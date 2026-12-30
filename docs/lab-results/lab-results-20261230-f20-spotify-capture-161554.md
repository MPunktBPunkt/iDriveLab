# F20 HU — Spotify Research Capture `CAP-20261230-161554` (30.12.2026, Abend)

**Stand:** 30.12.2026 · **labdbg:** `252342d` (`nomapNonalyticsFull`) · **Kommentar:** *Spotify neue Aufnahme*

**Rohdaten:** [`captures/CAP-20261230-161554/`](../examples/f20-field-20261230-aaidrive-hu-captures/captures/CAP-20261230-161554/)  
**Maschinenindex:** [`analysis-hu.json`](../examples/f20-field-20261230-aaidrive-hu-captures/analysis-hu.json) · Forensik: [`forensic-spotify-capture-161554.json`](../examples/f20-field-20261230-aaidrive-hu-captures/forensic-spotify-capture-161554.json)  
**Vormittags-Referenz:** Capture **`005`** in [`lab-results-20261230-f20-aaidrive-hu-captures.md`](lab-results-20261230-f20-aaidrive-hu-captures.md)

---

## 1. Kurzfazit

| Klasse | Befund |
|--------|--------|
| **F20-MEASURED** | Vollständige **Musik-Shell Handle 24** während Spotify-Nutzung: **445–447**, **451–452**, **462**, **458**, **456** (320×320 JPEG), **515** (App-Zeile), Browse/Queue-Modelle **530/535**, Aktionen **472–475** |
| **F20-MEASURED** | Neuer Logger: **194× `BINARY_PAYLOAD`** mit `sha256`/Abmessungen/MIME — korreliert zu **`resources/rhmi/*.bin`** (7× Cover **≥8 KiB** auf Modell **456**, **16 unique** Frame-Hashes laut `frame-stats`) |
| **F20-MEASURED** | **45× `RHMI_ACK_PHASE`** inkl. **`success:false`** für **actionId 329** (HU-Liste/Scroll) — ACK-Pfad sichtbar, Semantik **UNKNOWN** |
| **F20-MEASURED (negativ im Fenster)** | **Kein** `av_requestConnection` / `AV_PLAYERSTATE_*` — schließt AV für Spotify **nicht** aus (Vormittag **`005`** hatte AV) |
| **INFERENCE** | **515** zeigt zuerst *Audible*, dann *Audible \| Spotify*; parallel nur **Audible** in `am_sync.registered` — AM-Listen-Identität weiter offen |
| **SOURCE/HU** | `spotify_connect_failed` (`UserNotAuthorizedException`) — **Web-API/OAuth**, nicht Etch-Audio |

---

## 2. Bundle-Metadaten

| Feld | Wert |
|------|------|
| UTC | **16:15:54 → 16:18:16** (~2 min 22 s) |
| Events | **4013** · **RHMI_DATA** 1535 · **BINARY_PAYLOAD** 194 |
| `bundleSha256` | `32c14e4d26a18715c8ccf998356f60f9bb3a94ea1a0247d8eefc107b39215ca9` |
| `integrity.json` | `CAPTURE_ARTIFACT_REFERENCE_BUG` (Präfix in `artifactPath`; **194** `.bin` unter `resources/rhmi/` vorhanden) |
| `frameStats` | 194 frames, **16 unique**, max **16700** B, JPEG 320×320 + PNG 65×51/48×48 |

---

## 3. Zeitachse (Auswahl)

| UTC | Ereignis |
|-----|----------|
| 16:15:54 | `CAPTURE_START`; `am_sync`: nur **Audible** registriert |
| 16:15:58 | HU **actionId 336** → `rhmi_ackActionEvent` **success**; CDS **Apps** `50017` |
| 16:16:14 | `spotify_connect_failed`; `media_sessions`: **Spotify** + Audible; **515** → Zeile *Audible* → *Audible \| Spotify* |
| 16:16:15+ | Now-Playing **DIAMANTE / Like a Prayer** auf **445–447**; Cover-Updates **456** |
| 16:16:16 | **535** Playlist-Tabelle (American-Psycho-Soundtrack-Tracks); **530** Queue-Fragmente |
| 16:16:43–57 | Modell **530** Queue-Zeilen (*Love Is A Battlefield…*, *Dream On*, …) |
| 16:17:06–09 | **actionId 329** mehrfach → **ACK `success:false`** |
| 16:17:41 | Cover **456** **16700** B JPEG (`sha256` `7b3e92a3…`) |
| 16:16:14 | `spotifyExcludedFromAm: false` → **`true`** (gleiche Sekunde wie Spotify in **515** / `media_sessions`; `capture.jsonl` seq **114**) |
| 16:17:46+ | weitere `am_sync` mit `spotifyExcludedFromAm: true` (bereits ab 16:16:14) |
| 16:18:16 | `CAPTURE_STOP` |

---

## 4. RHMI Handle 24 — bestätigte Modell-Rollen

Gleiche Zuordnung wie Vormittag-Captures (wiederholt über Track-Wechsel):

| modelId | Rolle (Wire) | Diese Session |
|---------|--------------|---------------|
| **515** | 3-Spalten-Quellentabelle | 48×48 PNG in Zelle + Label *Audible* / *Spotify* |
| **445–447** | Artist / Album / Titel | u. a. *DIAMANTE*, *Like a Prayer*, lange Soundtrack-Titel |
| **451–452, 462** | Position / Dauer / Fortschritt | Sekunden-Ticks (`0:38`…`0:45`, `3:21`…`4:25`) |
| **456** | Cover **resourceData** | **7** JPEG 320×320, **≥3** distinct Cover-Hashes |
| **458** | Toolbar 3×10 | *Zurück* · Tracktitel · *Nächster* |
| **454–455** | kleine PNGs in Toolbar-Zellen | je 1× in `BINARY_PAYLOAD` |
| **530** | Play-Queue-Zeilen | 15× `dataTable` |
| **535** | Browse/Playlist | 8× (27×7-Tabelle mit Soundtrack-Liste) |
| **570** | Zusatz-Icons 48×48 | 6× PNG (BINARY) |
| **472–475** | Shuffle/Repeat-Strings + resourceIds | ~101 Updates |

**Kein** Modell **531** · **kein** Handle **26**-`setData` (reine Musik-Session).

---

## 5. `BINARY_PAYLOAD` vs. IMAGEDATA

**Neu gegenüber `01e11e7`:** Jede extrahierte `resourceData`-Zelle erzeugt zusätzlich eine **`BINARY_PAYLOAD`**-Zeile (`payloadKind`, `mime`, `width`/`height`, `artifactPath`, `sha256`).

| Verteilung | Anzahl |
|------------|--------|
| **458** / 65×51 PNG | 167 |
| **515** / 48×48 PNG | 12 |
| **456** / 320×320 JPEG | 7 |
| **570** / 48×48 PNG | 6 |

`frame-stats.uniqueFrames = 16` bei 194 Events → viele Toolbar-Wiederholungen, **mehrere** Cover-Hashes auf **456** — geeignet als **Logger-Positivkontrolle** (nicht Mirror).

---

## 6. AM / MediaSession / AV

| Pfad | 161554 | Vergleich `005` |
|------|--------|-----------------|
| `am_registerApp` Spotify | **nicht** im Wire | **nein** (auch 005) |
| `am_sync.registered` | durchgehend **Audible** | Spotify-Phase ähnlich, später YouTube-Register in 005 |
| `media_sessions` | ab 16:16:14 **com.spotify.music** | ja in 005 |
| `spotifyExcludedFromAm` | **16:16:14Z** → **true** | nach YouTube in 005 |
| **AV** Etch | **0 Events** | **av_requestConnection** + PLAY in 005 |

**Lesart:** Spotify-Metadaten und RHMI laufen in diesem Fenster **ohne** sichtbares AV-Etch — parallel zur bekannten MediaSession-Spotify-Route. **Kein Negativbeweis**, dass AV in anderen Spotify-Fenstern entfällt.

---

## 7. CDS (Beobachtung)

Häufigste **menuTitle**: *Spotify* (44×), *Aktionen* (24×), *Durchsuchen* (14×), *Apps* (12×), *Play Queue -* (6×).  
**visibleContext** u. a. **50013** (Spotify), **50025** (Aktionen), **50023** (Durchsuchen).

CDS korreliert mit HU-Navigation; ersetzt **nicht** RHMI-Modellnachweis.

---

## 8. Offen / Nicht behauptet

- **E22 targetState** trotz ACK-Phasen — nicht verifiziert.
- **A2DP** nach Playback — nicht gemessen.
- **515 = AM-App-Liste** — weiter **INFERENCE**.
- **ACK 329 failure** — HU-Verhalten vs. App-Policy **UNKNOWN**.

---

## Evidenz-Leitsatz

Diese Aufnahme **stärkt** die F20-**MEASURED**-Musik-Shell- und **IMAGEDATA/BINARY**-Kette auf Handle **24**; sie **ersetzt nicht** die AV-Messung in **`005`** und beweist **keinen** Mirror-Frame-Pfad.