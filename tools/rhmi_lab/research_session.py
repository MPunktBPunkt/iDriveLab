from __future__ import annotations

from pathlib import Path

from .capture import default_inbox
from .client import RhmiDebugClient
from .mission_evidence import MissionEvidence
from .planner import PlannedMission
from .session_engine import SessionEngine


from .mission_spec import drain_chat_since as _drain_chat_since
from .mission_spec import load_mission_spec

# re-export for CLI and tests
__all__ = ["ResearchSession", "load_mission_spec", "format_leglos_summary", "_drain_chat_since"]


class ResearchSession:
    """Legacy entrypoint — delegates to SessionEngine (journal, FSM, one TCP client)."""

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
        dry_run: bool = False,
    ):
        self.host = host
        self.port = port
        self.token = token
        self.out_root = out_root or default_inbox()
        self._engine = SessionEngine(
            host,
            port,
            token,
            human_timeout_s=human_timeout_s,
            out_root=self.out_root,
            apply_state=apply_state,
            apply_capability_map=apply_capability_map,
            dry_run=dry_run,
        )

    @property
    def client(self) -> RhmiDebugClient:
        return self._engine.client

    def connect(self) -> None:
        self._engine.connect()

    def close(self) -> None:
        self._engine.close()

    def run_mission_file(self, path: Path) -> MissionEvidence:
        try:
            return self._engine.run_mission_file(path)
        finally:
            self._engine.close()

    def run_mission(self, spec: dict[str, Any]) -> MissionEvidence:
        try:
            return self._engine.execute_mission(spec)
        finally:
            self._engine.close()

    def run_leglos(self) -> tuple[PlannedMission | None, MissionEvidence | None]:
        try:
            pairs = self._engine.leg_los(max_missions=1)
            if not pairs:
                return None, None
            decision, ev = pairs[0]
            return decision.selected, ev
        finally:
            self._engine.close()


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