#!/usr/bin/env bash
# Compare two wire PKCS#7 blobs (PEM or DER-ish) — offline parity check vs B3 reference.
set -euo pipefail

REF=${1:-}
CAND=${2:-}

if [[ -z "$REF" || -z "$CAND" ]]; then
  echo "Usage: compare-sas-cert.sh <reference.p7b> <candidate.p7b|hex-file>" >&2
  exit 1
fi

python3 - "$REF" "$CAND" <<'PY'
import hashlib, sys
from pathlib import Path

ref = Path(sys.argv[1]).read_bytes()
cand_path = Path(sys.argv[2])
raw = cand_path.read_bytes()
if cand_path.suffix == ".hex" or all(c in b"0123456789abcdefABCDEF\n\r\t " for c in raw[:200]):
    cand = bytes.fromhex("".join(raw.decode("ascii", errors="ignore").split()))
else:
    cand = raw

def sha(b: bytes) -> str:
    return hashlib.sha256(b).hexdigest()

identical = ref == cand
print(f"reference_bytes={len(ref)} sha256_prefix={sha(ref)[:16]}")
print(f"candidate_bytes={len(cand)} sha256_prefix={sha(cand)[:16]}")
print(f"byte_identical={identical}")
if not identical and ref.find(b"BEGIN PKCS7") >= 0 and cand.find(b"BEGIN PKCS7") >= 0:
    print("note=Both look like PEM; difference is expected until Kit-merge matches B3.")
sys.exit(0 if identical else 2)
PY