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

**Hinweis APK:** `manifest.json` in den Uploads nennt noch `versionName: untagged-3-f929252-dirty-labdbg` (erfasst bei erster Installation 14.12.). Am **7T** wurde am 23.12. **`untagged-4-18a19de-dirty-labdbg`** installiert — das **Feldtelefon** kann abweichen, bis dort ebenfalls **AAIdrive Lab holen** / Dist-Update.

---

## Kurzfassung (23.12. vs. 22.12.)

| Thema | 22.12. labdbg | 23.12. (dedupl. Events `ts` 2026-12-23) |
|--------|----------------|----------------------------------------|
| Notification-Listener | unklar / oft false in Auswertung | **`notificationListenerGranted: true`** |
| `am_registerApp` Musik | nur Google / Alexa | **+ Audible, VLC** (Spotify weiter **aus AM gefiltert**, ID5) |
| `av_create` / `av_requestConnection` | nicht im Journal | **ja** — Audible, `av_connectionGranted` |
| HU-Tipp **Aktion 336** | leerer Kontext (`GFXIDENTIFIER_INVALID`) | **336** → `rhmi_ackActionEvent` **success** (Spotify-Shell-Pfad aktiv) |
| `rhmi_setData` am Fahrtag | — | **0** Zeilen mit `ts` 2026-12-23 (siehe § RHMI-Lücke) |
| Spotify App Remote | — | **46×** `spotify_connect_failed` (`UserNotAuthorizedException` — OAuth fehlt) |

**Fazit:** Der **Telefon→HU-Dienstpfad für dynamische Medien-Apps** (AM + AV) ist am 23.12. **nachweislich offen** — großer Fortschritt gegenüber 22.12. Offen bleiben **Spotify-OAuth**, **laufende Cover/Metadaten auf der RHMI-Schale** (kein `setData` am Fahrtag protokolliert) und **Journal-Hygiene** (Kumulation + Upload-Rotation).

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
| **Cover groß/klein (Playback)** | `PlaybackView` — `MusicMetadata.coverArt` oder `coverArtUri` → `graphicsHelpers.compress` → **JPEG** auf `RaImageModel` (`rhmi_setData`, Typ **ByteArray**) | **Nur wenn** `rhmi_setData` läuft — Journal: `value: "bytes:<n>"` (kein JPEG-Inhalt). **Am 23.12.: keine** `rhmi_setData`-Zeilen |
| **Browse-/Warteschlangen-Cover** | `BrowsePageView` / `EnqueuedView` — 90×90 bzw. 180×180 JPEG | wie oben |
| **Titelfeld / IC / Sidebar-Text** | `GlobalMetadata` — Textmodelle + `rhmi_triggerEvent` | **Events ja** (`rhmi_triggerEvent` 130× am 23.12.), **Textwerte** nicht als Klartext im Journal (nur indirekt über `setData` int-String — fehlte am 23.12.) |
| **Shuffle/Repeat/App-Logo** | **IMAGEDB**-`imageId` über `MusicImageIDs` | Historisch im Journal als `rhmi_setData` `resourceId:*` (14.12.-Anteil im kumulativen Log), nicht am Fahrtag 23.12. |
| **Spotify-Cover** | Spotify Web API / App Remote `imagesApi` → Bitmap | Nur bei **OAuth**; Journal: `UserNotAuthorizedException` |

### 4.2 Was **nicht** vollständig erfasst ist (Evidenzlücken)

1. **`rhmi_setData` am Fahrtag 23.12. = 0** — entweder kein Metadata/Cover-Redraw (Controller lieferte nichts), HU blieb auf OEM-Platzhalter, oder Playback-View nicht sichtbar/fokussiert. Das Journal **beweist nicht**, dass Cover **auf der HU** fehlten — nur dass die **Telefon-App keine Model-Updates** loggte.
2. **Kein JPEG-Artefakt** — labdbg speichert **keine** Cover-Binärdateien, nur `bytes:N` in `remoting-journal.jsonl`.
3. **IMAGEDB-Inhalt nicht aufgeschlüsselt** — 162 KiB Binär liegt vor, aber kein automatisches „Icon-ID → PNG“ im Inbox-Workflow (manuell / RHMI-Tooling).
4. **`rhmi_onHmiEvent` / `graphicalContext`** — Callbacks sind als **rohe `args`** im Journal; keine Auswertung wie bei iDriveLab `events.jsonl` → `menuTitle` / `GFXIDENTIFIER` muss per Script nachgezogen werden (23.12.: **kein** `INVALID`-Treffer in Stichprobe live-Journals).
5. **`screen-mirror-journal.jsonl`** — **nomap**-Build: weiter **nicht** vorhanden (Karten-VirtualDisplay).
6. **Etch-Rohbytes** (`packets.bin`) — nur iDriveLab, nicht AAIdrive (bewusst).

### 4.3 Haben wir „alles“ zum Thema RHMI & Menü?

| Stufe | Abdeckung |
|-------|-----------|
| **Autorisierung / SAS / Ressourcen-Digests** | **Ja** (sas-wire + RHMI-Blobs + Caps) |
| **Menü-Schale & statische Icons** | **Ja** (DESCRIPTION/IMAGEDB; Wire-Cache-Hit) |
| **Dynamische Medienliste (AM)** | **Ja** am 23.12. (Audible/VLC); Spotify bewusst AM-ausgeblendet |
| **AV-Kontext / Player-Anbindung** | **Ja** (Audible) |
| **Laufende Cover + Titel auf der Shell** | **Nicht** am 23.12. im Journal belegt (`setData`-Lücke) |
| **Spotify-Inhalt** | **Nein** bis OAuth (Fehler klassifiziert) |

Für eine **vollständige** Grafik-/Menü-Forensik bräuchte es entweder einen Fahrt-Schnitt **mit** `rhmi_setData` (`bytes:…` für Cover) oder gezieltes Logging (z. B. Model-IDs für Albumart in `LabRemotingLog`) — optionaler labdbg-Ausbau, kein Muss für den AM/AV-Durchbruch.

---

## 5. Spotify & YouTube

| App | Befund 23.12. |
|-----|----------------|
| **Spotify** | In Media-Sessions sichtbar; **46×** Connect-Fail: *Explicit user authorization is required* → **Musik → Berechtigungen** / OAuth abschließen (Dist hat API-Key, Nutzer-Token fehlt). |
| **YouTube** | Default `HIDDEN_MUSIC_APPS` (`com.google.android.youtube`) — erscheint grau/versteckt; Steuerung nur über Session wenn eingeblendet/gespielt ([22.12. Musik-Diagnose](lab-results-20261222-aaidrive-labdbg-music-diagnostics.md)). |

---

## 6. Empfehlungen nächster Lauf

1. **Ein** vollständiges Senden **nach** Fahrtende **oder** Auswertung **`074407`** (+ Archive) — nicht nur letztes Rotations-Segment.
2. **Spotify:** OAuth am Telefon, dann erneut F20 — erwarte `av_requestConnection` / weniger `spotify_connect_failed`, ggf. **kein** manuelles AM-Icon für Spotify (ID5).
3. Während Wiedergabe (Audible/Spotify): prüfen ob **`rhmi_setData`** mit `bytes:>` 5 000 auftaucht (Cover) — sonst MusicController-Metadaten debuggen.
4. Feld-APK auf **`18a19de`-labdbg** angleichen wenn Music-Fixes aus dem Dist-Build genutzt werden sollen.
5. Optional Host: `compare-aaidrive-idrivelab-inbox.sh` nur wenn parallel iDriveLab-Session **gleicher Tag** existiert (23.12. keine `session-*` in Inbox).

---

## 7. Verweise

- [22.12. AAIdrive Musik-Diagnose & Dist](lab-results-20261222-aaidrive-labdbg-music-diagnostics.md)
- [DEVELOPER-RHMI-GRAPHICS.md](../DEVELOPER-RHMI-GRAPHICS.md) — DESCRIPTION / IMAGEDATA / Mirror
- [DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION.md](../DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION.md)
- AAIdrive: `docs/lab-music-diagnostics.md`, `scripts/analyze-lab-music-journal.py`

**Analyseroutine (dedupl. Tagesauswertung):** Inbox-Pfade `aaidrive-lab-20261223-*`; Schwerpunktjournal `074407/remoting-journal.jsonl` für Zeitleiste 07:42Z; Musik-Skript auf `--since 2026-12-23`.