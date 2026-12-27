from __future__ import annotations

import json
import re
from dataclasses import dataclass
from typing import Any

from .context import LabContext


@dataclass
class AssertOutcome:
    passed: bool
    detail: str
    spec: dict[str, Any]


def _resolve_field(ctx: LabContext, path: str) -> str | None:
    if path.startswith("$"):
        return ctx.vars.get(path[1:])
    merged = ctx.merged_diagnose()
    if path in merged:
        return merged[path]
    if ctx.last_command and path in ctx.last_command.data:
        return ctx.last_command.data[path]
    if path == "last_command.ok":
        if ctx.last_command is None:
            return None
        return "true" if ctx.last_command.ok else "false"
    if path == "last_command.error":
        return ctx.last_command.error if ctx.last_command else None
    return None


def _trace_matches(event: dict[str, Any], spec: dict[str, Any]) -> bool:
    if spec.get("operation") and event.get("operation") != spec["operation"]:
        return False
    want_fields = spec.get("fields") or {}
    ev_fields = event.get("fields") or {}
    for k, v in want_fields.items():
        if str(ev_fields.get(k)) != str(v):
            return False
    sub = spec.get("contains")
    if sub:
        blob = json.dumps(event, ensure_ascii=False)
        if sub not in blob:
            return False
    return True


def evaluate_assertion(ctx: LabContext, spec: dict[str, Any]) -> AssertOutcome:
    if "field" in spec:
        val = _resolve_field(ctx, str(spec["field"]))
        if "eq" in spec:
            ok = str(val) == str(spec["eq"])
            return AssertOutcome(ok, f"{spec['field']}={val!r} expected {spec['eq']!r}", spec)
        if "neq" in spec:
            ok = str(val) != str(spec["neq"])
            return AssertOutcome(ok, f"{spec['field']}={val!r} must not be {spec['neq']!r}", spec)
        if "matches" in spec:
            ok = val is not None and re.search(str(spec["matches"]), str(val)) is not None
            return AssertOutcome(ok, f"{spec['field']}={val!r} ~ /{spec['matches']}/", spec)
        return AssertOutcome(False, f"unknown assert on field: {spec}", spec)

    if spec.get("last_command_ok") is True:
        ok = ctx.last_command is not None and ctx.last_command.ok
        err = ctx.last_command.error if ctx.last_command else "no command"
        return AssertOutcome(ok, f"last_command.ok ({err})", spec)

    if "trace_contains" in spec:
        events = ctx.trace_since_mark()
        want = spec["trace_contains"]
        hit = any(e.get("type") == "rhmi_event" and _trace_matches(e, want) for e in events)
        return AssertOutcome(hit, f"trace_contains {want}", spec)

    if "trace_not_contains" in spec:
        events = ctx.trace_since_mark()
        want = spec["trace_not_contains"]
        hit = any(e.get("type") == "rhmi_event" and _trace_matches(e, want) for e in events)
        return AssertOutcome(not hit, f"trace_not_contains {want}", spec)

    if "menu_log_not_contains" in spec:
        tail = ctx.logs_snapshot.get("menuLogTail") or ""
        needle = str(spec["menu_log_not_contains"])
        ok = needle.lower() not in tail.lower()
        return AssertOutcome(ok, f"menu_log_not_contains {needle!r}", spec)

    if "label_eq" in spec:
        label, key, expected = spec["label_eq"]
        payload = ctx.labels.get(label) or {}
        val = payload.get(key)
        ok = str(val) == str(expected)
        return AssertOutcome(ok, f"label {label}.{key}={val!r} expected {expected!r}", spec)

    return AssertOutcome(False, f"unsupported assert spec: {spec}", spec)


def evaluate_all(ctx: LabContext, specs: list[dict[str, Any]]) -> tuple[bool, list[AssertOutcome]]:
    outcomes = [evaluate_assertion(ctx, s) for s in specs]
    return all(o.passed for o in outcomes), outcomes