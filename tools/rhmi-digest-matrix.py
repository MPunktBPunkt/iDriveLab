#!/usr/bin/env python3
"""Desk tool: map RHMI resource SHA-256 against SAS.Digests.* strings extracted from APP PKCS#7.

No network. Does not write secrets — reads local paths only. Typical use on research host:

  python3 tools/rhmi-digest-matrix.py \\
    --cert ~/idrive-lab/dist/sas-app-multimedia-bmw.p7b \\
    --description /path/to/ui_description.xml \\
    --imagedb /path/to/images.zip \\
    --textdb /path/to/texts.zip

Also compare lab DESCRIPTION:

  python3 tools/rhmi-digest-matrix.py \\
    --cert ~/idrive-lab/dist/sas-app.p7b \\
    --description app/src/main/assets/lab/rhmi_minimal_description.xml
"""

from __future__ import annotations

import argparse
import hashlib
import re
import sys
from pathlib import Path

DIGEST_PERMISSIONS = (
    "SAS.Digests.RHMIDescriptions",
    "SAS.Digests.ImageDatabases",
    "SAS.Digests.TextDatabases",
    "SAS.Digests.WidgetDatabases",
)


def sha256_hex(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def md5_hex(data: bytes) -> str:
    return hashlib.md5(data).hexdigest()


def extract_digest_lists(p7b: bytes, path: Path | None = None) -> dict[str, list[str]]:
    text = p7b.decode("latin-1", errors="ignore")
    if path is not None:
        try:
            import subprocess

            text += subprocess.check_output(["strings", str(path)], text=True, errors="ignore")
        except (OSError, subprocess.CalledProcessError):
            pass
    found: dict[str, list[str]] = {}
    for perm in DIGEST_PERMISSIONS:
        # Permission value often appears as comma-separated hex after the permission name.
        pattern = re.compile(re.escape(perm) + r"([\da-fA-F,]{64,})")
        m = pattern.search(text)
        if not m:
            found[perm] = []
            continue
        raw = m.group(1)
        digests = [d.lower() for d in re.findall(r"[0-9a-fA-F]{64}", raw)]
        found[perm] = digests
    return found


def load_file(path: Path) -> bytes:
    data = path.read_bytes()
    if not data:
        raise SystemExit(f"empty file: {path}")
    return data


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--cert", type=Path, required=True, help="APP PKCS#7 (.p7b)")
    parser.add_argument("--description", type=Path, help="DESCRIPTION XML bytes")
    parser.add_argument("--imagedb", type=Path, help="IMAGEDB zip")
    parser.add_argument("--textdb", type=Path, help="TEXTDB zip")
    parser.add_argument("--widgetdb", type=Path, help="WIDGETDB zip")
    args = parser.parse_args()

    cert_bytes = load_file(args.cert)
    lists = extract_digest_lists(cert_bytes, args.cert)
    if all(len(v) == 0 for v in lists.values()):
        print("  (warn) no SAS.Digests.* ASCII in cert — try merged wire PKCS#7 or openssl pkcs7 -print_certs)")
    print(f"cert: {args.cert} ({len(cert_bytes)} B)")
    for perm in DIGEST_PERMISSIONS:
        vals = lists[perm]
        print(f"  {perm}: {len(vals)} digest(s)")
        for d in vals[:5]:
            print(f"    {d}")
        if len(vals) > 5:
            print(f"    … +{len(vals) - 5} more")

    resources: list[tuple[str, str, Path]] = []
    if args.description:
        resources.append(("DESCRIPTION", "SAS.Digests.RHMIDescriptions", args.description))
    if args.imagedb:
        resources.append(("IMAGEDB", "SAS.Digests.ImageDatabases", args.imagedb))
    if args.textdb:
        resources.append(("TEXTDB", "SAS.Digests.TextDatabases", args.textdb))
    if args.widgetdb:
        resources.append(("WIDGETDB", "SAS.Digests.WidgetDatabases", args.widgetdb))

    if not resources:
        print("\nNo --description/--imagedb/--textdb given; cert inventory only.")
        return 0

    print("\nmembership (SHA-256 ∈ cert list):")
    for label, perm, path in resources:
        data = load_file(path)
        digest = sha256_hex(data)
        member = digest in lists.get(perm, [])
        print(f"  {label}: {path.name} ({len(data)} B)")
        print(f"    sha256: {digest}")
        print(f"    md5 (checkResource cache id): {md5_hex(data)}")
        print(f"    in {perm}: {'YES' if member else 'NO'}")
    return 0


if __name__ == "__main__":
    sys.exit(main())