from __future__ import annotations

import json
import time
from dataclasses import dataclass
from typing import Any

from .assertions import evaluate_assertion
from .context import LabContext


@dataclass
class WaitOutcome:
    ok: bool
    reason: str
    waited_s: float


def _poll_diagnose(ctx: LabContext, spec: dict[str, Any]) -> bool:
    ctx.refresh_diagnose()
    outcome = evaluate_assertion(ctx, {"field": spec.get("field", "rhmiPhase"), "eq": spec.get("eq")})
    if "eq" in spec:
        return outcome.passed
    if spec.get("rhmiPhase"):
        return ctx.merged_diagnose().get("rhmiPhase") == str(spec["rhmiPhase"])
    return False


def wait_until(ctx: LabContext, spec: dict[str, Any]) -> WaitOutcome:
    timeout_s = float(spec.get("timeout_s") or spec.get("timeout") or 15)
    deadline = time.time() + timeout_s
    start = time.time()
    kind = spec.get("condition") or spec.get("kind") or "diagnose"

    while time.time() < deadline:
        if kind in ("diagnose", "rhmi_phase"):
            field = spec.get("field", "rhmiPhase")
            eq = spec.get("eq") or spec.get("rhmiPhase") or "READY"
            ctx.refresh_diagnose()
            if ctx.merged_diagnose().get(field) == str(eq):
                return WaitOutcome(True, f"{field}=={eq}", time.time() - start)
        elif kind == "last_command_ok":
            if ctx.last_command and ctx.last_command.ok:
                return WaitOutcome(True, "last_command_ok", time.time() - start)
        elif kind == "trace_event":
            events = ctx.trace_since_mark()
            op = spec.get("operation")
            fields = spec.get("fields") or {}
            for e in events:
                if e.get("type") != "rhmi_event":
                    continue
                if op and e.get("operation") != op:
                    continue
                evf = e.get("fields") or {}
                if all(str(evf.get(k)) == str(v) for k, v in fields.items()):
                    return WaitOutcome(True, f"trace_event {op} {fields}", time.time() - start)
        elif kind == "trace_contains":
            needle = str(spec.get("contains") or spec.get("substring") or "")
            for e in ctx.trace_since_mark():
                if e.get("type") != "rhmi_event":
                    continue
                if needle in json.dumps(e, ensure_ascii=False):
                    return WaitOutcome(True, f"trace contains {needle!r}", time.time() - start)
        elif kind == "assert":
            ass = spec.get("assert") or spec
            out = evaluate_assertion(ctx, ass)
            if out.passed:
                return WaitOutcome(True, out.detail, time.time() - start)
        time.sleep(0.1)

    return WaitOutcome(False, f"timeout after {timeout_s}s ({kind})", time.time() - start)