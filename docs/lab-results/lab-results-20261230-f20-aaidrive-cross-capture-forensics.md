# F20 HU — gemeinsame Timeline und Diff der AAIdrive-Captures (30.12.2026)

**Stand:** 30.12.2026  
**Primärquelle:** [`docs/examples/f20-field-20261230-aaidrive-hu-captures/`](../examples/f20-field-20261230-aaidrive-hu-captures/)  
**Maschinenlesbar:** [`cross-capture-timeline.json`](../examples/f20-field-20261230-aaidrive-hu-captures/cross-capture-timeline.json), [`cross-capture-diff.json`](../examples/f20-field-20261230-aaidrive-hu-captures/cross-capture-diff.json), [`cross-capture-models.json`](../examples/f20-field-20261230-aaidrive-hu-captures/cross-capture-models.json), [`cross-capture-handles.json`](../examples/f20-field-20261230-aaidrive-hu-captures/cross-capture-handles.json), [`cross-capture-evidence.json`](../examples/f20-field-20261230-aaidrive-hu-captures/cross-capture-evidence.json)  
**Vertiefung (Desk, P0–P2):** [Forensik Runde 2](lab-results-20261230-f20-aaidrive-capture-forensic-round2.md) · [`forensic-round2-deep.json`](../examples/f20-field-20261230-aaidrive-hu-captures/forensic-round2-deep.json)
**App:** `me.hufman.androidautoidrive.labdbg` `untagged-11-01e11e7-dirty-labdbg`, Commit `01e11e7`, Flavor `nomapNonalyticsFull`

Die Capture-ID im Auftrag `CAP-20261230-005` entspricht im Bundle der ID `005`.

Zeitstempel in allen drei `capture.jsonl` haben Sekundenauflösung. Zeitliche Nähe innerhalb derselben Sekunde ist Korrelation, keine gemessene Reihenfolge unterhalb der Sekunde. `rpc_in` und `rpc_out` spiegeln RHMI-, AV- und AM-Aufrufe und sind in der Timeline ausgelassen.

---

## 1. Executive Summary

Die drei HU-Captures zeigen zwei verschiedene Wege in dieselbe ID5-Music-Shell auf RHMI-Handle **24** (`me.hufman.androidautoidrive.music`).

- **Spotify** erscheint in `005` zuerst als MediaSession `com.spotify.music`. Danach schreibt Handle 24 die Modelle 445/446/447, 451/452/462, Toolbar 458 und Cover **456**. `am_registerApp` für Spotify kommt in diesem Capture nicht vor. `spotifyExcludedFromAm` wird `true`, während `registered` leer bleibt. AV folgt später: `av_requestConnection` auf AV-Handle 1, dann `av_connectionGranted` und `AV_PLAYERSTATE_PLAY`.
- **YouTube** wird in `005` per `am_registerApp` auf AM-Handle 1 registriert. In derselben Sekunde wechseln Handle-24-Modelle 444/445/447 und Cover 456 auf YouTube-Metadaten. CDS `visibleContext` **50030** trägt dabei `menuTitle` `YouTube`.
- **Audible** erscheint in `143741` als MediaSession und wird per `am_registerApp` auf AM-Handle 1 registriert. Die App-Liste 515 nimmt `Audible` auf. Danach schreibt Handle 24 dieselben Music-Shell-Modelle. In diesem Capture wurde kein `av_requestConnection` beobachtet.
- **Screen Mirroring:** HUMAN-OBSERVED ist die App auf der HU sichtbar gewesen. F20-MEASURED in `143542` sind Handle 26, Modelle 512/513, die Texte `Grant mirroring permission` und `Screen mirroring not ready`, sowie CDS `visibleContext` **50062** mit `menuTitle` `Screen Mirroring`. Im Capture gibt es kein `resourceData`, kein JPEG und kein Modell 531. Wo die sichtbaren Frames transportiert oder geloggt wurden, bleibt UNKNOWN.

`visibleContext` 50030 ist in diesen Captures die Online-Entertainment-Seite. Der App-Name steht in `menuTitle`, nicht allein im Kontextwert.

---

## 2. Dataset / Provenance

| Capture | Kommentar | UTC | Events | RHMI_DATA | Rolle |
|---------|-----------|-----|--------|-----------|--------|
| `005` | echte HU | 14:27:53–14:31:21 | 5037 | 1931 | Spotify, dann YouTube |
| `CAP-20261230-143542` | screen mirroring | 14:35:42–14:36:18 | 598 | 264 | Mirror-Fenster, parallel Spotify-Shell |
| `CAP-20261230-143741` | audible | 14:37:41–14:39:38 | 2387 | 906 | Spotify-Vorphase, dann Audible |

Geprüft je Bundle: `capture.jsonl`, `metadata.json`, `summary.json`, `cds/events.jsonl`, `resources/rhmi/*`. Ein Verzeichnis `mirror/` und `screen-mirror-journal.jsonl` fehlen in allen drei Bundles. `005` hat zusätzlich `audio/relevant-events.jsonl`; die AV-Zeilen dort stimmen mit den `AV_CALL`-Events überein.

Die drei Fenster überlappen nicht. Lücken zwischen 14:31:21 und 14:35:42 sowie zwischen 14:36:18 und 14:37:41 sind nicht aufgezeichnet.

Sim-Captures `CAP-20261230-7T-SPOTIFY`, `CAP-20261230-7T-MIRROR-V3`, `CAP-20261230-7T-SCREEN-MIRROR-TEST` und `CAP-20261230-7T-SCREEN-MIRROR-TEST2` sind nur Vergleichsmaterial. Vorhandene Einzelberichte wurden gegen die Rohdaten geprüft und an mehreren Stellen präzisiert.

---

## 3. Global Timeline

Die normalisierte Timeline liegt in `cross-capture-timeline.json` (4346 Einträge inklusive einer HUMAN_OBSERVATION-Zeile ohne Zeitstempel).

Verdichtete Kette, nur gemessene Übergänge:

| UTC | Capture | Layer | Beobachtung |
|-----|---------|-------|-------------|
| 14:28:05 | 005 | RHMI | Handle 24, Ident `me.hufman.androidautoidrive.music`; Modell 515 = `<Keine Apps>` |
| 14:28:24 | 005 | MEDIA_SESSION | `com.spotify.music` |
| 14:28:34 | 005 | AM | `am_sync`: `spotifyExcludedFromAm=true`, `registered=[]`; Modell 515 = `Spotify` |
| 14:28:35 | 005 | CDS | `entertainment.multimedia`: They Don't Care About Us / Beast In Black / Dark Connection / source 34 |
| 14:28:35 | 005 | RHMI_DATA | Handle 24: 454/455 PNG 65×51, 458, 445/446/447, Cover 456 JPEG 320×320 23132 B |
| 14:29:06 | 005 | AV | `av_requestConnection` Handle 1, `AV_CONNECTION_TYPE_ENTERTAINMENT` |
| 14:29:07 | 005 | AV | `av_requestPlayerState` PLAY, `av_connectionGranted`, `av_playerStateChanged` PLAY |
| 14:29:07 | 005 | CDS | Multimedia geleert: Titel/Artist/Album leer, source 0 |
| 14:30:35 | 005 | MEDIA_SESSION | `com.spotify.music` und `com.google.android.youtube` |
| 14:30:40 | 005 | AM | `am_registerApp` Handle 1, YouTube |
| 14:30:40 | 005 | RHMI_DATA | 444=`YouTube`, 445=`Jan-Keno Janssen`, 447=`Da kommt was auf uns zu`, Cover 456 PNG 66409 B |
| 14:30:48 | 005 | CDS | visibleContext 50030, menuTitle `YouTube` |
| 14:31:12 | 005 | AM | `am_dispose` Handle 1; Music-Shell kehrt zu Dynazty / Heartless Madness zurück |
| 14:31:13 | 005 | AM | `am_create` liefert Handle 2 |
| 14:35:42 | 143542 | RHMI | Handle 26 `rhmi_setProperty`; Handle 24 spielt Heartless Madness weiter |
| 14:35:47 | 143542 | CDS | visibleContext 50062, menuTitle `Screen Mirroring`, appType 4 |
| 14:35:47 | 143542 | RHMI_DATA | Handle 26: 513 `Screen mirroring not ready`, 512 `Grant mirroring permission` |
| 14:37:41 | 143741 | RHMI_DATA | Handle 24: Eluveitie / Origins / The Call of the Mountains; 515=`Spotify` |
| 14:37:53 | 143741 | MEDIA_SESSION | `com.audible.application` und `com.spotify.music` |
| 14:37:54 | 143741 | AM | `am_registerApp` Handle 1, Audible; 515=`Audible \| Spotify` |
| 14:38:05 | 143741 | CDS | visibleContext 50030, menuTitle noch `Spotify` |
| 14:38:05–14:38:07 | 143741 | RHMI_DATA | 444=`Audible`, Kapitel 17 / Jussi Adler-Olsen / Erbarmen, Cover 456 |
| 14:38:33 | 143741 | CDS | visibleContext 50030, menuTitle `Audible` |
| 14:39:11 | 143741 | RHMI_DATA | Music-Shell wieder Eluveitie / The Call of the Mountains |

---

## 4. Spotify

### 4.1 MediaSession

In `005` ist `media_sessions` um 14:28:05 noch leer. Um 14:28:24 steht `com.spotify.music` mit `notificationListenerGranted=true`. **F20-MEASURED.**

### 4.2 CDS

Um 14:28:35 meldet `entertainment.multimedia` Titel, Artist, Album und `source` 34. Das ist das einzige befüllte Multimedia-Event in `005`. Um 14:29:07, in derselben Sekunde wie AV PLAY, sind Titel, Artist und Album leer und `source` 0. **F20-MEASURED.**

`visibleContext` 50030 erscheint ab 14:29:06 zuerst ohne Titel, ab 14:29:35 mit `menuTitle` `Spotify`. **F20-MEASURED.**

### 4.3 AV

Nur `005` enthält AV-Events, alle auf AV-Handle 1 und `AV_CONNECTION_TYPE_ENTERTAINMENT`:

| UTC | Methode | Richtung im Capture |
|-----|---------|---------------------|
| 14:29:06 | `av_requestConnection` | outbound (`rpc_out` source `av`) |
| 14:29:07 | `av_requestPlayerState` PLAY | inbound (`hu_callback`) |
| 14:29:07 | `av_connectionGranted` | inbound |
| 14:29:07 | `av_playerStateChanged` PLAY | outbound |

`av_requestContext` kommt nicht vor. PAUSE und STOP kommen nicht vor. **F20-MEASURED.**

Die Music-Shell schreibt Now-Playing schon um 14:28:35, 31 Sekunden vor `av_requestConnection`. AV ist in diesem Capture nicht der erste sichtbare Spotify-Schritt. **F20-MEASURED** für die Reihenfolge; die Ursache der Verzögerung ist UNKNOWN.

### 4.4 RHMI

Handle 24 trägt ab 14:28:35 die Music-Shell. Cover ist Modell **456**, 320×320. 454 und 455 sind je einmal 65×51 PNG. Toolbar 458 enthält `Zurück`, den Titel und `Nächster`. **F20-MEASURED.**

### 4.5 AM

In `005` gibt es kein `am_registerApp` mit einer Spotify-App-ID. Um 14:28:34 setzt `am_sync` `validCount=1`, `amRegisterCount=0`, `spotifyExcludedFromAm=true`, `registered=[]`. Gleichzeitig wechselt Modell 515 von `<Keine Apps>` auf `Spotify`. **F20-MEASURED.**

Welche interne Zuordnung `validCount=1` ohne Register-Eintrag erzeugt, steht nicht im Capture. **UNKNOWN.** Die App-Liste 515 ist der gemessene RHMI-Ort, an dem Spotify in der HU-Liste erscheint.

SIM-MEASURED: `CAP-20261230-7T-SPOTIFY` registriert `androidautoidrive.com.spotify.music` per `am_registerApp` auf Handle 12, mit `id5Playback=false` und `spotifyExcludedFromAm=false`. Das ist Desk-Sim, kein F20-Befund.

---

## 5. YouTube

### 5.1 AM

`005` 14:30:40, `am_registerApp`:

| Feld | Wert |
|------|------|
| AM-Handle | 1 |
| App-ID | `androidautoidrive.com.google.android.youtube` |
| imageId / Key 0 | 145 |
| Name | YouTube |
| Icon | PNG 48×48, 735 B, SHA256 `80917fc9…6d4a` |
| Kategorie | Multimedia |
| Key 5 | 464 |
| Rückgabewert | im `AM_CALL` nicht enthalten |

Direkt danach `am_sync`: `amRegisterCount=1`, `registered` enthält YouTube, `spotifyExcludedFromAm` bleibt `true`. `am_onAppEvent` kommt in `005` nicht vor. Um 14:31:12 folgen `am_removeAppEventHandler` und `am_dispose` für Handle 1. **F20-MEASURED.**

### 5.2 CDS

YouTube steht schon um 14:30:35 in `media_sessions`. CDS `menuTitle` `YouTube` auf visibleContext 50030 kommt um 14:30:48, acht Sekunden nach `am_registerApp`. **F20-MEASURED.**

### 5.3 RHMI

Um 14:30:40, dieselbe Sekunde wie `am_registerApp`, setzt Handle 24 Modell 444 auf `YouTube`, 445 auf `Jan-Keno Janssen`, 447 auf `Da kommt was auf uns zu`, Cover 456 auf PNG 320×320 66409 B. Modell 655 folgt um 14:30:41, Modell 515 um 14:30:46 mit `Spotify | YouTube`, Modell 551 um 14:30:55 mit `YouTube`. **F20-MEASURED.**

### 5.4 AV / MediaSession

Nach dem YouTube-Register gibt es in `005` kein weiteres AV-Event. YouTube ist als MediaSession sichtbar. Ein YouTube-AV-Pfad ist in diesem Capture nicht aufgezeichnet. **F20-MEASURED** als Abwesenheit.

YouTube läuft in `005` über AM-Registrierung und danach über dieselbe Handle-24-Music-Shell. Spotify läuft in demselben Capture ohne `am_registerApp`, mit MediaSession, RHMI-Liste 515 und später AV. **F20-MEASURED** für diese Capture. Keine Verallgemeinerung auf andere Builds.

---

## 6. Audible

### 6.1 AM

`143741` 14:37:54, `am_registerApp`: Handle 1, App-ID `androidautoidrive.com.audible.application`, imageId 145, Name Audible, Icon PNG 48×48 2800 B SHA256 `0adb1c48…a88e`, Kategorie Multimedia, Key 5 = **607**. Rückgabewert fehlt im `AM_CALL`. Danach `am_sync` mit Audible in `registered`. **F20-MEASURED.**

Key 5 ist bei YouTube 464 und bei Audible 607. Die Bedeutung dieses Keys ist in diesen Captures nicht aufgelöst. **UNKNOWN.**

### 6.2 CDS

`143741` enthält kein `entertainment.multimedia`. CDS beginnt in diesem Bundle erst um 14:38:05 mit visibleContext 50030 und `menuTitle` `Spotify`. `menuTitle` `Audible` kommt um 14:38:33. Um 14:38:25 steht `Kapitel -` auf visibleContext 50035. **F20-MEASURED.**

### 6.3 RHMI

Vor dem Register, ab 14:37:41, zeigt Handle 24 die Spotify-Vorphase: Eluveitie, Origins, The Call of the Mountains, 515=`Spotify`. Um 14:37:54 wird 515 zu `Audible | Spotify`. Ab 14:38:05 wechselt die Shell auf Audible-Metadaten und Cover 456. Um 14:39:11 kehren Eluveitie und The Call of the Mountains zurück. Um 14:39:28 folgen DIAMANTE / Like a Prayer. **F20-MEASURED.**

454 und 455 kommen in `143741` nicht vor. 551 kommt nicht vor. 444 und 655 tragen `Audible` bzw. später wieder `Spotify`.

### 6.4 AV / MediaSession

In `143741` gibt es keine `AV_CALL`. In diesem Capture wurde kein `av_requestConnection` in der Audible-Phase beobachtet. **F20-MEASURED.**

MediaSession zeigt ab 14:37:53 `com.audible.application` zusammen mit `com.spotify.music`. Ein Player-State für Audible steht nicht als AV-Event im Capture. **UNKNOWN.**

---

## 7. Spotify vs Audible vs YouTube

| Layer | Spotify in `005` | Audible in `143741` | YouTube in `005` | Unterschied |
|-------|------------------|---------------------|------------------|-------------|
| MediaSession | `com.spotify.music` ab 14:28:24 | `com.audible.application` ab 14:37:53, Spotify bleibt parallel | `com.google.android.youtube` ab 14:30:35 | alle drei als Package sichtbar |
| AM registration | kein `am_registerApp` | `am_registerApp` 14:37:54 | `am_registerApp` 14:30:40 | Spotify ohne AM-Register in diesem Capture |
| AM handle | — | 1 | 1 | YouTube und Audible nutzen AM-Handle 1 in getrennten Captures |
| AV request | 14:29:06, Handle 1 | nicht beobachtet | nach Register nicht beobachtet | nur Spotify-Phase in `005` |
| AV granted | 14:29:07 | nicht beobachtet | nicht beobachtet | nur Spotify-Phase in `005` |
| CDS multimedia | 14:28:35 befüllt, 14:29:07 geleert | kein `entertainment.multimedia` | kein eigenes Multimedia-Event nach Register | CDS-Multimedia nur in der Spotify-Phase von `005` |
| RHMI handle | 24 | 24 | 24 | gemeinsame Music-Shell |
| App list | 515 `Spotify` ab 14:28:34 | 515 `Audible \| Spotify` ab 14:37:54 | 515 `Spotify \| YouTube` ab 14:30:46 | 515 nimmt den Anzeigenamen auf |
| Now Playing | 445/446/447 | 445/446/447, Kapitel als Artist-Text | 445/447, Album leer | gleiche Modelle, anderer Inhalt |
| Cover | 456, einmal auch 454/455 | 456 | 456 als PNG | 456 ist das große Cover |
| Toolbar | 458 | 458 | 458 weiter aktiv | gemeinsame Toolbar |
| Errors | `spotify_connect_failed` / `UserNotAuthorizedException` | derselbe Spotify-Webfehler um 14:39:16 | kein eigener Fehler | Web-API, nicht RHMI |

Gemeinsame ID5-Music-Shell in diesen Captures: RHMI-Handle 24, Ident `me.hufman.androidautoidrive.music`, Modelle 445/446/447, 451/452/462, 456, 458. Quellspezifisch sind MediaSession-Package, AM-Register für YouTube und Audible, AV nur in der Spotify-Phase von `005`, und die Anzeigenamen in 515/444/655.

---

## 8. Screen Mirroring

### 8.1 Human Observation

**HUMAN-OBSERVED:** Screen Mirroring hat auf dem F20 funktioniert. Die App wurde auf der HU sichtbar dargestellt.

Diese Beobachtung hat keinen Zeitstempel und ist nicht als Event in `143542` enthalten. Sie wird in der Timeline als eigene Zeile ohne UTC geführt.

### 8.2 CDS

`143542` 14:35:47: `visibleContext` 50062, `menuTitle` `Screen Mirroring`, `appType` 4. Derselbe Kontext kommt erneut um 14:35:53 und 14:36:13. Dazwischen liegen ConnectedDrive, Media/Radio und Bluetooth. **F20-MEASURED.**

50062 kommt in `005` und `143741` nicht vor. Ob 50062 ein stabiler Mirror-Identifikator über weitere Fahrten ist, ist mit einem Capture nicht entschieden. **INFERENCE** nur für dieses Fenster.

### 8.3 Add-on RHMI

Handle 26 ist ab Capture-Start aktiv. Um 14:35:42 setzt `rhmi_setProperty` Property 3 auf Komponenten 81, 82, 83, 84 = false und 77, 79 = true. Parallel läuft Handle 24 mit Heartless Madness. **F20-MEASURED.**

### 8.4 Handle 26

Handle 26 kommt in allen drei Captures vor, überwiegend als `rhmi_triggerEvent` eventId 1. Nur `143542` schreibt auf Handle 26 die Modelle 511, 512, 513, 521 und 563. In `005` und `143741` gibt es auf Handle 26 kein `rhmi_setData`. Handle 26 allein ist deshalb kein Beleg für eine sichtbare Mirror-Seite. **F20-MEASURED.**

### 8.5 Models 512/513

| UTC | Seq | Modell | Wert |
|-----|-----|--------|------|
| 14:35:47 | 114 | 513 | `Screen mirroring not ready` |
| 14:35:47 | 116 | 512 | `Grant mirroring permission` |

Je einmal. Dazu 511 = 0 und IMAGEID 122 auf 521 und 563. **F20-MEASURED.**

### 8.6 Image/Frame search

In `143542` `capture.jsonl`:

| Suche | Treffer |
|-------|---------|
| `resourceData` / IMAGEDATA | 0 |
| `image/jpeg` / `image/png` | 0 |
| modelId 531 | 0 |
| `byteLength` | nur in anderen Feldern, keine Bildpayload auf RHMI_DATA |
| RHMI_DATA valueKind | string, dataTable, bool, resourceId, int |

Histogramm der extrahierten Dateien unter `resources/rhmi/`: 37 Dateien, alle 354 B, PNG-Magic `89504e47`, Dateiname `*-bg-m458-r1-c1.bin`. Das sind Toolbar-Zellen von Modell 458 auf Handle 24, keine Mirror-Frames.

`143542` enthält damit weder große noch kleine Mirror-IMAGEDATA. Vorhanden sind Permission-Texte, IMAGEID 122, Property-Schalter auf Handle 26, CDS 50062 und die parallele Spotify-Shell.

### 8.7 Historical Model 531 comparison

SOURCE-DOCUMENTATION, Forensic Review 26.12.: der dokumentierte Add-on-Pfad ist `RaImageModel` 531 → IMAGEDATA → `rhmi_setData`. Derselbe Review hält fest, dass Modell 531 am F20 damals nicht als Wire-Fakt belegt war, und dass Modell 456 das Basic-Cover ist, nicht Mirror 531.

Im aktuellen F20-Capture ist 531 nicht vorhanden. Der historische Pfad bleibt die dokumentierte Erwartung. Er ist durch `143542` weder bestätigt noch als Transport widerlegt.

### 8.8 Capture-vs-HU discrepancy

| Aussage | Klasse |
|---------|--------|
| Die App war über Screen Mirroring auf der HU sichtbar | HUMAN-OBSERVED |
| Handle 26 aktiv, Modelle 512/513, Permission-/Ready-Texte, CDS Screen Mirroring | F20-MEASURED |
| Keine IMAGEDATA-Bursts und keine kleinen Mirror-Frames in `143542` | F20-MEASURED |
| Wo die dargestellten Frames dieses Laufs aufgezeichnet wurden | UNKNOWN |
| Historischer Pfad RaImageModel / IMAGEDATA / 531 | SOURCE-DOCUMENTATION |
| Die Lücke ist eine Logging-Lücke und keine Transport-Lücke | INFERENCE |

Zwei Lesarten bleiben offen: das Capture-Fenster von 36 Sekunden endet im Permission-/Ready-Zustand, und die sichtbare Spiegelung lag außerhalb dieses Fensters; oder die Spiegelung lief in diesem Fenster und der Logger hat die Frame-Payloads nicht geschrieben. Das Capture allein trennt diese Lesarten nicht.

---

## 9. RHMI Model Diff

Vollständige Frequenzen stehen in `cross-capture-models.json`. Auszug der geforderten Modelle:

| modelId | Captures | Handle | valueKind | Inhalt | Frequenz |
|---------|----------|--------|-----------|--------|----------|
| 515 | 005, 143741 | 24 | DATA_TABLE | `<Keine Apps>`, `Spotify`, `Spotify \| YouTube`, `Audible \| Spotify` | 50 / 31 |
| 445 | alle drei | 24 | TEXT | Artist bzw. Kapitel | 188 / 37 / 90 |
| 446 | alle drei | 24 | TEXT | Album bzw. Autor | 188 / 37 / 90 |
| 447 | alle drei | 24 | TEXT | Titel | 188 / 37 / 90 |
| 458 | alle drei | 24 | DATA_TABLE | Zurück / Titel / Nächster, IMAGEID-Zellen | 206 / 37 / 102 |
| 451 | alle drei | 24 | TEXT | Laufzeit | 188 / 37 / 90 |
| 452 | alle drei | 24 | TEXT | Restzeit | 188 / 37 / 90 |
| 454 | nur 005 | 24 | IMAGEDATA | PNG 65×51, 422 B | 1 |
| 455 | nur 005 | 24 | IMAGEDATA | PNG 65×51, 864 B | 1 |
| 456 | 005, 143741 | 24 | IMAGEDATA | Cover 320×320, JPEG oder PNG | 7 / 6 |
| 462 | alle drei | 24 | TEXT | Fortschritt, z. B. `0.65` | 188 / 37 / 90 |
| 466 | nur 005 | 24 | TEXT | `Durchsuchen` | 1 |
| 444 | 005, 143741 | 24 | TEXT | `Spotify` / `YouTube` / `Audible` | 3 / 2 |
| 655 | 005, 143741 | 24 | TEXT | dieselben Quellnamen | 3 / 2 |
| 551 | nur 005 | 24 | TEXT | `Spotify` / `YouTube` | 3 |
| 512 | nur 143542 | 26 | TEXT | `Grant mirroring permission` | 1 |
| 513 | nur 143542 | 26 | TEXT | `Screen mirroring not ready` | 1 |
| 531 | keines | — | — | nicht gesetzt | 0 |

Quellenabhängig in diesen Captures sind die Texte auf 444, 515, 551, 655 und die Mirror-Texte 512/513. Die Music-Shell-Modelle 445–447, 451, 452, 456, 458 und 462 tragen wechselnde Quelleninhalte auf demselben Handle.

---

## 10. Handle Diff

| Capture | Ebene | Handle | Verwendung in diesem Capture | Spanne UTC |
|---------|-------|--------|------------------------------|------------|
| 005 | RHMI | 24 | Music-Shell, Ident `me.hufman.androidautoidrive.music` | 14:28:05–14:31:20 |
| 005 | RHMI | 26 | nur `rhmi_triggerEvent` | 14:28:16–14:31:13 |
| 005 | AV | 1 | Entertainment-Verbindung | 14:29:06–14:29:07 |
| 005 | AM | 1 | YouTube `am_registerApp`, später dispose | 14:30:40–14:31:12 |
| 005 | AM | 2 | `am_create` Rückgabe 2, Handler `me.hufman.androidautoidrive.music` | 14:31:13 |
| 143542 | RHMI | 24 | Spotify-Now-Playing Heartless Madness | 14:35:42–14:36:18 |
| 143542 | RHMI | 26 | Mirror-Properties, 512/513, Trigger | 14:35:42–14:36:14 |
| 143741 | RHMI | 24 | Music-Shell Spotify und Audible | 14:37:41–14:39:38 |
| 143741 | RHMI | 26 | nur `rhmi_triggerEvent` | 14:37:54–14:39:32 |
| 143741 | AM | 1 | Audible `am_registerApp` | 14:37:54 |

In `005` ist die Zahl 1 sowohl AV-Handle als auch später AM-Handle. Die Nummer allein identifiziert keine App. RHMI-Handle 24 bleibt über Spotify, YouTube und Audible dieselbe Music-Shell. RHMI-Handle 26 läuft parallel, schreibt Mirror-Modelle aber nur im Mirror-Capture.

`rhmi_create` für Handle 24 oder 26 liegt vor den Capture-Starts. Die Erzeugung dieser RHMI-Handles ist in den drei Fenstern nicht enthalten. **UNKNOWN.**

---

## 11. AM Diff

| App | AM in diesen Captures |
|-----|------------------------|
| Spotify | kein `am_registerApp`; `am_sync` mit `spotifyExcludedFromAm=true` und leerem `registered` |
| YouTube | `am_registerApp` Handle 1 in `005` |
| Audible | `am_registerApp` Handle 1 in `143741` |
| Screen Mirror | kein `am_registerApp`, kein App-ID-String `screenmirror` in `143542` |

`am_create` ist in `005` erst um 14:31:13 sichtbar, nach `am_dispose` von Handle 1. Der AM-Handle für das YouTube-Register um 14:30:40 war zu Capture-Beginn schon vorhanden. **F20-MEASURED.**

In diesen Captures brauchen YouTube und Audible eine eigene AM-Registrierung. Spotify liefert die HU-Präsenz über MediaSession, Modell 515 und die Music-Shell, ohne AM-Register. Screen Mirroring zeigt in `143542` keine AM-Registrierung.

---

## 12. AV / Audio Diff

| Quelle | AV in diesen Captures |
|--------|------------------------|
| Spotify, `005` | request, grant, PLAY auf AV-Handle 1 |
| YouTube, `005` | kein AV-Event nach dem Register |
| Audible, `143741` | kein `av_requestConnection` beobachtet |
| Mirror, `143542` | kein AV-Event |

Der belastbare Audio-Befund gilt nur für die Spotify-Phase in `005`: AV Entertainment auf Handle 1 mit PLAY. Für Audible und YouTube ist nur die Abwesenheit von AV-Events in den jeweiligen Captures gemessen.

---

## 13. CDS Diff

| Capture | Property | Beobachtete Wechsel |
|---------|----------|---------------------|
| 005 | `entertainment.multimedia` | 14:28:35 Spotify-Metadaten source 34; 14:29:07 leer source 0 |
| 005 | `hmi.graphicalContext` | u. a. 50034 `Apps`, 50030 `Spotify` dann `YouTube`, 50040 `Durchsuchen`, 50042 `Aktionen`, 50035 `Play Queue` |
| 143741 | `hmi.graphicalContext` | 50030 `Spotify` dann `Audible`, 50035 `Kapitel` und `Play Queue`, 50034 `Apps` |
| 143741 | `entertainment.multimedia` | nicht vorhanden |
| 143542 | `hmi.graphicalContext` | 50062 `Screen Mirroring` appType 4, außerdem 20, 50, 1013, 1246 |
| 143542 | `hmi.tts` | `{"error":401}` |

CDS ist eine HU-Beobachtungsebene für den sichtbaren Kontext. `menuTitle` unterscheidet Spotify, YouTube und Audible auf demselben visibleContext 50030. `entertainment.multimedia` ist in diesen drei Bundles nur in `005` und nur zweimal vorhanden. Für Audible und YouTube trägt RHMI die Now-Playing-Texte, nicht CDS-Multimedia.

---

## 14. Error Analysis

| Capture | UTC | Ereignis | Ebene |
|---------|-----|----------|-------|
| 005 | 14:28:20, 14:28:25 zweimal, 14:28:35, 14:28:55, 14:31:13 | `spotify_connect_failed`, `UserNotAuthorizedException` | WEB API |
| 143741 | 14:39:16 | derselbe Spotify-Webfehler | WEB API |
| 143542 | 14:35:44 | CDS `hmi.tts` error 401 | CDS |

Der Spotify-Webfehler liegt parallel zur laufenden MediaSession und zur Music-Shell. Er ist kein RHMI-Fehler und kein HU-Verbindungsfehler. AM-, AV- und RHMI-Aufrufe in diesen Captures tragen kein Fehlerfeld. **F20-MEASURED.**

---

## 15. Capture Integrity

| Capture | Start/Stop | Sequenz | metadata.eventCount | CDS-Datei = CDS_EVENT | Artefakt-Referenzen |
|---------|------------|---------|---------------------|------------------------|---------------------|
| 005 | ja | lückenlos 1–5037 | 5037 | 210 = 210 | 274/274 |
| 143542 | ja | lückenlos 1–598 | 598 | 39 = 39 | 37/37 |
| 143741 | ja | lückenlos 1–2387 | 2387 | 86 = 86 | 157 Referenzen, 154 Dateien |

`143741` referenziert `resources/rhmi/97-bg-m458-r1-c1.bin`, `98-bg-m458-r1-c1.bin` und `99-bg-m458-r1-c1.bin`. Die Dateien fehlen. Der referenzierte SHA256 `6ed93a6cfd3e1d7510af46d0154eba5e17abf3ddda1be4a0ef42efed781d9c82` liegt als 354-Byte-PNG unter anderen Dateinamen derselben Aufnahme. Klassifikation: **CAPTURE_ARTIFACT_REFERENCE_BUG**. Kein Payloadverlust.

Empfehlung für den Exporter: nach `CAPTURE_STOP` alle Artifact-Referenzen gegen den Dateibaum prüfen und das Bundle bei fehlenden Referenzen als `artifact_integrity_warning` markieren.

Die neue Capture-Version schreibt Start, Stop, lückenlose Sequenzen, CDS und RHMI_DATA mit Modell, Handle und Bildmetadaten. Zeitstempel bleiben auf Sekunden begrenzt. Mirror-Frames sind in `143542` nicht als Payload enthalten. Ob das am Logger oder am kurzen Permission-Fenster liegt, ist UNKNOWN.

---

## 16. Evidence Classification

Die Einzelclaims stehen in `cross-capture-evidence.json`. Kurzfassung:

- **F20-MEASURED:** Spotify ohne `am_registerApp` in `005`; YouTube- und Audible-Register; Music-Shell auf Handle 24; Cover 456; AV nur in der Spotify-Phase von `005`; Mirror-Permission auf Handle 26; keine IMAGEDATA in `143542`; Artifact-Referenzfehler in `143741`.
- **HUMAN-OBSERVED:** Screen Mirroring bzw. die App war auf der HU sichtbar.
- **SIM-MEASURED:** Desk-Sim registriert Spotify per `am_registerApp`.
- **SOURCE-DOCUMENTATION:** historischer Mirror-Pfad über RaImageModel 531 und IMAGEDATA.
- **INFERENCE:** die fehlenden Mirror-Frames können eine Logging-Lücke sein.
- **UNKNOWN:** Frame-Transport des sichtbaren Mirror-Laufs; Bedeutung von AM-Key 5; Erzeugung der RHMI-Handles vor Capture-Start.
- **REJECTED:** „Screen Mirroring wurde nicht nachgewiesen.“ „Audible benutzt AV nicht.“ „visibleContext 50030 ist ein YouTube-Identifikator.“

---

## 17. Confirmed Findings

- Handle 24 ist in allen drei Captures die Music-Shell, Ident in `005` und `143741` `me.hufman.androidautoidrive.music`.
- Now-Playing läuft über 445/446/447, Zeiten über 451/452/462, Toolbar über 458.
- Das große Cover ist Modell 456, 320×320.
- YouTube und Audible werden in diesen Captures per `am_registerApp` registriert.
- Spotify erscheint in `005` ohne `am_registerApp`, mit MediaSession und Modell 515.
- CDS `menuTitle` folgt der geöffneten Quelle, auch wenn `visibleContext` 50030 gleich bleibt.

---

## 18. Corrected / Refined Findings

- Cover in diesen Captures ist 456. 454/455 sind in `005` kleine 65×51-PNGs, nicht das 320×320-Cover.
- `visibleContext` 50030 ist die gemeinsame Online-Entertainment-Seite für Spotify, YouTube und Audible. Der bisherige Berichtstext, der 50030 mit YouTube-Fokus gleichsetzt, ist zu eng.
- Handle 26 ist nicht nur im Mirror-Capture aktiv. Ohne 512/513 ist Handle 26 kein Mirror-Seitenbeleg.
- `am_registerApp` speichert in diesen Bundles keinen Rückgabewert.
- In `005` wird AM-Handle 1 nach YouTube disposed und durch Handle 2 ersetzt.
- AV startet in `005` erst nach dem ersten RHMI-Now-Playing.
- CDS `entertainment.multimedia` fehlt in `143741` und `143542`.

---

## 19. Rejected Findings

- „Screen Mirroring wurde nicht nachgewiesen.“ Die HU-Sichtbarkeit ist HUMAN-OBSERVED. Gemessen ist der Permission-Zustand und das Fehlen von Frame-Payloads im Capture.
- „Audible benutzt AV nicht.“ Gemessen ist nur: in `143741` wurde kein `av_requestConnection` beobachtet.
- „visibleContext 50030 bedeutet YouTube.“ Derselbe Wert trägt `menuTitle` Spotify und Audible.
- „Handle-Nummer 1 ist eine App.“ In `005` ist 1 zuerst AV-Handle und später AM-Handle.

---

## 20. Remaining Unknowns

- Wo die sichtbar dargestellten Mirror-Frames dieses F20-Laufs transportiert oder geloggt wurden.
- Ob das 36-Sekunden-Fenster `143542` die sichtbare Spiegelung überhaupt enthält.
- Ob Audible oder YouTube auf dem F20 einen AV-Pfad nutzen, der in diesen Fenstern nicht vorkommt.
- Warum `am_sync` für Spotify `validCount=1` setzt, während `registered` leer bleibt.
- Bedeutung von AM-Register-Key 5 (464 bei YouTube, 607 bei Audible).
- Ob `rhmi_setData` für Modell 531 in einem längeren Mirror-Lauf erscheint.

---

## 21. Minimal Next-Test Plan

Keine neuen Tests, solange die vorhandenen Captures die offenen Punkte schon enthalten könnten. Die folgenden drei Punkte sind die verbleibenden Messlücken:

1. Ein Mirror-Capture, das den HUMAN-OBSERVED sichtbaren Spiegelzustand zeitlich einschließt, mit unverändertem Logger. Danach prüfen, ob Modell 531 oder eine andere IMAGEDATA-Payload erscheint.
2. Falls dieser Lauf wieder keine Frame-Payload enthält, obwohl die HU das Bild zeigt: Logger um die tatsächlich gesendete `rhmi_setData`-Payload für das Mirror-Image erweitern. Das ist eine Logging-Frage, kein neuer UI-Test.
3. Ein Audible-Fenster, das lang genug ist, um AV-Events zu sehen oder ihr Ausbleiben bei laufendem Hörbuch zu wiederholen. Ein kurzes YouTube-Fenster mit AV-Mitschnitt nur, wenn der YouTube-Audiopfad noch gebraucht wird.

---

## 22. Fragen Q1–Q13

**Q1.** Spotify in `005`: MediaSession, CDS-Multimedia, RHMI-Handle 24, später AV-Handle 1, kein `am_registerApp`. YouTube: MediaSession, `am_registerApp`, danach dieselbe RHMI-Shell, CDS 50030 mit Titel YouTube, kein weiteres AV. Audible: MediaSession, `am_registerApp`, RHMI-Shell, CDS 50030 mit Titel Audible, kein `entertainment.multimedia`, kein beobachtetes `av_requestConnection`.

**Q2.** Gemeinsam sind RHMI-Handle 24, Modelle 445/446/447, 451/452/462, 456 und 458.

**Q3.** Quellenabhängig sind die Texte auf 444, 515, 551 und 655 sowie die Mirror-Modelle 512/513 auf Handle 26. 551 kommt in `143741` nicht vor.

**Q4.** RHMI 24 = Music-Shell. RHMI 26 = zweiter RHMI-Kontext, Mirror-Daten nur in `143542`. AV 1 = Spotify-Entertainment in `005`. AM 1 = YouTube in `005` und Audible in `143741`. AM 2 = neu erzeugter AM-Handle am Ende von `005`.

**Q5.** Gemessene Übergänge: MediaSession Spotify → RHMI 515 und 445/447; RHMI Now-Playing vor AV request; `am_registerApp` YouTube → RHMI 444/445/447 in derselben Sekunde → CDS menuTitle YouTube acht Sekunden später; MediaSession Audible → `am_registerApp` → 515 → RHMI-Metadaten → CDS menuTitle Audible. CDS folgt der RHMI-Quelle, es steuert sie in diesen Daten nicht nachweisbar.

**Q6.** Für Spotify in `005` ist AV Entertainment Handle 1 mit PLAY gemessen. Für Audible und YouTube ist in diesen Captures kein AV-Pfad aufgezeichnet.

**Q7.** YouTube und Audible haben in diesen Captures eine AM-Registrierung. Spotify hat keine. Screen Mirroring hat in `143542` keine.

**Q8.** CDS zeigt den sichtbaren HU-Kontext und `menuTitle`. Es ist keine vollständige Now-Playing-Quelle: Multimedia fehlt in zwei der drei Captures.

**Q9.** Gemessen ist der Permission-/Ready-Zustand auf Handle 26 und die CDS-Seite Screen Mirroring. HUMAN-OBSERVED ist die sichtbare Spiegelung. Der Frame-Transport dieses Laufs ist UNKNOWN.

**Q10.** Bestätigt: ID5-Music-Shell auf Handle 24; YouTube und Audible über `am_registerApp`; Spotify in diesem HU-Capture ohne AM-Register; Mirror-Permission-Texte 512/513; CDS 50062 für die Mirror-Seite in diesem Fenster.

**Q11.** Präzisieren: Cover 456 statt 454/455; 50030 ist nicht YouTube-spezifisch; Handle 26 ist nicht nur Mirror; „kein JPEG im Capture“ ist eine Logger-Aussage.

**Q12.** Widerlegt: Mirror sei nicht nachgewiesen; 50030 sei YouTube; Audible nutze AV nicht, allein weil ein Capture kein AV-Event enthält.

**Q13.** Nötig bleiben ein zeitlich passendes Mirror-Capture mit Frame-Prüfung, bei weiter fehlender Payload eine Logger-Prüfung, und nur bei Bedarf ein längeres Audible- oder YouTube-AV-Fenster.

---

## 23. Forschungsentscheidung

| Frage | Ergebnis | Evidence | Noch testen? |
|-------|----------|----------|--------------|
| Spotify Audio-Pfad | AV Handle 1, Entertainment, PLAY in `005`, nach RHMI-Now-Playing | F20-MEASURED | nein für diesen Capture-Stand |
| Audible Audio-Pfad | kein `av_requestConnection` in `143741` beobachtet | F20-MEASURED | nur wenn der Audible-Audiopfad noch offen bleiben soll |
| YouTube AM-Pfad | `am_registerApp` Handle 1, danach Music-Shell | F20-MEASURED | nein |
| Music Shell | Handle 24, Modelle 445/446/447, 451/452/462, 456, 458 | F20-MEASURED | nein |
| App-Liste 515 | nimmt Spotify, YouTube und Audible als Tabellenzeilen auf | F20-MEASURED | nein |
| Cover 454/455 | in `005` je einmal 65×51 PNG; großes Cover ist 456 | F20-MEASURED | nein |
| Screen Mirror Permission | Handle 26, 512/513, CDS 50062 | F20-MEASURED | nein |
| Screen Mirror funktioniert | App auf der HU sichtbar | HUMAN-OBSERVED | nein |
| Mirror Frame Transport | im Capture `143542` keine Frame-Payload | UNKNOWN | ja, ein zeitlich passendes Capture |
| Model 531 | in keinem der drei Captures gesetzt | F20-MEASURED für die Abwesenheit; historischer Pfad SOURCE-DOCUMENTATION | ja, im selben Mirror-Lauf |
| CDS-Kontext | 50030 mit wechselndem menuTitle; 50062 nur im Mirror-Fenster | F20-MEASURED | nein für diese drei Captures |
| AM Handles | YouTube und Audible auf AM-Handle 1; Spotify ohne Register | F20-MEASURED | nein |
| AV Handles | nur `005`, AV-Handle 1 | F20-MEASURED | nein für Spotify in `005` |

Nach dieser Analyse sind Music-Shell, App-Liste, Cover 456, YouTube- und Audible-Register sowie der Spotify-AV-Ausschnitt in `005` gemessen. Offen bleibt der technische Frame-Weg des sichtbar funktionierenden Screen Mirrorings.
