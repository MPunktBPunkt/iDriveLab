#!/usr/bin/env python3
"""Parse ID5 Spotify/BMW IMAGEDB + DESCRIPTION; emit inventory JSON or markdown table.

Source bundle (default):
  idrivelab/app-basic/src/main/assets/rhmi/id5/

Usage:
  ./tools/rhmi-imagedb-inventory.py
  ./tools/rhmi-imagedb-inventory.py --markdown > /tmp/imagedb-table.md
"""
from __future__ import annotations

import argparse
import hashlib
import io
import json
import re
import sys
import zipfile
from pathlib import Path

try:
    from PIL import Image
except ImportError as e:  # pragma: no cover
    raise SystemExit("Pillow required: pip install pillow") from e

REPO_ROOT = Path(__file__).resolve().parents[1]
DEFAULT_BUNDLE = REPO_ROOT / "app-basic/src/main/assets/rhmi/id5"

# Desk visual review (PNG pixels); not BMW semantics.
VISUAL: dict[int, tuple[str, str]] = {
    147: ("FACT", "visuell: große RGBA-Hintergrundgrafik, konzentrische Bögen (200×200)"),
    148: ("FACT", "visuell: große RGBA-Hintergrundgrafik, konzentrische Bögen (320×320)"),
    149: ("FACT", "visuell: schräge CD-/Scheiben-Silhouette"),
    150: ("FACT", "visuell: Häkchen / Checkmark"),
    151: ("FACT", "visuell: Personenkopf-/Profil-Silhouette"),
    152: ("FACT", "visuell: Shuffle-Pfeile mit Häkchen darunter"),
    153: ("FACT", "visuell: beamed Doppel-Musiknote"),
    154: ("FACT", "visuell: Lautsprecher mit drei horizontalen Listenbalken"),
    155: ("FACT", "visuell: Lupe / Suchsymbol"),
    156: ("FACT", "visuell: Einzelnote mit drei Listenbalken"),
    157: ("FACT", "visuell: offenes Buch mit Textzeilen (rechte Seite)"),
    158: ("FACT", "visuell: Personensilhouette mit zwei Funkbögen oben"),
    159: ("FACT", "visuell: kreuzende Pfeile nach rechts (Shuffle-Glyphe)"),
    160: ("FACT", "visuell: Skip-Back (Balken + hohles Dreieck links)"),
    161: ("FACT", "visuell: Skip-Forward (hohles Dreieck rechts + Balken)"),
    162: ("FACT", "visuell: grüner Kreis mit schwarzen Schallwellen (Spotify-Markenlogo)"),
    1000: ("FACT", "visuell: drei horizontale abgerundete Balken (Listen/Hamburger)"),
    1001: ("FACT", "visuell: Medien-Stapel / Scheibe im Rechteckrahmen"),
    1007: ("FACT", "visuell: Repeat-Loop mit Häkchen am rechten Ende"),
    1008: ("FACT", "visuell: Repeat-One (Pfeil-Loop mit Ziffer 1)"),
    1015: ("FACT", "visuell: zwei horizontale Loop-Pfeile (Repeat aus)"),
}


def parse_description(desc: str) -> tuple[dict[int, dict], list[int], list[int]]:
    models: dict[int, dict] = {}
    for m in re.finditer(r'<imageIdModel\s+id="(\d+)"(?:\s+imageId="(\d+)")?\s*/>', desc):
        mid = int(m.group(1))
        iid = int(m.group(2)) if m.group(2) else None
        models[mid] = {"imageId": iid, "binding": "static" if iid is not None else "runtime-empty"}

    usages: dict[int, list[dict]] = {mid: [] for mid in models}
    for m in re.finditer(r'(imageModel|statusBarImageModel|providerLogoImageModel)="(\d+)"', desc):
        kind, mid = m.group(1), int(m.group(2))
        if mid not in usages:
            continue
        pos = m.start()
        before = desc[:pos]
        st = re.findall(
            r'<(toolbarHmiState|audioHmiState|hmiState|popupHmiState)\s+id="(\d+)"', before
        )
        state = f"{st[-1][0]}:{st[-1][1]}" if st else "global"
        usages[mid].append({"via": kind, "state": state})

    ref_by_id: dict[int, list] = {}
    for mid, info in models.items():
        if info["imageId"] is not None:
            ref_by_id.setdefault(info["imageId"], []).append(
                {"model": mid, "usages": usages[mid]}
            )

    runtime_candidates = [mid for mid, v in models.items() if v["binding"] == "runtime-empty"]

    state_pat = re.compile(
        r"<(toolbarHmiState|audioHmiState)\s+id=\"(\d+)\"[^>]*>(.*?)</\1>", re.DOTALL
    )
    toolbar_states = []
    for m in state_pat.finditer(desc):
        body = m.group(3)
        toolbar_states.append(
            {
                "type": m.group(1),
                "id": int(m.group(2)),
                "buttonCount": len(re.findall(r"<button\b", body)),
                "buttonsWithImageModel": len(re.findall(r'imageModel="', body)),
            }
        )

    return models, ref_by_id, runtime_candidates, toolbar_states, usages


def load_images(zip_path: Path) -> list[dict]:
    rows = []
    with zipfile.ZipFile(zip_path) as z:
        for name in sorted(z.namelist(), key=lambda n: int(Path(n).stem)):
            data = z.read(name)
            im = Image.open(io.BytesIO(data))
            iid = int(Path(name).stem)
            rows.append(
                {
                    "imageId": iid,
                    "file": name,
                    "bytes": len(data),
                    "sha256": hashlib.sha256(data).hexdigest(),
                    "width": im.size[0],
                    "height": im.size[1],
                    "mode": im.mode,
                }
            )
    return rows


def build_inventory(bundle: Path) -> dict:
    desc_path = bundle / "ui_description.xml"
    zip_path = bundle / "bmw/images.zip"
    inv_path = bundle / "inventory.json"

    desc = desc_path.read_text(encoding="utf-8")
    models, ref_by_id, runtime_candidates, toolbar_states, usages = parse_description(desc)
    images = load_images(zip_path)
    inventory_meta = json.loads(inv_path.read_text())

    for img in images:
        iid = img["imageId"]
        img["referencedInDescription"] = iid in ref_by_id
        img["descriptionRefs"] = ref_by_id.get(iid, [])
        tag, vis = VISUAL.get(iid, ("UNKNOWN", "visuell: nicht einzeln desk-verifiziert"))
        img["visualEvidence"] = tag
        img["visualDescription"] = vis

    return {
        "bundleRoot": str(bundle),
        "inventory": inventory_meta,
        "imageCount": len(images),
        "images": images,
        "imageIdModels": {
            str(k): {**v, "usages": usages[k]} for k, v in sorted(models.items())
        },
        "referencedImageIds": sorted(ref_by_id.keys()),
        "unreferencedImageIds": sorted(
            i["imageId"] for i in images if not i["referencedInDescription"]
        ),
        "runtimeImageIdModels": runtime_candidates,
        "toolbarStates": toolbar_states,
    }


def markdown_table(inv: dict) -> str:
    lines = [
        "| imageId | bytes | size | mode | referenziert? | Runtime-setzbar? | visuelle Beschreibung | Evidenz |",
        "|--------:|------:|------|------|---------------|------------------|------------------------|---------|",
    ]
    for img in inv["images"]:
        iid = img["imageId"]
        ref = "ja" if img["referencedInDescription"] else "nein"
        if iid in inv["referencedImageIds"]:
            runtime = "NEIN / statisch in DESCRIPTION"
        else:
            runtime = "POTENTIELL / nur per leeres imageIdModel + Feldtest"
        lines.append(
            f"| {iid} | {img['bytes']} | {img['width']}×{img['height']} | {img['mode']} "
            f"| {ref} | {runtime} | {img['visualDescription']} | {img['visualEvidence']} |"
        )
    return "\n".join(lines)


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--bundle", type=Path, default=DEFAULT_BUNDLE)
    ap.add_argument("--markdown", action="store_true")
    ap.add_argument("--json", action="store_true")
    args = ap.parse_args()

    inv = build_inventory(args.bundle)
    if args.markdown:
        print(markdown_table(inv))
        return 0
    if args.json or not sys.stdout.isatty():
        json.dump(inv, sys.stdout, indent=2)
        print()
        return 0
    print(
        f"IMAGEDB images: {inv['imageCount']}; "
        f"referenced: {len(inv['referencedImageIds'])}; "
        f"unreferenced: {len(inv['unreferencedImageIds'])}"
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())