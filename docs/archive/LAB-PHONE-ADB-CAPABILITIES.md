# Lab-Handy: ADB-Fähigkeiten (OnePlus 7T) — iDriveLab-Bezug

Stand **2026-12-14**. Beschreibet, was **Cursor / ADB auf dem Research-Host** mit dem dedizierten Lab-Telefon kann — für **Deployment, Sessions und Bluetooth-Vorbereitung** der iDriveLab-App.

**Kanonische Quelle:**  
`/home/martin/projects/mobile/android-lab/CAPABILITIES.md`

**Lab Agent:** [`../../mobile/android-lab/AGENT-APK.md`](../../mobile/android-lab/AGENT-APK.md) — **in iDriveLab genutzt** (Tab Verbindung → Karte „Lab Agent“, `LabAgentClient`). Backlog: [`../LAB-AGENT.md`](../../LAB-AGENT.md). **iDriveSim:** [`idrivesim/docs/LAB-AGENT-PHONE.md`](../../idrivesim/docs/LAB-AGENT-PHONE.md)

**Gleiche Beschreibung (iDriveSim-Kontext):**  
`/home/martin/projects/idrivesim/docs/LAB-PHONE-ADB-CAPABILITIES.md`

**Verwandt:** [LAB-STACK-CAPABILITIES.md](LAB-STACK-CAPABILITIES.md) · [LAB-B3-SAS-VERIFICATION.md](LAB-B3-SAS-VERIFICATION.md) · [STAND-20261213-LAB.md](STAND-20261213-LAB.md) · [../INFRA-SSH-BRIDGE.md](../../INFRA-SSH-BRIDGE.md) · iDriveSim [LAB-REAL-BT-ONEPLUS.md](../idrivesim/docs/LAB-REAL-BT-ONEPLUS.md) · [IDRIVELAB-SESSION-INBOX.md](../idrivesim/docs/IDRIVELAB-SESSION-INBOX.md)

Legende: **TESTED** · **FACT** · **BLOCKED** · **UNKNOWN**

---

## Warum iDriveLab das braucht

| iDriveLab-Thema | Nutzen ADB am Handy |
|-----------------|---------------------|
| **RFCOMM / Verbindung** | App installieren/updaten; Logcat während Connect/BCL; Screenshots der Verbindungs-UI |
| **Session-Inbox** | APK + Artefakte per `push`/`pull`; parallel SFTP `martin@192.168.178.187` (siehe Inbox-Doku) |
| **Gekoppelte HU `BMW 38304`** | Lab Agent oder `adb-bt-bmw-pair.sh` + Host-Pair-Agent; Details in Mobile [`AGENT-APK.md`](../../mobile/android-lab/AGENT-APK.md) |
| **myBMW-Tunnel** | Optional Desk-Tests mit `adb reverse` (iDriveSim CONNECTED-LOCALHOST-TUNNEL) |
| Lab-Metriken | CPU/RAM/Speicher/Akku während langer Sessions |

Die **App** macht Bluetooth-Socket selbst (`RFCOMM` Kanal 6 / SPP). **ADB ersetzt das nicht** — es automatisert Drumherum; langfristig sollen ausgewählte Agent-Funktionen **in iDriveLab** landen ([`../LAB-AGENT.md`](../LAB-AGENT.md)).

---

## Umgebung & Gerät

Siehe kanonische [`CAPABILITIES.md`](../../mobile/android-lab/CAPABILITIES.md) §1–2: CT **`.187`**, BlueZ **`.108`**, OnePlus 7T **`48:01:C5:6A:4A:1C`**, WLAN-ADB Port (z. B. **`40777`**).

---

## Bluetooth (Kurz)

| Fähigkeit | Status | Anmerkung |
|-----------|--------|-----------|
| BT ein/aus, dumpsys | TESTED | `svc bluetooth enable` |
| Lab Agent HTTP (`/api/bt/*`) | TESTED (`/api/health`) | `adb-agent-install.sh`, `adb-agent-forward.sh` |
| BMW-Kopplung vollautomatisch | teilweise | Accessibility einmal aktivieren; BT-Runtime-Berechtigung |
| RFCOMM / Sim | App | iDriveLab + Host-Brücke, nicht ADB |

---

## Typische Workflows

### Lab Agent + BMW

```bash
/home/martin/projects/mobile/android-lab/scripts/adb-wlan-connect.sh
/home/martin/projects/mobile/android-lab/scripts/adb-agent-install.sh
/home/martin/projects/mobile/android-lab/scripts/adb-agent-forward.sh
curl -s http://127.0.0.1:18765/api/health
```

### iDriveLab installieren (Entwurf)

```bash
DEV=192.168.178.43:40777
adb connect "$DEV"
adb -s "$DEV" install -r /home/martin/projects/idrivelab/app/build/outputs/apk/debug/app-debug.apk
adb -s "$DEV" shell am start -n lab.idrive.console/.MainActivity
```

### BT vor HU-Test

```bash
LAB_DEVICE_PIN='(gesetzt)' /home/martin/projects/mobile/android-lab/scripts/adb-bt-bmw-pair.sh
```

---

## Lab-Zugang & Pflege

Entsperr-PIN nur über Umgebungsvariable **`LAB_DEVICE_PIN`** — kein Vorgabewert im Repo; siehe Mobile `CAPABILITIES.md` §7.

Neue **TESTED**-Fähigkeiten zuerst in `mobile/android-lab/CAPABILITIES.md`; dieses Dokument verlinkt und ergänzt **iDriveLab-Kontext**.