# Lab 0.6.2e — E22 Listen bei Seitenfokus

**Build:** `0.6.2e` / **116** · Profil **nur** `id5-spotify-basic-rhmi` (PiDrive/Fahrerprofil unverändert).

## Desk (Auftrag 3)

| Schritt | Ergebnis |
|---------|----------|
| Listen 515/530/554/556/570 erst nach HU **Event 1** Fokus auf State **11/12/16/18** | `E22SpotifyField` + `AmMenuClient.sendE22PageOpen` |
| Reihenfolge je Seite: Property → Überschrift → Tabelle | implementiert |
| Start: keine deferred Tabellen; **458** unverändert | `RhmiMultimediaShell.e22SpotifyField` |
| Markieren ohne Druck: keine **447/445/446**-Updates bei offener Subpage | `e22SubpageFocused` |
| Wire 530/570 gemessen (4 bzw. 3 Spalten, PNG/IMAGEID, kein `1,2,3`) | `RhmiDataTable` E22-Encoder |
| Tests `AmMenuClientTest` e22-* | grün |
| `check-basic-release.sh` / `privacy-scan.sh` | grün |

## 161554 vs Basic E22 (Tabellen)

| Modell | AAIdrive 161554 (Rohdaten) | Basic 0.6.2e |
|--------|---------------------------|--------------|
| **570** | 3 Spalten: **PNG 48×48**, leerer Text, Text; kein LIST_COLUMNWIDTH auf 94 | gleich (PNG-Zeilen, keine Breite 94 beim Öffnen) |
| **530** | 4 Spalten: IMAGEID **150** oder leer, leer, leer, Text; Breite `57,0,10,*` + ENABLED/SELECTABLE auf 70 | gleich |
| **515** | leer, IMAGEDATA 48×48, Text | E22-Apps-Spalten-Encoder |

Symbole sind **PNG-Symbole**, keine Hintergrund-JPEGs.

## Feld (Martin, mit 2c F1–F6)

| Nr. | Inhalt | Status |
|-----|--------|--------|
| L1–L4 | E22-Seiten, PiDrive-Vergleich, Export | **offen** (nach Dist) |

**Dist:** `./gradlew :app-basic:publishBasicDist` auf Research-Host.