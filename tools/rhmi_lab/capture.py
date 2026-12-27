from __future__ import annotations

import json
from dataclasses import asdict, dataclass, field
from datetime import datetime, timezone
from pathlib import Path
from typing import Any

from .assertions import AssertOutcome
from .context import LabContext


def default_inbox() -> Path:
    return Path.home() / "idrive-lab" / "inbox" / "basic-debug-probes"


@dataclass
class StepRecord:
    index: int
    step: dict[str, Any]
    ok: bool
    detail: str
    at_utc: str


@dataclass
class ExperimentCapture:
    experiment_id: str
    host: str
    port: int
    debug_session_id: str = ""
    profile: str = ""
    photo_required: str | None = None
    classification: dict[str, list[str]] = field(default_factory=dict)
    step_records: list[StepRecord] = field(default_factory=list)
    assert_outcomes: list[dict[str, Any]] = field(default_factory=list)
    result: str = "UNKNOWN"
    fail_reason: str | None = None
    labels: dict[str, Any] = field(default_factory=dict)
    trace_diff: dict[str, Any] | None = None
    manifest_extra: dict[str, Any] = field(default_factory=dict)

    def add_assert_outcomes(self, outcomes: list[AssertOutcome]) -> None:
        for o in outcomes:
            self.assert_outcomes.append(
                {"passed": o.passed, "detail": o.detail, "spec": o.spec},
            )

    def write_bundle(self, root: Path | None = None) -> Path:
        base = root or default_inbox()
        safe_id = self.experiment_id.replace("/", "-")
        out = base / f"experiment-{safe_id}"
        out.mkdir(parents=True, exist_ok=True)
        manifest = {
            "experimentId": self.experiment_id,
            "result": self.result,
            "failReason": self.fail_reason,
            "host": self.host,
            "port": self.port,
            "debugSessionId": self.debug_session_id,
            "profile": self.profile,
            "photoRequired": self.photo_required,
            "classification": self.classification,
            "writtenUtc": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
            **self.manifest_extra,
        }
        (out / "manifest.json").write_text(json.dumps(manifest, indent=2, ensure_ascii=False) + "\n")
        (out / "commands.jsonl").write_text(
            "".join(json.dumps(asdict(s), ensure_ascii=False) + "\n" for s in self.step_records),
        )
        (out / "results.jsonl").write_text(
            "".join(json.dumps(a, ensure_ascii=False) + "\n" for a in self.assert_outcomes),
        )
        (out / "labels.json").write_text(json.dumps(self.labels, indent=2, ensure_ascii=False) + "\n")
        if self.trace_diff:
            (out / "trace-diff.json").write_text(json.dumps(self.trace_diff, indent=2) + "\n")
        return out


def snapshot_diagnose(ctx: LabContext) -> dict[str, Any]:
    ctx.refresh_diagnose()
    snap = {
        "lab": dict(ctx.lab_diagnose),
        "rhmi": dict(ctx.rhmi_diagnose),
        "atUtc": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
    }
    r = ctx.client.command("lab_logs_snapshot")
    if r.ok:
        ctx.logs_snapshot = dict(r.data)
        snap["logs"] = dict(r.data)
    return snap


def write_trace_jsonl(ctx: LabContext, path: Path) -> None:
    events = [e for e in ctx.client.drain_events() if e.get("type") == "rhmi_event"]
    path.write_text("".join(json.dumps(e, ensure_ascii=False) + "\n" for e in events))


def compare_before_after(before: dict[str, Any], after: dict[str, Any]) -> dict[str, Any]:
    b = {**before.get("lab", {}), **before.get("rhmi", {})}
    a = {**after.get("lab", {}), **after.get("rhmi", {})}
    keys = sorted(set(b.keys()) | set(a.keys()))
    delta = {}
    for k in keys:
        if b.get(k) != a.get(k):
            delta[k] = {"before": b.get(k), "after": a.get(k)}
    return delta