# F20 HU — AAIdrive Research Captures (30.12.2026)

**Stand:** 30.12.2026 · **Fahrzeug:** BMW F20 (CDS: `Bluetooth: OnePlus 12`) · **App:** Vormittag `01e11e7` · Abend **`252342d`** (nomapNonalyticsFull) · **Rohdaten:** [`docs/examples/f20-field-20261230-aaidrive-hu-captures/`](../examples/f20-field-20261230-aaidrive-hu-captures/README.md)

---

## 1. Übersicht der HU-Aufnahmen

| Capture-ID | Kommentar | UTC Start → Stop | Events | RHMI_DATA | Tier | `bundleSha256` |
|------------|-----------|------------------|--------|-----------|------|----------------|
| **`005`** | echte HU (Spotify → YouTube, eine Session) | 14:27:53 → 14:31:21 | 5037 | 1931 | **referenz** | `b684e824…1ed5d` |
| **`CAP-20261230-143411`** | nur Verbindung | 14:34:11 → 14:35:04 | 2 | 0 | dünn | `d0dad6b2…70e0` |
| **`CAP-20261230-143542`** | screen mirroring (eigener Bericht) | 14:35:42 → 14:36:18 | 598 | 264 | referenz | `95280bdd…5059` |
| **`CAP-20261230-143741`** | audible (mit Spotify-Vorphase) | 14:37:41 → 14:39:38 | 2387 | 906 | referenz | `28d6052d…bdca4` |
| **`CAP-20261230-161427`** | screen mirroring (Abend) | 16:14:27 → 16:15:05 | 54 | 4 | dünn | `9484d165…4dc1d` — [Auswertung](lab-results-20261230-f20-screen-mirror-capture-161427.md) |
| **`CAP-20261230-161554`** | Spotify (Abend, `252342d`) | 16:15:54 → 16:18:16 | 4013 | 1535 | referenz | `32c14e4d…5ca9` — [Auswertung](lab-results-20261230-f20-spotify-capture-161554.md) |

**Lab-Diagnose-Upload** `aaidrive-lab-20261230-144132` (15:41 CET): lieferte genau diese vier Bundles — siehe [`lab-diagnosis/README`](../examples/f20-field-20261230-aaidrive-hu-captures/lab-diagnosis/README.md).

**Sim-Referenz** (Desk, gleicher Tag): [`sim-reference/CAP-20261230-7T-SPOTIFY`](../examples/f20-field-20261230-aaidrive-hu-captures/sim-reference/CAP-20261230-7T-SPOTIFY/) — `am_registerApp` für `androidautoidrive.com.spotify.music`, Browse-Listen im Wire.

---

## 2. Gemeinsame RHMI-IDs (Spotify / ID5-Musik-Shell, Handle 24)

Die HU sendet überwiegend **`rhmi_setData` auf Handle 24** (Spotify-Musik-App). Typische Modelle (abgeglichen mit Sim-Referenz und ID5-Lab-Inventar):

| modelId | Rolle (Beobachtung HU) | Beispiel-Inhalt |
|---------|------------------------|-----------------|
| **515** | App-/Quellenliste (3 Spalten) | Icon IMAGEDATA + Label „Spotify“ / „Audible“ |
| **445** | Künstler | Beast In Black / Eluveitie |
| **446** | Album | Dark Connection / Origins |
| **447** | Titel | They Don't Care About Us / The Call of the Mountains |
| **458** | Toolbar (3×10) | Zurück · Titel · Nächster |
| **451–452, 462** | Fortschritt / Restzeit | `0:49` / `4:13` usw. |
| **454–455** | Cover **IMAGEDATA** | 65×51 PNG |
| **466** | Tab-Zeile | `Durchsuchen` |
| **459** | Int-Flag | z. B. `1` nach Browse |

**YouTube** (andere Shell, weiterhin oft Handle 24): u. a. **444**, **655**, **551** als String-Labels „YouTube“; **`am_registerApp`** mit **imageId 145**, **type key 5 → 464**.

---

## 3. Aufnahme `005` — „echte HU“

### 3.1 Zeitachse (Auswahl)

| UTC | Ereignis | Beleg |
|-----|----------|--------|
| 14:27:53 | `CAPTURE_START`, Kommentar „echte HU“ | `captures/005/capture.jsonl` seq 1 |
| 14:28:01–14:28:35 | HU-Navigation CDS `hmi.graphicalContext` | menuTitle u. a. Media/Radio, Apps, Spotify, Durchsuchen |
| 14:28:20–14:28:25 | `spotify_connect_failed` (`UserNotAuthorizedException`) | seq 58, 63–64 — **Web-API**, nicht MediaSession |
| 14:28:24 | `media_sessions`: `com.spotify.music` | seq 60 |
| 14:28:35 | CDS `entertainment.multimedia`: Beast In Black / *They Don't Care About Us* / source **34** | seq 109 |
| 14:28:35 | RHMI Now-Playing + Toolbar + Cover **454/455** | seq 131–155, modelId 445–466 |
| 14:29:06 | **`av_requestConnection`** Handle 1 → `com.spotify.music` / ENTERTAINMENT | seq 772; auch `audio/relevant-events.jsonl` |
| 14:29:07 | `av_connectionGranted`, `AV_PLAYERSTATE_PLAY` | audio excerpt |
| 14:30:40 | **`am_registerApp` Handle 1** → `androidautoidrive.com.google.android.youtube` / „YouTube“ | seq 3829–3830 |
| 14:30:40 | `am_sync`: registered YouTube; `spotifyExcludedFromAm: true` | seq 3831 |
| 14:30:48 | CDS focus **YouTube** `visibleContext` **50030** | seq 4063–4066 |
| 14:31:21 | `CAPTURE_STOP` | seq 5037 |

### 3.2 App-Registrierung Spotify vs. YouTube

| App | AM `am_registerApp` | Anderer Pfad | Anzeige HU (CDS menuTitle) |
|-----|---------------------|--------------|----------------------------|
| **Spotify** | **Nein** in dieser Session | **AV** + MediaSession; Liste **515** mit Label Spotify; `spotifyExcludedFromAm: true` nach YouTube-Registrierung | Spotify, Durchsuchen, Play Queue |
| **YouTube** | **Ja** Handle 1 · appId `androidautoidrive.com.google.android.youtube` · Icon SHA `80917fc9…` · category Multimedia | RHMI-Strings 444/655/551 | YouTube (`visibleContext` 50030) |

**Parität Sim:** Referenz-Capture `CAP-20261230-7T-SPOTIFY` registriert Spotify explizit per **`am_registerApp`** (Handle 12) und liefert Browse-`RHMI_DATA` — an der HU läuft Spotify zunächst ohne AM-Register, später parallel zu registriertem YouTube.

### 3.3 Gesendete Inhalte (Spotify-Phase, 14:28:35Z)

- **CDS:** `{"title":"They Don't Care About Us","artist":"Beast In Black","album":"Dark Connection","source":34}`
- **RHMI:** Artist/Album/Titel/Toolbar wie §2; Tab **Durchsuchen** (466)
- **HU-Menütitel (CDS, aggregiert):** Spotify (36×), Play Queue (24×), Aktionen (24×), Durchsuchen (20×), Media/Radio, Apps, YouTube (je 16×)

### 3.4 Artefakte

- `capture.jsonl` (2,3 MB), `cds/events.jsonl`, **`resources/rhmi/`** (IMAGEDATA-Extrakte), `metadata.json`, `summary.json`
- Maschinenauszug: [`analysis-hu.json`](../examples/f20-field-20261230-aaidrive-hu-captures/analysis-hu.json) Eintrag `005`

---

## 4. Aufnahme `CAP-20261230-143411` — „nur Verbindung“

| Feld | Wert |
|------|------|
| Dauer | ~53 s |
| Wire | nur `CAPTURE_START` + `CAPTURE_STOP` (Reconnect-Test ohne Media) |
| Nutzen | Beweis, dass Capture-Kanal nach getrennten Sessions noch funktioniert |

---

## 5. Aufnahme `CAP-20261230-143741` — „audible“

### 5.1 Phasen

1. **14:37:41–14:37:53** — Weiterhin **Spotify/ID5-Now-Playing** im Wire: **Eluveitie** / **Origins** / *The Call of the Mountains* (modelId 445–447, Toolbar 458) — gleiche Shell wie zuvor, **ohne** frisches `am_registerApp` in dieser Phase.
2. **14:37:53** — `media_sessions`: `com.audible.application` + `com.spotify.music`
3. **14:37:54** — **`am_registerApp` Handle 1** → `androidautoidrive.com.audible.application` / „Audible“ · Icon IMAGEDATA 2800 B SHA `0adb1c48…` · **imageId 145**
4. **14:37:54+** — `am_sync`: registered Audible; `spotifyExcludedFromAm: true`; **515**-Tabelle mit Zeile **Audible** (+ weiterhin Spotify-Zeile in 2-Row-Layouts)

### 5.2 RHMI nach Audible-Register

- Wiederkehrende Updates auf **515** (App-Liste), Now-Playing-Strings und Toolbar — Fortschritts-Strings im Capture.
- **Kein** `av_requestConnection` in der Analyse — Audible-Pfad dominiert über **AM**, nicht über den Spotify-AV-Pfad aus `005`.

---

## 6. Abgleich HU ↔ Sim (Spotify)

| Merkmal | Sim `CAP-20261230-7T-SPOTIFY` | HU `005` (Spotify-Teil) |
|---------|-------------------------------|-------------------------|
| `am_registerApp` Spotify | Ja (Handle 12) | Nein |
| Browse-Listen / EntIC | Ja im Wire | In `005` Fokus Now-Playing + Durchsuchen-Tab; keine volle Browse-Tabelle wie Sim in diesem Ausschnitt |
| `spotify_connect_failed` | Ja (Desk) | Ja (Feld) |
| modelId 515/445–447/458 | Ja | Ja — gleiche ID-Familie |
| CDS `entertainment.multimedia` | (Sim weniger) | Ja — Titel/Artist/Album |

**Fazit:** Die **RHMI-Modell-IDs und Shell-Strings** der HU passen zur ID5-Spotify-Shell; der **Registrierungsweg** unterscheidet sich (HU: MediaSession/AV; Sim: oft explizites `am_registerApp`).

---

## 7. Forensik Runde 2 (Desk)

Tiefere Auswertung ohne neuen Feldlauf: [lab-results-20261230-f20-aaidrive-capture-forensic-round2.md](lab-results-20261230-f20-aaidrive-capture-forensic-round2.md) · Maschinendaten [`forensic-round2-deep.json`](../examples/f20-field-20261230-aaidrive-hu-captures/forensic-round2-deep.json).

## 8. Offene Punkte

- [ ] Spotify: bewusst **AM-Register** an HU auslösen (Einstellungen?) und zweite Capture mit Browse wie Sim
- [ ] YouTube: Menü-Lieferung nach Register — in `005` CDS/YouTube-Labels vorhanden; Tiefe `rhmi_setData`-Browse noch mit Sim `USER-SIM` vergleichen
- [ ] Vollständige Lab-Diagnose mit `remoting-journal.jsonl` optional nachreichen (Upload 144132 war captures-only)
- [ ] Screen Mirroring: [`lab-results-20261230-f20-aaidrive-screen-mirror-hu.md`](lab-results-20261230-f20-aaidrive-screen-mirror-hu.md)

---

## 9. Auswertung reproduzieren

```bash
python3 scripts/analyze-aaidrive-research-capture.py \
  docs/examples/f20-field-20261230-aaidrive-hu-captures/captures/005 \
  docs/examples/f20-field-20261230-aaidrive-hu-captures/captures/CAP-20261230-143741
```

Journale liegen vollständig unter `docs/examples/f20-field-20261230-aaidrive-hu-captures/captures/<id>/capture.jsonl`.