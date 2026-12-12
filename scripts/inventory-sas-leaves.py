#!/usr/bin/env python3
"""Leaf-for-leaf inventory of SAS PKCS#7 bundles (APP / APP_AUTH / CA / CRL)."""
from __future__ import annotations

import argparse
import hashlib
import json
import subprocess
import sys
from pathlib import Path

SCRIPT_DIR = Path(__file__).resolve().parent
sys.path.insert(0, str(SCRIPT_DIR))
from sas_pem_utils import leaf_inventory, load_pem_bytes  # noqa: E402


def main() -> int:
    parser = argparse.ArgumentParser(description="Inventory X.509 leaves in SAS PKCS#7 PEM files.")
    parser.add_argument(
        "bundles",
        nargs="*",
        help="path/to/file.p7b (default: ~/idrive-lab/dist/*p7b)",
    )
    parser.add_argument("--hex", metavar="FILE", help="candidate PKCS#7 as hex file (e.g. session certHex)")
    parser.add_argument("--json", metavar="OUT", help="write JSON inventory")
    args = parser.parse_args()

    paths: list[Path] = [Path(p) for p in args.bundles]
    if not paths and not args.hex:
        dist = Path.home() / "idrive-lab/dist"
        paths = sorted(dist.glob("*.p7b"))

    all_leaves: list[dict] = []
    for path in paths:
        try:
            pem = load_pem_bytes(path=path)
        except OSError as error:
            print(f"skip {path}: {error}", file=sys.stderr)
            continue
        label = path.name
        sha = hashlib.sha256(pem).hexdigest()[:16]
        try:
            inv = leaf_inventory(pem, label)
        except (subprocess.CalledProcessError, ValueError) as error:
            print(f"skip {path}: PKCS#7 inventory failed: {error}", file=sys.stderr)
            continue
        for leaf in inv:
            leaf["bundleSha256Prefix"] = sha
            leaf["bundleBytes"] = len(pem)
            all_leaves.append(leaf)

    if args.hex:
        raw = Path(args.hex).read_text()
        hex_clean = "".join(raw.split())
        pem = load_pem_bytes(data=bytes.fromhex(hex_clean))
        label = Path(args.hex).name
        sha = hashlib.sha256(pem).hexdigest()[:16]
        for leaf in leaf_inventory(pem, f"hex:{label}"):
            leaf["bundleSha256Prefix"] = sha
            leaf["bundleBytes"] = len(pem)
            all_leaves.append(leaf)

    comparison = _app_auth_matrix(all_leaves)
    out = {"leaves": all_leaves, "appAuthSpkiComparison": comparison}

    if args.json:
        Path(args.json).write_text(json.dumps(out, indent=2, ensure_ascii=False) + "\n")
        print(f"Wrote {args.json} ({len(all_leaves)} leaves)")
    else:
        print(json.dumps(out, indent=2, ensure_ascii=False))

    _print_human_summary(all_leaves, comparison)
    return 0


def _app_auth_matrix(leaves: list[dict]) -> dict:
    b3_auth = _find_leaf(leaves, "b3-gateb-reference.p7b", "APP_AUTH")
    b3_app = _find_leaf(leaves, "b3-gateb-reference.p7b", "APP")
    rows = []
    for bundle in sorted({x["bundle"] for x in leaves}):
        app = _find_leaf(leaves, bundle, "APP")
        auth = _find_leaf(leaves, bundle, "APP_AUTH")
        rows.append(
            {
                "bundle": bundle,
                "appCn": app["cn"] if app else None,
                "appSpkiPrefix": app["spkiSha256Prefix"] if app else None,
                "appAuthCn": auth["cn"] if auth else None,
                "appAuthSpkiPrefix": auth["spkiSha256Prefix"] if auth else None,
                "appSpkiMatchesB3App": (
                    bool(app and b3_app and app["spkiSha256"] == b3_app["spkiSha256"])
                ),
                "appAuthSpkiMatchesB3Auth": (
                    bool(auth and b3_auth and auth["spkiSha256"] == b3_auth["spkiSha256"])
                ),
            },
        )
    return {"b3ReferenceApp": b3_app, "b3ReferenceAppAuth": b3_auth, "bundles": rows}


def _find_leaf(leaves: list[dict], bundle_substr: str, sas_type: str) -> dict | None:
    for leaf in leaves:
        if bundle_substr in leaf["bundle"] and leaf["sasCertificateType"] == sas_type:
            return leaf
    return None


def _print_human_summary(leaves: list[dict], comparison: dict) -> None:
    print("\n--- APP / APP_AUTH matrix (SPKI prefix) ---")
    for row in comparison["bundles"]:
        print(
            f"{row['bundle']}: APP {row['appCn'] or '?'} [{row['appSpkiPrefix'] or '—'}] "
            f"B3-app-match={row['appSpkiMatchesB3App']} | "
            f"APP_AUTH {row['appAuthCn'] or '?'} [{row['appAuthSpkiPrefix'] or '—'}] "
            f"B3-auth-match={row['appAuthSpkiMatchesB3Auth']}",
        )


if __name__ == "__main__":
    raise SystemExit(main())