#!/usr/bin/env bash
# Build a parseable B3 Gate B wire PKCS#7 on the research host (for F20 discriminator test).
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
OUT_P7B=${OUT_P7B:-$HOME/idrive-lab/dist/b3-gateb-reference.p7b}
OUT_GOLDEN=${OUT_GOLDEN:-$HOME/idrive-lab/dist/sas-bundle-golden.p7b}
EXPECTED_SHA_PREFIX=${EXPECTED_SHA_PREFIX:-84ed0a045208bc7a}

B3_FORENSIC_DIRS=(
  "$HOME/projects/bt-analyzer/docs/evidence/FIELD_B3_GATEB_20261121T112446Z/forensic"
  "$HOME/projects/technology-audit/audits/bmw-sas-auth-field-crypto-2026-11-21/forensic"
)
B3_CAPTURE_BIN="$HOME/idrivesim-captures/d4918fa5061e425d8f165e9a1d34c356/raw/91c0033be72d4306ac39602b861b27e0.phone-to-hu.bin"

usage() {
  cat <<EOF
Usage: prepare-b3-golden-bundle.sh

Writes:
  $OUT_P7B      (reference / verify scripts)
  $OUT_GOLDEN   (copy for deploy-sas-bundle.sh)

Order: forensic SAS_CERTIFICATE.* → extract raw-bin (validated blocks) → fail with hints.

Expected SHA-256 prefix (PEM bytes): $EXPECTED_SHA_PREFIX
EOF
}

verify_p7b() {
  local f=$1
  openssl pkcs7 -in "$f" -print_certs -noout >/dev/null 2>&1
}

sha_prefix() {
  sha256sum "$1" | awk '{print substr($1,1,16)}'
}

mkdir -p "$(dirname "$OUT_P7B")"

try_forensic() {
  local dir cand
  for dir in "${B3_FORENSIC_DIRS[@]}"; do
    for cand in "$dir/SAS_CERTIFICATE.p7b" "$dir/SAS_CERTIFICATE.der"; do
      [[ -f "$cand" ]] || continue
      echo "Using forensic: $cand" >&2
      if [[ "$cand" == *.der ]]; then
        OUT="$OUT_P7B" "$REPO_ROOT/scripts/extract-sas-wire-reference.sh" "forensic=$cand"
      else
        cp "$cand" "$OUT_P7B"
      fi
      if verify_p7b "$OUT_P7B"; then
        cp "$OUT_P7B" "$OUT_GOLDEN"
        echo "OK sha=$(sha_prefix "$OUT_P7B") bytes=$(wc -c <"$OUT_P7B")" >&2
        return 0
      fi
    done
  done
  return 1
}

try_capture() {
  [[ -f "$B3_CAPTURE_BIN" ]] || return 1
  echo "Trying capture extract: $B3_CAPTURE_BIN" >&2
  OUT="$OUT_P7B" "$REPO_ROOT/scripts/extract-sas-wire-reference.sh" "raw-bin=$B3_CAPTURE_BIN" || true
  if [[ -f "$OUT_P7B" ]] && verify_p7b "$OUT_P7B"; then
    cp "$OUT_P7B" "$OUT_GOLDEN"
    echo "OK sha=$(sha_prefix "$OUT_P7B") bytes=$(wc -c <"$OUT_P7B")" >&2
    local got
    got=$(sha_prefix "$OUT_P7B")
    if [[ "$got" != "$EXPECTED_SHA_PREFIX" ]]; then
      echo "WARN: SHA prefix $got != expected $EXPECTED_SHA_PREFIX (still parseable)." >&2
    fi
    return 0
  fi
  return 1
}

[[ "${1:-}" == "-h" || "${1:-}" == "--help" ]] && { usage; exit 0; }

if try_forensic || try_capture; then
  echo "Golden bundle ready: $OUT_GOLDEN" >&2
  exit 0
fi

echo "Could not build parseable B3 PKCS#7 on this host." >&2
echo "Sync evidence FIELD_B3_GATEB forensic/ (SAS_CERTIFICATE.p7b or .der) to:" >&2
printf '  %s\n' "${B3_FORENSIC_DIRS[@]}" >&2
echo "Or fix capture extract: $REPO_ROOT/scripts/extract-sas-wire-reference.sh raw-bin=…" >&2
usage >&2
exit 1