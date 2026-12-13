#!/usr/bin/env python3
"""Offline SAS credential matrix: B3, APP-P7B candidates, optional Kit-merge vs OEM connection."""
from __future__ import annotations

import argparse
import hashlib
import json
import subprocess
import sys
from pathlib import Path

SCRIPT_DIR = Path(__file__).resolve().parent
sys.path.insert(0, str(SCRIPT_DIR))
import importlib.util

from sas_pem_utils import leaf_inventory, load_pem_bytes, merge_bmw_cert, split_pem_certificates  # noqa: E402

_inv_spec = importlib.util.spec_from_file_location(
    "inventory_sas_leaves",
    SCRIPT_DIR / "inventory-sas-leaves.py",
)
_inv_mod = importlib.util.module_from_spec(_inv_spec)
assert _inv_spec.loader is not None
_inv_spec.loader.exec_module(_inv_mod)
_app_auth_matrix = _inv_mod._app_auth_matrix
_print_human_summary = _inv_mod._print_human_summary


def main() -> int:
    parser = argparse.ArgumentParser(description="Build SAS credential diff matrix (offline).")
    parser.add_argument(
        "--dist",
        type=Path,
        default=Path.home() / "idrive-lab/dist",
        help="Directory with *.p7b (default ~/idrive-lab/dist)",
    )
    parser.add_argument(
        "--oem-connection",
        type=Path,
        help="PKCS#7 with APP_AUTH connection leaf(s) only, or full getCertificates bundle",
    )
    parser.add_argument("--json", type=Path, help="Write full inventory JSON")
    args = parser.parse_args()

    paths = sorted(args.dist.glob("*.p7b"))
    if not paths:
        print(f"No .p7b in {args.dist}", file=sys.stderr)
        return 1

    all_leaves: list[dict] = []
    merge_candidates: list[dict] = []

    oem_conn_pem: bytes | None = None
    if args.oem_connection and args.oem_connection.is_file():
        oem_conn_pem = load_pem_bytes(path=args.oem_connection)

    for path in paths:
        name = path.name
        if name.startswith("kit-merge-"):
            continue
        try:
            pem = load_pem_bytes(path=path)
        except OSError as error:
            print(f"skip {name}: {error}", file=sys.stderr)
            continue
        sha = hashlib.sha256(pem).hexdigest()[:16]
        try:
            inv = leaf_inventory(pem, name)
        except (subprocess.CalledProcessError, ValueError) as error:
            print(f"skip {name}: PKCS#7 inventory failed: {error}", file=sys.stderr)
            continue
        for leaf in inv:
            leaf["bundleSha256Prefix"] = sha
            leaf["bundleBytes"] = len(pem)
            all_leaves.append(leaf)

        if oem_conn_pem and name.startswith("sas-app") and "golden" not in name and "bundle" not in name:
            merged = merge_bmw_cert(pem, oem_conn_pem)
            if merged:
                out_name = f"kit-merge-{name}"
                merge_candidates.append(
                    {
                        "label": out_name,
                        "appSource": name,
                        "bytes": len(merged),
                        "sha256Prefix": hashlib.sha256(merged).hexdigest()[:16],
                        "certCount": len(split_pem_certificates(merged)),
                    },
                )
                for leaf in leaf_inventory(merged, out_name):
                    leaf["bundleSha256Prefix"] = merge_candidates[-1]["sha256Prefix"]
                    leaf["bundleBytes"] = len(merged)
                    all_leaves.append(leaf)

    comparison = _app_auth_matrix(all_leaves)
    out = {
        "leaves": all_leaves,
        "appAuthSpkiComparison": comparison,
        "kitMergeCandidates": merge_candidates,
        "oemConnectionSource": str(args.oem_connection) if args.oem_connection else None,
    }

    if args.json:
        args.json.write_text(json.dumps(out, indent=2, ensure_ascii=False) + "\n")
        print(f"Wrote {args.json}")

    _print_human_summary(all_leaves, comparison)
    if merge_candidates:
        print("\n--- Kit-merge candidates (APP-P7B + OEM connection bundle) ---")
        for row in merge_candidates:
            print(
                f"{row['label']}: {row['bytes']} B sha={row['sha256Prefix']} "
                f"certs={row['certCount']} from {row['appSource']}",
            )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())