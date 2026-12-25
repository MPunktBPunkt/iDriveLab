# F20 · iDrive Basic **0.2.16** — Profil `id5-basic-lab` (Desk-Release)

**Datum:** 25.12.2026 (Abend)  
**Commit:** `69b8591` auf `main`  
**Build:** `0.2.16` · `versionCode` **67**  
**Art:** Produkt-/Doku-Release — **kein** separater F20-Feldlauf in dieser Auswertung

## Ziel

Parallele **RHMI Lab Console** neben **E22** (`id5-spotify-basic-rhmi`):

| Profil | `vehicleFieldRun` | Zweck |
|--------|-------------------|--------|
| `id5-spotify-basic-rhmi` | ja | ACK (#39), Toolbar-Feld, Referenz #34 |
| `id5-basic-lab` | nein | Demo, Metadaten/Cover/Playlist, Monitor, Evidence |

Gleiche ID5-RHMI-Bytes und Spotify-SAS; **keine** neue DESCRIPTION.

Normativ: [ID5-BASIC-LAB-PROFILE](../basic/ID5-BASIC-LAB-PROFILE.md) · [CHANGELOG 0.2.16](../basic/CHANGELOG.md).

## Top-5 (v1, Telefon-UI)

| # | Funktion | Modelle / Wire |
|---|----------|----------------|
| 1 | Metadata Editor | 447 / 445 / 446 (`ShellApply`) |
| 2 | Cover (Galerie → JPEG) | 456 / 455 |
| 3 | Playlist Builder | 458 (`SetPhonePlaylist`) |
| 4 | Action Monitor | Filter 198–243, ACK; ingest aus `BasicFieldEvent` |
| 5 | Evidence Export | `files/id5-lab-evidence/RHMI-LAB-*.json` |

Sichtbar nur bei **Debug-APK** und Profil **`id5-basic-lab`** (`MenuBody` → `Id5LabConsole`).

## Code-Pfade (Desk)

- Katalog: `BasicRhmiCatalog.PROFILE_ID5_BASIC_LAB`, `PROTECTED_BUILTIN_IDS`, nicht in `FIELD_RUN_PROFILE_IDS`
- Menü F20 (Debug): Dropdown **E22 + Lab**
- Session: `CarService.executeMenuDebug` · `RhmiDebugOp.ShellApply` / `SetPhonePlaylist` · Provenance **`ID5_LAB`**
- Bindings: `multimedia-shell-bindings.json` → `album: 446`, `playList: 458`

## Evidenz-Stufe

| Behauptung | Stufe |
|------------|--------|
| Profil registriert und nutzt dieselbe READY-Kette wie E22 | **erwartet** (gleiche Bytes) — **FIELD noch offen** |
| Publisher-Pfade 447/445/446/456/455/458 | **DEBUG/FIELD-Wire** bereits unter #36/#37 für E22; Lab nutzt dieselben Ops |
| Action Monitor korreliert mit Export | **DESK** (UI + JSON-Schema) |
| Operator-HU-Screenshot pro Run-ID | **Prozess** dokumentiert; HU-Foto folgt erstem Lab-Feldlauf |

Nach erstem Auto-Test: Inbox `basic-menu/` mit `profile=id5-basic-lab`, Run-ID aus Evidence-JSON, Verlinkung in [RHMI-EVIDENCE](../basic/RHMI-EVIDENCE.md) (**E30**).

## Nicht in v1

Browse-State-Editor, State-Navigator, Demo-Mode, Toolbar-IMAGEID-Labor, Advanced-Forensic-Tab — siehe Profil-Doku Backlog.

## Nächste Schritte

1. Dist **0.2.16** auf OnePlus · Profil **ID5 RHMI Lab** · READY · Publish + Evidence
2. E22 **#39** weiter strikt unter **`id5-spotify-basic-rhmi`**
3. Optional: iDriveSim-Smoke mit `BASIC_RHMI_PROFILE=id5-basic-lab` (Skript-Default bleibt E22)