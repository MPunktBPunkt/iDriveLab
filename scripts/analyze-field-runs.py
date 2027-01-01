#!/usr/bin/env python3
"""Summarize iDrive Basic field export JSON (MenuTrace / field journal)."""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path
from typing import Any


TOOLBAR = list(range(198, 214)) + list(range(238, 244))
MEASURED_NAV = {257, 277, 300, 304, 329}
LEGACY_NAV = {272, 278, 315, 316, 334}
OPEN_STATE_EVENTS = {11, 12, 16, 18, 24}


def load_attempt(path: Path) -> list[dict[str, Any]]:
    data = json.loads(path.read_text(encoding="utf-8"))
    if isinstance(data, dict) and "runs" in data:
        return data["runs"]
    if isinstance(data, dict) and "attempts" in data:
        return data["attempts"]
    if isinstance(data, list):
        return data
    raise ValueError(f"unsupported export shape in {path}")


def action_ids(attempt: dict[str, Any]) -> list[int]:
    ids: list[int] = []
    for ev in attempt.get("events") or attempt.get("trace") or []:
        if not isinstance(ev, dict):
            continue
        op = ev.get("operation") or ev.get("op")
        fields = ev.get("fields") or ev.get("semantic") or {}
        if op in ("rhmi_onActionEvent", "ACTION_RX", "action") and "actionId" in fields:
            try:
                ids.append(int(fields["actionId"]))
            except (TypeError, ValueError):
                pass
        aid = ev.get("actionId")
        if aid is not None:
            try:
                ids.append(int(aid))
            except (TypeError, ValueError):
                pass
    return ids


def acked_actions(attempt: dict[str, Any]) -> set[int]:
    acked: set[int] = set()
    for ev in attempt.get("events") or attempt.get("trace") or []:
        if not isinstance(ev, dict):
            continue
        op = ev.get("operation") or ev.get("op")
        if op not in ("rhmi_ackActionEvent", "ACTION_ACK_TX"):
            continue
        fields = ev.get("fields") or {}
        if "actionId" in fields:
            acked.add(int(fields["actionId"]))
    return acked


def event11_states(attempt: dict[str, Any]) -> list[int]:
    out: list[int] = []
    for ev in attempt.get("events") or attempt.get("trace") or []:
        fields = ev.get("fields") or {}
        if (ev.get("operation") or "") == "rhmi_onHmiEvent" and fields.get("eventId") == "11":
            comp = fields.get("componentId") or fields.get("state")
            if comp is not None:
                out.append(int(comp))
    return out


def markdown_table(rows: list[tuple[str, ...]], headers: tuple[str, ...]) -> str:
    lines = [
        "| " + " | ".join(headers) + " |",
        "| " + " | ".join("---" for _ in headers) + " |",
    ]
    for row in rows:
        lines.append("| " + " | ".join(str(c) for c in row) + " |")
    return "\n".join(lines)


def analyze(path: Path) -> str:
    attempts = load_attempt(path)
    rows = []
    for i, attempt in enumerate(attempts, start=1):
        aids = action_ids(attempt)
        acked = acked_actions(attempt)
        toolbar_seen = [a for a in aids if a in TOOLBAR]
        unacked = sorted({a for a in aids if a not in acked})
        rows.append(
            (
                i,
                ",".join(map(str, toolbar_seen)) or "—",
                "yes" if aids and aids[0] == 238 else "no",
                ",".join(map(str, event11_states(attempt))) or "—",
                ",".join(map(str, [a for a in aids if a in MEASURED_NAV])) or "—",
                ",".join(map(str, [a for a in aids if a in LEGACY_NAV])) or "—",
                len(unacked),
            )
        )
    return markdown_table(
        rows,
        (
            "Versuch",
            "198–213/238–243 (Folge)",
            "238 direkt nach Öffnen",
            "Event-11 States",
            "257/277/300/304/329",
            "272/278/315/316/334",
            "ohne ACK",
        ),
    )


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("export", nargs="?", type=Path, help="Field export JSON")
    parser.add_argument(
        "--example",
        action="store_true",
        help="Run against bundled example fixture",
    )
    parser.add_argument(
        "--deep",
        action="store_true",
        help="Markdown report from field-runs.v1 timeline (listIndex, latency, navigation)",
    )
    parser.add_argument(
        "--paths",
        nargs="*",
        type=Path,
        help="Multiple exports for --deep",
    )
    args = parser.parse_args()
    if args.deep:
        import sys as _sys

        _sys.path.insert(0, str(Path(__file__).resolve().parent))
        from lib.field_run_timeline import analyze_paths

        paths = args.paths or ([args.export] if args.export else [])
        if not paths:
            print("--deep needs export path(s)", file=sys.stderr)
            return 1
        print(analyze_paths([p for p in paths if p]))
        return 0
    if args.example or args.export is None:
        example = Path(__file__).resolve().parents[1] / "docs/examples/field-export-example.json"
        if not example.is_file():
            print("No export given; example fixture missing — re-run with a field export JSON path.", file=sys.stderr)
            return 1
        path = example
    else:
        path = args.export
    print(analyze(path))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())