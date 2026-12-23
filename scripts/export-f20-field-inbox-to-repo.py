#!/usr/bin/env python3
"""Copy redacted F20 field inbox artefacts (Basic + AAIdrive summaries) into docs/examples/."""
from __future__ import annotations

import argparse
import json
import shutil
import subprocess
import sys
from collections import Counter
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parent.parent
DEFAULT_INBOX = Path.home() / "idrive-lab/inbox"
DEFAULT_OUT = REPO_ROOT / "docs/examples/f20-field-20261222-23"
AA_ANALYZE = Path.home() / "projects/AAIdrive/scripts/analyze-lab-music-journal.py"


def redact_basic_status(doc: dict) -> dict:
    out = json.loads(json.dumps(doc))
    server = out.get("server")
    if isinstance(server, dict):
        server["host"] = "REDACTED"
        server["username"] = "REDACTED"
    return out


def summarize_aaidrive_bundle(bundle_dir: Path, since: str) -> dict:
    journal = bundle_dir / "remoting-journal.jsonl"
    manifest_path = bundle_dir / "manifest.json"
    summary: dict = {
        "bundle": bundle_dir.name,
        "since": since,
        "journalBytes": journal.stat().st_size if journal.is_file() else 0,
        "manifest": json.loads(manifest_path.read_text()) if manifest_path.is_file() else None,
    }
    if not journal.is_file():
        return summary

    music_events: Counter[str] = Counter()
    rpc_out: Counter[str] = Counter()
    rpc_in: Counter[str] = Counter()
    events_on_day = 0
    setdata_on_day = 0
    key_timeline: list[dict] = []
    last_env = last_am_sync = None
    spotify_fails = 0

    interesting_methods = {
        "sas_certificate",
        "sas_login",
        "rhmi_create",
        "rhmi_initialize",
        "rhmi_setResourceCached",
        "am_registerApp",
        "av_create",
        "av_requestConnection",
        "rhmi_setData",
    }
    interesting_in = {"av_connectionGranted", "rhmi_onActionEvent"}

    for line in journal.read_text(encoding="utf-8").splitlines():
        if not line.strip():
            continue
        try:
            ev = json.loads(line)
        except json.JSONDecodeError:
            continue
        ts = str(ev.get("ts", ""))
        if since and not ts.startswith(since):
            continue
        events_on_day += 1
        typ = ev.get("type", "")
        if typ == "music_discovery":
            name = ev.get("event", "?")
            music_events[name] += 1
            if name == "am_sync":
                last_am_sync = ev.get("detail")
            elif name == "environment":
                last_env = ev.get("detail")
            elif name == "spotify_connect_failed":
                spotify_fails += 1
        elif typ == "rpc_out":
            method = ev.get("method", "?")
            rpc_out[method] += 1
            if method == "rhmi_setData":
                setdata_on_day += 1
            if method in interesting_methods and len(key_timeline) < 80:
                key_timeline.append(
                    {
                        "ts": ts,
                        "direction": "TX",
                        "method": method,
                        "detail": ev.get("detail"),
                        "source": ev.get("source"),
                    }
                )
        elif typ == "rpc_in":
            method = ev.get("method", "?")
            rpc_in[method] += 1
            if method in interesting_in and len(key_timeline) < 80:
                key_timeline.append(
                    {
                        "ts": ts,
                        "direction": "RX",
                        "method": method,
                        "detail": ev.get("detail"),
                    }
                )

    summary.update(
        {
            "eventsOnDay": events_on_day,
            "rhmi_setDataOnDay": setdata_on_day,
            "spotify_connect_failed": spotify_fails,
            "music_discovery": dict(sorted(music_events.items())),
            "rpc_out_top": rpc_out.most_common(25),
            "rpc_in_top": rpc_in.most_common(15),
            "last_environment": last_env,
            "last_am_sync": last_am_sync,
            "key_timeline": key_timeline,
        }
    )
    return summary


def basic_run_index(menu_dir: Path) -> list[dict]:
    rows: list[dict] = []
    for path in sorted(menu_dir.glob("run-*.json")):
        data = json.loads(path.read_text(encoding="utf-8"))
        for run in data.get("runs", []):
            steps = run.get("steps", [])
            rhmi_chain = [
                (s["operation"], s.get("resource"), s["outcome"])
                for s in steps
                if str(s.get("operation", "")).startswith("rhmi_")
            ]
            rows.append(
                {
                    "exportFile": path.name,
                    "exportedAtMs": data.get("exportedAtMs"),
                    "number": run.get("number"),
                    "startedAtMs": run.get("startedAtMs"),
                    "version": run.get("version"),
                    "launch": run.get("launch"),
                    "launchSource": run.get("launchSource"),
                    "profile": run.get("profile"),
                    "category": run.get("category"),
                    "amPhase": run.get("amPhase"),
                    "rhmiPhase": run.get("rhmiPhase"),
                    "endReason": run.get("endReason"),
                    "observations": run.get("observations"),
                    "comment": run.get("comment"),
                    "resourceSha256": run.get("resourceSha256"),
                    "rhmiChain": rhmi_chain,
                    "analysis": run.get("analysis"),
                    "droppedEvents": run.get("droppedEvents"),
                }
            )
    return rows


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--inbox", type=Path, default=DEFAULT_INBOX)
    parser.add_argument("--out", type=Path, default=DEFAULT_OUT)
    args = parser.parse_args()

    inbox = args.inbox
    out = args.out
    menu_src = inbox / "basic-menu"
    if not menu_src.is_dir():
        print(f"missing: {menu_src}", file=sys.stderr)
        return 1

    out.mkdir(parents=True, exist_ok=True)
    menu_dst = out / "basic-menu"
    if menu_dst.exists():
        shutil.rmtree(menu_dst)
    shutil.copytree(menu_src, menu_dst)

    status_dst = out / "basic-status-redacted"
    status_dst.mkdir(parents=True, exist_ok=True)
    for status in sorted((inbox / "basic-status").glob("status-2026122*.json")):
        redacted = redact_basic_status(json.loads(status.read_text(encoding="utf-8")))
        (status_dst / status.name).write_text(
            json.dumps(redacted, indent=2, ensure_ascii=False) + "\n", encoding="utf-8"
        )

    index = basic_run_index(menu_dst)
    (out / "basic-runs-index.json").write_text(
        json.dumps({"schema": "idrivelab.basic-runs-index.v1", "runs": index}, indent=2) + "\n",
        encoding="utf-8",
    )

    compare_script = REPO_ROOT / "scripts/compare-basic-field-runs.py"
    compare_paths = [str(p) for p in sorted(menu_dst.glob("run-*.json"))]
    if compare_script.is_file() and compare_paths:
        for flag, name in [([], "basic-compare-f20-only.json"), (["--include-normal"], "basic-compare-all.json")]:
            proc = subprocess.run(
                [sys.executable, str(compare_script), *flag, *compare_paths],
                capture_output=True,
                text=True,
                check=False,
            )
            if proc.returncode == 0 and proc.stdout.strip():
                (out / name).write_text(proc.stdout)

    aa_dst = out / "aaidrive"
    aa_dst.mkdir(parents=True, exist_ok=True)
    summaries = []
    for day in ("20261222", "20261223"):
        since = f"{day[:4]}-{day[4:6]}-{day[6:]}"
        for bundle in sorted(inbox.glob(f"aaidrive-lab-{day}-*")):
            summ = summarize_aaidrive_bundle(bundle, since=since)
            summaries.append(summ)
            manifest_only = aa_dst / bundle.name
            manifest_only.mkdir(parents=True, exist_ok=True)
            for name in ("manifest.json", "README.txt"):
                src = bundle / name
                if src.is_file():
                    shutil.copy2(src, manifest_only / name)
            tl_name = f"{bundle.name}-timeline-{since}.json"
            (aa_dst / tl_name).write_text(
                json.dumps(summ.get("key_timeline", []), indent=2) + "\n", encoding="utf-8"
            )
    compact = [{k: v for k, v in s.items() if k != "key_timeline"} for s in summaries]
    (aa_dst / "summaries.json").write_text(json.dumps(compact, indent=2) + "\n", encoding="utf-8")

    analyze_lines = []
    if AA_ANALYZE.is_file():
        for s in summaries:
            journal = inbox / s["bundle"] / "remoting-journal.jsonl"
            if journal.is_file():
                proc = subprocess.run(
                    [sys.executable, str(AA_ANALYZE), str(journal), "--since", s["since"]],
                    capture_output=True,
                    text=True,
                    check=False,
                )
                analyze_lines.append(proc.stdout)

    (out / "aaidrive-analyze-host.txt").write_text("\n".join(analyze_lines))

    readme = f"""# F20 field inbox export (22.–23.12.2026)

Kopie der Research-Host-Inbox-Artefakte für Offline-Auswertung ohne SFTP.

| Pfad | Inhalt |
|------|--------|
| `basic-menu/` | Alle **14** `idrive.basic.field-runs.v1` Senden-Exporte (Läufe #1–#14) |
| `basic-status-redacted/` | Diagnose-Snapshots Dez 22–23 (`server` redigiert) |
| `basic-runs-index.json` | Kompaktindex inkl. RHMI-Kette und `analysis` |
| `basic-compare-f20-only.json` | `compare-basic-field-runs.py` (nur `launch=F20`/`SIMULATOR`) |
| `basic-compare-all.json` | Vergleich inkl. `launch=NORMAL` |
| `aaidrive/summaries.json` | RPC-/Musik-Zähler je Bundle und Tag |
| `aaidrive/*-timeline-*.json` | Ausgewählte TX/RX-Kernereignisse (kein Volljournal) |
| `aaidrive-analyze-host.txt` | Ausgabe `analyze-lab-music-journal.py` |

**Quelle:** `{inbox}` — erzeugt mit `python3 scripts/export-f20-field-inbox-to-repo.py`.

**Hinweis:** Vollständige `remoting-journal.jsonl` (kumulativ, teils >1 MB) bleiben nur auf dem Host unter `aaidrive-lab-*`.
"""
    (out / "README.md").write_text(readme, encoding="utf-8")

    print(f"Wrote package under {out}")
    print(f"  basic-menu: {len(list(menu_dst.glob('run-*.json')))} files")
    print(f"  aaidrive bundles summarized: {len(summaries)}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())