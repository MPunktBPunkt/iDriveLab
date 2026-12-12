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

def write_pem(pem: bytes) -> None:
    out.write_bytes(pem)
    print(f"Wrote {len(pem)} bytes PKCS#7 PEM -> {out}")
    import hashlib
    print(f"sha256_prefix={hashlib.sha256(pem).hexdigest()[:16]}")

if src.startswith("inbox-session="):
    session = Path(src.split("=", 1)[1])
    events = session / "events.jsonl"
    for line in events.read_text().splitlines():
        o = json.loads(line)
        if o.get("name") == "sas_certificate" and o.get("direction") == "PHONE_TO_HU":
            raw = bytes.fromhex(o["rawHex"])
            i = raw.find(b"BEGIN PKCS7")
            if i < 0:
                sys.exit("No PKCS#7 in first sas_certificate frame")
            j = raw.find(b"END PKCS7", i) + len(b"END PKCS7")
            write_pem(raw[i:j])
            sys.exit(0)
    sys.exit("No sas_certificate in events.jsonl")

if src.startswith("raw-bin="):
    data = Path(src.split("=", 1)[1]).read_bytes()
    i = data.find(b"BEGIN PKCS7")
    if i < 0:
        sys.exit("No BEGIN PKCS7 in bin")
    j = data.find(b"END PKCS7", i) + len(b"END PKCS7")
    write_pem(data[i:j])
    sys.exit(0)

sys.exit(f"Unknown source: {src}")
PY