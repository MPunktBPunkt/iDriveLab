# iDrive Basic — F20 AUTHENTICATED (myBMW-Tunnel)

**Datum:** 2026-12-17 (Fahrt, Diagnose-Upload ~17:18–17:22 Lokalzeit)  
**Gerät:** OnePlus **CPH2581** (7T), Android SDK **36**  
**App:** `lab.idrive.basic` **0.1.10 (11)**  
**OEM:** `de.bmw.connected.mobile20.row` sichtbar, Login-Client gebunden  

## Ergebnis

| Kriterium | Nachweis |
|-----------|----------|
| Tunnel | `127.0.0.1` Port **4007** (`tunnel/port_open` in Diagnose) |
| SAS | `kit_merge_external_app_p7b`, **6774 B**, SHA256-Prefix **`b512116d5a65f0fc`** (gleiches Material wie iDriveLab-F20) |
| `login_result` | **`accepted`** |
| Paket in OEM-Trace | **`pkg=lab.idrive.basic`**, `appName=a4a_app_BMWTouchCommand_Connection_00.00.10`, Signatur **512 B** |
| UI-Phase | **`AUTHENTICATED`** (grüner Zustand, Tacho/CDS laut Operator) |

**Inbox (Research-Host):**

- `~/idrive-lab/inbox/basic-status/status-20261217-161849Z.json`
- `~/idrive-lab/inbox/basic-status/status-20261217-162252Z.json`

Schema: `idrive-basic-connection-status` v1, erzeugt über Basic **Einstellungen → Diagnose senden** (Debug-SFTP).

## Hinweis Diagnose-JSON

Beim Upload steht `connection.telemetryLive: false` und es gibt **keine** `cds/*`-Events im Ringpuffer — der Export erfasst primär Verbindungs-/SAS-Phasen. Live-Tachowerte am Display sind damit **nicht widerlegt**; für CDS-Nachweis in Dateiform wären künftig `cds/first_event`-Zeilen im Diag-Log oder ein Lab-Style Session-Export nötig.

## Bezug Sim / Folgefahrt

Desk-Nachweis am selben Tag (iDriveSim, `adb reverse`): [lab-results-20261217-basic-7t-idrivesim-tunnel.md](lab-results-20261217-basic-7t-idrivesim-tunnel.md).

**18.12.2026:** **0.1.16**, `telemetryLive: true`, CDS `first_event` `engine.RPMSpeed` — siehe [lab-results-20261218-f20-basic-idrivelab-dual-upload.md](lab-results-20261218-f20-basic-idrivelab-dual-upload.md).

## Bedeutung

**Erster Feldnachweis:** die HU akzeptiert SAS für **`lab.idrive.basic`** mit Kit-Merge-**sas-app.p7b** und myBMW-`signChallenge` — nicht nur für `lab.idrive.console`.