from __future__ import annotations

import json
import time
from datetime import datetime, timezone
from pathlib import Path
from typing import Any

from .assertions import evaluate_all
from .capture import default_inbox, snapshot_diagnose
from .client import RhmiDebugClient
from .context import LabContext
from .mission_evidence import MissionEvidence
from .operator import OperatorSession
from .planner import PlannedMission, select_next_mission
from .capability_map import apply_capability_patch, load_capability_map, propose_capability_updates, save_capability_map
from .classification import capability_status_for_outcome, derive_outcome, legacy_classification_label
from .research_state import apply_state_patch, load_state, patch_from_mission_result, save_state, write_patch_json
from .runner import execute_step


def _utc() -> str:
    return datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")


def load_mission_spec(path: Path) -> dict[str, Any]:
    text = path.read_text(encoding="utf-8")
    if path.suffix in (".yaml", ".yml"):
        try:
            import yaml  # type: ignore
        except ImportError as e:
            raise RuntimeError("PyYAML required for YAML missions") from e
        data = yaml.safe_load(text)
    else:
        data = json.loads(text)
    if not isinstance(data, dict):
        raise ValueError("mission spec must be a JSON object")
    return data


def _drain_chat_since(
    client: RhmiDebugClient,
    mark: int,
    buf: list[dict[str, Any]],
) -> int:
    for msg in client.drain_events(mark):
        if msg.get("type") == "debug_chat_message" and msg.get("author") == "operator":
            buf.append(msg)
    return client.event_count()


class ResearchSession:
    """One TCP debug channel: RPC, trace, operator instructions, chat (listen-only)."""

    def __init__(
        self,
        host: str,
        port: int,
        token: str,
        *,
        human_timeout_s: float = 600,
        out_root: Path | None = None,
        apply_state: bool = False,
        apply_capability_map: bool = False,
    ):
        self.host = host
        self.port = port
        self.token = token
        self.human_timeout_s = human_timeout_s
        self.out_root = out_root or default_inbox()
        self.apply_state = apply_state
        self.apply_capability_map = apply_capability_map or apply_state
        self.client = RhmiDebugClient(host, port, token)
        self.operator = OperatorSession(self.client)
        self.ctx = LabContext(client=self.client)

    def connect(self) -> None:
        self.operator.connect()

    def close(self) -> None:
        self.client.close()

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
            ev.classification = "REJECTED"
            ev.classification_note = detail
        return ok

    def run_mission_file(self, path: Path) -> MissionEvidence:
        spec = load_mission_spec(path)
        return self.run_mission(spec)

    def run_mission(self, spec: dict[str, Any]) -> MissionEvidence:
        mission_id = str(spec.get("missionId", "MISSION-UNKNOWN"))
        open_q = str(spec.get("openQuestionId", ""))
        profile = str(spec.get("profile", "id5-basic-lab"))
        self.ctx.vars["profile"] = profile

        cap_ids = [str(x) for x in spec.get("capability_ids") or []]
        class_cfg = spec.get("classification") or {}
        requires_human = bool(class_cfg.get("requires_human")) or any(
            (s.get("kind") == "human_checkpoint") for s in (spec.get("steps") or [])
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
        self.connect()
        ev.debug_session_id = self.client.debug_session_id
        trace_mark = self.client.event_count()
        chat_buf: list[dict[str, Any]] = []
        wire_ok = True
        wire_layers: dict[str, bool] = {}
        last_human = ""

        try:
            if not self._check_preconditions(spec, ev):
                traces = self.client.drain_events(trace_mark)
                ev.write_bundle(self.out_root, traces)
                return ev

            steps = spec.get("steps") or []
            rpc_index = 0
            for step in steps:
                kind = step.get("kind") or ("rpc" if step.get("command") else "")
                chat_mark = _drain_chat_since(self.client, trace_mark, chat_buf)

                if kind == "human_checkpoint":
                    exp_id = mission_id
                    iid = self.operator.send_instruction(
                        experiment_id=exp_id,
                        step_id=str(step.get("id", "human")),
                        step_index=int(step.get("step_index", 1)),
                        step_count=int(step.get("step_count", 1)),
                        title=str(step.get("title", mission_id)),
                        text=str(step.get("text", "")),
                        expected_hint=str(step.get("expected_hint", "")),
                        responses=list(step.get("responses") or ["JA", "NEIN", "KOMMENTAR", "BEENDEN"]),
                    )
                    ev.add_step(
                        step_id=str(step.get("id", "human")),
                        kind="human_checkpoint",
                        ok=True,
                        detail=f"instruction sent {iid}",
                        at_utc=_utc(),
                        payload={"instructionId": iid},
                    )
                    wait_mark = self.client.event_count()
                    resp = self.operator.wait_for(
                        "debug_user_response",
                        timeout_s=self.human_timeout_s,
                        predicate=lambda m, iid=iid: m.get("instructionId") == iid,
                    )
                    _drain_chat_since(self.client, wait_mark, chat_buf)
                    if not resp:
                        ev.stop_reason = "human_timeout"
                        ev.classification = "UNKNOWN"
                        ev.classification_note = "no operator response"
                        break
                    if resp.get("rejected"):
                        ev.stop_reason = "stale_instruction"
                        ev.classification = "REJECTED"
                        ev.classification_note = str(resp.get("rejected"))
                        break
                    last_human = str(resp.get("response", ""))
                    ev.human_response = last_human
                    ev.human_comment = str(resp.get("comment") or "")
                    ev.add_step(
                        step_id=str(step.get("id", "human")),
                        kind="human_response",
                        ok=last_human != "BEENDEN",
                        detail=last_human,
                        at_utc=_utc(),
                        payload=resp,
                    )
                    if last_human == "BEENDEN":
                        ev.stop_reason = "operator_abort"
                        break
                    continue

                if kind == "chat_listen":
                    ev.add_step(
                        step_id=str(step.get("id", "chat")),
                        kind="chat_listen",
                        ok=True,
                        detail="passive drain only",
                        at_utc=_utc(),
                    )
                    continue

                # RPC / executor step
                rec = execute_step(self.ctx, step, rpc_index)
                rpc_index += 1
                if not rec.ok:
                    wire_ok = False
                if step.get("command") == "raw_etch_imageid" or step.get("command") in (
                    "rhmi_set_data",
                    "rhmi_set_data_image",
                ):
                    wire_ok = wire_ok and rec.ok
                sid = str(step.get("id", rec.step.get("command", f"rpc-{rpc_index}")))
                ev.add_step(
                    step_id=sid,
                    kind="rpc",
                    ok=rec.ok,
                    detail=rec.detail,
                    at_utc=rec.at_utc,
                    payload=rec.step,
                )
                wire_layers[sid] = rec.ok
                if step.get("command") == "wait" and not rec.ok:
                    wire_ok = False

            ev.wire_ok = wire_ok
            ev.wire_layers = dict(wire_layers)
            ev.chat_observations = chat_buf
            self.ctx.refresh_diagnose()
            ev.diagnose_after = snapshot_diagnose(self.ctx)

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

            traces = self.client.drain_events(trace_mark)
            bundle_rel = f"mission-{mission_id.replace('/', '-')}"
            cap_patch = propose_capability_updates(
                load_capability_map(),
                mission_id=mission_id,
                outcome=outcome,
                bundle_rel=bundle_rel,
                observation=note,
                capability_ids=cap_ids or None,
            )
            bundle = ev.write_bundle(
                self.out_root,
                traces,
                capability_patch=cap_patch,
            )
            patch = patch_from_mission_result(
                mission_id,
                open_q,
                ev.classification,
                f"{outcome}: {note}",
                {},
            )
            write_patch_json(patch, bundle)

            if self.apply_state:
                state = load_state()
                save_state(apply_state_patch(state, patch))

            if self.apply_capability_map:
                cmap = load_capability_map()
                updated = apply_capability_patch(cmap, cap_patch)
                save_capability_map(updated)

            return ev
        finally:
            self.operator.clear_instruction(mission_id)
            self.close()

    def run_leglos(self) -> tuple[PlannedMission | None, MissionEvidence | None]:
        state = load_state()
        planned = select_next_mission(state)
        if not planned:
            return None, None
        spec = load_mission_spec(planned.mission_path)
        ev = self.run_mission(spec)
        return planned, ev


def format_leglos_summary(planned: PlannedMission, ev: MissionEvidence, bundle: Path) -> str:
    lines = [
        f"Mission: {ev.mission_id}",
        f"Question ({planned.open_question_id}): {planned.question}",
        f"Outcome: {ev.outcome_label} · Evidence: {ev.evidence_status} ({ev.classification})",
        f"Wire layers: {ev.wire_layers}",
        f"Human: {ev.human_response or '-'}",
        f"Bundle: {bundle}",
    ]
    if ev.classification == "MEASURED":
        lines.append("Next: consider closing open question or deepening (e.g. repeat with second ImageID).")
    elif ev.wire_ok and ev.human_response == "NEIN":
        lines.append("Next: wire-accepted-not-visible — try adjacent model/state or photo evidence.")
    else:
        lines.append("Next: review stop_reason / preconditions before auto-continuing.")
    return "\n".join(lines)