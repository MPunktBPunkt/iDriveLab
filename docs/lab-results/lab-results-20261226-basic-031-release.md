# Lab: iDrive Basic 0.3.1 — Release-Notiz (26.12.2026)

**APK:** `~/idrive-lab/dist/iDriveBasic-debug.apk` · **versionName** `0.3.1` · **versionCode** `77`  
**Git:** `main` ab Commit `699ce20`  
**Gradle:** `./gradlew :app-basic:publishBasicDist` (research host, Lab-Keystore)  
**Dist-Build (26.12.2026):** APK **~19,6 MiB**, `iDriveBasic-debug.version.txt` = `0.3.1 (77)`; `basic-rhmi/` mitgesynct.

## Zusammenfassung

Die Linie **0.3.x** bündelt drei Schwerpunkte für **kurze Autosessions** und **Desk/Sim-Feldarbeit**:

| Bereich | Inhalt |
|---------|--------|
| **Vollbild (M1)** | Drawer-Tab „Vollbild“ (vorletzter Eintrag): aktivieren → Datei oder Testprofil → JPEG auf Modell **456**; Journal `Id5LabImageJournal` |
| **Dist / Update** | Dreistellige Version; **Einstellungen → Update holen** lädt `iDriveBasic-debug.apk` per SFTP (wie iDriveLab) |
| **Debugkanal + Cursor** | Lab-RPCs für Profil-Sync, Register, Logs, Fullscreen; `raw_etch_send` im Modus **RPC**; Playbook [CURSOR-REMOTE-RHMI-LAB.md](../basic/CURSOR-REMOTE-RHMI-LAB.md) |

## Installation (Lab-Phone)

1. **Erstinstall / Upgrade:** Einstellungen → SSH-Zugang + Passwort → **Update holen**  
   Oder iDriveLab → Host → **iDrive Basic holen**  
   Oder `http://192.168.178.187:8765/iDriveBasic-debug.apk` (wenn HTTP-Server auf `~/idrive-lab/dist/` läuft)
2. Signatur muss zur installierten App passen (`~/.idrivelab/debug.keystore` auf dem Forschungshost).
3. Nach Upgrade: optional **F20-Labor-Probe** / Menü-Profil prüfen (unverändert zu 0.2.x).

## Vollbild-Tab (Feldmessung M1)

**Doku:** [ID5-VOLLBILD-UI-SPEC.md](../basic/ID5-VOLLBILD-UI-SPEC.md), [ID5-VOLLBILD-TAB-SPEC.md](../basic/ID5-VOLLBILD-TAB-SPEC.md)

**Voraussetzung:** Menü-Tab → **RHMI READY** (T1 / Profil z. B. `id5-basic-lab`, `launch=F20`).

| UI-Schritt | Wire-Effekt |
|------------|-------------|
| Vollbild aktivieren | nur UI |
| Testprofil **512×288 – Standard** → Senden | `rhmi_setData` IMAGEDATA, Modell **456**, Provenance `FULLSCREEN_TAB` |
| Datei wählen → Bild senden | gleicher Pfad, Bytes unverändert |
| Diagnose senden (unten) | SFTP `basic-status/` (SSH wie Einstellungen) |

**Auswertungsmatrix M1** (unverändert zur UI-Spec): `setDataOk` + HU-Sicht → Widget vs. Vollbild vs. Transportfehler.

## RHMI Debugkanal (0.3.1)

**Normativ:** [DEVELOPER-RHMI-DEBUG-CHANNEL.md](../basic/DEVELOPER-RHMI-DEBUG-CHANNEL.md)

### Kanal starten

1. **Einstellungen → RHMI Debug** → Modus **RPC**, Transport **SSH** (Desk) oder **VPN** (Feldtelefon)
2. **Debug-Kanal öffnen** (SSH-Passwort in Einstellungen)
3. Token: UI kopieren oder Logcat `RhmiDebugChannel` nach `lab-basic-rhmi-debug-channel.sh`

**Host:** `127.0.0.1:18765` (SSH-Reverse-Forward) oder `<phone-ip>:18765`

### Neue Lab-RPCs (ab 0.3.1)

| command | args | Hinweis |
|---------|------|---------|
| `lab_profile_sync` | — | SFTP `idrive-lab/dist/basic-rhmi/`; braucht gespeichertes SSH-Passwort |
| `lab_profile_list` | — | `data.profile_*_id`, `selectedProfileId` |
| `lab_profile_select` | `profileId` | Prefs + SAS-Asset |
| `lab_menu_register` | `profileId?`, `confirmFieldRun?` | E22: `confirmFieldRun=true` + Ticket |
| `lab_logs_snapshot` | `maxImageJournal` (default 20) | `menuLogTail`, `fieldRunsJson`, `imageJournalJson` |
| `fullscreen_send` | `profile` oder `imageBase64`, `modelId` (default 456) | wie Vollbild-Tab + Journal |

**Raw:** `raw_etch_send` funktioniert im UI-Modus **RPC** und **RAW_ETCH** (IMAGEID-Battery, Playlist-458-Frames).

### Typische Cursor-Session (F20, Kanal offen)

```bash
export RHMI_DEBUG_TOKEN='…'
H=127.0.0.1
scripts/rhmi-debug-cmd.sh "$H" "$TOKEN" lab_profile_sync
scripts/rhmi-debug-cmd.sh "$H" "$TOKEN" lab_profile_select profileId=id5-basic-lab
scripts/rhmi-debug-cmd.sh "$H" "$TOKEN" lab_menu_register
scripts/rhmi-debug-cmd.sh "$H" "$TOKEN" rhmi_diagnose
scripts/rhmi-debug-cmd.sh "$H" "$TOKEN" lab_logs_snapshot maxImageJournal=20
scripts/rhmi-debug-cmd.sh "$H" "$TOKEN" fullscreen_send profile=standard_512_288
# parallel auswerten: JSON in debug_result.data
scripts/rhmi-debug-remote-lab.sh "$H" "$TOKEN"   # Batch → ~/idrive-lab/inbox/basic-debug-probes/
```

**Mensch im Auto:** nur noch HU-Sicht bestätigen, wenn Wire `ok` und Fragestellung visuell ist.

### Fehlercodes (Lab / Wire)

| `error` | Bedeutung |
|---------|-----------|
| `lab_host_unavailable` | App nicht im Vordergrund / keine Activity (ViewModel nicht gebunden) |
| `rhmi_session_inactive` | Menü nicht registriert oder Port nicht attached |
| `rhmi_not_ready` | Fullscreen/RHMI noch nicht READY |
| `sftp_password_missing` | `lab_profile_sync` ohne ServerStore-Passwort |
| `field_run_ticket_missing` | `lab_menu_register` für E22 ohne Ticket (`confirmFieldRun`) |

## Artefakt-Pfade (Research-Host)

| Pfad | Inhalt |
|------|--------|
| `~/idrive-lab/dist/iDriveBasic-debug.apk` | Lab-APK |
| `~/idrive-lab/dist/iDriveBasic-debug.version.txt` | `0.3.1 (77)` |
| `~/idrive-lab/dist/basic-rhmi/` | RHMI-Profilbundle für Sync |
| `~/idrive-lab/inbox/basic-debug-probes/` | JSONL von `rhmi-debug-remote-lab.sh` |
| `~/idrive-lab/inbox/basic-menu/` | Senden-Exports (Menü-Tab) |
| `~/idrive-lab/inbox/basic-status/` | Diagnose senden |

## Offen (nach 0.3.1)

- **M1 Feldbeweis** Modell 456 auf akzeptierter ID5-DESCRIPTION (Vollbild-Tab oder `fullscreen_send`)
- **M1.1** Property-Survey WIDTH/HEIGHT ohne neue DESCRIPTION
- **V2** VirtualDisplay / Mirror bleibt Fallback ([ID5-VOLLBILD-TAB-SPEC.md](../basic/ID5-VOLLBILD-TAB-SPEC.md))

## Versionshistorie Kurz

| Version | versionCode | Schwerpunkt |
|---------|-------------|-------------|
| 0.3.1 | 77 | Debugkanal Lab-RPC, RPC-raw, Cursor-Playbook |
| 0.3.0 | 76 | Vollbild-Tab, Update holen, Version dreistellig |
| 0.2.23.0 | 75 | Erster Vollbild-Tab (nur Debug-Drawer) |