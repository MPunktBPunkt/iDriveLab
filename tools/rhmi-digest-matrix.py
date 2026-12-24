#!/usr/bin/env python3
"""Desk tool: map RHMI resource SHA-256 against SAS.Digests.* lists.

Parses PKCS#7 bundles (each X.509 leaf separately) and reads BMW SAS extension
OID 1.3.6.1.4.1.513.59.4.2 from APP leaves — not from APP_AUTH challenge certs.

No network. Does not write secrets. A missing readable digest list is UNREADABLE,
not a negative membership result.

  python3 tools/rhmi-digest-matrix.py \\
    --cert ~/idrive-lab/dist/b3-gateb-reference.p7b \\
    --description ~/projects/AAIdrive/app/src/main/assets/carapplications/spotify/rhmi/ui_description.xml \\
    --imagedb ~/projects/AAIdrive/app/src/main/assets/carapplications/spotify/rhmi/bmw/images.zip \\
    --textdb ~/projects/AAIdrive/app/src/main/assets/carapplications/spotify/rhmi/bmw/texts.zip

Exit codes: 0 MATCH or inventory only, 2 NO_MATCH, 3 UNREADABLE, 4 NOT_AVAILABLE.
"""

from __future__ import annotations

import argparse
import hashlib
import re
import shutil
import subprocess
import sys
import tempfile
from dataclasses import dataclass
from pathlib import Path

SAS_OID = "1.3.6.1.4.1.513.59.4.2"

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

_PEM_BLOCK = re.compile(
    rb"-----BEGIN CERTIFICATE-----.*?-----END CERTIFICATE-----",
    re.DOTALL,
)


def sha256_hex(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def md5_hex(data: bytes) -> str:
    return hashlib.md5(data).hexdigest()


def sas_blob_from_openssl_text(text: str) -> str:
    for line in text.splitlines():
        idx = line.find("SAS.CertificateType=")
        if idx >= 0:
            return line[idx:].strip()
    return ""


def parse_sas_extension_text(ext_printable: str) -> dict[str, str]:
    """Parse key=value pairs from openssl -text SAS extension blob."""
    cleaned = re.sub(r"^\.+", "", ext_printable.strip())
    props: dict[str, str] = {}
    for part in cleaned.split("&"):
        if "=" not in part:
            continue
        key, value = part.split("=", 1)
        props[key.strip()] = value.strip()
    return props


def digests_from_prop(props: dict[str, str], perm: str) -> list[str] | None:
    raw = props.get(perm)
    if raw is None:
        return None
    if raw == "0":
        return []
    digests = [d.lower() for d in re.findall(r"[0-9a-fA-F]{64}", raw)]
    return digests if digests else None


@dataclass
class CertInfo:
    subject: str
    serial: str
    cert_type: str | None
    rhmi: bool | None
    props: dict[str, str]
    lists: dict[str, list[str] | None]


def _openssl_x509_text(pem: bytes) -> str:
    with tempfile.NamedTemporaryFile(delete=False, suffix=".pem") as tmp:
        tmp.write(pem)
        path = tmp.name
    try:
        return subprocess.check_output(
            ["openssl", "x509", "-in", path, "-noout", "-text"],
            stderr=subprocess.STDOUT,
            text=True,
        )
    finally:
        Path(path).unlink(missing_ok=True)


def cert_info_from_pem(pem: bytes) -> CertInfo:
    text = _openssl_x509_text(pem)
    subject = ""
    serial = ""
    for line in text.splitlines():
        if line.strip().startswith("Subject:"):
            subject = line.split(":", 1)[1].strip()
        if line.strip().startswith("Serial Number:"):
            serial = line.split(":", 1)[1].strip().replace(":", "")
    ext_blob = sas_blob_from_openssl_text(text)
    props = parse_sas_extension_text(ext_blob) if ext_blob else {}
    lists = {perm: digests_from_prop(props, perm) for perm in DIGEST_PERMISSIONS}
    rhmi_raw = props.get("RHMI")
    rhmi = None if rhmi_raw is None else rhmi_raw.lower() == "true"
    return CertInfo(
        subject=subject,
        serial=serial,
        cert_type=props.get("SAS.CertificateType"),
        rhmi=rhmi,
        props=props,
        lists=lists,
    )


def certs_from_pkcs7_bytes(p7b: bytes) -> list[bytes]:
    if shutil.which("openssl") is None:
        return []
    with tempfile.NamedTemporaryFile(delete=False, suffix=".p7b") as tmp:
        tmp.write(p7b)
        path = tmp.name
    try:
        pem = subprocess.check_output(
            ["openssl", "pkcs7", "-in", path, "-print_certs"],
            stderr=subprocess.STDOUT,
        )
    except subprocess.CalledProcessError:
        return []
    finally:
        Path(path).unlink(missing_ok=True)
    return [block for block in _PEM_BLOCK.findall(pem)]


def readable_digest_count(lists: dict[str, list[str] | None]) -> int:
    return sum(1 for perm in DIGEST_PERMISSIONS if lists.get(perm) is not None)


def non_empty_digest_count(lists: dict[str, list[str] | None]) -> int:
    return sum(
        1
        for perm in DIGEST_PERMISSIONS
        if lists.get(perm) is not None and len(lists[perm] or []) > 0
    )


def select_app_leaf(certs: list[CertInfo]) -> CertInfo | None:
    """Pick the APP resource leaf (not APP_AUTH) that carries digest lists."""
    candidates = [c for c in certs if c.cert_type == "APP"]
    if not candidates:
        return None

    def score(c: CertInfo) -> tuple[int, int, int]:
        rhmi_score = 1 if c.rhmi else 0
        return (non_empty_digest_count(c.lists), rhmi_score, readable_digest_count(c.lists))

    return max(candidates, key=score)


def extract_digest_lists_legacy_ascii(p7b: bytes) -> dict[str, list[str] | None]:
    """Fallback for synthetic test fixtures (ASCII embedded digests)."""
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


@dataclass
class BundleSelection:
    lists: dict[str, list[str] | None]
    role: str
    subject: str
    serial: str
    cert_count: int
    app_auth_seen: bool


def extract_from_bundle(p7b: bytes) -> BundleSelection:
    pem_blocks = certs_from_pkcs7_bytes(p7b)
    if not pem_blocks:
        lists = extract_digest_lists_legacy_ascii(p7b)
        readable = readable_digest_count(lists)
        return BundleSelection(
            lists=lists,
            role="legacy-ascii" if readable else "unknown",
            subject="",
            serial="",
            cert_count=0,
            app_auth_seen=False,
        )

    infos = [cert_info_from_pem(block) for block in pem_blocks]
    app_auth_seen = any(c.cert_type == "APP_AUTH" for c in infos)
    leaf = select_app_leaf(infos)
    if leaf is None:
        return BundleSelection(
            lists={perm: None for perm in DIGEST_PERMISSIONS},
            role="no-app-leaf",
            subject="",
            serial="",
            cert_count=len(infos),
            app_auth_seen=app_auth_seen,
        )

    return BundleSelection(
        lists=leaf.lists,
        role="APP",
        subject=leaf.subject,
        serial=leaf.serial,
        cert_count=len(infos),
        app_auth_seen=app_auth_seen,
    )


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

    selection = extract_from_bundle(cert_bytes)
    lists = selection.lists
    print(f"cert: {args.cert} ({len(cert_bytes)} B)")
    if selection.cert_count:
        print(f"certificate_count: {selection.cert_count}")
        if selection.app_auth_seen:
            print("certificate_role: APP (digest source; APP_AUTH ignored for digests)")
        else:
            print(f"certificate_role: {selection.role}")
        if selection.subject:
            print(f"certificate_subject: {selection.subject}")
        if selection.serial:
            print(f"certificate_serial: {selection.serial}")
    else:
        print(f"certificate_role: {selection.role}")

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
        matched = status == MATCH
        print(f"  {label}: {path.name} ({len(data)} B)")
        print(f"    sha256: {digest}")
        print(f"    md5 (checkResource cache id): {md5_hex(data)}")
        print(f"    {perm}: {status}")
        if matched:
            print(f"    matched_resource: {label}")

    if NOT_AVAILABLE in statuses:
        overall = NOT_AVAILABLE
    else:
        overall = worst(statuses)
    print(f"status: {overall}")
    return EXIT[overall]


if __name__ == "__main__":
    sys.exit(main())