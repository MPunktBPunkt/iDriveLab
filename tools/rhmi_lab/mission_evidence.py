from __future__ import annotations

import json
from dataclasses import asdict, dataclass, field
from datetime import datetime, timezone
from pathlib import Path
from typing import Any

from .capture import default_inbox


@dataclass
class StepEvidence:
    step_id: str
    kind: str
    ok: bool
    detail: str
    at_utc: str
    payload: dict[str, Any] = field(default_factory=dict)


@dataclass
class MissionEvidence:
    mission_id: str
    open_question_id: str
    question: str
    host: str
    port: int
    debug_session_id: str = ""
    profile: str = ""
    wire_ok: bool = False
    human_response: str = ""
    human_comment: str = ""
    classification: str = "UNKNOWN"
    classification_note: str = ""
    chat_observations: list[dict[str, Any]] = field(default_factory=list)
    steps: list[StepEvidence] = field(default_factory=list)
    hypotheses: list[dict[str, Any]] = field(default_factory=list)
    diagnose_before: dict[str, Any] = field(default_factory=dict)
    diagnose_after: dict[str, Any] = field(default_factory=dict)
    trace_jsonl_path: str | None = None
    stop_reason: str | None = None

    def add_step(self, **kwargs: Any) -> None:
        self.steps.append(StepEvidence(**kwargs))

    def write_bundle(self, root: Path | None = None, trace_events: list[dict[str, Any]] | None = None) -> Path:
        base = root or default_inbox()
        safe = self.mission_id.replace("/", "-")
        out = base / f"mission-{safe}"
        out.mkdir(parents=True, exist_ok=True)
        manifest = {
            "missionId": self.mission_id,
            "openQuestionId": self.open_question_id,
            "question": self.question,
            "classification": self.classification,
            "classificationNote": self.classification_note,
            "wireOk": self.wire_ok,
            "humanResponse": self.human_response,
            "humanComment": self.human_comment,
            "host": self.host,
            "port": self.port,
            "debugSessionId": self.debug_session_id,
            "profile": self.profile,
            "stopReason": self.stop_reason,
            "writtenUtc": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
        }
        (out / "manifest.json").write_text(
            json.dumps(manifest, indent=2, ensure_ascii=False) + "\n",
            encoding="utf-8",
        )
        (out / "steps.jsonl").write_text(
            "".join(json.dumps(asdict(s), ensure_ascii=False) + "\n" for s in self.steps),
            encoding="utf-8",
        )
        (out / "hypotheses.json").write_text(
            json.dumps(self.hypotheses, indent=2, ensure_ascii=False) + "\n",
            encoding="utf-8",
        )
        if self.chat_observations:
            (out / "chat-observations.jsonl").write_text(
                "".join(json.dumps(c, ensure_ascii=False) + "\n" for c in self.chat_observations),
                encoding="utf-8",
            )
        if trace_events:
            tp = out / "rhmi-trace.jsonl"
            tp.write_text("".join(json.dumps(e, ensure_ascii=False) + "\n" for e in trace_events))
            self.trace_jsonl_path = str(tp)
        return out