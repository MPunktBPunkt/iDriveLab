# iDrive Basic 0.1.10 — 7T + iDriveSim (TCP-Etch-Tunnel)

**Datum:** 2026-12-17  
**Gerät:** OnePlus 7T (`HD1900`), WLAN-ADB `192.168.178.43:38547`  
**Sim:** `idrivesim-web` auf `.187`, `IDRIVESIM_TCP_ETCH_TUNNEL=1`, Listener `127.0.0.1:4004–4008`, SAS-Policy `off` (Lab-Accept)  
**App:** `lab.idrive.basic` **0.1.10 (11)**, `adb reverse tcp:4004–4008`  

## Ergebnis

| Kriterium | Status |
|-----------|--------|
| Tunnel `127.0.0.1:4004` | OK (`tunnel/port_open`) |
| SAS-Strategie `kit_merge_external_app_p7b` | OK |
| `_result_sas_login` | `outcome=accepted` |
| UI-Phase | `AUTHENTICATED` |
| `sas-app.p7b` / Merge | `6774B`, sha256-Prefix `b512116d…`, OEM `de.bmw.connected.mobile20.row` |

**Logcat (`ConnectionDiag`):** `CONNECTING` → `CONNECTED` → `login/accepted` → `state/AUTHENTICATED` in ~2 s.

## Bedeutung für F20

Dieser Lauf beweist die **Basic-SAS-Kette + Diagnose-Log** gegen **iDriveSim Pfad B** (ohne echtes myBMW-Tunnel-Probing am Auto).  
**Nicht** belegt: `lab.idrive.basic` **AUTHENTICATED** am F20 — dort kann dieselbe P7B mit anderer Paket-ID an der HU scheitern; dafür **`Diagnose senden`** nach Repro im Auto.

## Wiederholung

```bash
export ADB_SERIAL=192.168.178.43:38547   # ggf. Port anpassen
./scripts/lab-basic-idrivesim-verify.sh
```

Voraussetzungen: `systemctl --user is-active idrivesim-web`, `~/idrive-lab/dist/iDriveBasic-debug.apk` ( `./gradlew :app-basic:publishBasicDist` ), myBMW **installiert** auf dem 7T (für `signChallenge`).