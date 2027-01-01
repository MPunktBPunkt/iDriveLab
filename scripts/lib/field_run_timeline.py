"""Parse idrive.basic.field-runs.v1 timelines for field diagnostics."""
from __future__ import annotations

import json
import statistics
from collections import Counter, defaultdict
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any

LIST_ACTIONS = {277, 278, 329, 334, 234}
TOOLBAR_NAV = {198, 201, 204, 207}
PAGE_STATES = {11, 16, 12, 18}
TABLE_MODELS = {515, 554, 556, 530, 570}
RANDEL = {283, 284}


def load_runs(path: Path) -> list[dict[str, Any]]:
    data = json.loads(path.read_text(encoding="utf-8"))
    if isinstance(data, dict) and data.get("schema") == "idrive.basic.field-runs.v1":
        return list(data.get("runs") or [])
    raise ValueError(f"unsupported schema in {path}")


def _int_field(fields: dict[str, Any], key: str) -> int | None:
    v = fields.get(key)
    if v is None or v == "":
        return None
    try:
        return int(v)
    except (TypeError, ValueError):
        return None


@dataclass
class RunAnalysis:
    number: int
    profile: str
    duration_s: float
    list_index: dict[int, list[str]] = field(default_factory=dict)
    action_336: bool = False
    randel: list[int] = field(default_factory=list)
    hmi_after_toolbar: dict[int, list[tuple[int, int]]] = field(default_factory=dict)
    event2_requests: list[dict[str, str]] = field(default_factory=list)
    event146: bool = False
    setdata_latency_456: list[int] = field(default_factory=list)
    setdata_latency_text: list[int] = field(default_factory=list)
    inflight_max: int = 0
    ack_329_false: list[tuple[int, int | None]] = field(default_factory=list)
    table_sends: dict[int, list[dict[str, Any]]] = field(default_factory=lambda: defaultdict(list))
    tx_setdata_counts: Counter[int] = field(default_factory=Counter)
    nav_setdata: Counter[int] = field(default_factory=Counter)


def analyze_run(run: dict[str, Any]) -> RunAnalysis:
    tl = run.get("timeline") or []
    num = int(run.get("number") or 0)
    profile = str(run.get("profile") or "")
    dur = (float(run.get("endedAtMs") or 0) - float(run.get("startedAtMs") or 0)) / 1000.0
    out = RunAnalysis(number=num, profile=profile, duration_s=dur)

    pending_tx: dict[int, tuple[int, int, str]] = {}
    inflight = 0
    inflight_max = 0
    actions: list[tuple[int, int, dict[str, Any]]] = []

    for ev in tl:
        op = ev.get("operation") or ""
        d = ev.get("direction") or ""
        fields = ev.get("fields") or {}
        off = int(ev.get("offsetMs") or 0)
        rid = _int_field(ev, "requestId")

        if op == "rhmi_setData" and d == "TX":
            mid = _int_field(fields, "modelId")
            if mid is not None:
                out.tx_setdata_counts[mid] += 1
                if mid in (168, 172, 176, 180):
                    out.nav_setdata[mid] += 1
            if rid is not None:
                kind = "456" if mid == 456 else "text" if mid in (447, 445, 446, 451, 452) else "other"
                pending_tx[rid] = (off, mid or -1, kind)
                inflight += 1
                inflight_max = max(inflight_max, inflight)

        if op == "_result_rhmi_setData" and d == "RX":
            reply = _int_field(ev, "inReplyTo") or _int_field(fields, "inReplyTo")
            if reply is not None and reply in pending_tx:
                start, mid, kind = pending_tx.pop(reply)
                inflight = max(0, inflight - 1)
                dt = off - start
                if kind == "456":
                    out.setdata_latency_456.append(dt)
                elif kind == "text":
                    out.setdata_latency_text.append(dt)

        if op == "rhmi_onActionEvent" and d == "RX":
            aid = _int_field(fields, "actionId")
            if aid is not None:
                actions.append((off, aid, dict(fields)))
                if aid in LIST_ACTIONS:
                    li = fields.get("listIndex")
                    out.list_index.setdefault(aid, []).append(str(li))
                if aid == 336:
                    out.action_336 = True
                if aid in RANDEL:
                    out.randel.append(aid)

        if op == "rhmi_ackActionEvent" and d == "TX" and fields.get("success") == "false":
            aid = _int_field(fields, "actionId")
            if aid == 329:
                out.ack_329_false.append((off, _int_field(fields, "listIndex")))

        if op == "rhmi_onHmiEvent" and d == "RX":
            eid = _int_field(fields, "eventId")
            if eid == 2:
                out.event2_requests.append(
                    {
                        "componentId": str(fields.get("componentId", "")),
                        "requestFrom": str(fields.get("requestFrom", "")),
                        "requestCount": str(fields.get("requestCount", "")),
                        "offsetMs": str(off),
                    }
                )
            if eid == 146 or str(fields.get("eventId")) == "146":
                out.event146 = True
            if eid in (1, 11):
                comp = _int_field(fields, "componentId") or _int_field(fields, "state")
                if comp in PAGE_STATES:
                    for t_off, aid, _ in reversed(actions):
                        if aid in TOOLBAR_NAV and off - t_off < 800:
                            out.hmi_after_toolbar.setdefault(aid, []).append((comp, off - t_off))
                            break

        if op == "rhmi_setData" and d == "TX":
            mid = _int_field(fields, "modelId")
            if mid in TABLE_MODELS:
                out.table_sends[mid].append({"offsetMs": off})

    out.inflight_max = inflight_max
    return out


def _latency_stats(vals: list[int]) -> str:
    if not vals:
        return "—"
    vals = sorted(vals)
    p95 = vals[int(0.95 * (len(vals) - 1))]
    return f"n={len(vals)} med={statistics.median(vals):.0f}ms p95={p95}ms max={max(vals)}ms"


def markdown_report(runs: list[tuple[str, RunAnalysis]]) -> str:
    lines: list[str] = ["## Schritt-1-Auswertung (Inbox, kein Rohbytes)", ""]

    lines.append("### listIndex (277/278/329/334/234)")
    lines.append("| Run | Profil | 277 | 278 | 329 | 334 | 234 |")
    lines.append("|-----|--------|-----|-----|-----|-----|-----|")
    for label, r in runs:
        row = [label, r.profile.split("-")[-2] if r.profile else "—"]
        for aid in LIST_ACTIONS:
            vals = r.list_index.get(aid)
            row.append(",".join(vals[:6]) + ("…" if vals and len(vals) > 6 else "") if vals else "—")
        lines.append("| " + " | ".join(row) + " |")

    lines.append("")
    lines.append("### Toolbar → HMI state (Event 1/11, componentId 11/16/12/18)")
    for label, r in runs:
        lines.append(f"- **{label}** ({r.profile}): " + (
            "; ".join(f"{aid}→{comps}" for aid, comps in r.hmi_after_toolbar.items()) or "keine Zuordnung <800ms"
        ))

    lines.append("")
    lines.append("### Sonstiges")
    for label, r in runs:
        lines.append(
            f"- **{label}**: 336={'ja' if r.action_336 else 'nein'}; "
            f"Rändel {r.randel or '—'}; Event146={'ja' if r.event146 else 'nein'}; "
            f"Event2-Zeilen={len(r.event2_requests)}; "
            f"Nav-setData {dict(r.nav_setdata) or '—'}; "
            f"456-Latenz {_latency_stats(r.setdata_latency_456)}; "
            f"Text-Latenz {_latency_stats(r.setdata_latency_text)}; "
            f"max inflight={r.inflight_max}; "
            f"329-false={len(r.ack_329_false)}"
        )

    lines.append("")
    lines.append("### setData-Häufigkeit (456/447/451)")
    lines.append("| Run | 456 | 447 | 451 | 637 |")
    lines.append("|-----|-----|-----|-----|-----|")
    for label, r in runs:
        c = r.tx_setdata_counts
        lines.append(
            f"| {label} | {c.get(456,0)} | {c.get(447,0)} | {c.get(451,0)} | {c.get(637,0)} |"
        )

    lines.append("")
    lines.append("### Tabellen-Modelle (TX mit dataTable-Hinweis)")
    for label, r in runs:
        if r.table_sends:
            lines.append(f"- **{label}**: " + ", ".join(f"{m}×{len(v)}" for m, v in sorted(r.table_sends.items())))
        else:
            lines.append(f"- **{label}**: keine dataTable-TX im Export (Felder evtl. redigiert)")

    return "\n".join(lines)


def analyze_paths(paths: list[Path]) -> str:
    runs: list[tuple[str, RunAnalysis]] = []
    for p in paths:
        for run in load_runs(p):
            runs.append((f"#{run.get('number')}", analyze_run(run)))
    return markdown_report(runs)