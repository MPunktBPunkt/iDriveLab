from __future__ import annotations

import json
import logging
import uuid
from pathlib import Path
from typing import Any

from .assertions import evaluate_all
from .capability_map import apply_capability_patch, load_capability_map, propose_capability_updates, save_capability_map
from .capture import default_inbox, snapshot_diagnose
from .classification import (
    OUTCOME_HU_VISIBLE_UNKNOWN,
    capability_status_for_outcome,
    derive_autonomous_outcome,
    derive_outcome,
    human_observation_for_checkpoint,
    interpret_operator_answer,
    legacy_classification_label,
)
from .client import RhmiDebugClient
from .context import LabContext
from .delivery import DeliveryStatus
from .event_journal import EventJournal, EventType
from .fake_debug_client import FakeRhmiDebugClient
from .mission_evidence import MissionEvidence
from .operator import OperatorSession
from .operator_guard import check_duplicate_instruction, validate_operator_response
from .planner import PlannerDecision, PlannedMission, plan_next
from .mission_spec import drain_chat_since as _drain_chat_since
from .mission_spec import load_mission_spec, utc_now as _utc
from .research_state import apply_state_patch, load_state, patch_from_mission_result, save_state, write_patch_json
from .runner import execute_step
from .session_persist import (
    default_session_doc,
    get_active_session_id,
    new_run_id,
    new_session_id,
    save_session_doc,
    session_dir,
    set_active_session,
    write_state_transition,
)
from .states import ConnectionState, MissionLifecycle, SessionState, transition_session

log = logging.getLogger("rhmi_lab.session")

WIRE_STEP_IDS = frozenset({"state23", "apply_imageid", "diagnose_lab", "diagnose_rhmi"})


class SessionEngine:
    """Host-side research session: one TCP client, mission FSM, event journal."""

    def __init__(
        self,
        host: str,
        port: int,
        token: str,
        *,
        session_id: str | None = None,
        dry_run: bool = False,
        human_timeout_s: float = 600,
        out_root: Path | None = None,
        apply_state: bool = False,
        apply_capability_map: bool = False,
        client: RhmiDebugClient | None = None,
        autonomous: bool = False,
    ):
        self.host = host
        self.port = port
        self.token = token
        self.dry_run = dry_run
        self.human_timeout_s = human_timeout_s
        self.out_root = out_root or default_inbox()
        self.apply_state = apply_state
        self.apply_capability_map = apply_capability_map or apply_state
        self.autonomous = autonomous

        self.session_id = session_id or get_active_session_id() or new_session_id()
        self.doc = default_session_doc(self.session_id)
        if session_id is None:
            set_active_session(self.session_id)

        jpath = session_dir(self.session_id) / "events.jsonl"
        self.journal = EventJournal(self.session_id, path=jpath)

        if client is not None:
            self.client = client
        elif dry_run:
            self.client = FakeRhmiDebugClient()
        else:
            self.client = RhmiDebugClient(host, port, token)
        self.operator = OperatorSession(self.client)
        self.ctx = LabContext(client=self.client)

        self.delivery: dict[str, DeliveryStatus] = {}
        self.paused = False
        self._processed_instructions: set[str] = set()

    def _set_session(self, state: SessionState, *, strict: bool = False) -> None:
        prev = SessionState(self.doc["sessionState"])
        self.doc["sessionState"] = transition_session(prev, state, strict=strict).value
        write_state_transition(self.session_id, "session", prev.value, state.value)
        self.journal.append(EventType.SESSION_STATE, payload={"from": prev.value, "to": state.value})
        save_session_doc(self.session_id, self.doc)

    def _set_connection(self, state: ConnectionState) -> None:
        prev = self.doc.get("connectionState", ConnectionState.DISCONNECTED.value)
        self.doc["connectionState"] = state.value
        write_state_transition(self.session_id, "connection", str(prev), state.value)
        self.journal.append(EventType.CONNECTION_STATE, payload={"from": prev, "to": state.value})
        save_session_doc(self.session_id, self.doc)

    def _set_mission_lifecycle(self, state: MissionLifecycle, mission_id: str = "") -> None:
        prev = self.doc.get("missionLifecycle", MissionLifecycle.PROPOSED.value)
        self.doc["missionLifecycle"] = state.value
        if mission_id:
            self.doc["currentMissionId"] = mission_id
        write_state_transition(self.session_id, "mission", str(prev), state.value)
        self.journal.append(
            EventType.MISSION_STATE,
            mission_id=mission_id or self.doc.get("currentMissionId", ""),
            payload={"from": prev, "to": state.value},
        )
        save_session_doc(self.session_id, self.doc)

    def connect(self) -> None:
        if self.dry_run:
            self._set_connection(ConnectionState.CONNECTING)
            self.client.connect()
            self._set_connection(ConnectionState.AUTHENTICATED)
            self._set_session(SessionState.CONNECTED)
            return
        try:
            self._set_connection(ConnectionState.CONNECTING)
            self.operator.connect()
            self._set_connection(ConnectionState.AUTHENTICATED)
            self._set_session(SessionState.CONNECTED)
        except OSError as exc:
            self.journal.append(EventType.ERROR, payload={"phase": "connect", "error": str(exc)})
            self._set_connection(ConnectionState.DEGRADED)
            raise

    def close(self) -> None:
        self.client.close()
        self._set_connection(ConnectionState.CLOSED)
        self._set_session(SessionState.CLOSED)

    def start(self) -> str:
        log.info("[SESSION] start %s", self.session_id)
        self.journal.append(EventType.SYSTEM, payload={"action": "start"})
        self._set_session(SessionState.SESSION_STARTING)
        self.connect()
        self._set_session(SessionState.READING_RESEARCH_STATE)
        return self.session_id

    def status(self) -> dict[str, Any]:
        state = load_state()
        cmap = load_capability_map()
        decision = plan_next(state, capability_map=cmap)
        return {
            "sessionId": self.session_id,
            "sessionState": self.doc["sessionState"],
            "connectionState": self.doc["connectionState"],
            "missionLifecycle": self.doc["missionLifecycle"],
            "currentMissionId": self.doc.get("currentMissionId", ""),
            "currentRunId": self.doc.get("currentRunId", ""),
            "paused": self.doc.get("paused", False),
            "openQuestions": len(state.get("open_questions") or []),
            "unknownCapabilities": len([c for c in cmap.get("capabilities") or [] if c.get("status") == "UNKNOWN"]),
            "nextMission": decision.selected.mission_id if decision else None,
        }

    def pause(self) -> None:
        self.doc["paused"] = True
        self.paused = True
        self._set_session(SessionState.PAUSED)
        save_session_doc(self.session_id, self.doc)

    def resume(self) -> None:
        self.doc["paused"] = False
        self.paused = False
        st = self.doc.get("sessionState", SessionState.PAUSED.value)
        if st == SessionState.RESUME_REVIEW_REQUIRED.value:
            raise RuntimeError("resume blocked: RESUME_REVIEW_REQUIRED")
        self._set_session(SessionState.MISSION_SELECTED)
        save_session_doc(self.session_id, self.doc)

    def abort(self) -> None:
        self._set_session(SessionState.ABORTED)
        self._set_mission_lifecycle(MissionLifecycle.ABORTED)

    def dry_run_plan(self) -> PlannerDecision | None:
        self._set_session(SessionState.READING_RESEARCH_STATE)
        decision = plan_next()
        if decision:
            self.journal.append(EventType.PLANNER, payload=decision.to_dict())
            (session_dir(self.session_id) / "planner-decision.json").write_text(
                json.dumps(decision.to_dict(), indent=2) + "\n",
                encoding="utf-8",
            )
            spec = load_mission_spec(decision.selected.mission_path)
            preview = {
                "missionId": spec.get("missionId"),
                "steps": [
                    {
                        "id": s.get("id"),
                        "kind": s.get("kind") or s.get("command"),
                    }
                    for s in spec.get("steps") or []
                ],
            }
            (session_dir(self.session_id) / "dry-run-preview.json").write_text(
                json.dumps(preview, indent=2) + "\n",
                encoding="utf-8",
            )
        return decision

    def leg_los(self, *, max_missions: int = 1, planner_decision: PlannerDecision | None = None) -> list[tuple[PlannerDecision, MissionEvidence]]:
        if not self.doc.get("connectionState") == ConnectionState.AUTHENTICATED.value:
            self.start()
        self._set_session(SessionState.READING_RESEARCH_STATE)
        results: list[tuple[PlannerDecision, MissionEvidence]] = []
        for _ in range(max_missions):
            if self.paused:
                break
            decision = planner_decision or plan_next()
            planner_decision = None
            if not decision:
                break
            self.journal.append(EventType.PLANNER, payload=decision.to_dict())
            (session_dir(self.session_id) / "planner-decision.json").write_text(
                json.dumps(decision.to_dict(), indent=2) + "\n",
                encoding="utf-8",
            )
            self._set_session(SessionState.MISSION_SELECTED)
            spec = load_mission_spec(decision.selected.mission_path)
            ev = self.execute_mission(spec, planner_decision=decision)
            results.append((decision, ev))
            self._set_session(SessionState.MISSION_COMPLETE)
            self._set_session(SessionState.NEXT_MISSION)
        return results

    def execute_mission(
        self,
        spec: dict[str, Any],
        *,
        run_id: str | None = None,
        planner_decision: PlannerDecision | None = None,
    ) -> MissionEvidence:
        mission_id = str(spec.get("missionId", "MISSION-UNKNOWN"))
        open_q = str(spec.get("openQuestionId", ""))
        profile = str(spec.get("profile", "id5-basic-lab"))
        self.ctx.vars["profile"] = profile
        run_id = run_id or new_run_id(mission_id, self.session_id)
        self.doc["currentRunId"] = run_id
        self._set_mission_lifecycle(MissionLifecycle.SELECTED, mission_id)
        self._set_session(SessionState.PREPARING)

        cap_ids = [str(x) for x in spec.get("capability_ids") or []]
        class_cfg = spec.get("classification") or {}
        auto_run = bool(spec.get("autonomousRun")) or self.autonomous
        requires_human = (
            not auto_run
            and (
                bool(class_cfg.get("requires_human"))
                or any((s.get("kind") == "human_checkpoint") for s in (spec.get("steps") or []))
            )
        )

        ev = MissionEvidence(
            mission_id=mission_id,
            open_question_id=open_q,
            question=str(spec.get("question", "")),
            host=self.host,
            port=self.port,
            profile=profile,
            hypotheses=list(spec.get("hypotheses") or []),
            capability_ids=cap_ids,
        )
        ev.autonomous_run = auto_run
        if not self.dry_run and self.doc.get("connectionState") != ConnectionState.AUTHENTICATED.value:
            self.connect()
        elif self.dry_run:
            self.client.connect()

        ev.debug_session_id = getattr(self.client, "debug_session_id", "")
        if self.dry_run and isinstance(self.client, FakeRhmiDebugClient):
            self.client.menu_profile_id = profile
        trace_mark = self.client.event_count()
        chat_buf: list[dict[str, Any]] = []
        wire_ok = True
        wire_layers: dict[str, bool] = {}
        last_human = ""
        human_observations: list[dict[str, Any]] = []
        active_instruction_id = ""

        try:
            self._set_mission_lifecycle(MissionLifecycle.PREPARING, mission_id)
            if not self._check_preconditions(spec, ev):
                traces = self.client.drain_events(trace_mark)
                return self._finalize_mission(
                    ev,
                    spec,
                    traces,
                    wire_ok,
                    wire_layers,
                    last_human,
                    requires_human,
                    cap_ids,
                    run_id,
                    planner_decision,
                    human_observations,
                )

            self._set_session(SessionState.EXECUTING)
            self._set_mission_lifecycle(MissionLifecycle.RUNNING, mission_id)
            steps = spec.get("steps") or []
            rpc_index = 0
            for step in steps:
                if self.paused:
                    ev.stop_reason = "paused"
                    break
                kind = step.get("kind") or ("rpc" if step.get("command") else "")
                _drain_chat_since(self.client, trace_mark, chat_buf)

                if kind == "human_checkpoint":
                    if auto_run:
                        step_id = str(step.get("id", "human"))
                        ev.human_deferred = True
                        ev.add_step(
                            step_id=step_id,
                            kind="human_deferred",
                            ok=True,
                            detail="HUMAN_REQUIRED",
                            at_utc=_utc(),
                            payload={"reason": "autonomous_run_visibility_not_observed"},
                        )
                        self.journal.append(
                            EventType.CLASSIFICATION,
                            mission_id=mission_id,
                            step_id=step_id,
                            payload={"outcome": "HUMAN_REQUIRED", "skipped": True},
                        )
                        continue
                    self._set_session(SessionState.WAITING_FOR_HU_OBSERVATION)
                    self._set_connection(ConnectionState.WAITING_OPERATOR)
                    self._set_mission_lifecycle(MissionLifecycle.WAITING_OBSERVATION, mission_id)
                    step_id = str(step.get("id", "human"))
                    corr = str(uuid.uuid4())
                    iid = self.operator.send_instruction(
                        experiment_id=mission_id,
                        step_id=step_id,
                        step_index=int(step.get("step_index", 1)),
                        step_count=int(step.get("step_count", 1)),
                        title=str(step.get("title", mission_id)),
                        text=str(step.get("text", "")),
                        expected_hint=str(step.get("expected_hint", "")),
                        responses=list(step.get("responses") or ["JA", "NEIN", "KOMMENTAR", "BEENDEN"]),
                    )
                    active_instruction_id = iid
                    self.doc["activeInstructionId"] = iid
                    save_session_doc(self.session_id, self.doc)
                    self.journal.append(
                        EventType.OPERATOR_INSTRUCTION,
                        mission_id=mission_id,
                        step_id=step_id,
                        correlation_id=corr,
                        payload={"instructionId": iid, "text": step.get("text", "")},
                    )
                    ev.add_step(
                        step_id=step_id,
                        kind="human_checkpoint",
                        ok=True,
                        detail=f"instruction sent {iid}",
                        at_utc=_utc(),
                        payload={"instructionId": iid, "correlation_id": corr},
                    )
                    wait_mark = self.client.event_count()
                    since_idx = wait_mark
                    if self.dry_run:
                        auto = str(step.get("dry_run_operator", "JA"))
                        synth = {
                            "type": "debug_user_response",
                            "instructionId": iid,
                            "experimentId": mission_id,
                            "stepId": step_id,
                            "response": auto,
                            "comment": step.get("dry_run_comment", ""),
                        }
                        with self.client._lock:
                            self.client._lines.append(synth)
                    resp = self.operator.wait_for(
                        "debug_user_response",
                        timeout_s=self.human_timeout_s if not self.dry_run else 1.0,
                        predicate=lambda m, iid=iid: m.get("instructionId") == iid,
                        since_index=since_idx,
                    )
                    _drain_chat_since(self.client, trace_mark, chat_buf)
                    ok_resp, reason = validate_operator_response(
                        resp or {},
                        active_instruction_id=iid,
                        active_mission_id=mission_id,
                        active_step_id=step_id,
                    )
                    if not resp:
                        ev.stop_reason = "human_timeout"
                        self.journal.append(EventType.OPERATOR_STALE, payload={"reason": "timeout"})
                        break
                    if not ok_resp:
                        ev.stop_reason = reason
                        self.journal.append(EventType.OPERATOR_STALE, payload={"reason": reason, "msg": resp})
                        break
                    dup_ok, dup_reason = check_duplicate_instruction(self._processed_instructions, iid)
                    if not dup_ok:
                        ev.stop_reason = dup_reason
                        self.journal.append(EventType.OPERATOR_STALE, payload={"reason": dup_reason})
                        break
                    self._processed_instructions.add(iid)
                    last_human = interpret_operator_answer(str(resp.get("response", "")), expects_visibility=True)
                    ev.human_response = last_human
                    ev.human_comment = str(resp.get("comment") or "")
                    obs = human_observation_for_checkpoint(last_human, ev.human_comment)
                    obs.update(
                        {
                            "mission_id": mission_id,
                            "step_id": step_id,
                            "run_id": run_id,
                            "correlation_id": corr,
                        },
                    )
                    human_observations.append(obs)
                    self.journal.append(
                        EventType.HUMAN_OBSERVATION,
                        mission_id=mission_id,
                        step_id=step_id,
                        correlation_id=corr,
                        payload=obs,
                    )
                    self.journal.append(
                        EventType.OPERATOR_RESPONSE,
                        mission_id=mission_id,
                        step_id=step_id,
                        payload=resp,
                    )
                    ev.add_step(
                        step_id=step_id,
                        kind="human_response",
                        ok=last_human not in ("BEENDEN", "NÄCHSTES"),
                        detail=last_human,
                        at_utc=_utc(),
                        payload=resp,
                    )
                    if last_human == "BEENDEN":
                        ev.stop_reason = "operator_abort"
                        break
                    if last_human == "NÄCHSTES":
                        ev.stop_reason = "operator_skip"
                        break
                    self._set_connection(ConnectionState.STREAMING_EVENTS)
                    continue

                if kind == "chat_listen":
                    ev.add_step(step_id=str(step.get("id", "chat")), kind="chat_listen", ok=True, detail="drain", at_utc=_utc())
                    continue

                step_id = str(step.get("id", step.get("command", f"rpc-{rpc_index}")))
                corr = str(uuid.uuid4())
                self._set_connection(ConnectionState.COMMAND_PENDING)
                self.delivery[step_id] = DeliveryStatus.NOT_SENT
                self.journal.append(
                    EventType.WIRE_TX,
                    mission_id=mission_id,
                    step_id=step_id,
                    correlation_id=corr,
                    payload={"command": step.get("command"), "step": step},
                )
                try:
                    rec = execute_step(self.ctx, step, rpc_index)
                    self.delivery[step_id] = DeliveryStatus.RESULT_RECEIVED if rec.ok else DeliveryStatus.FAILED
                    self.journal.append(
                        EventType.WIRE_RX,
                        mission_id=mission_id,
                        step_id=step_id,
                        correlation_id=corr,
                        payload={"ok": rec.ok, "detail": rec.detail},
                    )
                except (OSError, ConnectionError) as exc:
                    self.delivery[step_id] = DeliveryStatus.DELIVERY_UNKNOWN
                    self.journal.append(EventType.RECONNECT, payload={"step_id": step_id, "error": str(exc)})
                    self._set_session(SessionState.CHANNEL_LOST)
                    self._set_connection(ConnectionState.RECONNECTING)
                    ev.stop_reason = "delivery_unknown"
                    self.doc["sessionState"] = SessionState.RESUME_REVIEW_REQUIRED.value
                    save_session_doc(self.session_id, self.doc)
                    raise
                rpc_index += 1
                if not rec.ok:
                    wire_ok = False
                if step.get("command") in ("raw_etch_imageid", "rhmi_set_data", "rhmi_set_data_image"):
                    wire_ok = wire_ok and rec.ok
                ev.add_step(
                    step_id=step_id,
                    kind="rpc",
                    ok=rec.ok,
                    detail=rec.detail,
                    at_utc=rec.at_utc,
                    payload={**rec.step, "correlation_id": corr, "delivery": self.delivery[step_id].value},
                )
                wire_layers[step_id] = rec.ok
                if step.get("command") == "wait" and not rec.ok:
                    wire_ok = False
                self._set_connection(ConnectionState.STREAMING_EVENTS)

            return self._finalize_mission(
                ev,
                spec,
                self.client.drain_events(trace_mark),
                wire_ok,
                wire_layers,
                last_human,
                requires_human,
                cap_ids,
                run_id,
                planner_decision,
                human_observations,
            )
        finally:
            self.operator.clear_instruction(mission_id)
            if not self.dry_run:
                pass  # keep connection for leg_los multi-mission

    def _check_preconditions(self, spec: dict[str, Any], ev: MissionEvidence) -> bool:
        pre = spec.get("preconditions") or []
        if not pre:
            return True
        self.ctx.refresh_diagnose()
        ev.diagnose_before = snapshot_diagnose(self.ctx)
        ok, outcomes = evaluate_all(self.ctx, pre)
        detail = "; ".join(o.detail for o in outcomes if not o.passed) or "ok"
        ev.add_step(
            step_id="preconditions",
            kind="rpc",
            ok=ok,
            detail=detail,
            at_utc=_utc(),
            payload={"outcomes": [o.detail for o in outcomes]},
        )
        if not ok:
            ev.stop_reason = "preconditions_failed"
            self._set_mission_lifecycle(MissionLifecycle.BLOCKED)
        return ok

    def _finalize_mission(
        self,
        ev: MissionEvidence,
        spec: dict[str, Any],
        traces: list[dict[str, Any]],
        wire_ok: bool,
        wire_layers: dict[str, bool],
        last_human: str,
        requires_human: bool,
        cap_ids: list[str],
        run_id: str,
        planner_decision: PlannerDecision | None,
        human_observations: list[dict[str, Any]],
    ) -> MissionEvidence:
        mission_id = ev.mission_id
        open_q = ev.open_question_id
        ev.wire_ok = wire_ok
        ev.wire_layers = wire_layers
        self.ctx.refresh_diagnose()
        ev.diagnose_after = snapshot_diagnose(self.ctx)

        self._set_session(SessionState.CLASSIFYING)
        self._set_mission_lifecycle(MissionLifecycle.CLASSIFYING, mission_id)
        hu_event_seen = any(t.get("type") == "rhmi_event" for t in traces)
        if ev.autonomous_run or ev.human_deferred:
            outcome, note = derive_autonomous_outcome(
                wire_ok=wire_ok,
                human=last_human or "",
                stop_reason=ev.stop_reason,
                requires_human=requires_human or ev.human_deferred,
                human_deferred=ev.human_deferred,
                hu_event_seen=hu_event_seen,
            )
            if ev.human_deferred and wire_ok and outcome == OUTCOME_HU_VISIBLE_UNKNOWN:
                note = "wire confirmed; HU visibility HUMAN_REQUIRED"
        else:
            outcome, note = derive_outcome(
                wire_ok=wire_ok,
                human=last_human or "",
                stop_reason=ev.stop_reason,
                requires_human=requires_human,
            )
        ev.outcome_label = outcome
        ev.evidence_status = capability_status_for_outcome(outcome)
        ev.classification_note = note
        ev.classification = legacy_classification_label(outcome, ev.evidence_status)
        self.journal.append(
            EventType.CLASSIFICATION,
            mission_id=mission_id,
            payload={
                "outcome": outcome,
                "evidenceStatus": ev.evidence_status,
                "wireOk": wire_ok,
                "human": last_human,
            },
        )

        self._set_session(SessionState.EVIDENCE_COMMIT)
        bundle_rel = f"mission-{mission_id.replace('/', '-')}"
        cap_patch = propose_capability_updates(
            load_capability_map(),
            mission_id=mission_id,
            outcome=outcome,
            bundle_rel=bundle_rel,
            observation=note,
            capability_ids=cap_ids or None,
        )
        self.journal.append(EventType.CAPABILITY_PROPOSAL, mission_id=mission_id, payload=cap_patch)
        bundle = ev.write_bundle(self.out_root, traces, capability_patch=cap_patch)

        session_snapshot = {
            "sessionId": self.session_id,
            "runId": run_id,
            "sessionState": self.doc["sessionState"],
            "connectionState": self.doc["connectionState"],
            "delivery": {k: v.value for k, v in self.delivery.items()},
        }
        (bundle / "session.json").write_text(json.dumps(session_snapshot, indent=2) + "\n", encoding="utf-8")
        self.journal.flush_to(bundle)
        if planner_decision:
            (bundle / "planner-decision.json").write_text(
                json.dumps(planner_decision.to_dict(), indent=2) + "\n",
                encoding="utf-8",
            )
        if human_observations:
            (bundle / "operator-observations.jsonl").write_text(
                "".join(json.dumps(o, ensure_ascii=False) + "\n" for o in human_observations),
                encoding="utf-8",
            )

        patch = patch_from_mission_result(mission_id, open_q, ev.classification, f"{outcome}: {note}", {})
        write_patch_json(patch, bundle)

        self._set_session(SessionState.CAPABILITY_UPDATE_PROPOSED)
        self._set_mission_lifecycle(MissionLifecycle.REVIEW_REQUIRED, mission_id)

        if self.apply_state:
            save_state(apply_state_patch(load_state(), patch))
        if self.apply_capability_map:
            save_capability_map(apply_capability_patch(load_capability_map(), cap_patch))

        return ev

    def run_mission_file(self, path: Path) -> MissionEvidence:
        return self.execute_mission(load_mission_spec(path))

    def execute_mission_autonomous(self, spec: dict[str, Any]) -> MissionEvidence:
        prev = self.autonomous
        self.autonomous = True
        try:
            return self.execute_mission(spec)
        finally:
            self.autonomous = prev