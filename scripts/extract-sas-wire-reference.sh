#!/usr/bin/env bash
# Extract PKCS#7 PEM from session, B3 capture bin, or forensic DER/P7B (OpenSSL-parseable output).
set -euo pipefail

usage() {
  cat <<'EOF'
extract-sas-wire-reference.sh <source>

Sources:
  inbox-session=<path-to-session-dir>     events.jsonl sas_certificate rawHex
  raw-bin=<path-to.phone-to-hu.bin>       scan PEM blocks; keep first OpenSSL-valid PKCS#7
  forensic=<path-to.SAS_CERTIFICATE.der|.p7b>
  copy-p7b=<path>                         normalize PEM wrapping

OUT env: output path (default: ~/idrive-lab/dist/b3-gateb-reference.p7b)
EOF
}

SRC=${1:-}
OUT=${OUT:-$HOME/idrive-lab/dist/b3-gateb-reference.p7b}

if [[ -z "$SRC" ]]; then
  usage
  exit 1
fi

mkdir -p "$(dirname "$OUT")"

python3 - "$SRC" "$OUT" <<'PY'
import base64
import hashlib
import json
import re
import subprocess
import sys
from pathlib import Path

src, out = sys.argv[1], Path(sys.argv[2])


def normalize_pem(pem: bytes) -> bytes:
    text = pem.decode("utf-8", errors="replace").strip()
    if not text.startswith("-----BEGIN PKCS7-----"):
        if text.startswith("BEGIN PKCS7"):
            text = "-----" + text
        else:
            text = "-----BEGIN PKCS7-----\n" + text
    if "-----END PKCS7-----" not in text:
        if text.rstrip().endswith("-----END PKCS7"):
            text = text.rstrip() + "-----"
        elif text.endswith("END PKCS7-----"):
            text = "-----" + text if not text.startswith("-----") else text
    if not text.endswith("\n"):
        text += "\n"
    return text.encode("utf-8")


def openssl_pkcs7_ok(pem: bytes) -> bool:
    try:
        p = subprocess.run(
            ["openssl", "pkcs7", "-inform", "PEM", "-noout"],
            input=pem,
            capture_output=True,
            check=False,
        )
        return p.returncode == 0
    except FileNotFoundError:
        return len(pem) > 64


def write_pem(pem: bytes) -> None:
    pem = normalize_pem(pem)
    out.write_bytes(pem)
    print(f"Wrote {len(pem)} bytes PKCS#7 PEM -> {out}")
    print(f"sha256_prefix={hashlib.sha256(pem).hexdigest()[:16]}")


def der_to_pem(der: bytes) -> bytes:
    body = base64.encodebytes(der).decode("ascii")
    return f"-----BEGIN PKCS7-----\n{body}-----END PKCS7-----\n".encode()


def pem_from_der_file(path: Path) -> bytes:
    raw = path.read_bytes()
    if raw.startswith(b"-----BEGIN"):
        return normalize_pem(raw)
    return der_to_pem(raw)


def extract_pkcs7_blocks(raw: bytes) -> list[bytes]:
    """All PEM blocks; each block stops at first non-base64 line (avoids BCL binary bleed)."""
    text = raw.decode("latin-1", errors="replace")
    blocks: list[bytes] = []
    pos = 0
    while True:
        start = text.find("BEGIN PKCS7", pos)
        if start < 0:
            break
        end_mark = text.find("END PKCS7", start)
        if end_mark < 0:
            break
        region = text[start:end_mark]
        lines: list[str] = []
        for line in region.splitlines():
            line = line.strip()
            if line.startswith("BEGIN"):
                continue
            if re.fullmatch(r"[A-Za-z0-9+/=]+", line):
                lines.append(line)
            elif lines:
                break
        if lines:
            body = "\n".join(lines)
            blocks.append(f"-----BEGIN PKCS7-----\n{body}\n-----END PKCS7-----\n".encode())
        pos = end_mark + 9
    return blocks


def extract_pkcs7_pem(raw: bytes) -> bytes:
    blocks = extract_pkcs7_blocks(raw)
    for block in sorted(blocks, key=len, reverse=True):
        norm = normalize_pem(block)
        if openssl_pkcs7_ok(norm):
            return norm
    if blocks:
        return normalize_pem(max(blocks, key=len))
    raise SystemExit("No BEGIN PKCS7 in frame")


if src.startswith("forensic="):
    path = Path(src.split("=", 1)[1])
    if not path.is_file():
        sys.exit(f"Missing forensic file: {path}")
    write_pem(pem_from_der_file(path))
    sys.exit(0)

if src.startswith("copy-p7b="):
    path = Path(src.split("=", 1)[1])
    write_pem(path.read_bytes())
    sys.exit(0)

if src.startswith("inbox-session="):
    session = Path(src.split("=", 1)[1])
    events = session / "events.jsonl"
    for line in events.read_text().splitlines():
        o = json.loads(line)
        if o.get("name") == "sas_certificate" and o.get("direction") == "PHONE_TO_HU":
            raw = bytes.fromhex(o["rawHex"])
            write_pem(extract_pkcs7_pem(raw))
            sys.exit(0)
    sys.exit("No sas_certificate in events.jsonl")

if src.startswith("raw-bin="):
    data = Path(src.split("=", 1)[1]).read_bytes()
    write_pem(extract_pkcs7_pem(data))
    sys.exit(0)

sys.exit(f"Unknown source: {src}")
PY