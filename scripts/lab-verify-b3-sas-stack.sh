#!/usr/bin/env bash
# Verify B3-backed SAS lab stack: host material, Lab Agent, iDriveSim service, offline RSA.
# Full Sim wire (challenge_received) still requires iDriveLab UI: Verbindung → SPP → Anmelden.
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
IP="${ONEPLUS_IP:-192.168.178.43}"
PORT="${ONEPLUS_ADB_PORT:-38547}"
DEV="${ADB_SERIAL:-${IP}:${PORT}}"
AGENT_PORT="${LAB_AGENT_PORT:-18765}"
B3_CHALLENGE_HEX="${B3_CHALLENGE_HEX:-0d92ddbdf2dca3b3bdfd1ba935c91af6}"

log() { echo "[lab-verify-b3] $*" >&2; }
fail() { log "FAIL: $*"; exit 1; }

adb connect "${IP}:${PORT}" >/dev/null 2>&1 || true
[[ "$(adb -s "$DEV" get-state 2>/dev/null)" == "device" ]] || fail "ADB nicht bereit ($DEV)"

log "B3 Golden-Bundle auf Host"
"$REPO_ROOT/scripts/prepare-b3-golden-bundle.sh" >/dev/null

log "Pakete auf dem Handy"
adb -s "$DEV" shell pm list packages | grep -qE '^package:lab\.idrive\.console$' || fail "iDriveLab fehlt"
adb -s "$DEV" shell pm list packages | grep -qE '^package:lab\.mobile\.agent$' || fail "Lab Agent fehlt"
adb -s "$DEV" shell pm list packages | grep -qE '^package:de\.bmw\.connected\.mobile20\.' || fail "myBMW/Connected fehlt"

adb -s "$DEV" forward "tcp:${AGENT_PORT}" "tcp:${AGENT_PORT}" >/dev/null 2>&1 || true
health="$(curl -sf "http://127.0.0.1:${AGENT_PORT}/api/health" 2>/dev/null || true)"
[[ -n "$health" ]] || fail "Lab Agent /api/health — Dienst starten (adb-agent-install.sh)"
echo "$health" | grep -q '"ok":true' || fail "Lab Agent health nicht ok"

rfcomm="$(curl -sf -X POST "http://127.0.0.1:${AGENT_PORT}/api/bt/rfcomm-probe" \
  -H 'Content-Type: application/json' \
  -d '{"address":"00:1A:7D:DA:71:02","channel":6,"timeoutMs":8000}' 2>/dev/null || true)"
echo "$rfcomm" | grep -q '"ok":true' || fail "RFCOMM ch6 zum CSR — Handy↔BMW 38304 prüfen"

if systemctl --user is-active idrivesim-web >/dev/null 2>&1; then
  log "iDriveSim-Web: active (user)"
elif systemctl is-active idrivesim-web >/dev/null 2>&1; then
  log "iDriveSim-Web: active (system)"
else
  fail "idrivesim-web nicht active"
fi

curl -sf "http://127.0.0.1:38304/api/state" >/dev/null || fail "iDriveSim :38304 nicht erreichbar"

log "Leaf-Inventar B3-Referenz"
python3 "$REPO_ROOT/scripts/inventory-sas-leaves.py" \
  "$HOME/idrive-lab/dist/b3-gateb-reference.p7b" \
  --json "${TMPDIR:-/tmp}/b3-inv-lab-verify.json" >/dev/null

log "Offline RSA (B3 APP_AUTH, B3-Referenz-Challenge)"
sig_file="${TMPDIR:-/tmp}/b3-desk-sig.hex"
if [[ ! -s "$sig_file" ]]; then
  python3 - <<'PY'
import re
from pathlib import Path
hexsig = None
for p in sorted(Path.home().joinpath("idrive-lab/inbox").glob("session-*/events.jsonl"), reverse=True):
    txt = p.read_text(errors="ignore")
    if "responseHex" not in txt:
        continue
    m = re.search(r'"responseHex":"([0-9a-fA-F]+)"', txt)
    if m and len(m.group(1)) >= 1024:
        hexsig = m.group(1).lower()
        break
out = Path("/tmp/b3-desk-sig.hex")
if hexsig:
    out.write_text(hexsig)
PY
fi
[[ -s "$sig_file" ]] || log "WARN: Keine responseHex in inbox — nach Desk-Test erneut ausführen"
if [[ -s "$sig_file" ]]; then
  python3 "$REPO_ROOT/scripts/verify-sas-sign-response.py" \
    --challenge "$B3_CHALLENGE_HEX" \
    --p7b "$HOME/idrive-lab/dist/b3-gateb-reference.p7b" \
    --signature "$sig_file" || fail "RSA verify"
fi

log "OK — Stack bereit. Sim-Wire: iDriveLab → Verbindung → RFCOMM → Kanal 6/SPP → Anmelden (sas-bundle.p7b)."
log "Desk-Wire: Kontext → SAS testen (lokal). Doku: docs/archive/LAB-B3-SAS-VERIFICATION.md"