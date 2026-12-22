#!/usr/bin/env python3
"""Desk tool: map RHMI resource SHA-256 against SAS.Digests.* lists.

No network. Does not write secrets. A missing readable digest list is UNREADABLE,
not a negative membership result.

  python3 tools/rhmi-digest-matrix.py \\
    --cert ~/idrive-lab/dist/sas-app.p7b \\
    --description app-basic/src/main/assets/rhmi/rhmi_basic_minimal_description.xml

Exit codes: 0 MATCH or inventory only, 2 NO_MATCH, 3 UNREADABLE, 4 NOT_AVAILABLE.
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

MATCH = "MATCH"
NO_MATCH = "NO_MATCH"
UNREADABLE = "UNREADABLE"
NOT_AVAILABLE = "NOT_AVAILABLE"

EXIT = {MATCH: 0, NO_MATCH: 2, UNREADABLE: 3, NOT_AVAILABLE: 4}


def sha256_hex(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def md5_hex(data: bytes) -> str:
    return hashlib.md5(data).hexdigest()


def extract_digest_lists(p7b: bytes) -> dict[str, list[str] | None]:
    """Return digest lists. None means the permission was not reliably readable."""
    text = p7b.decode("latin-1", errors="ignore")
    found: dict[str, list[str] | None] = {perm: None for perm in DIGEST_PERMISSIONS}
    for perm in DIGEST_PERMISSIONS:
        pattern = re.compile(re.escape(perm) + r"([\da-fA-F,\s]{64,})")
        match = pattern.search(text)
        if not match:
            continue
        digests = [d.lower() for d in re.findall(r"[0-9a-fA-F]{64}", match.group(1))]
        if digests:
            found[perm] = digests
    return found


def membership(digest: str, digests: list[str] | None) -> str:
    if digests is None:
        return UNREADABLE
    return MATCH if digest.lower() in digests else NO_MATCH


def worst(statuses: list[str]) -> str:
    if not statuses:
        return UNREADABLE
    if UNREADABLE in statuses:
        return UNREADABLE
    if NO_MATCH in statuses:
        return NO_MATCH
    return MATCH


def load_file(path: Path) -> bytes | None:
    if not path.is_file():
        return None
    data = path.read_bytes()
    return data or None


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--cert", type=Path, required=True, help="APP PKCS#7 (.p7b)")
    parser.add_argument("--description", type=Path, help="DESCRIPTION XML bytes")
    parser.add_argument("--imagedb", type=Path, help="IMAGEDB zip")
    parser.add_argument("--textdb", type=Path, help="TEXTDB zip")
    parser.add_argument("--widgetdb", type=Path, help="WIDGETDB zip")
    args = parser.parse_args(argv)

    cert_bytes = load_file(args.cert)
    if cert_bytes is None:
        print(f"cert: {args.cert}")
        print(f"status: {NOT_AVAILABLE}")
        return EXIT[NOT_AVAILABLE]

    lists = extract_digest_lists(cert_bytes)
    print(f"cert: {args.cert} ({len(cert_bytes)} B)")
    readable = 0
    for perm in DIGEST_PERMISSIONS:
        vals = lists[perm]
        if vals is None:
            print(f"  {perm}: {UNREADABLE}")
            continue
        readable += 1
        print(f"  {perm}: {len(vals)} digest(s)")
        for digest in vals[:5]:
            print(f"    {digest}")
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
        status = MATCH if readable else UNREADABLE
        print(f"status: {status}")
        return EXIT[status]

    print("\nmembership (SHA-256 ∈ cert list):")
    statuses: list[str] = []
    for label, perm, path in resources:
        data = load_file(path)
        if data is None:
            print(f"  {label}: {path} {NOT_AVAILABLE}")
            statuses.append(NOT_AVAILABLE)
            continue
        digest = sha256_hex(data)
        status = membership(digest, lists.get(perm))
        statuses.append(status)
        print(f"  {label}: {path.name} ({len(data)} B)")
        print(f"    sha256: {digest}")
        print(f"    md5 (checkResource cache id): {md5_hex(data)}")
        print(f"    {perm}: {status}")

    if NOT_AVAILABLE in statuses:
        overall = NOT_AVAILABLE
    else:
        overall = worst(statuses)
    print(f"status: {overall}")
    return EXIT[overall]


if __name__ == "__main__":
    sys.exit(main())
