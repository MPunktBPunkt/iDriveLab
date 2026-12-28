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
    wire_layers: dict[str, bool] = field(default_factory=dict)
    human_response: str = ""
    human_comment: str = ""
    classification: str = "UNKNOWN"
    outcome_label: str = "INCONCLUSIVE"
    evidence_status: str | None = None
    classification_note: str = ""
    capability_ids: list[str] = field(default_factory=list)
    chat_observations: list[dict[str, Any]] = field(default_factory=list)
    steps: list[StepEvidence] = field(default_factory=list)
    hypotheses: list[dict[str, Any]] = field(default_factory=list)
    diagnose_before: dict[str, Any] = field(default_factory=dict)
    diagnose_after: dict[str, Any] = field(default_factory=dict)
    trace_jsonl_path: str | None = None
    stop_reason: str | None = None
    human_deferred: bool = False
    autonomous_run: bool = False
    capability_patch: dict[str, Any] = field(default_factory=dict)

    def add_step(self, **kwargs: Any) -> None:
        self.steps.append(StepEvidence(**kwargs))

    def write_bundle(
        self,
        root: Path | None = None,
        trace_events: list[dict[str, Any]] | None = None,
        capability_patch: dict[str, Any] | None = None,
    ) -> Path:
        base = root or default_inbox()
        safe = self.mission_id.replace("/", "-")
        out = base / f"mission-{safe}"
        out.mkdir(parents=True, exist_ok=True)
        written = datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")

        mission_doc = {
            "missionId": self.mission_id,
            "openQuestionId": self.open_question_id,
            "question": self.question,
            "profile": self.profile,
            "hypotheses": self.hypotheses,
            "capabilityIds": self.capability_ids,
            "writtenUtc": written,
        }
        (out / "mission.json").write_text(
            json.dumps(mission_doc, indent=2, ensure_ascii=False) + "\n",
            encoding="utf-8",
        )

        manifest = {
            "missionId": self.mission_id,
            "openQuestionId": self.open_question_id,
            "question": self.question,
            "outcomeLabel": self.outcome_label,
            "evidenceStatus": self.evidence_status,
            "classification": self.classification,
            "classificationNote": self.classification_note,
            "wireOk": self.wire_ok,
            "wireLayers": self.wire_layers,
            "humanResponse": self.human_response,
            "humanComment": self.human_comment,
            "host": self.host,
            "port": self.port,
            "debugSessionId": self.debug_session_id,
            "profile": self.profile,
            "stopReason": self.stop_reason,
            "writtenUtc": written,
        }
        (out / "manifest.json").write_text(
            json.dumps(manifest, indent=2, ensure_ascii=False) + "\n",
            encoding="utf-8",
        )

        classification_doc = {
            "outcomeLabel": self.outcome_label,
            "evidenceStatus": self.evidence_status,
            "legacyClassification": self.classification,
            "wireOk": self.wire_ok,
            "wireLayers": self.wire_layers,
            "humanResponse": self.human_response,
            "humanComment": self.human_comment,
            "note": self.classification_note,
            "rule": "MEASURED capability only when outcome=BOTH_CONFIRMED",
        }
        (out / "classification.json").write_text(
            json.dumps(classification_doc, indent=2, ensure_ascii=False) + "\n",
            encoding="utf-8",
        )

        rpc_lines = [asdict(s) for s in self.steps if s.kind in ("rpc", "preconditions")]
        (out / "commands.jsonl").write_text(
            "".join(json.dumps(line, ensure_ascii=False) + "\n" for line in rpc_lines),
            encoding="utf-8",
        )
        (out / "steps.jsonl").write_text(
            "".join(json.dumps(asdict(s), ensure_ascii=False) + "\n" for s in self.steps),
            encoding="utf-8",
        )
        responses = [asdict(s) for s in self.steps if s.kind in ("human_checkpoint", "human_response")]
        (out / "responses.jsonl").write_text(
            "".join(json.dumps(line, ensure_ascii=False) + "\n" for line in responses),
            encoding="utf-8",
        )
        if self.human_response or self.human_comment:
            (out / "operator-response.json").write_text(
                json.dumps(
                    {
                        "response": self.human_response,
                        "comment": self.human_comment,
                    },
                    indent=2,
                    ensure_ascii=False,
                )
                + "\n",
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
            trace_text = "".join(json.dumps(e, ensure_ascii=False) + "\n" for e in trace_events)
            (out / "trace.jsonl").write_text(trace_text, encoding="utf-8")
            (out / "rhmi-trace.jsonl").write_text(trace_text, encoding="utf-8")
            self.trace_jsonl_path = str(out / "trace.jsonl")

        if capability_patch:
            (out / "capability-update-proposed.json").write_text(
                json.dumps(capability_patch, indent=2, ensure_ascii=False) + "\n",
                encoding="utf-8",
            )
            self.capability_patch = capability_patch

        return out