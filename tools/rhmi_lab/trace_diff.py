from __future__ import annotations

from typing import Any


def _sig(e: dict[str, Any]) -> str:
    op = e.get("operation", "?")
    direction = e.get("direction", "?")
    fields = e.get("fields") or {}
    keys = ",".join(f"{k}={fields[k]}" for k in sorted(fields.keys())[:6])
    return f"{direction}:{op}:{keys}"


def compare_trace_lists(
    baseline: list[dict[str, Any]],
    test: list[dict[str, Any]],
) -> dict[str, Any]:
    b_ops = [_sig(e) for e in baseline if e.get("type") == "rhmi_event"]
    t_ops = [_sig(e) for e in test if e.get("type") == "rhmi_event"]
    b_set = set(b_ops)
    t_set = set(t_ops)
    return {
        "baseline_count": len(b_ops),
        "test_count": len(t_ops),
        "only_in_baseline": sorted(b_set - t_set)[:40],
        "only_in_test": sorted(t_set - b_set)[:40],
        "shared": sorted(b_set & t_set)[:40],
    }