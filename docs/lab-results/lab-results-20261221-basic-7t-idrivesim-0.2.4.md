# iDrive Basic **0.2.4** — 7T + iDriveSim (TCP-Etch, USB-ADB)

**Datum:** 2026-12-21  
**Gerät:** OnePlus 7T (`HD1900`), **USB-ADB** `e095fdd8` (kein WLAN-ADB)  
**Sim:** `idrivesim-web` aktiv, `127.0.0.1:4004–4008`, `adb reverse`  
**APK:** `~/idrive-lab/dist/iDriveBasic-debug.apk` — **0.2.4 (46)**  
**Script:** `./scripts/lab-basic-idrivesim-verify.sh` (`ADB_SERIAL=e095fdd8`, `WAIT_SEC=50`)

## Ergebnis Pfad B (Tunnel + SAS + CDS)

| Kriterium | Status | Beleg |
|-----------|--------|--------|
| Host-Listener 4004–4008 | **PASS** | `ss -tln` vor Lauf |
| `adb reverse` | **PASS** | Script / `adb-tunnel-reverse` |
| APK-Install | **PASS** | Streamed Install Success |
| Tunnel `127.0.0.1:4004` | **PASS** | `tunnel/port_open` |
| SAS `kit_merge_external_app_p7b` | **PASS** | `sas/login_result accepted` |
| Phase **AUTHENTICATED** | **PASS** | `state/AUTHENTICATED` ~1 s nach CONNECTED |
| CDS Subscribe | **PASS** | `cds/subscribed {count=22}`, `cds/first_event` |

**Logcat (Auszug, nach Display-Wake — erster Lauf nur Install bei gesperrtem Display, ohne `ConnectionDiag`):**

```text
ConnectionDiag: state/CONNECTING {from=WAITING_MYBMW}
ConnectionDiag: tunnel/port_open {port=4004, host=127.0.0.1}
ConnectionDiag: state/CONNECTED {from=CONNECTING}
ConnectionDiag: sas/login_result {outcome=accepted}
ConnectionDiag: sas/oem_trace {line=... pkg=lab.idrive.basic ...}
ConnectionDiag: state/AUTHENTICATED {from=CONNECTED}
ConnectionDiag: cds/subscribed {count=22}
```

**UI-Automator:** Während des automatischen Laufs war das **Lockscreen/NotificationShade** im Vordergrund → kein zuverlässiger String-Match „Authentifiziert“ im Dump; **Logcat gilt als Source of Truth** (wie 2026-12-17).

## Tab „Menü“ / RHMI (0.2.4)

**Nicht automatisiert** in diesem Lauf (kein UIAutomator-Flow für Profil-Dropdown). Manuell nach gleicher Verbindung:

1. Tab **Menü** → Profil **Basic minimal (DESCRIPTION)**.
2. **Menüeintrag anmelden** → RHMI-Schrittekarte + **Kopieren** (Sim kann anders enden als F20).

F20-`checkResource`-Feld bleibt separat ([Vorlage](lab-results-TEMPLATE-basic-f20-0.2.3-checkresource.md)).

## Hinweis für Verify-Script

Bei **gesperrtem 7T** startet Basic, aber **Oplus-Freezer** / Keyguard kann FGS verzögern — vor dem Lauf entsperren oder `input keyevent WAKEUP` + Swipe (wie im Agent-Lauf).

## Wiederholung

```bash
export ADB_SERIAL=e095fdd8   # USB serial aus adb devices
cd iDriveLab
./gradlew :app-basic:publishBasicDist
./scripts/lab-basic-idrivesim-verify.sh
```

Vergleich: [lab-results-20261217-basic-7t-idrivesim-tunnel.md](lab-results-20261217-basic-7t-idrivesim-tunnel.md) (0.1.10, WLAN-ADB).