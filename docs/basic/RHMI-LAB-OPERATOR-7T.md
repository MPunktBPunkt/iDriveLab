# RHMI LAB Operator — 7T Desk Automation

Normativ: [DEVELOPER-RHMI-DEBUG-CHANNEL.md](DEVELOPER-RHMI-DEBUG-CHANNEL.md) § LAB Operator · APK **0.3.4+**.

## Voraussetzungen

- **OnePlus 7T** per WLAN-ADB (`adb-lab-connect.sh`, `ADB_SERIAL` in `mobile/android-lab/logs/adb-lab.env`)
- **iDrive Basic** Debug-APK mit **LAB**-Tab (Drawer vor **Einstellungen**)
- Lab-SSH-Passwort in Basic **Einstellungen** (Host **192.168.178.187**) für Transport **SSH**
- `lab.mobile.agent` **gestoppt** (Port **18765**)

## Skripte

| Skript | Rolle |
|--------|--------|
| [`lab-basic-rhmi-debug-channel.sh`](../../scripts/lab-basic-rhmi-debug-channel.sh) | UI: **RPC+SSH**, Kanal öffnen, Token → `~/idrive-lab/tmp/basic-debug-token.txt` |
| [`lab-basic-open-lab-tab.sh`](../../scripts/lab-basic-open-lab-tab.sh) | Drawer → **LAB** |
| [`lab-basic-lab-ui-tap.sh`](../../scripts/lab-basic-lab-ui-tap.sh) | Sichtbaren Button tippen (z. B. `ERLEDIGT`) |
| [`rhmi-lab-operator-harness.sh`](../../scripts/rhmi-lab-operator-harness.sh) | Host-only Akzeptanz (Mensch am Phone) |
| [`rhmi-lab-operator-harness-7t.sh`](../../scripts/rhmi-lab-operator-harness-7t.sh) | **Vollautomatisch:** Kanal + LAB + UIAutomator + eine TCP-Session |

Shared UI-Helfer: [`scripts/lib/basic-ui-adb.sh`](../../scripts/lib/basic-ui-adb.sh).

## Schnelllauf (Desk)

```bash
source ~/projects/mobile/android-lab/logs/adb-lab.env
export ADB_REVERSE_PORT=18765 RHMI_DEBUG_QUICK=1
~/projects/idrivelab/scripts/rhmi-lab-operator-harness-7t.sh
```

Erfolg: Zeile `HARNESS PASS`. Bei SSH-Warnung in Logcat kann **`adb reverse tcp:18765`** trotzdem reichen (Kanal lauscht auf Phone-Loopback).

## Manuell (Feld / halbautomatisch)

```bash
export RHMI_DEBUG_TOKEN="$(cat ~/idrive-lab/tmp/basic-debug-token.txt)"
./scripts/rhmi-lab-operator-harness.sh 127.0.0.1 "$RHMI_DEBUG_TOKEN"
```

Python: `tools/rhmi_lab/operator.py`, `tools/rhmi_lab/harness_7t.py`.