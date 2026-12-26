# ID5-Menü-Lab — Toolbar-Beschriftung und Dummy-Listen (26.12.2026)

**Build:** iDrive Basic **0.2.21.0** (`versionCode` 73)  
**Auslöser:** AAIdrive-labdbg-Auswertung (23.12.) — wie „Apps“ und App-Listen auf die HU kommen; Basic soll
diesen Pfad **nachbauen** mit kontrollierten Platzhaltern.

Vollständige Einordnung (Listen **mit** Symbolen vs. Shuffle **ohne** Liste):
[Gesamtbericht](lab-results-20261226-idf5-menu-lab-gesamtbericht.md).

## Was die App jetzt macht

Mit `id5MenuLab: true` in [`multimedia-shell-bindings.json`](../basic/../../app-basic/src/main/assets/multimedia-shell-bindings.json)
(gilt für **`id5-spotify-basic-rhmi`** und **`id5-basic-lab`** nach `READY`):

| Phase | Wire | Inhalt |
|--------|------|--------|
| Shell-Start | `rhmi_setData` String | Tooltips **464–470** (Apps … Aktionen); **472/474** dynamisch (Shuffle/Repeat) |
| Shell-Start | `rhmi_setData` **IMAGEID** | **473/475** Shuffle- und Repeat-Icon (IMAGEDB-IDs wie AAIdrive Spotify) |
| Toolbar-Druck/Select | `rhmi_ackActionEvent` (`confirmId=1`) | wie AAIdrive-Desk-Korrelation |
| Tasten **1–4** | String + `RHMIDataTable` | State-Titel + Dummy-Zeilen |
| Tasten **5–6** | String + **IMAGEID** nur | Toggle Shuffle/Repeat — **kein** Listen-`setData` |

### Toolbar → Verhalten

| Taste | Druck / Select | Listennavigation? | Titel-Modell | Listen-Modell | Inhalt |
|-------|----------------|-------------------|--------------|---------------|--------|
| 1 Apps | 198 / 238 (+336) | ja | 511 | **515–523** (5×) | **App 1…10** je Spalte |
| 2 Durchsuchen | 201 / 239 | ja | 550 | 554 | **Bibliothek 1…10** |
| 3 Warteschlange | 204 / 240 | ja | 524 | 530 | **Titel 1…10** |
| 4 Aktionen | 207 / 241 | ja | 569 | 570 | **Aktion 1…10** |
| 5 Shuffle | 210 / 242 | **nein** | — | — | Tooltip **472**, Icon **473** (152/159) |
| 6 Wiederholen | 213 / 243 | **nein** | — | — | Tooltip **474**, Icon **475** (1007/1008/1015) |

Playback-Metadaten (447/445/456/455) laufen unverändert parallel.

**0.2.19:** Listen ab **READY**, **458** mit `encodeAudioHmiPlaylist` (Zurück / Titel / Nächster, IMAGEID 160/161;
bei Ziel Warteschlange **Nächster** deaktiviert). **0.2.20:** Shuffle/Repeat aus Listen-Matrix entfernt.

## Code

| Modul | Datei |
|--------|--------|
| Konfiguration / IDs | `feature-rhmi/.../RhmiId5MenuLab.kt` |
| Snapshot + `onAction` | `RhmiMultimediaShell.kt` |
| Publisher (String, Table, IMAGEID) | `RhmiMultimediaPublisher.kt`, `RhmiOpenOnPress.kt` |
| Tabellen-Encoding | `protocol/.../RhmiDataTable.kt` |
| ACK | `AmMenuClient.kt` |

## Feldtest

1. Dist-APK holen (Telefon **Update**-Button oder `~/idrive-lab/dist/iDriveBasic-debug.apk`).
2. Menü **F20 Lab** oder E22-Profil, `launch=F20` bzw. Feldmodus wie gewohnt.
3. Nach **READY**: Toolbar-Tooltips; Long-Press Taste **5** → **„Zufallswiedergabe aktivieren“** (nicht Action-Liste).
4. Tasten **1–4**: Ziel-Titel + **Action1…** in der jeweiligen Liste.
5. Export / Debug-Kanal: `modelId` 511/515/…; **kein** `setData` auf **570** bei reiner Shuffle-Bedienung.

## Bezug AAIdrive-Aufzeichnung

Journal `~/idrive-lab/inbox/aaidrive-lab-20261223-*/…/remoting-journal.jsonl`: `String:Apps` auf **511**,
`am_registerApp` + RHMI-Listen separat. Basic: RHMI-Pfad mit Platzhaltern; **kein** `am_registerApp`-Discovery.

## Grenzen

- Keine echten App-Icons in **515** (Platzhalter-Spalte im 3-Spalten-Phone-Menü).
- Shuffle/Repeat: kein MediaSession-Toggle am Telefon (nur Lab-State für Tooltip/Icon).
- AAIdrive: **`RHMIActionAbort`** nach Shuffle — HU soll nicht auf State **18** springen; Basic vermeidet Listen-Update auf Taste 5/6.
- Produkt-ACK #39 bleibt E22-Thema; Menü-Lab sendet ACK für konfigurierte IDs.