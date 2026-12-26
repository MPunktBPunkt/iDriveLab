# Lab: iDrive Basic 0.3.2 · 7T · iDriveSim (26.12.2026)

**APK:** `~/idrive-lab/dist/iDriveBasic-debug.apk` · **0.3.2 (78)**  
**Gerät:** OnePlus 7T · WLAN ADB `192.168.178.43:40491`  
**Sim:** `idrivesim-web` (TCP-Etch **4004–4008**, Preview `http://192.168.178.187:38304`)

## Ausgangslage (0.3.1)

| Symptom | Ursache (behoben in 0.3.2 / Sim) |
|---------|----------------------------------|
| `rhmi_diagnose` **timeout** | `AmMenuClient` rief `executeDebug` ohne `ProducerScope`-Receiver auf → Debug-Queue oft unbedient; zusätzlich `lab_menu_register` ohne Warten auf **READY** |
| `fullscreen_send` **rhmi_not_ready** / Timeout | Wie oben; M1-RPC kam vor fertiger RHMI-Installation |
| `lab_menu_register` `ok` aber `rhmi/failed` | RPC antwortete sofort; Wire lief asynchron weiter |
| Sim `setDataCount=0` trotz Wire | Kein `rhmi_setData` bis M1; Projektion ignorierte Live-JPEG-Metadaten in Dedup-Tuple |
| UI-Skript Dropdown | Compose — Profil schon gewählt → falscher Tap; Skript angepasst |

## Fixes iDrive Basic **0.3.2** (`versionCode` 78)

| Bereich | Änderung |
|---------|----------|
| `AmMenuClient` | `port.run { this@registerAndMonitor.executeDebug(op) }` |
| `RhmiDebugLabHostImpl.menuRegister` | Wartet bis **RHMI READY** / FAILED (`awaitMenuRhmiOutcome`, max. 90 s); `data`: `menuPhase`, `rhmiPhase`, `rhmiHandle` |
| E22 am Sim | Automatisch `nextFieldRun()` wenn kein Ticket und `launch≠F20` |
| `lab_rhmi_diagnose` | Neuer Lab-RPC — Menü-State ohne `RhmiDebugPort` |
| `rhmi-debug-cmd.sh` | Eindeutige `id` (`date +%s%N`); `RHMI_DEBUG_READ_TIMEOUT` default **60** |

## Fixes **iDriveSim** (`PhoneMenuProjection`)

- Dedup-Version enthält **`ImageDataSeen`**, **`LastLiveFrame`** (Modell + Bytes) → API `/api/state` aktualisiert nach M1-JPEG.
- `PhoneMediaSession`: optionale Felder **`liveMirrorModelId`**, **`liveMirrorBytes`** (JSON camelCase in State-API).

Deploy: `dotnet build` + `systemctl --user restart idrivesim-web` auf dem Forschungshost.

## Verifikation (26.12.2026 ~23:56 UTC)

### Pfad B

`scripts/lab-basic-idrivesim-verify.sh` → **AUTHENTICATED**, CDS **22**.

### Debug-RPC (Kanal RPC+SSH, Token aus Logcat)

| command | Ergebnis |
|---------|----------|
| `lab_profile_select profileId=id5-spotify-basic-rhmi` | `ok:true` |
| `lab_menu_register` | `ok:true`, `rhmiPhase=READY`, `rhmiHandle=12` |
| `lab_rhmi_diagnose` | `ok:true`, `rhmiPhase=READY` |
| `fullscreen_send profile=standard_512_288` | `ok:true`, `jpegBytes=12326`, `sendDurationMs=57` |
| `lab_logs_snapshot` | `imageJournalJson` → `setDataOk:true`, Modell **456** |

### Sim-API nach `fullscreen_send`

```
setDataCount=1  liveMirrorModelId=456  liveMirrorBytes=12326
```

### Artefakte

- Inbox-Notiz (vorheriger Lauf): `~/idrive-lab/inbox/basic-verify/lab-7t-031-idrivesim-20261226T2126Z.md`
- UI-RPC-Log: `~/idrive-lab/inbox/basic-verify/` (`basic-7t-rhmi-menu-*.log` bei Skript-Lauf)

## Bedienung Desk (Kurz)

```bash
source mobile/android-lab/logs/adb-lab.env   # oder adb-lab-connect.sh
./gradlew :app-basic:publishBasicDist
adb install -r ~/idrive-lab/dist/iDriveBasic-debug.apk
scripts/lab-basic-idrivesim-verify.sh
scripts/lab-basic-rhmi-debug-channel.sh
export RHMI_DEBUG_TOKEN='…'   # logcat RhmiDebugChannel
scripts/rhmi-debug-cmd.sh 127.0.0.1 "$RHMI_DEBUG_TOKEN" lab_menu_register
scripts/rhmi-debug-cmd.sh 127.0.0.1 "$RHMI_DEBUG_TOKEN" fullscreen_send profile=standard_512_288
```

Normativ: [DEVELOPER-RHMI-DEBUG-CHANNEL.md](../basic/DEVELOPER-RHMI-DEBUG-CHANNEL.md), [CURSOR-REMOTE-RHMI-LAB.md](../basic/CURSOR-REMOTE-RHMI-LAB.md).

## Noch F20

- **`id5-basic-lab`**: `reference_unavailable` am Sim (Policy) — nur F20 oder Referenzlauf.
- **HU-Sicht** Modell **456** am echten F20: weiterhin Feldmatrix M1 ([ID5-VOLLBILD-UI-SPEC.md](../basic/ID5-VOLLBILD-UI-SPEC.md)).