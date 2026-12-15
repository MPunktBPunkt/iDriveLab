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

## Geräte-Smoke (7T, 2026-12-14 ~12:18 CET)

| Check | Ergebnis |
|-------|----------|
| CI `Android` workflow_dispatch **49273082984** | APK gebaut, Artefakt `iDriveLab-debug` |
| Install **0.3.36** auf 7T | `uninstall` + install (neue Signatur vs. alte 0.3.35) |
| UI **Verbindung** | Preflight-Zeile sichtbar: `RFCOMM ch6 OK (79 ms) · iDriveSim CSR: Host-Bridge/A2DP…` |
| `BLUETOOTH_CONNECT` | **granted** (Dialog beim ersten Tab-Open) |
| `./scripts/lab-verify-b3-sas-stack.sh` | **OK** nach `force-stop` myBMW (RFCOMM ~80 ms) |
| `deploy-sas-bundle.sh` | `sas-bundle.p7b` + `wire-one-shot.flag` (Fix: `run-as touch`, kein `sh -c`) |

Operator-Checkliste für Wire:

1. myBMW/AAIdrive stoppen vor RFCOMM
2. **Verbindung** → **Preflight** grün → **Gekoppelt** / **Kanal 6** → **Anmelden**

## Offen (bewusst nicht in 0.3.36)

- Vollständiger **Sim-Wire** `challenge_received` (Bridge + manueller Kanal-6-Connect)
- **AAIdrive**-Tunnel-Mitschnitt (Experiment A)
- Programmatisches Beenden fremder Apps (kein Privileg) — nur Hinweis