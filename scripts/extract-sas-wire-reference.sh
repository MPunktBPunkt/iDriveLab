#!/usr/bin/env bash
# Extract first PKCS#7 PEM from an iDriveLab session or iDriveSim/B3 raw phone-to-hu bin.
set -euo pipefail

usage() {
  cat <<'EOF'
extract-sas-wire-reference.sh <source>

Sources:
  inbox-session=<path-to-session-dir>     events.jsonl sas_certificate rawHex
  raw-bin=<path-to.phone-to-hu.bin>       first BEGIN PKCS7 … END PKCS7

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
import json, sys
from pathlib import Path

src, out = sys.argv[1], Path(sys.argv[2])

def normalize_pem(peem: bytes) -> bytes:
    text = peem.decode("utf-8", errors="replace").strip()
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

def write_pem(pem: bytes) -> None:
    pem = normalize_pem(pem)
    out.write_bytes(pem)
    print(f"Wrote {len(pem)} bytes PKCS#7 PEM -> {out}")
    import hashlib
    print(f"sha256_prefix={hashlib.sha256(pem).hexdigest()[:16]}")

def extract_pkcs7_pem(raw: bytes) -> bytes:
    import re
    text = raw.decode("latin-1", errors="replace")
    start = text.find("BEGIN PKCS7")
    if start < 0:
        sys.exit("No BEGIN PKCS7 in frame")
    end = text.find("END PKCS7", start)
    if end < 0:
        sys.exit("No END PKCS7 in frame")
    chunk = text[start:end]
    lines = []
    for line in chunk.splitlines():
        line = line.strip()
        if line.startswith("BEGIN") or not line:
            continue
        if re.fullmatch(r"[A-Za-z0-9+/=]+", line):
            lines.append(line)
    body = "\n".join(lines)
    return f"-----BEGIN PKCS7-----\n{body}\n-----END PKCS7-----\n".encode()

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