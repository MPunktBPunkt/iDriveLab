# Lab-Ergebnis 2026-12-14 — iDriveLab 0.3.36 Link-Preflight (7T)

**Auslöser:** A/B-Sim-Befunde [lab-results-20261214-ab-sim-7t.md](lab-results-20261214-ab-sim-7t.md) — leere Gekoppelt-Liste ohne Runtime-BT, myBMW belegt RFCOMM ch6, App-Wechsel während Connect.

**Version:** **0.3.36** (`versionCode` 39)

## Umgesetzte Maßnahmen

| Maßnahme | Zweck |
|----------|--------|
| **BT-Runtime beim Tab Verbindung** | System-Dialog für CONNECT/SCAN beim Öffnen; Karte „Bluetooth-Berechtigung“ wenn verweigert |
| **`LabRfcommPreflight`** | Erkennung laufender **myBMW** / **AAIdrive labdbg**; SPP-Konflikt-Hinweis |
| **Preflight-Zeile + Button** | Agent **RFCOMM ch6**-Probe, iDriveSim-Bridge-Hinweis; Refresh **Preflight** |
| **Connect** | Foreground-Service **vor** RFCOMM-Timeout; Probe + Konflikt-Notice vor `connect()` |
| **Display** | `FLAG_KEEP_SCREEN_ON` während CONNECTING/CONNECTED |
| **`deploy-sas-bundle.sh`** | `ADB_SERIAL`, atomisches `mkdir`+`cp`+`wire-one-shot.flag` in einem `run-as` |

## Automatisierte Tests (Host)

| Lauf | Ergebnis |
|------|----------|
| `./gradlew :protocol:test :session:test :capture:test` | **PASS** |
| `LabRfcommPreflightTest` (3 Tests) | mit APK-Build in CI `:app:testDebugUnitTest` |

**Hinweis:** Auf dem Research-Host fehlt lokal `sdk.dir` — Debug-APK-Build über **GitHub Actions** `workflow_dispatch` → Artefakt `iDriveLab-debug`.

## Geräte-Smoke (nach APK-Install)

Operator-Checkliste nach Deploy:

1. `adb install -r iDriveLab-debug.apk` (signaturgleich debug)
2. App starten → Tab **Verbindung** → BT-Dialog sollte erscheinen
3. **Preflight** zeigt RFCOMM-Probe (nach myBMW-Stop: OK)
4. **Gekoppelt** listet **BMW 38304**
5. `./scripts/lab-verify-b3-sas-stack.sh` mit `ONEPLUS_ADB_PORT`
6. `ADB_SERIAL=… ./scripts/deploy-sas-bundle.sh` → `wire-one-shot.flag` vorhanden

## Offen (bewusst nicht in 0.3.36)

- Vollständiger **Sim-Wire** `challenge_received` (Bridge + manueller Kanal-6-Connect)
- **AAIdrive**-Tunnel-Mitschnitt (Experiment A)
- Programmatisches Beenden fremder Apps (kein Privileg) — nur Hinweis