#!/usr/bin/env python3
"""Generate the CDS reference from Kit identifiers and observed BMW sessions."""
from __future__ import annotations

import argparse
import json
import re
import sys
from collections import Counter
from datetime import datetime, timezone
from pathlib import Path

REPO = Path(__file__).resolve().parents[1]
REFERENCES = REPO / "docs/examples/reference-sessions"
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


def classify(value: object) -> str:
    if value is None or value == "":
        return "EMPTY"
    if isinstance(value, dict) and "error" in value:
        return "ERROR"
    if isinstance(value, (dict, list)):
        children = value.values() if isinstance(value, dict) else value
        classes = {classify(child) for child in children}
        if "ERROR" in classes:
            return "ERROR"
        if not value or "SENTINEL" in classes:
            return "SENTINEL"
    elif value in (-1, 255):
        return "SENTINEL"
    return "VALUE"


def public_measurement(value: object) -> bool:
    if isinstance(value, list):
        return all(public_measurement(item) for item in value)
    if isinstance(value, dict):
        return all(
            re.fullmatch(r"[A-Za-z0-9_]+", key)
            and not re.search("latitude|longitude|address|vin$|position|serial|odometer", key, re.I)
            and public_measurement(item)
            for key, item in value.items()
        )
    return isinstance(value, (int, float, bool))


def example(name: str, raw: object) -> tuple[str, str]:
    if isinstance(raw, str):
        try:
            raw = json.loads(raw)
        except json.JSONDecodeError:
            raw = raw.strip()
    quality = classify(raw)
    if quality == "EMPTY":
        return quality, ""
    # Examples also ship in the app. Do not republish locations or free text.
    if quality == "ERROR" and isinstance(raw, dict) and isinstance(raw.get("error"), int):
        raw = {"error": raw["error"]}
    elif name.split(".")[0] not in {
        "driving", "engine", "climate", "controls", "sensors", "vehicle",
    } or name in {"driving.odometer", "vehicle.time"}:
        return quality, "[redigiert]"
    if not public_measurement(raw):
        return quality, "[redigiert]"
    text = json.dumps(raw, ensure_ascii=False, separators=(",", ":"))
    return quality, text if len(text) <= 500 else text[:499] + "…"


def load_measured(*roots: Path) -> dict[str, dict]:
    out: dict[str, dict] = {}
    for cds_file in sorted({p for root in roots for p in root.rglob("cds.jsonl")}):
        meta = cds_file.with_name("metadata.json")
        if not meta.is_file() or meta.stat().st_size == 0:
            continue
        try:
            metadata = json.loads(meta.read_text(encoding="utf-8-sig"))
        except json.JSONDecodeError as exc:
            print(f"{meta}: skipped ({exc})", file=sys.stderr)
            continue
        if metadata.get("linkProfile") != "vehicle-bmw" or (
            metadata.get("headUnit", {}).get("evidence") != "OBSERVED"
        ):
            continue
        for number, line in enumerate(cds_file.read_text(encoding="utf-8-sig").splitlines(), 1):
            if not line.strip():
                continue
            try:
                row = json.loads(line)
                if row.get("name") != "cds_onPropertyChangedEvent" or row.get("direction") != "HU_TO_PHONE":
                    continue
                sem = row.get("semantic") or {}
                name = sem.get("propertyName")
                if not name or name in SKIP_NAMES or sem.get("outcome") != "RESPONSE":
                    continue
                when = datetime.fromisoformat(row["timestamp"].replace("Z", "+00:00"))
                if when.tzinfo is None:
                    raise ValueError("missing UTC offset")
                order = (when.astimezone(timezone.utc), int(row["seq"]))
            except (ValueError, KeyError, TypeError) as exc:
                print(f"{cds_file}:{number}: skipped ({type(exc).__name__})", file=sys.stderr)
                continue
            if name in out and order <= out[name]["order"]:
                continue
            raw = next((sem[k] for k in ("propertyValue", "jsonValue", "value") if k in sem), None)
            quality, text = example(name, raw)
            out[name] = {
                "order": order,
                "example": text,
                "class": quality,
                "session": cds_file.parent.name,
                "outcome": "RESPONSE",
            }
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
                "measuredClass": m["class"] if m else "OPEN",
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


def session_contribution_summary(measured: dict[str, dict]) -> str:
    by_session: dict[str, set[str]] = {}
    for name, row in measured.items():
        by_session.setdefault(row["session"], set()).add(name)
    parts = [
        f"**{sid}** ({len(names)} RESPONSE-Namen)"
        for sid, names in sorted(by_session.items(), key=lambda item: item[0])
    ]
    return " · ".join(parts)


def write_markdown(catalog: dict, measured: dict[str, dict]) -> None:
    props = catalog["properties"]
    counts = Counter(p["measuredClass"] for p in props)
    open_n = counts["OPEN"]
    ui_n = sum(1 for p in props if p["aaidriveCarInfoUi"])
    lines = [
        "# CDS — Property-Referenz (Kit / AAIdrive / iDriveLab)",
        "",
        "Automatisch generiert aus Kit-IDs und [F20-Referenzfahrten](examples/reference-sessions/README.md)"
        " sowie optional `--inbox` (F20 `vehicle-bmw`, `headUnit.evidence=OBSERVED`). "
        f"**{len(props)}** Properties (ohne `vehicle.VIN`), **{ui_n}** in AAIdrive „Fahrzeuginformationen“, "
        f"**{len(props) - open_n}** mit RESPONSE, **{open_n}** noch **OPEN**.",
        "",
        " · ".join(f"**{k}: {counts[k]}**" for k in ("VALUE", "ERROR", "SENTINEL", "EMPTY")),
        "",
        "Letzte RESPONSE je Property nach UTC und Sequenz. Beiträge: "
        f"{session_contribution_summary(measured)}. "
        "Quelle ist das beobachtete Fahrzeugprofil der Session, nicht das "
        "teilweise widersprüchliche `evidence` des Decoders.",
        "",
        "ERROR = Fehlerobjekt (auch verschachtelt), EMPTY = leer/null, SENTINEL = möglicher Platzhalter "
        "(-1, 255 oder leere Liste/Objekt, auch in Teilfeldern). Das ist eine Heuristik: "
        "z. B. kann −1 °C richtig sein. VALUE ist keine Plausibilitätsgarantie. "
        "OPEN bedeutet keine beobachtete RESPONSE, nicht fehlende Unterstützung. "
        "Positionen, Freitext und weitere sensible Beispiele sind redigiert.",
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
        "Optional `--kit PFAD/CDSProperty.kt` für neue IDs und `--inbox PFAD` für zusätzliche "
        "beobachtete BMW-Sessions (nur F20 auswählen). Ohne Kit bleiben die Katalog-IDs erhalten.",
        "",
        "## Matrix",
        "",
        "| propertyName (CDS key) | ident | AAIdrive UI | F20-Wertklasse | Beispiel | Quelle |",
        "|---|---:|:---:|---|---|---|",
    ]
    for p in props:
        ui = "ja" if p["aaidriveCarInfoUi"] else ""
        ex = p["measuredExample"]
        if ex != "OPEN" and len(ex) > 80:
            ex = ex[:77] + "…"
        ex = ex.replace("|", r"\|").replace("`", "ˋ")
        ex = f"`{ex}`" if ex and ex != "OPEN" else "—"
        lines.append(f"| `{p['propertyName']}` | {p['ident']} | {ui} | "
                     f"{p['measuredClass']} | {ex} | {p['measuredSource'] or '—'} |")
    lines.append("")
    OUT_MD.write_bytes("\n".join(lines).encode("utf-8"))


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--kit", type=Path)
    parser.add_argument("--inbox", type=Path)
    args = parser.parse_args()
    idents = parse_kit(args.kit) if args.kit else {
        p["propertyName"]: p["ident"]
        for p in json.loads(OUT_JSON.read_text(encoding="utf-8"))["properties"]
    }
    measured = load_measured(REFERENCES, args.inbox) if args.inbox else load_measured(REFERENCES)
    if not idents or not measured:
        parser.error("empty Kit catalog or missing observed sessions")
    catalog = build_catalog(idents, measured)
    text = json.dumps(catalog, indent=2, ensure_ascii=False) + "\n"
    OUT_JSON.write_bytes(text.encode("utf-8"))
    DOMAIN_RES.parent.mkdir(parents=True, exist_ok=True)
    DOMAIN_RES.write_bytes(text.encode("utf-8"))
    write_markdown(catalog, measured)
    print(f"Wrote {len(catalog['properties'])} properties; measured {len(measured)} unique RESPONSE values")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())