#!/usr/bin/env python3
"""Extract CDS propertyName + ident from IDriveConnectKit and merge iDriveLab inbox examples."""
from __future__ import annotations

import json
import re
import sys
from pathlib import Path

REPO = Path(__file__).resolve().parents[1]
KIT_CDS = (
    Path("/home/martin/projects/IDriveConnectKit")
    / "core/src/commonMain/kotlin/io/bimmergestalt/idriveconnectkit/CDSProperty.kt"
)
INBOX = Path.home() / "idrive-lab/inbox"
OUT_JSON = REPO / "docs/examples/cds-property-catalog.json"
OUT_MD = REPO / "docs/DEVELOPER-CDS-PROPERTY-REFERENCE.md"
DOMAIN_RES = REPO / "domain/src/main/resources/cds-property-catalog.json"

AAIDRIVE_CAR_INFO_UI = {
    "vehicle.units",
    "driving.odometer",
    "driving.averageConsumption",
    "driving.averageSpeed",
    "driving.displayRangeElectricVehicle",
    "driving.drivingStyle",
    "driving.ecoRangeWon",
    "engine.rangeCalc",
    "navigation.GPSPosition",
    "navigation.currentPositionDetailedInfo",
    "navigation.GPSExtendedInfo",
    "sensors.battery",
    "sensors.fuel",
    "sensors.SOCBatteryHybrid",
    "vehicle.time",
    "engine.info",
    "engine.temperature",
    "controls.sunroof",
    "controls.windowDriverFront",
    "controls.windowPassengerFront",
    "controls.windowDriverRear",
    "controls.windowPassengerRear",
    "driving.parkingBrake",
    "driving.speedActual",
    "driving.speedDisplayed",
    "driving.gear",
    "driving.mode",
    "sensors.temperatureInterior",
    "sensors.temperatureExterior",
    "engine.RPMSpeed",
    "engine.status",
    "engine.consumption",
    "engine.torque",
    "vehicle.language",
    "vehicle.country",
    "vehicle.type",
    "hmi.iDrive",
    "climate.ACCompressor",
    "climate.ACMode",
    "climate.ACSystemTemperatures",
    "climate.airConditionerCompressor",
    "controls.headlights",
    "controls.lights",
    "sensors.batteryTemp",
}

SKIP_NAMES = {"vehicle.VIN", "replaying"}


def parse_kit(path: Path) -> dict[str, str]:
    text = path.read_text(encoding="utf-8")
    pat = re.compile(r'val\s+\w+\s*=\s*CDSProperty\((\d+),\s*"([^"]+)"\)')
    idents: dict[str, str] = {}
    for ident, name in pat.findall(text):
        idents[name] = ident
    return idents


def load_measured(inbox: Path) -> dict[str, dict]:
    out: dict[str, dict] = {}
    if not inbox.is_dir():
        return out
    for cds_file in inbox.rglob("cds.jsonl"):
        try:
            for line in cds_file.read_text(encoding="utf-8").splitlines():
                if not line.strip():
                    continue
                row = json.loads(line)
                sem = row.get("semantic") or {}
                name = sem.get("propertyName")
                if not name:
                    continue
                if sem.get("outcome") != "RESPONSE":
                    continue
                val = sem.get("value") or sem.get("jsonValue") or sem.get("propertyValue")
                if not val:
                    continue
                out[name] = {
                    "example": str(val)[:500],
                    "session": cds_file.parent.name,
                    "outcome": "RESPONSE",
                }
        except (OSError, json.JSONDecodeError):
            continue
    return out


def build_catalog(idents: dict[str, str], measured: dict[str, dict]) -> dict:
    props = []
    for name in sorted(idents.keys()):
        if name in SKIP_NAMES:
            continue
        m = measured.get(name)
        props.append(
            {
                "propertyName": name,
                "ident": idents[name],
                "etchGet": "cds_getPropertyAsync",
                "etchSubscribe": "cds_addPropertyChangedEventHandler",
                "aaidriveCarInfoUi": name in AAIDRIVE_CAR_INFO_UI,
                "measuredExample": m["example"] if m else "OPEN",
                "measuredSource": m["session"] if m else None,
                "measuredOutcome": m["outcome"] if m else "OPEN",
            }
        )
    return {
        "schema": "idrive-lab-cds-catalog",
        "version": 1,
        "label": "IDriveConnectKit CDSProperty (generated)",
        "source": "IDriveConnectKit CDSProperty.kt — same idents as AAIdrive",
        "generatedNote": "Regenerate: python3 scripts/sync-cds-catalog-from-kit.py",
        "properties": props,
    }


def write_markdown(catalog: dict) -> None:
    props = catalog["properties"]
    open_n = sum(1 for p in props if p["measuredExample"] == "OPEN")
    ui_n = sum(1 for p in props if p["aaidriveCarInfoUi"])
    lines = [
        "# CDS — Property-Referenz (Kit / AAIdrive / iDriveLab)",
        "",
        f"Stand: **automatisch generiert** aus `IDriveConnectKit/CDSProperty.kt` + Inbox `cds.jsonl`. "
        f"**{len(props)}** Properties (ohne `vehicle.VIN`), **{ui_n}** in AAIdrive „Fahrzeuginformationen“, "
        f"**{len(props) - open_n}** mit gemessenem Beispiel, **{open_n}** noch **OPEN**.",
        "",
        "## Abruf (identisch AAIdrive)",
        "",
        "Nach SAS und `cds_create` (Handle aus `_result_cds_create`):",
        "",
        "1. `cds_addPropertyChangedEventHandler(handle, ident, propertyName, intervalLimit)`",
        "2. `cds_getPropertyAsync(handle, ident, propertyName)`",
        "",
        "Etch-Namen gehasht in `:protocol` (`MenuCalls`). Idents unten als String wie am Wire.",
        "",
        "Details: [DEVELOPER-CDS.md](DEVELOPER-CDS.md) · Labor-Probe: `probe-f20-lab.json` lädt diesen Katalog.",
        "",
        "AAIdrive-Referenz-UI: Screenshots in iDriveSim `Pictures/aaidrive-*.jpg`.",
        "",
        "Katalog-JSON: [examples/cds-property-catalog.json](examples/cds-property-catalog.json).",
        "",
        "Regenerieren: `python3 scripts/sync-cds-catalog-from-kit.py`",
        "",
        "## Matrix",
        "",
        "| propertyName (CDS key) | ident | AAIdrive UI | Beispiel / Status |",
        "|------------------------|------:|:-----------:|-------------------|",
    ]
    for p in props:
        ui = "ja" if p["aaidriveCarInfoUi"] else ""
        ex = p["measuredExample"]
        if ex != "OPEN" and len(ex) > 80:
            ex = ex[:77] + "…"
        if p["measuredSource"]:
            ex = f"`{ex}` ({p['measuredSource']})"
        elif ex == "OPEN":
            ex = "**OPEN**"
        else:
            ex = f"`{ex}`"
        lines.append(f"| `{p['propertyName']}` | {p['ident']} | {ui} | {ex} |")
    lines.append("")
    OUT_MD.write_text("\n".join(lines), encoding="utf-8")


def main() -> int:
    if not KIT_CDS.is_file():
        print(f"missing Kit source: {KIT_CDS}", file=sys.stderr)
        return 1
    idents = parse_kit(KIT_CDS)
    measured = load_measured(INBOX)
    catalog = build_catalog(idents, measured)
    text = json.dumps(catalog, indent=2, ensure_ascii=False) + "\n"
    OUT_JSON.write_text(text, encoding="utf-8")
    DOMAIN_RES.parent.mkdir(parents=True, exist_ok=True)
    DOMAIN_RES.write_text(text, encoding="utf-8")
    write_markdown(catalog)
    print(f"Wrote {len(catalog['properties'])} properties; measured {len(measured)} unique RESPONSE values")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())