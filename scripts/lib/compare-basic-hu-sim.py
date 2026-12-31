#!/usr/bin/env python3
"""Compare iDrive Basic shell bindings vs F20 golden traces and optional lab artifacts."""
from __future__ import annotations

import argparse
import json
import re
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
SIM = Path.home() / "projects" / "idrivesim"
GOLDEN_RUN36 = SIM / "fixtures/golden/basic-id5-run36-shell-setdata.jsonl"
GOLDEN_MISSING = SIM / "fixtures/golden/basic-id5-state-shell-missing.jsonl"
BINDINGS_MAIN = REPO / "app-basic/src/main/assets/multimedia-shell-bindings.json"
BINDINGS_PIDRIVE = REPO / "app-basic/src/main/assets/multimedia-shell-bindings-pidrive.json"
GRADLE = REPO / "app-basic/build.gradle.kts"

F20_PROGRESS = {440, 451, 452, 462}
F20_SHELL = {447, 445, 446, 456, 455, 458}


def load_jsonl(path: Path) -> list[dict]:
    if not path.is_file():
        return []
    out = []
    for line in path.read_text().splitlines():
        line = line.strip()
        if line:
            out.append(json.loads(line))
    return out


def gradle_version() -> tuple[str, str]:
    text = GRADLE.read_text()
    name = re.search(r'versionName\s*=\s*"([^"]+)"', text)
    code = re.search(r"versionCode\s*=\s*(\d+)", text)
    return (
        name.group(1) if name else "?",
        code.group(1) if code else "?",
    )


def binding_models() -> dict[str, int]:
    models: dict[str, int] = {}
    for path in (BINDINGS_MAIN, BINDINGS_PIDRIVE):
        if not path.is_file():
            continue
        data = json.loads(path.read_text())
        for k, v in (data.get("models") or {}).items():
            if isinstance(v, int):
                models[k] = v
    return models


def parse_logcat_rhmi(path: Path | None) -> list[str]:
    if not path or not path.is_file():
        return []
    lines = []
    for line in path.read_text().splitlines():
        if "rhmi/" in line or "setData" in line.lower():
            lines.append(line.strip())
    return lines[-30:]


def latest_diagnose(diagnose_dir: Path | None) -> dict | None:
    if not diagnose_dir or not diagnose_dir.is_dir():
        return None
    jsonl = sorted(diagnose_dir.glob("session-*.jsonl"))
    if not jsonl:
        return None
    last = jsonl[-1]
    for line in reversed(last.read_text().splitlines()):
        if not line.strip():
            continue
        try:
            row = json.loads(line)
        except json.JSONDecodeError:
            continue
        if row.get("command") in ("lab_rhmi_diagnose", "rhmi_diagnose") and row.get("ok"):
            return row.get("data") or row.get("result")
    return None


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", type=Path, required=True)
    ap.add_argument("--report", type=Path, required=True)
    ap.add_argument("--diagnose-dir", type=Path, default=None)
    ap.add_argument("--sim-state", type=Path, default=None)
    ap.add_argument("--phone-log", type=Path, default=None)
    ap.add_argument("--rhmi-menu-log", type=Path, default=None)
    args = ap.parse_args()

    vn, vc = gradle_version()
    golden36 = load_jsonl(GOLDEN_RUN36)
    golden_miss = load_jsonl(GOLDEN_MISSING)
    hu_accepted = {r["modelId"] for r in golden36 if r.get("outcome") == "accepted"}
    bindings = binding_models()
    basic_published = set(bindings.values())

    diag = latest_diagnose(args.diagnose_dir)
    sim_session = None
    if args.sim_state and args.sim_state.is_file():
        try:
            sim_session = json.loads(args.sim_state.read_text()).get("media", {}).get("phoneSession")
        except json.JSONDecodeError:
            sim_session = None

    menu_pass = None
    if args.rhmi_menu_log and args.rhmi_menu_log.is_file():
        text = args.rhmi_menu_log.read_text()
        menu_pass = "PASS: rhmi/ready" in text

    diff = {
        "basicVersion": {"versionName": vn, "versionCode": vc},
        "f20GoldenRun36": {
            "source": str(GOLDEN_RUN36),
            "acceptedModels": sorted(hu_accepted),
            "profile": next((r.get("profile") for r in golden36 if "profile" in r), None),
            "note": "F20 field export #36 — audioHmiState 24 shell TX",
        },
        "f20StateMissing": golden_miss,
        "basicBindingsModels": bindings,
        "parity": {
            "shellModelsInBindings": sorted(basic_published & F20_SHELL),
            "shellModelsMissingVsF20": sorted(F20_SHELL - basic_published),
            "progressModelsInBindings": sorted(basic_published & F20_PROGRESS),
            "progressGapVsHu": sorted(F20_PROGRESS - basic_published),
        },
        "labRun": {
            "rhmiMenuPass": menu_pass,
            "diagnose": diag,
            "simPhoneSession": sim_session,
            "logcatRhmiTail": parse_logcat_rhmi(args.phone_log),
        },
    }
    args.out.write_text(json.dumps(diff, indent=2, ensure_ascii=False) + "\n")

    lines = [
        f"# Basic {vn} ({vc}) vs iDriveSim / F20 HU",
        "",
        "## Artefakte",
        f"- Maschinenlesbar: `{args.out}`",
        "",
        "## F20-Referenz (Golden Run #36)",
        f"- Akzeptierte Shell-`setData`-Modelle: **{sorted(hu_accepted)}**",
        f"- State-Gate (Sim S1): Nav-States **11/16/18** → Shell **MISSING**; State **24** → **accepted**",
        "",
        "## Basic 0.x Bindings (Repo)",
    ]
    if bindings:
        for k, mid in sorted(bindings.items(), key=lambda x: x[1]):
            lines.append(f"- `{k}` → Modell **{mid}**")
    else:
        lines.append("- *(keine festen `models` in main/pidrive JSON — Profil nutzt id5MenuLab/PiDrive-Pfade)*")

    pg = diff["parity"]["progressGapVsHu"]
    lines.extend(
        [
            "",
            "## HU-Datenlücke (erwartet)",
            f"- Fortschritt am F20 (Spotify/AAIdrive): **{sorted(F20_PROGRESS)}** — Basic publishert diese **nicht** "
            f"({ 'alle offen' if pg == sorted(F20_PROGRESS) else 'teilweise' }).",
            "- Sim **S5** kann Position simulieren, wenn `duration` in `phoneSession.music` ankommt.",
            "",
            "## Lab-Lauf",
            f"- `rhmi/ready`: **{menu_pass if menu_pass is not None else 'nicht gelaufen / inconclusive'}**",
        ]
    )
    if diag:
        lines.append(f"- Diagnose-RPC: `{json.dumps(diag, ensure_ascii=False)[:500]}…`")
    elif args.diagnose_dir:
        lines.append("- Diagnose-RPC: *keine erfolgreiche `lab_rhmi_diagnose` in Probe-Session*")
    if sim_session:
        lines.append(
            f"- iDriveSim `phoneSession`: setDataCount={sim_session.get('setDataCount')}, "
            f"musicHandle={sim_session.get('musicHandle')}, "
            f"liveMirror={sim_session.get('liveMirrorModelId')} ({sim_session.get('liveMirrorBytes')} B)"
        )
    else:
        lines.append("- iDriveSim `phoneSession`: *leer (kein aktiver Phone-Etch-Tunnel)*")

    args.report.write_text("\n".join(lines) + "\n")


if __name__ == "__main__":
    main()