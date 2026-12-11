#!/usr/bin/env bash
# Extract Kit-style APP-only PKCS#7 from an AAIdrive or Connected/MyBMW APK.
# Output is public certificate material only (no private keys). Do not commit .p7b to git.
set -euo pipefail

usage() {
  cat <<'EOF'
Usage:
  extract-sas-app-p7b.sh <apk-file> [asset-path-inside-apk]

Examples:
  # List candidates:
  unzip -l my.apk 'assets/carapplications/*/*.p7b' 'assets/carapplications/*/*/*.p7b'

  # AAIdrive multimedia (BMW), matches IDriveConnectKit CarAppAssetResources layout:
  extract-sas-app-p7b.sh aaidrive.apk assets/carapplications/multimedia/rhmi/bmw/multimedia.p7b

  # Flat car app:
  extract-sas-app-p7b.sh connected.apk assets/carapplications/foo/foo.p7b

Writes PKCS#7 PEM to stdout or to OUT env (default: sas-app.p7b in cwd).
EOF
}

[[ $# -ge 1 ]] || { usage; exit 1; }
APK=$1
PATH_IN=${2:-}

if [[ -z "$PATH_IN" ]]; then
  echo "No asset path given. .p7b files in APK:" >&2
  unzip -l "$APK" 'assets/carapplications/*' 2>/dev/null | rg '\.p7b' || true
  exit 2
fi

OUT=${OUT:-sas-app.p7b}
TMP=$(mktemp)
trap 'rm -f "$TMP"' EXIT
unzip -p "$APK" "$PATH_IN" > "$TMP"
if ! rg -q 'BEGIN PKCS7' "$TMP"; then
  echo "Extracted file does not look like PKCS#7 PEM: $PATH_IN" >&2
  exit 3
fi
cp "$TMP" "$OUT"
echo "Wrote $OUT ($(wc -c <"$OUT") bytes) from $PATH_IN" >&2
openssl pkcs7 -inform PEM -in "$OUT" -print_certs 2>/dev/null \
  | openssl x509 -noout -subject -dates 2>/dev/null \
  | sed 's/^/  /' >&2 || true