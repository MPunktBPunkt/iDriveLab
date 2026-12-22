#!/usr/bin/env python3
"""Start Basic debug on isolated iDriveSim (default) or arm a parked F20 test (--f20)."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import subprocess
import urllib.request
import xml.etree.ElementTree as ET


ROOT = Path(__file__).resolve().parents[1]
INVENTORY = ROOT / "app-basic/src/debug/assets/multimedia-reference.json"
PACKAGE = "lab.idrive.basic"
STAGE = "cache/rhmi-reference"
PORT = "tcp:43804"


def load_bundle(directory, inventory):
    resources = {}
    for kind in ("DESCRIPTION", "TEXTDB", "IMAGEDB"):
        expected = inventory[kind]
        path = directory / expected["path"]
        if path.stat().st_size != expected["size"]:
            raise ValueError(f"{path}: expected {expected['size']} bytes (ID5 v3)")
        data = path.read_bytes()
        if hashlib.sha256(data).hexdigest() != expected["sha256"]:
            raise ValueError(f"{path}: SHA-256 does not match A-2026-190")
        resources[kind] = data
    return resources


def focus_target(description, state_id=None, event_id=None):
    root = ET.fromstring(description)

    def tag(element):
        return element.tag.rsplit("}", 1)[-1].lower()

    events = [int(e.attrib["id"]) for e in root.iter() if tag(e) == "focusevent" and "id" in e.attrib]
    states = [(tag(s), int(s.attrib["id"])) for group in root.iter() if tag(group) == "hmistates"
              for s in group if "id" in s.attrib]
    if not events or not states:
        raise ValueError("No focusEvent or hmiStates found in DESCRIPTION")
    if state_id is None:
        # Prefer the playback view. Never assume the Basic state or label IDs.
        state_id = next((i for kind, i in states if "audio" in kind or "playback" in kind), states[0][1])
    if event_id is None:
        event_id = events[0]
    if state_id <= 0 or state_id not in {i for _, i in states}:
        raise ValueError(f"Unknown state {state_id}: {states}")
    if event_id <= 0 or event_id not in events:
        raise ValueError(f"Unknown focus event {event_id}: {events}")
    print(f"States: {states}\nFocus events: {events}\nSelected: {event_id} → {state_id}")
    return {"focusEventId": event_id, "stateId": state_id}


def launch(resources, focus, serial, *, f20=False):
    if not f20:
        with urllib.request.urlopen("http://127.0.0.1:38304/api/state", timeout=5) as response:
            state = json.load(response)
        if not isinstance(state, dict) or not {"navigation", "media"} <= state.keys():
            raise ValueError("Expected local iDriveSim state on port 38304")
    adb = ["adb"] + (["-s", serial] if serial else [])

    def run(*args, data=None):
        subprocess.run([*adb, *args], input=data, check=True)

    private = ("shell", "-T", "run-as", PACKAGE)
    run(*private, "mkdir", "-p", STAGE)
    run(*private, "rm", "-f", f"{STAGE}/launch", f"{STAGE}/launch-f20")
    mappings = subprocess.check_output([*adb, "reverse", "--list"], text=True)
    routes = [line.split()[-2:] for line in mappings.splitlines() if len(line.split()) >= 2]
    if f20:
        if any(device in {f"tcp:{p}" for p in range(4004, 4009)} for device, _ in routes):
            raise ValueError("adb reverse on a myBMW port (4004–4008); disconnect the lab route first")
    elif [PORT, "tcp:4004"] not in routes:
        run("reverse", "--no-rebind", PORT, "tcp:4004")
    if resources is None:
        # Do not enable the reference based on a previous launch's cached inventory.
        run(*private, "rm", "-f", f"{STAGE}/focus.json")
    else:
        for name in ("DESCRIPTION", "TEXTDB", "IMAGEDB"):
            run(*private, "dd", f"of={STAGE}/{name}", data=resources[name])
        run(*private, "dd", f"of={STAGE}/focus.json", data=json.dumps(focus).encode())
    marker = f"{STAGE}/launch-f20" if f20 else f"{STAGE}/launch"
    run(*private, "touch", marker)
    try:
        run("shell", "am", "start", "-S", "-W", "-n", f"{PACKAGE}/.MainActivity")
    except subprocess.CalledProcessError:
        run(*private, "rm", "-f", marker)
        raise
    if f20:
        print("F20-Feldtest · Nur im Stand, AAIdrive getrennt. Menü → Profil wählen → einmal anmelden.")
    elif resources is None:
        print("iDriveSim → Menü → Profil wählen → Menüeintrag anmelden (ohne Multimedia-Referenz)")
    else:
        print("Basic → Menü → Multimedia-Referenz (Experiment) → Menüeintrag anmelden")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", nargs="?", type=Path, help="Authorized local ID5 rhmi/ with ui_description.xml and bmw/*.zip")
    parser.add_argument("--without-reference", action="store_true", help="Use only the seven Basic profiles; no ID5 files needed")
    parser.add_argument("--state-id", type=int)
    parser.add_argument("--focus-id", type=int)
    parser.add_argument("--serial", default=os.environ.get("ADB_SERIAL"))
    parser.add_argument("--f20", action="store_true", help="Parked vehicle, authorized files only; normal myBMW route, manual confirmation")
    parser.add_argument("--check", action="store_true", help="Validate locally without contacting adb or iDriveSim")
    args = parser.parse_args()
    try:
        if args.without_reference:
            if args.directory or args.check or args.state_id is not None or args.focus_id is not None:
                parser.error("--without-reference cannot be combined with ID5 inputs or --check")
            launch(None, None, args.serial, f20=args.f20)
            return
        if not args.directory:
            parser.error("provide the ID5 directory or explicitly use --without-reference")
        resources = load_bundle(args.directory, json.loads(INVENTORY.read_text()))
        focus = focus_target(resources["DESCRIPTION"], args.state_id, args.focus_id)
        if not args.check:
            launch(resources, focus, args.serial, f20=args.f20)
    except (OSError, ValueError, ET.ParseError, subprocess.CalledProcessError) as exc:
        parser.exit(1, f"Multimedia reference: {exc}\n")


if __name__ == "__main__":
    main()
