# ID5-Menü-Lab — Toolbar-Beschriftung und Dummy-Listen (26.12.2026)

**Build:** iDrive Basic **0.2.19.0** (`versionCode` 71); Listen ab 0.2.19 automatisch nach **READY**  
**Auslöser:** AAIdrive-labdbg-Auswertung (23.12.) — wie „Apps“ und App-Listen auf die HU kommen; Basic soll
diesen Pfad **nachbauen** mit kontrollierten Platzhaltern.

## Was die App jetzt macht

Mit `id5MenuLab: true` in [`multimedia-shell-bindings.json`](../basic/../../app-basic/src/main/assets/multimedia-shell-bindings.json)
(gilt für **`id5-spotify-basic-rhmi`** und **`id5-basic-lab`** nach `READY`):

| Phase | Wire | Inhalt |
|--------|------|--------|
| Shell-Start | `rhmi_setData` String | Toolbar-Tooltips **464** Apps, **466** Durchsuchen, **468** Warteschlange, **470** Aktionen, **472** Zufall, **474** Wiederholen |
| Toolbar-Druck/Select | `rhmi_ackActionEvent` (`confirmId=1` für Toolbar/Listen-Navigation) | wie AAIdrive-Desk-Korrelation |
| Nach Öffnen eines Ziels | `rhmi_setData` String + `RHMIDataTable` | State-Titel (`textModel`) + Listenzeilen |

### Toolbar → Ziel (DESCRIPTION-Map)

| Taste | Druck / Select | Titel-Modell | Listen-Modell | Dummy-Zeilen |
|-------|----------------|--------------|---------------|----------------|
| 1 Apps | 198 / 238 (+336 Kachel) | 511 | 515 | Action1 … Action5 |
| 2 Durchsuchen | 201 / 239 | 550 | 554 | Action1 … Action5 |
| 3 Warteschlange | 204 / 240 | 524 | 530 | Action1 … Action5 |
| 4 Aktionen | 207 / 241 | 569 | 570 | Action1 … Action5 |
| 5 Zufall | 210 / 242 | 569 | 570 | Shuffle1 … Shuffle5 |
| 6 Wiederholen | 213 / 243 | 602 | 606 | Repeat1 … Repeat5 |

Playback-Metadaten (447/445/456/455) laufen unverändert parallel.

**0.2.19:** Zusätzlich **458** (linke Dreierliste): `encodeAudioHmiPlaylist` mit **Zurück** / Tracktitel /
**Nächster** (Icons **160/161**); bei Toolbar-Ziel **Warteschlange** ist **Nächster** deaktiviert (Demo
ohne Skip-Next). Menü-Listen (**515**, **554**, …) gehen ab READY mit Dummyzeilen mit raus.

## Code

| Modul | Datei |
|--------|--------|
| Konfiguration / IDs | `feature-rhmi/.../RhmiId5MenuLab.kt` |
| Snapshot + `onAction` | `RhmiMultimediaShell.kt` |
| `rhmi_setData` Listen | `RhmiMultimediaPublisher.kt` + `RhmiDataTable` Phone-Menü (3 Spalten) |
| ACK | `AmMenuClient.kt` |

## Feldtest

1. Dist-APK holen (Telefon **Update**-Button oder `~/idrive-lab/dist/iDriveBasic-debug.apk`).
2. Menü **F20 Lab** oder E22-Profil, `launch=F20` bzw. Feldmodus wie gewohnt.
3. Nach **READY**: Spotify-Shell sichtbar; Toolbar sollte beschriftet sein (Long-Press/Tooltip je nach HU).
4. Icons **1–6** nacheinander: jeweils Ziel-Titel + **Action1…** in der Liste erwarten.
5. Export / Debug-Kanal: `rhmi_setData` mit `modelId` 464–474, 511/550/… und Tabellen auf 515/554/…

## Bezug AAIdrive-Aufzeichnung

Journal `~/idrive-lab/inbox/aaidrive-lab-20261223-*/…/remoting-journal.jsonl`: `String:Apps` auf **511**,
`menuTitle":"Apps"`, `am_registerApp` + RHMI-Listen separat. Basic implementiert **nur** den RHMI-Text-/Listenpfad
ohne dynamische `am_registerApp`-Discovery.

## Grenzen

- Keine echten App-Icons in der App-Liste (nur Platzhalter-Icon-Spalte im Phone-Menü-Table).
- Shuffle/Repeat teilen sich State **18**-Liste **570** mit „Aktionen“ (unterschiedliche Dummy-Präfixe).
- Produkt-ACK für alle Toolbar-IDs (#39) bleibt E22-Thema; dieses Lab sendet ACK für die konfigurierten IDs.