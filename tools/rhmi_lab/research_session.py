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


def _classify(
    rules: list[dict[str, Any]],
    wire_ok: bool,
    human: str,
) -> tuple[str, str, dict[str, str]]:
    capability_updates: dict[str, str] = {}
    for rule in rules:
        when = rule.get("when") or {}
        w_wire = when.get("wire_ok")
        w_human = when.get("human")
        if w_wire is not None and bool(w_wire) != wire_ok:
            continue
        if w_human is not None and str(w_human) != human:
            continue
        result = str(rule.get("result", "UNKNOWN"))
        note = str(rule.get("note", ""))
        cap = rule.get("updates_capability")
        if cap:
            status = "MEASURED" if result == "MEASURED" else "PARTIAL"
            capability_updates[str(cap)] = status
        return result, note, capability_updates
    return "UNKNOWN", "no classification rule matched", capability_updates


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
    ):
        self.host = host
        self.port = port
        self.token = token
        self.human_timeout_s = human_timeout_s
        self.out_root = out_root or default_inbox()
        self.apply_state = apply_state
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

        ev = MissionEvidence(
            mission_id=mission_id,
            open_question_id=open_q,
            question=str(spec.get("question", "")),
            host=self.host,
            port=self.port,
            profile=profile,
            hypotheses=list(spec.get("hypotheses") or []),
        )
        self.connect()
        ev.debug_session_id = self.client.debug_session_id
        trace_mark = self.client.event_count()
        chat_buf: list[dict[str, Any]] = []
        wire_ok = True
        last_human = ""

        try:
            if not self._check_preconditions(spec, ev):
                ev.write_bundle(self.out_root, self.client.drain_events(trace_mark))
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
                ev.add_step(
                    step_id=str(step.get("id", rec.step.get("command", f"rpc-{rpc_index}"))),
                    kind="rpc",
                    ok=rec.ok,
                    detail=rec.detail,
                    at_utc=rec.at_utc,
                    payload=rec.step,
                )
                if step.get("command") == "wait" and not rec.ok:
                    wire_ok = False

            ev.wire_ok = wire_ok
            ev.chat_observations = chat_buf
            self.ctx.refresh_diagnose()
            ev.diagnose_after = snapshot_diagnose(self.ctx)

            rules = (spec.get("classification") or {}).get("rules") or []
            if not ev.stop_reason or ev.stop_reason not in ("preconditions_failed",):
                result, note, cap_updates = _classify(rules, wire_ok, last_human or "")
                ev.classification = result
                ev.classification_note = note
            else:
                cap_updates = {}

            bundle = ev.write_bundle(self.out_root, self.client.drain_events(trace_mark))
            patch = patch_from_mission_result(
                mission_id,
                open_q,
                ev.classification,
                ev.classification_note,
                cap_updates,
            )
            write_patch_json(patch, bundle)

            if self.apply_state and ev.classification in ("MEASURED", "UNKNOWN", "FAIL", "ABORTED"):
                state = load_state()
                new_state = apply_state_patch(state, patch)
                if cap_updates:
                    for k, v in cap_updates.items():
                        from .research_state import set_capability_status

                        set_capability_status(new_state, k, v)
                save_state(new_state)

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
        f"Classification: {ev.classification} — {ev.classification_note}",
        f"Wire ok: {ev.wire_ok} · Human: {ev.human_response or '-'}",
        f"Bundle: {bundle}",
    ]
    if ev.classification == "MEASURED":
        lines.append("Next: consider closing open question or deepening (e.g. repeat with second ImageID).")
    elif ev.wire_ok and ev.human_response == "NEIN":
        lines.append("Next: wire-accepted-not-visible — try adjacent model/state or photo evidence.")
    else:
        lines.append("Next: review stop_reason / preconditions before auto-continuing.")
    return "\n".join(lines)