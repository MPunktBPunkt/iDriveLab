#!/usr/bin/env python3
"""Summarize Basic field exports + AAIdrive lab uploads for one calendar day (host inbox)."""
from __future__ import annotations

import argparse
import json
import subprocess
import sys
from pathlib import Path


def load_basic_runs(inbox: Path, day: str) -> list[dict]:
    runs: list[dict] = []
    menu = inbox / "basic-menu"
    if not menu.is_dir():
        return runs
    for path in sorted(menu.glob("run-*.json")):
        try:
            data = json.loads(path.read_text(encoding="utf-8"))
        except (OSError, json.JSONDecodeError):
            continue
        exported = data.get("exportedAtMs")
        for run in data.get("runs", []):
            started = run.get("startedAtMs")
            # Heuristic: include if export or monotonic clock day matches when ISO ts unavailable
            if run.get("version") and run.get("profile"):
                runs.append({**run, "_exportFile": path.name, "_exportedAtMs": exported})
    return runs


def aaidrive_dirs(inbox: Path, day: str) -> list[Path]:
    return sorted(inbox.glob(f"aaidrive-lab-{day.replace('-', '')}*"))


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--inbox", type=Path, default=Path.home() / "idrive-lab/inbox")
    parser.add_argument("--day", default="2026-12-23", help="ISO date YYYY-MM-DD")
    parser.add_argument("--compare-basic", action="store_true", help="Run compare-basic-field-runs.py")
    args = parser.parse_args()

    day_compact = args.day.replace("-", "")
    print(f"# Inbox F20 day {args.day}")
    print(f"inbox: {args.inbox}\n")

    runs = load_basic_runs(args.inbox, args.day)
    if runs:
        by_launch: dict[str, list] = {}
        for r in runs:
            by_launch.setdefault(r.get("launch", "?"), []).append(r)
        print(f"## Basic field exports ({len(runs)} runs in basic-menu/)")
        for launch, group in sorted(by_launch.items()):
            print(f"\n### launch={launch} ({len(group)} runs)")
            for r in sorted(group, key=lambda x: x.get("number", 0)):
                obs = r.get("observations") or {}
                print(
                    f"  #{r.get('number')} {r.get('version')} {r.get('profile'):28} "
                    f"am={r.get('amPhase')} rhmi={r.get('rhmiPhase')} "
                    f"end={r.get('endReason')!s:18} "
                    f"entry={obs.get('ENTRY_VISIBLE')} icon={obs.get('ICON_VISIBLE')} "
                    f"file={r.get('_exportFile')}"
                )
    else:
        print("## Basic: no run-*.json in basic-menu/")

    aa = aaidrive_dirs(args.inbox, args.day)
    print(f"\n## AAIdrive lab uploads ({len(aa)} dirs)")
    analyze = Path(__file__).resolve().parent.parent.parent / "AAIdrive/scripts/analyze-lab-music-journal.py"
    for d in aa:
        journal = d / "remoting-journal.jsonl"
        if not journal.is_file():
            print(f"  {d.name}: (no journal)")
            continue
        print(f"\n### {d.name} ({journal.stat().st_size} B journal)")
        if analyze.is_file():
            subprocess.run(
                [sys.executable, str(analyze), str(journal), "--since", args.day],
                check=False,
            )
        else:
            print("  (analyze-lab-music-journal.py not found under ~/projects/AAIdrive)")

    if args.compare_basic and runs:
        compare = Path(__file__).resolve().parent / "compare-basic-field-runs.py"
        paths = list((args.inbox / "basic-menu").glob("run-*.json"))
        if compare.is_file() and paths:
            print("\n## compare-basic-field-runs.py (NORMAL excluded)")
            subprocess.run(
                [sys.executable, str(compare), "--include-normal", *[str(p) for p in paths]],
                check=False,
            )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())