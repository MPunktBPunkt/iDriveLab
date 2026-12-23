# F20 Tiefenanalyse — AAIdrive labdbg, vier Lab-Diagnosen (23.12.2026)

**Kontext:** Nach Fix **Musik-Discovery** (`probeApps` am Car-Connect, Notification-Listener, Spotify-Key im Dist-Build) vier aufeinanderfolgende **Lab-Diagnose senden**-Uploads während/ nach einem F20-Lauf.  
**Vergleich:** [22.12. Tagesauswertung](lab-results-20261222-f20-basic-tagesauswertung.md) (kein Musik-`am_registerApp`, kein `av_*`, leeres Menü nach Aktion **336**).

**Inbox (Research-Host):** `~/idrive-lab/inbox/`

| Upload-Ordner | Lokal (CET) | Rolle |
|---------------|-------------|--------|
| `aaidrive-lab-20261223-074407` | ~08:44 | Erster Upload; **kumulatives** `remoting-journal.jsonl` seit 14.12. + kompletter 23.12.-Morgen bis Rotation |
| `aaidrive-lab-20261223-074758` | ~08:47 | Segment **07:44:56–07:47:59Z** + Archiv `upload-archive/20261223-074454/` |
| `aaidrive-lab-20261223-074906` | ~08:49 | Kurzes Segment **07:48:16–07:49:07Z** |
| `aaidrive-lab-20261223-075019` | ~08:50 | Segment **07:49:22–07:50:20Z** + Archiv-Kette bis `074921` |

**Hinweis APK:** Root-`manifest.json` in Uploads bleibt oft bei **`untagged-3-f929252`** / **14.12.** (einmaliges Snapshot bei erstem Lab-Setup). **Feld-F20 Nachmittag 23.12.:** **`untagged-4-18a19de-dirty-labdbg`** per **AAIdrive Lab holen**, Nachweis **`sas-wire/manifest.json`** (`capturedAt` **16:24:40 Z**) — siehe [Sessions-Auswertung](lab-results-20261223-f20-aaidrive-sessions-auswertung.md). Dist auf dem Research-Host danach **`ba8be35`** für den nächsten Button-Klick.

---

## Kurzfassung (23.12. vs. 22.12.)

| Thema | 22.12. labdbg | 23.12. (dedupl. Events `ts` 2026-12-23) |
|--------|----------------|----------------------------------------|
| Notification-Listener | unklar / oft false in Auswertung | **`notificationListenerGranted: true`** |
| `am_registerApp` Musik | nur Google / Alexa | **+ Audible, VLC** (Spotify weiter **aus AM gefiltert**, ID5) |
| `av_create` / `av_requestConnection` | nicht im Journal | **ja** — Audible, `av_connectionGranted` |
| HU-Tipp **Aktion 336** | leerer Kontext (`GFXIDENTIFIER_INVALID`) | **336** → `rhmi_ackActionEvent` **success** (Spotify-Shell-Pfad aktiv) |
| `rhmi_setData` am Fahrtag (Journal) | — | **0** Zeilen mit `ts` 2026-12-23 (siehe § Journal vs. HU) |
| Spotify App Remote / Web API | — | **46×** `spotify_connect_failed` (`UserNotAuthorizedException` — vollständiges OAuth fehlt) |
| **Operator (HU)** | Spotify-Menü leer / kein Icon | **Cover sichtbar**, bei Titelwechsel **doppelt**; **Suche** in Musikdatenbank **nein**; **YouTube** am Telefon ohne Eintrag in App-Liste |

**Fazit:** Der **Telefon→HU-Dienstpfad für dynamische Medien-Apps** (AM + AV) ist am 23.12. **nachweislich offen** — großer Fortschritt gegenüber 22.12. **Playback/Cover auf der HU** funktionierten für Spotify **subjektiv am Fahrzeug** (Operatorbefund), während das **hochgeladene Journal** dafür **keine** `rhmi_setData`-Spur hat. Offen: **Musikdatenbank-Suche** (OAuth/Web-API), **YouTube-Sichtbarkeit** (Hide-Liste + Session-Erkennung), **Journal-Hygiene** (Rotation / Zeitfenster).

---

## Operatorbefund (Martin, F20 23.12. — ergänzt nach Host-Auswertung)

| Beobachtung | Einordnung |
|-------------|------------|
| **Spotify-Cover auf der HU sichtbar**, bei **Titelwechsel zeitweise doppelt** | **FACT (Feld).** Passt zu AAIdrive **ID5-`PlaybackView`**: großes + kleines Albumart-Modell werden pro Track **beide** per JPEG (`albumArtBigModel` / `albumArtSmallModel`) aktualisiert — auf der HU kann das wie zwei Cover wirken. Cover kommen aus **Spotify-Metadaten** (App Remote / Session-Bitmap oder URI), nicht aus **IMAGEDB**. |
| **Suche in der Musikdatenbank** auf der HU **funktionierte nicht**; Freigabe in der **Telefon-App** nicht möglich | **FACT (Feld).** Konsistent mit Journal: **`UserNotAuthorizedException`** (Spotify **Web API** / OAuth). `BrowseView`/`SearchInputView` brauchen `MusicAppInfo.searchable` bzw. `MusicAction.PLAY_FROM_SEARCH` — Spotify setzt Search oft erst nach **Web-API-Auth** (`SpotifyWebApi`). Ohne OAuth bleibt Suche **gesperrt** (nicht nur HU-Bug). |
| **YouTube** lief auf dem **Telefon**, erschien **nicht** in der **App-Liste** (HU-Musik / App-Switcher) | **FACT (Feld).** Code: `com.google.android.youtube` steht in **Default `HIDDEN_MUSIC_APPS`**. `AppSwitcherView` listet nur `validApps` — versteckte Apps nur wenn sie **die** von `MusicSessions.getPlayingApp()` erkannte Quelle sind. Läuft YouTube parallel zu Spotify/VLC/Audible oder liefert die Session kein steuerbares `MediaSession`-Signal für AAIdrive, fehlt YouTube in der Liste (**erwartetes Verhalten**, bis Wisch-Geste zum Einblenden oder eindeutige Playing-Session). |

---

## 1. Auswertungsmethode

```bash
# Einzeljournal (letztes Segment)
python3 ~/projects/AAIdrive/scripts/analyze-lab-music-journal.py \
  ~/idrive-lab/inbox/aaidrive-lab-20261223-075019/remoting-journal.jsonl \
  --since 2026-12-23

# Host: alle vier Ordner + upload-archive/* (dedupliziert nach ts/type/method/detail-prefix)
# → 1924 eindeutige Events mit ts-Präfix 2026-12-23 (Skriptlauf in Session-Analyse 23.12.)
```

**Upload-Rotation:** Ab dem zweiten Senden liegen ältere Journal-Abschnitte unter `upload-archive/<stamp>/`. Für die **gesamte Fahrt** `#1` **074407** lesen oder Archive **+** livee Journal **deduplizieren** — nicht nur das letzte Segment `075019` (dort fast nur CDS + `am_sync`).

---

## 2. Zeitachse Kernereignisse (23.12., UTC)

Aus `aaidrive-lab-20261223-074407/remoting-journal.jsonl` (Filter `2026-12-23T07:42`):

| Zeit (Z) | RPC / Event | Bedeutung |
|----------|-------------|-----------|
| 07:42:33 | `sas_certificate` / `sas_login`, `rhmi_create` + `rhmi_setResourceCached` ×3 | Musik-RHMI Session, Handle **24** |
| 07:42:33–34 | `am_registerApp` Google, Alexa | Assistenten (wie historisch) |
| 07:42:34 | `rhmi_initialize` handle **24** | Musik-UI live |
| 07:42:41 | `am_registerApp` **Audible**, **VLC** | Dynamische Medienliste |
| 07:42:41 | `rhmi_onActionEvent` **action 336** (`kind: map`) → `rhmi_ackActionEvent` success | Spotify-Layout-Kachel / App-Switcher (ID5) |
| 07:42:41 | `music_discovery` `am_sync`: validCount **3**, amRegisterCount **2**, Spotify excluded | Spotify in `validApps`, aber **nicht** in AM |
| 07:42:41 | `av_create` | AV-Instanz Musik |
| 07:42:46 | `av_requestConnection` → **Audible** | Entertainment-Kontext |
| 07:42:47 | `av_connectionGranted`, `av_playerStateChanged` PLAY | HU-seitige AV-Freigabe |

**Media-Sessions (23.12.):** Pakete in `media_sessions`-Events: `com.audible.application`, `org.videolan.vlc`, `com.spotify.music`.

Spätere Upload-Segmente: viele `rhmi_onActionEvent` / `rhmi_ackActionEvent` (u. a. **334**, **272**, Browse/Player-Actions), **949** `cds_onPropertyChangedEvent` — typisch Fahrt + CDS-Subscribe.

---

## 3. RHMI-Ressourcen (Shell / Menü-„Gerüst“)

| Artefakt | Größe | SHA / Inhalt |
|----------|-------|----------------|
| `rhmi/resource-music-DESCRIPTION.bin` | **92 085 B** | unverändert vs. [AAIdrive-Referenz](DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION.md) |
| `rhmi/resource-music-IMAGEDB.bin` | **162 483 B** | statische RHMI-Grafik-IDs (Buttons, Platzhalter, Spotify-OEM-Layout) |
| `rhmi/resource-music-TEXTDB.bin` | **393 B** | UI-Strings |
| `rhmi/capabilities-latest.json` | **176** Keys | **F20**, **BMW ID6L**, **800×480** |
| `sas-wire/last-wire-bundle.p7b` | (Merge) | SHA256 `b4364f34…` |

`resources-index.jsonl`: letzter Eintrag **2026-12-23T07:42:33Z** — erneuter Cache-Hit / Whitelist-Pfad, keine neue DESCRIPTION-Größe.

**ID5 / Spotify-Shell:** `am_sync` meldet durchgehend `id5Playback: true`, `spotifyExcludedFromAm: true` — Spotify erscheint **nicht** als `am_registerApp`, Steuerung über **RHMI spotify-Assets** + ggf. `av_requestContext` (vgl. `docs/lab-music-diagnostics.md` im AAIdrive-Repo).

---

## 4. RHMI & Menü — Icons, Cover, Text: **woher kommt was?**

### 4.1 Was die Lab-Diagnose **erfasst**

| UI-Element | Quelle (AAIdrive-Code) | Im Upload / Journal |
|------------|------------------------|---------------------|
| **Menü-Layout, Listen, Buttons, Spotify-Kachel (statisch)** | `assets/carapplications/spotify` oder `multimedia` → `ui_description.xml` + **IMAGEDB** | **Ja** — `resource-music-*.bin`, `rhmi_setResourceCached` mit bytes+sha256 |
| **AM-Listen-Icons** (Audible, VLC, …) | `AMAppList` — **48×48** aus Android-`PackageManager` / App-Icon | **Teilweise** — `am_registerApp` loggt Name/`appId`, **nicht** die Icon-Bytes |
| **Cover groß/klein (Playback)** | `PlaybackView` — `MusicMetadata.coverArt` oder `coverArtUri` → `graphicsHelpers.compress` → **JPEG** auf **zwei** `RaImageModel` (groß/klein) | Journal: `value: "bytes:<n>"` ohne JPEG. **23.12. Upload:** keine `setData`-Zeilen mit diesem `ts` — **Operator: Cover trotzdem auf HU** (§ Operatorbefund) |
| **Browse-/Warteschlangen-Cover** | `BrowsePageView` / `EnqueuedView` — 90×90 bzw. 180×180 JPEG | wie oben |
| **Titelfeld / IC / Sidebar-Text** | `GlobalMetadata` — Textmodelle + `rhmi_triggerEvent` | **Events ja** (`rhmi_triggerEvent` 130× am 23.12.), **Textwerte** nicht als Klartext im Journal (nur indirekt über `setData` int-String — fehlte am 23.12.) |
| **Shuffle/Repeat/App-Logo** | **IMAGEDB**-`imageId` über `MusicImageIDs` | Historisch im Journal als `rhmi_setData` `resourceId:*` (14.12.-Anteil im kumulativen Log), nicht am Fahrtag 23.12. |
| **Spotify-Cover** | Primär App Remote / laufende Session; optional Web API `imagesApi` | OAuth-Fehler betrifft vor allem **Browse/Search/Web API**; **Cover-Playback** kann am HU trotzdem laufen (Operator 23.12.) |
| **Musikdatenbank-Suche (HU)** | `SearchInputView` + `SpotifyWebApi.search` / `PLAY_FROM_SEARCH` | **Nein** am 23.12. (Operator + `spotify_connect_failed`) |

### 4.2 Journal vs. HU — warum `rhmi_setData` fehlt, Cover aber sichtbar waren

1. **Operator-FACT widerspricht nicht dem Code-Pfad** — Cover **müssen** über `rhmi_setData` (ByteArray) zur HU; dass sie sichtbar waren, heißt: Updates liefen **auf dem Telefon**, sind im **SFTP-Journal-Schnitt** aber nicht enthalten oder nicht geloggt.
2. **Wahrscheinliche Ursachen für die Lücke im Upload:**
   - **Zeitfenster:** Letztes Segment endet ~**07:50Z**; längere Spotify-Wiedergabe / Titelwechsel **danach** landen nur auf dem Gerät, bis erneut **Lab-Diagnose senden**.
   - **Rotation:** Mehrfach-Senden rotiert `remoting-journal.jsonl` → Archive unter `upload-archive/`; Cover-`setData` können in einem Archiv liegen, das nicht mit dem `--since 2026-12-23`-Filter der Tagesauswertung verknüpft wurde (Stichprobe: **0** `rhmi_setData` mit `ts` 2026-12-23 in `074407`).
   - **APK-Stand:** Root-Manifest **`f929252`** irreführend; Nachmittag **`18a19de`** (`sas-wire`); Dist danach **`ba8be35`** für strukturiertes `setData`/Manifest.
3. **„Doppelt“ beim Titelwechsel:** kein Fehler — **zwei** sichtbare Albumart-Slots in der Spotify-ID5-Oberfläche werden pro Metadaten-Update befüllt (`PlaybackView`).
4. **Kein JPEG-Artefakt** — labdbg speichert **keine** Cover-Binärdateien, nur `bytes:N` in `remoting-journal.jsonl`.
5. **IMAGEDB-Inhalt nicht aufgeschlüsselt** — 162 KiB Binär liegt vor, aber kein automatisches „Icon-ID → PNG“ im Inbox-Workflow (manuell / RHMI-Tooling).
6. **`rhmi_onHmiEvent` / `graphicalContext`** — Callbacks sind als **rohe `args`** im Journal; keine Auswertung wie bei iDriveLab `events.jsonl` → `menuTitle` / `GFXIDENTIFIER` muss per Script nachgezogen werden (23.12.: **kein** `INVALID`-Treffer in Stichprobe live-Journals).
7. **`screen-mirror-journal.jsonl`** — **nomap**-Build: weiter **nicht** vorhanden (Karten-VirtualDisplay).
8. **Etch-Rohbytes** (`packets.bin`) — nur iDriveLab, nicht AAIdrive (bewusst).

### 4.3 Haben wir „alles“ zum Thema RHMI & Menü?

| Stufe | Abdeckung |
|-------|-----------|
| **Autorisierung / SAS / Ressourcen-Digests** | **Ja** (sas-wire + RHMI-Blobs + Caps) |
| **Menü-Schale & statische Icons** | **Ja** (DESCRIPTION/IMAGEDB; Wire-Cache-Hit) |
| **Dynamische Medienliste (AM)** | **Ja** am 23.12. (Audible/VLC); Spotify bewusst AM-ausgeblendet |
| **AV-Kontext / Player-Anbindung** | **Ja** (Audible; Spotify-Playback/Cover laut Operator) |
| **Laufende Cover + Titel** | **Ja (Feld)** für Spotify-Cover; **Nein (Journal)** — `setData`-Bytes fehlen im Upload |
| **Musikdatenbank-Suche** | **Nein** — OAuth/Web API (Operator + Journal) |
| **YouTube in App-Liste** | **Nein** — versteckt + Session-Regeln (Operator) |

Optional labdbg: nach Fahrtende ein Senden **oder** gezieltes Loggen von Albumart-`modelId` + `bytes`-Größe pro Titelwechsel, damit Journal und Operator-FACT künftig **ohne Lücke** korrelieren.

---

## 5. Spotify, Suche & YouTube

| App / Funktion | Journal 23.12. | Operator 23.12. | Code / Maßnahme |
|----------------|----------------|-----------------|-----------------|
| **Spotify Playback / Cover** | Session in `media_sessions`; viele `spotify_connect_failed` | **Cover + Titelwechsel auf HU** | ID5-Shell + `PlaybackView`; OAuth nicht zwingend für **laufendes** Cover aus Session |
| **Spotify Suche / „Musikdatenbank“** | Kein erfolgreiches Web-API-Auth | **Suche kaputt**, Freigabe in App nicht möglich | **Musik → Berechtigungen** → Spotify OAuth; Dashboard: Paket `…labdbg` + Debug-SHA1 ([22.12. Dist-Doku](lab-results-20261222-aaidrive-labdbg-music-diagnostics.md)) |
| **YouTube** | Nicht in `am_registerApp` / typ. nicht in `validApps` | **Läuft am Telefon**, **nicht** in App-Liste | **Musik-App-Liste:** auf YouTube **wischen** → aus `HIDDEN_MUSIC_APPS` nehmen; Notification-Listener; nur als **Playing**-App in `validApps`, wenn AAIdrive diese Session als aktiv sieht ([22.12. Musik-Diagnose](lab-results-20261222-aaidrive-labdbg-music-diagnostics.md)) |

---

## 6. Empfehlungen nächster Lauf

1. **Lab-Diagnose senden erst nach Fahrtende** (oder einmalig), damit Spotify-`rhmi_setData`/`bytes:*` mit im Journal sind — Cover-Forensik.
2. **Spotify OAuth** auf dem **Feldtelefon** abschließen → HU-**Suche** erneut testen; Journal sollte weniger `spotify_connect_failed` und ggf. `searchable: true` in `probe_finished` zeigen.
3. **YouTube testen:** in der Telefon-Musikliste **einblenden** (Swipe), YouTube **allein** abspielen, dann App-Switcher auf der HU öffnen.
4. Feld-APK auf **`18a19de`-labdbg** angleichen (**AAIdrive Lab holen**) — bessere `music_discovery`/Journal-Parität.
5. Optional: Archiv-Gesamtscan `upload-archive/*/remoting-journal.jsonl` nach `rhmi_setData` + `bytes:` für den Rest des 23.12.

---

## 7. Verweise

- [22.12. AAIdrive Musik-Diagnose & Dist](lab-results-20261222-aaidrive-labdbg-music-diagnostics.md)
- [DEVELOPER-RHMI-GRAPHICS.md](../DEVELOPER-RHMI-GRAPHICS.md) — DESCRIPTION / IMAGEDATA / Mirror
- [DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION.md](../DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION.md)
- AAIdrive: `docs/lab-music-diagnostics.md`, `scripts/analyze-lab-music-journal.py`

**Analyseroutine (dedupl. Tagesauswertung):** Inbox-Pfade `aaidrive-lab-20261223-*`; Schwerpunktjournal `074407/remoting-journal.jsonl` für Zeitleiste 07:42Z; Musik-Skript auf `--since 2026-12-23`.