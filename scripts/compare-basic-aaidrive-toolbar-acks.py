#!/usr/bin/env python3
"""Correlate Basic field-menu exports with AAIdrive remoting-journal toolbar ACKs.

Reads:
  ~/idrive-lab/inbox/basic-menu/run-*-{38,39}-*.json
  ~/idrive-lab/inbox/aaidrive-lab-*/upload-archive/*/remoting-journal.jsonl
     (or top-level remoting-journal.jsonl)

Prints actionId pairs, operator comments (#38), and AAIdrive onAction→ack sequences.
"""
from __future__ import annotations

import argparse
import json
import re
from collections import defaultdict
from pathlib import Path

TOOLBAR_IDS = {198, 201, 204, 207, 210, 213, 238, 239, 240, 241, 242, 243, 272}


def iter_journal(path: Path):
    with path.open(encoding="utf-8") as fh:
        for line in fh:
            line = line.strip()
            if not line:
                continue
            try:
                yield json.loads(line)
            except json.JSONDecodeError:
                continue


def journal_paths(inbox: Path) -> list[Path]:
    out: list[Path] = []
    for lab in sorted(inbox.glob("aaidrive-lab-*/upload-archive/*/remoting-journal.jsonl")):
        out.append(lab)
    for lab in sorted(inbox.glob("aaidrive-lab-*/remoting-journal.jsonl")):
        if lab not in out:
            out.append(lab)
    return out


def ack_pairs(events: list[dict]) -> list[dict]:
    on: dict[tuple, str] = {}
    pairs: list[dict] = []
    for ev in events:
        if ev.get("type") == "rpc_in" and ev.get("method") == "rhmi_onActionEvent":
            args = (ev.get("detail") or {}).get("args") or []
            if len(args) < 3:
                continue
            try:
                h, aid = int(args[0]), int(args[2])
            except (TypeError, ValueError):
                continue
            on[(h, aid)] = ev.get("ts", "")
        elif ev.get("type") == "rpc_out" and ev.get("method") == "rhmi_ackActionEvent":
            d = ev.get("detail") or {}
            try:
                aid = int(d["actionId"])
                h = int(d["handle"])
            except (KeyError, TypeError, ValueError):
                continue
            pairs.append(
                {
                    "ts": ev.get("ts"),
                    "handle": h,
                    "actionId": aid,
                    "success": d.get("success"),
                    "onTs": on.get((h, aid)),
                    "actionKey": d.get("actionKey"),
                }
            )
    return pairs


def summarize_basic(path: Path) -> dict:
    data = json.loads(path.read_text(encoding="utf-8"))
    run = data["runs"][0]
    acts = [
        t["fields"].get("actionId")
        for t in run.get("timeline", [])
        if t.get("operation") == "rhmi_onActionEvent"
    ]
    acks = [t for t in run.get("timeline", []) if "ack" in (t.get("operation") or "").lower()]
    return {
        "path": str(path),
        "number": run.get("number"),
        "comment": (run.get("comment") or "").strip(),
        "presses": run.get("presses"),
        "controls": (run.get("observations") or {}).get("CONTROLS_WORK"),
        "actionIds": acts,
        "ackTimeline": len(acks),
        "ackSent": (run.get("analysis") or {}).get("interaction", {}).get("ackSent"),
    }


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--inbox",
        type=Path,
        default=Path.home() / "idrive-lab" / "inbox",
    )
    args = parser.parse_args()
    inbox: Path = args.inbox

    print("## Basic field-menu exports (38 / 39)\n")
    menus = sorted(inbox.glob("basic-menu/run-*-38-*.json")) + sorted(
        inbox.glob("basic-menu/run-*-39-*.json")
    )
    for p in menus:
        s = summarize_basic(p)
        print(
            f"run={s['number']} presses={s['presses']} controls={s['controls']} "
            f"ackSent={s['ackSent']} ackTimeline={s['ackTimeline']}"
        )
        if s["comment"]:
            print(f"  comment: {s['comment']!r}")
        print(f"  actionIds: {s['actionIds']}")
        print(f"  file: {p.name}\n")

    print("## AAIdrive remoting journals (toolbar-class ACKs)\n")
    by_prefix: dict[str, list[dict]] = defaultdict(list)
    for jp in journal_paths(inbox):
        events = list(iter_journal(jp))
        for p in ack_pairs(events):
            if p["actionId"] not in TOOLBAR_IDS:
                continue
            prefix = (p["ts"] or "")[:16]  # YYYY-MM-DDTHH:MM
            by_prefix[prefix].append(p)

    for prefix in sorted(by_prefix.keys())[-12:]:
        rows = by_prefix[prefix]
        ids = [r["actionId"] for r in rows]
        print(f"{prefix}*  n={len(rows)}  actionIds={ids}")

    return 0


if __name__ == "__main__":
    raise SystemExit(main())