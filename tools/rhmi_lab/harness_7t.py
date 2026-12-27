#!/usr/bin/env python3
"""7T acceptance harness: one debug socket + ADB UI taps between steps."""
from __future__ import annotations

import argparse
import os
import subprocess
import sys
from pathlib import Path

from .client import RhmiDebugClient
from .operator import OperatorSession


def tap(root: Path, label: str, serial: str) -> None:
    env = {**os.environ, "ADB_SERIAL": serial}
    subprocess.run(
        [str(root / "scripts/lab-basic-lab-ui-tap.sh"), label],
        env=env,
        check=True,
        timeout=30,
    )


def adb_input(root: Path, serial: str, text: str) -> None:
    env = {**os.environ, "ADB_SERIAL": serial}
    subprocess.run(
        [str(root / "scripts/lab-basic-lab-ui-input.sh"), text],
        env=env,
        check=True,
        timeout=30,
    )


def chat_field_tap(root: Path, serial: str) -> None:
    env = {**os.environ, "ADB_SERIAL": serial}
    subprocess.run(
        [
            "bash",
            "-c",
            f'source "{root}/scripts/lib/basic-ui-adb.sh" && basic_ui_dump && '
            f'read x y < <(basic_ui_tap_contains "Nachricht" || echo "540 1200") && '
            f'basic_ui_tap_coords "${{x:-540}}" "${{y:-1200}}"',
        ],
        env=env,
        check=True,
        timeout=30,
    )


def main() -> int:
    p = argparse.ArgumentParser()
    p.add_argument("--host", default="127.0.0.1")
    p.add_argument("--port", type=int, default=18765)
    p.add_argument("--token", default=os.environ.get("RHMI_DEBUG_TOKEN", ""))
    p.add_argument("--adb", default=os.environ.get("ADB_SERIAL", ""))
    p.add_argument("--comment", default="Harness-Kommentar:HU-Anzeige unveraendert")
    p.add_argument("--chat", default="Toolbar sichtbar Symbol leer")
    args = p.parse_args()
    if not args.adb:
        print("Need --adb (or ADB_SERIAL)", file=sys.stderr)
        return 2
    root = Path(__file__).resolve().parents[2]
    client = RhmiDebugClient(args.host, args.port, args.token)
    op = OperatorSession(client)
    op.connect()
    exp = "EXP-HARNESS-LAB-7T"

    op.send_instruction(
        experiment_id=exp,
        step_id="01",
        step_index=1,
        step_count=4,
        text="Drücke jetzt eine beliebige Taste am iDrive-Controller.",
        responses=["ERLEDIGT", "BEENDEN"],
    )
    tap(root, "ERLEDIGT", args.adb)
    r1 = op.wait_for(
        "debug_user_response",
        timeout_s=90,
        predicate=lambda m: m.get("experimentId") == exp and m.get("response") == "ERLEDIGT",
    )
    if not r1 or r1.get("rejected"):
        print("FAIL step1", r1, file=sys.stderr)
        return 1
    print("STEP1", r1)

    op.send_instruction(
        experiment_id=exp,
        step_id="02",
        step_index=2,
        step_count=4,
        text="Beschreibe per Kommentar, was du auf der HU gesehen hast.",
        responses=["KOMMENTAR", "BEENDEN"],
    )
    tap(root, "KOMMENTAR", args.adb)
    adb_input(root, args.adb, args.comment)
    tap(root, "Senden", args.adb)
    r2 = op.wait_for(
        "debug_user_response",
        timeout_s=90,
        predicate=lambda m: m.get("experimentId") == exp and m.get("response") == "KOMMENTAR",
    )
    if not r2:
        print("FAIL step2", r2, file=sys.stderr)
        return 1
    print("STEP2", r2)

    op.send_chat("Chat-Test: Welche Anzeige siehst du aktuell?")
    chat_field_tap(root, args.adb)
    adb_input(root, args.adb, args.chat)
    tap(root, "Senden", args.adb)
    r3 = op.wait_for(
        "debug_chat_message",
        timeout_s=90,
        predicate=lambda m: m.get("author") == "operator",
    )
    if not r3:
        print("FAIL step3", file=sys.stderr)
        return 1
    print("STEP3", r3)

    op.send_instruction(
        experiment_id=exp,
        step_id="99",
        step_index=4,
        step_count=4,
        text="Harness beenden.",
        responses=["BEENDEN"],
    )
    tap(root, "BEENDEN", args.adb)
    r4 = op.wait_for(
        "debug_user_response",
        timeout_s=90,
        predicate=lambda m: m.get("response") == "BEENDEN",
    )
    if not r4:
        print("FAIL step4", file=sys.stderr)
        return 1
    print("STEP4", r4)
    op.clear_instruction(exp)
    print("HARNESS PASS")
    client.close()
    return 0


if __name__ == "__main__":
    raise SystemExit(main())