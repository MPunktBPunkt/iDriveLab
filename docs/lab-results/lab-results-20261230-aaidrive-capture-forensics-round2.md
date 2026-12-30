# AAIdrive Capture Forensics Round 2 (30.12.2026)

**Stand:** 30.12.2026  
**Primärquelle:** Rohdaten unter [`docs/examples/f20-field-20261230-aaidrive-hu-captures/`](../examples/f20-field-20261230-aaidrive-hu-captures/)  
**Vorherige Auswertung:** [`lab-results-20261230-f20-aaidrive-cross-capture-forensics.md`](lab-results-20261230-f20-aaidrive-cross-capture-forensics.md)  
**Maschinenlesbar:** `forensic-model-lifecycle.json`, `forensic-cross-layer-correlation.json`, `forensic-image-payloads.json`, `forensic-handles.json`, `forensic-resource-plane.json`, `forensic-errors.json`, `forensic-capture-integrity.json`, `forensic-evidence-graph.json`  
**Vorschlag, nicht angewendet:** [`capability-update-proposed.json`](../examples/f20-field-20261230-aaidrive-hu-captures/capability-update-proposed.json)  
**App:** `me.hufman.androidautoidrive.labdbg` `untagged-11-01e11e7-dirty-labdbg`, Commit `01e11e7`

Zeitstempel haben Sekundenauflösung. Mehrere Events in derselben Sekunde sind über `sequenceId` geordnet. Nähe innerhalb einer Sekunde ist Korrelation, keine gemessene Reihenfolge unterhalb der Sekunde. `rpc_in` und `rpc_out` spiegeln Aufrufe und sind in den Zählungen der Lifecycle-Tabellen nicht als eigene Schreibvorgänge gezählt. RHMI_DATA-Zählungen beziehen sich auf `type=RHMI_DATA`.

Evidenzklassen: **F20-MEASURED**, **HUMAN-OBSERVED**, **SOURCE-DOCUMENTATION**, **INFERENCE**, **UNKNOWN**, **REJECTED**. Sim-Beobachtungen sind nur Desk-Messungen und werden nicht zu F20-MEASURED hochgestuft.

`capability-map.yaml` wurde nicht geändert.

---

## Executive Summary

Aus den vorhandenen Rohdaten lässt sich neu oder schärfer belegen:

- Die Music-Shell auf RHMI-Handle 24 schreibt Modell 445 mit Artist-Text, 446 mit Album-Text, 447 mit Titel-Text, 456 mit 320×320-Bilddaten und 458 mit Toolbar-Text. Das ist in `005` und `CAP-20261230-143741` wiederholt gemessen. **F20-MEASURED**
- Modell 515 ändert seinen Text, ohne dass jede Änderung ein `am_registerApp` braucht. Spotify erscheint in 515 in derselben Sekunde wie `am_sync` mit `spotifyExcludedFromAm=true` und `registered=[]`. Nach der Rückkehr der Wiedergabe von Audible zu Spotify bleibt 515 bei `Audible | Spotify`. Die Lesart „515 ist die AM-App-Liste“ bleibt **INFERENCE**.
- In `CAP-20261230-143542` ist der größte Byte-Payload 354 Byte, ein 65×51-PNG der Toolbar von Handle 24. Modell 531 kommt nicht vor. `resourceData` kommt nicht vor. Wo die sichtbar gewesenen Mirror-Frames transportiert wurden, bleibt **UNKNOWN**.
- `rhmi_setData` der Music-Shell ist nach dem bekannten Fix als Quelle `rhmi_bg` sichtbar. Handle 26 schreibt in `143542` über `rhmi_sync`. **F20-MEASURED**
- Die HU-Fenster enthalten kein `rhmi_create`, `rhmi_checkResource`, `rhmi_setResource` und kein `rhmi_initialize`. Dieselben Aufrufe sind in den Desk-Sim-Captures vorhanden. Für die HU-Läufe ist der Resource-Lifecycle im Fenster nicht sichtbar. **F20-MEASURED** als Abwesenheit im Fenster, nicht als Beweis, dass die Apps nie initialisiert wurden.
- `rhmi_ackActionEvent` und `RHMI_ACK_PHASE` mit `ACK_SENT` sind in `005` und `143741` gemessen. Ein ACK in `005` trägt `success=false`. Die Phase enthält kein `targetModel` und kein `targetState`. Die ACK-Zielzustandskette bleibt **UNKNOWN**.
- Die fehlenden Audible-Dateien `97/98/99-bg-m458-r1-c1.bin` tragen denselben SHA-256 wie vorhandene 354-Byte-PNGs. Das ist ein Referenzfehler, kein Payload-Verlust. **F20-MEASURED**

Screen Mirroring war auf der HU sichtbar. Das bleibt **HUMAN-OBSERVED** und wird hier nicht neu verhandelt.

---

## 1. Datenbasis

Untersucht wurden die Dateien `capture.jsonl`, `metadata.json`, `summary.json`, `cds/events.jsonl` soweit vorhanden, und `resources/rhmi/*`.

| Capture | Rolle | UTC | Events | Kommentar |
|---------|-------|-----|--------|-----------|
| `005` | F20-HU | 14:27:53–14:31:21 | 5037 | echte HU, Spotify dann YouTube |
| `CAP-20261230-143411` | F20-HU | 14:34:11–14:35:04 | 2 | nur CAPTURE_START und CAPTURE_STOP |
| `CAP-20261230-143542` | F20-HU | 14:35:42–14:36:18 | 598 | Screen-Mirroring-Fenster |
| `CAP-20261230-143741` | F20-HU | 14:37:41–14:39:38 | 2387 | Audible |
| `CAP-20261230-7T-SPOTIFY` | Desk-Sim | 13:23:51–13:33:44 | 524 | Spotify-Referenz |
| `CAP-20261230-7T-MIRROR-V3` | Desk-Sim | 13:53:07–13:53:47 | 390 | Mirror-Sim |
| `CAP-20261230-7T-SCREEN-MIRROR-TEST` | Desk-Sim | — | 8 | nur `ver_getVersion` |
| `CAP-20261230-7T-SCREEN-MIRROR-TEST2` | Desk-Sim | — | 4 | nur `ver_getVersion` |

`screen-mirror-captures/CAP-20261230-143542` ist die byte-gleiche Kopie des HU-Bundles und wurde nicht ein zweites Mal gezählt.

Nicht im Paket, daher nicht ausgewertet: Desk-Captures `1`, `2` und `CAP-20261230-130226` aus dem Diagnose-Manifest. `remoting-journal.jsonl` und `screen-mirror-journal.jsonl` fehlen in allen untersuchten Bundles. Ein Verzeichnis `mirror/` fehlt in den HU-Bundles.

Bestehende Reports und Cross-Capture-JSONs wurden als Vergleich gelesen. Die Zahlen in diesem Bericht stammen aus den Rohdateien.

---

## 2. RHMI Model Lifecycle

Vollständige Zeilen: `forensic-model-lifecycle.json`. Gezählt sind RHMI_DATA-Schreibvorgänge. `numberOfChanges` zählt Wertwechsel gegenüber dem vorherigen Schreibvorgang desselben Handles und Modells.

### Music-Shell, Handle 24

| Modell | 005 Writes / Changes | 143741 Writes / Changes | 143542 Writes / Changes | Beobachtete Werte | Klasse |
|--------|----------------------|-------------------------|-------------------------|-------------------|--------|
| 444 | 3 / 3 | 2 / 2 | 0 | Spotify, YouTube, Audible | F20-MEASURED |
| 445 | 188 / 5 | 90 / 6 | 37 / 1 | Beast In Black, Disturbed, Dynazty, Jan-Keno Janssen, Eluveitie, Kapitel 17/10/11 | F20-MEASURED |
| 446 | 188 / 5 | 90 / 4 | 37 / 1 | Dark Connection, I Will Not Break, The Dark Delight, leer, Origins, Jussi Adler-Olsen, Like a Prayer | F20-MEASURED |
| 447 | 188 / 5 | 90 / 4 | 37 / 1 | They Don't Care About Us, I Will Not Break, Heartless Madness, Da kommt was auf uns zu, The Call of the Mountains, Erbarmen, Like a Prayer | F20-MEASURED |
| 451 | 188 / 168 | 90 / 86 | 37 / 37 | laufende Positionszeit | F20-MEASURED |
| 452 | 188 / 5 | 90 / 6 | 37 / 1 | Dauer | F20-MEASURED |
| 454 | 1 / 1 | 0 | 0 | PNG 65×51, 422 B | F20-MEASURED, einmalig |
| 455 | 1 / 1 | 0 | 0 | PNG 65×51, 864 B | F20-MEASURED, einmalig |
| 456 | 7 / 7 | 6 / 3 | 0 | JPEG oder PNG 320×320 | F20-MEASURED |
| 458 | 206 / 6 | 102 / 4 | 37 / 1 | Toolbar-Tabelle mit Titel | F20-MEASURED |
| 459 | 10 / 1 | 3 / 1 | 0 | Wert 1 | F20-MEASURED |
| 462 | 188 / 57 | 90 / 28 | 37 / 16 | Fortschritt 0.65 … | F20-MEASURED |
| 466 | 1 / 1 | 0 | 0 | Durchsuchen | F20-MEASURED, einmalig |
| 515 | 50 / 3 | 31 / 2 | 0 | Keine Apps, Spotify, Spotify \| YouTube, Audible \| Spotify | F20-MEASURED |
| 551 | 3 / 2 | 0 | 0 | Spotify, YouTube | F20-MEASURED |
| 655 | 3 / 3 | 2 / 2 | 0 | Spotify, YouTube, Audible | F20-MEASURED |
| 531 | 0 | 0 | 0 | — | im Fenster nicht beobachtet |

Die Zuordnung 445 Artist, 446 Album, 447 Titel, 456 Cover, 458 Toolbar hält der erneuten Rohdatenprüfung stand. Sie ist aus den geschriebenen Texten und Bildmaßen abgeleitet und in diesen Captures wiederholt. **F20-MEASURED** für die geschriebenen Inhalte. Die UI-Beschriftung selbst ist in den Captures nicht als separates Label-Event enthalten.

Beim Wechsel Spotify → YouTube in `005` werden 444, 445, 446, 447 und 456 in derselben Sekunde wie `am_registerApp` überschrieben: 14:30:40Z, Sequenzen 3830–3842. 446 wird dabei leer. 655 folgt eine Sekunde später. 515 wechselt erst 14:30:46Z. 551 wechselt 14:30:55Z.

Beim Rückweg 14:31:12Z kehren 444, 445, 446, 447 und 456 auf Spotify-Werte zurück. 515 wird in den verbleibenden Sekunden bis 14:31:21Z nicht erneut geschrieben. Ob 515 YouTube später entfernt hätte, ist **UNKNOWN**.

In `143741` wechselt 515 um 14:37:54Z auf `Audible | Spotify`. Die Now-Playing-Modelle wechseln erst 14:38:05Z–14:38:07Z. Später kehren 445/447 zur Spotify-Wiedergabe zurück. 515 bleibt bis Capture-Ende `Audible | Spotify`. **F20-MEASURED**

Persistente Shell-Modelle in den Music-Fenstern: 445, 446, 447, 451, 452, 458, 462 werden etwa im Sekundentakt erneut geschrieben, auch wenn sich der Text nicht ändert. 456 wird nur bei Cover-Wechsel geschrieben.

### Weitere Modelle auf Handle 24

In `005` zusätzlich geschrieben, jeweils F20-MEASURED als Schreibvorgang, Semantik nicht separat bewiesen:

| Modell | Writes / Changes | Beispielwert |
|--------|------------------|--------------|
| 172 | 2 / 1 | 16 |
| 302 | 1 / 1 | 15 |
| 338 | 2 / 2 | 11, dann 24 um 14:29:06Z |
| 464 | 1 / 1 | Apps |
| 468 | 1 / 1 | Aktuelle Wiedergabe |
| 470 | 1 / 1 | Aktionen |
| 471 | 1 / 1 | IMAGEID 158 |
| 472 / 474 | 106 / 3 und 106 / 3 | Zufallswiedergabe- und Wiederholen-Texte |
| 473 / 475 | 106 / 1 | IMAGEID 159 und 1015 |
| 524 | 3 / 1 | Play Queue - |
| 530 / 535 | 22 / 9 und 7 / 5 | Listen-Tabellen |
| 536 | 7 / 1 | EntICPlaylist |
| 540 / 653 / 654 | je 7 / 5 | Titel- bzw. Artist-Texte |
| 570 | 2 / 2 | Aktionstabellen um 14:30:04Z und 14:31:03Z |

`143741` wiederholt 472–475, 524–526, 530, 535, 536, 540, 653, 654. Modell 570 kommt dort nicht vor.

Der String `EntICPlaylist` in Modell 536 belegt keinen Instrument-Cluster-Pfad. **UNKNOWN**

Die zwei Schreibvorgänge von Modell 570 belegen, dass eine Aktionstabelle geschrieben wurde. Ob State 18 oder Modell 570 auf der HU wirkt, bleibt **UNKNOWN**.

Modell 338 wechselt von 11 auf 24 in derselben Sekunde wie `av_requestConnection`. In den drei HU-Captures kommt kein `rhmi_setState` vor. Die Bedeutung von 11 und 24 bleibt **UNKNOWN**.

### Mirror-Handle 26

Nur `143542` schreibt Modelle auf Handle 26, jeweils einmal, Quelle `rhmi_sync`:

| Modell | Wert | Zeit |
|--------|------|------|
| 521 | IMAGEID 122 | 14:35:42Z |
| 511 | 0 | 14:35:47Z |
| 513 | Screen mirroring not ready | 14:35:47Z |
| 512 | Grant mirroring permission | 14:35:47Z |
| 563 | IMAGEID 122 | 14:35:47Z |

512 und 513 kommen in `005` und `143741` nicht als Modellschreibvorgang vor. Handle 26 selbst ist dort nur über `rhmi_triggerEvent` sichtbar.

### Desk-Sim

Die Sim-Captures schreiben auf RHMI-Handle 10 andere Modellnummern. Sie sind keine zweite Messung der F20-Modelle 445–458. **Desk-Messung**, nicht F20-MEASURED.

---

## 3. Cross-Layer Correlation

Fenster etwa −10 s bis +10 s um die Quellenwechsel. Beziehungen sind klassifiziert. Zeitliche Nähe ist keine Ursache.

### Spotify, Capture 005

| Zeit | Schicht | Beobachtung |
|------|---------|-------------|
| 14:28:05 | RHMI | Handle 24, Ident `me.hufman.androidautoidrive.music`, 515 = `<Keine Apps>` |
| 14:28:24 | MediaSession | `com.spotify.music` |
| 14:28:34 | AM | `am_sync`: validCount 1, amRegisterCount 0, spotifyExcludedFromAm true, registered [] |
| 14:28:34 | RHMI | 515 wechselt auf `Spotify` |
| 14:28:35 | CDS | `entertainment.multimedia` mit They Don't Care About Us / Beast In Black / Dark Connection |
| 14:28:35 | RHMI | 445/446/447, 458, 454, 455, 456 |
| 14:29:06 | AV | `av_requestConnection` Handle 1 |
| 14:29:06 | RHMI | 444 = Spotify, 338 = 24 |
| 14:29:07 | AV | `av_requestPlayerState` PLAY, `av_connectionGranted`, `av_playerStateChanged` PLAY |
| 14:29:07 | CDS | Multimedia-Felder geleert, source 0 |
| 14:29:35 | CDS | visibleContext 50030, menuTitle Spotify |

| Beziehung | Klasse | Häufigkeit |
|-----------|--------|------------|
| MediaSession `com.spotify.music` vor den Now-Playing-Schreibvorgängen | zeitlich korreliert | einmal in 005, Spotify-Shell auch in 143542 und 143741 schon aktiv |
| kein `am_registerApp` für Spotify in 005 | direkt beobachtet | wiederholt: auch 143741 registriert Spotify nicht |
| 515 = Spotify in derselben Sekunde wie der `am_sync`-Flagwechsel | zeitlich korreliert | einmal in 005 |
| CDS multimedia und RHMI-Texte in derselben Sekunde | zeitlich korreliert | einmal in 005 |
| AV-Request nach den ersten Now-Playing-Schreibvorgängen | zeitlich korreliert | einmal in 005 |
| AV granted und PLAY | direkt beobachtet | einmal in 005 |
| `am_registerApp` verursacht die RHMI-Updates | — | REJECTED als Schluss aus diesen Daten; Spotify zeigt RHMI ohne dieses Register |

`spotify_connect_failed` liegt parallel, unter anderem 14:28:20, 14:28:25, 14:28:35. Die Music-Shell schreibt danach weiter. **F20-MEASURED**

### YouTube, Capture 005

| Zeit | Schicht | Beobachtung |
|------|---------|-------------|
| 14:30:35 | MediaSession | zusätzlich `com.google.android.youtube` |
| 14:30:40 | AM | `am_registerApp` Handle 1, `androidautoidrive.com.google.android.youtube` |
| 14:30:40 | AM | `am_sync` registered enthält YouTube, spotifyExcludedFromAm bleibt true |
| 14:30:40 | RHMI | 444 YouTube, 445 Jan-Keno Janssen, 446 leer, 447 Da kommt was auf uns zu, 456 PNG 320×320 66409 B |
| 14:30:41 | RHMI | 655 = YouTube |
| 14:30:46 | CDS | visibleContext 50034, menuTitle Apps |
| 14:30:46 | RHMI | 515 = Spotify \| YouTube |
| 14:30:48 | CDS | visibleContext 50030, menuTitle YouTube |
| 14:30:55 | RHMI | 551 = YouTube |
| 14:31:12 | AM | `am_removeAppEventHandler`, `am_dispose` Handle 1 |
| 14:31:12 | RHMI | 444 Spotify, 445 Dynazty, 456 wieder JPEG |
| 14:31:12 | CDS | letzter 50030-Titel im Fenster noch YouTube |
| 14:31:13 | AM | `am_create` liefert Handle 2, registered wieder leer |

Im Fenster nach 14:30:40 kommt kein weiteres AV-Event vor. **F20-MEASURED:** in diesem Capture-Fenster wurde nach der YouTube-Registrierung kein AV-Event beobachtet. Daraus folgt nicht, dass YouTube kein AV verwendet. **UNKNOWN**

AM-Registrierung und RHMI-Wechsel liegen in derselben Sekunde. Das ist zeitlich korreliert, einmal beobachtet. Eine Verursachung ist damit nicht gemessen.

### Audible, Capture 143741

| Zeit | Schicht | Beobachtung |
|------|---------|-------------|
| 14:37:41 | RHMI | Fenster beginnt bereits mit Spotify-Shell, 515 = Spotify |
| 14:37:53 | MediaSession | `com.audible.application` zusätzlich |
| 14:37:54 | AM | `am_registerApp` Handle 1, Audible |
| 14:37:54 | RHMI | 515 = Audible \| Spotify |
| 14:38:05 | CDS | erster CDS-Eintrag dieses Bundles, 50030, menuTitle noch Spotify |
| 14:38:05 | RHMI | 444 = Audible, 445 = Kapitel 17 |
| 14:38:07 | RHMI | 447 = Erbarmen, 456 JPEG 22344 B |
| 14:38:33 | CDS | menuTitle Audible |
| 14:39:11 | RHMI | Rückkehr zu Spotify-Metadaten, 515 unverändert |

In diesem Capture wurden kein `AV_CALL` und kein `entertainment.multimedia` beobachtet. **F20-MEASURED** als Fensterbefund. Der AV-Pfad von Audible bleibt **UNKNOWN**.

CDS-Titel und RHMI-Quelle fallen in beiden Wechseln nicht in dieselbe Sekunde. Die Verzögerung ist gemessen. Eine Ursache ist nicht gemessen.

---

## 4. AM / Model 515

515 ist eine Datentabelle auf Handle 24. Beobachtete Textwechsel:

| Capture | Zeit | Text | AM im Fenster |
|---------|------|------|----------------|
| 005 | 14:28:05 | `<Keine Apps>` | `am_sync` registered leer, spotifyExcludedFromAm false |
| 005 | 14:28:34 | `Spotify` | dieselbe Sekunde: am_sync validCount 1, spotifyExcludedFromAm true, registered [], kein am_registerApp |
| 005 | 14:30:46 | `Spotify \| YouTube` | 6 s nach am_registerApp YouTube |
| 143741 | 14:37:41 | `Spotify` | kein AM-Event in den vorherigen 10 s dieses Bundles |
| 143741 | 14:37:54 | `Audible \| Spotify` | dieselbe Sekunde wie am_registerApp Audible |

Weitere 515-Schreibvorgänge wiederholen denselben Text. In 005 sind es 50 Writes bei 3 Changes. Die Wiederholung läuft auch in Sekunden ohne neues AM-Register. **F20-MEASURED**

`spotifyExcludedFromAm=true` und `registered=[]` treten zusammen mit dem 515-Text `Spotify` auf. Spotify steht in 515, obwohl Spotify nicht in `registered` steht. **F20-MEASURED**

YouTube und Audible stehen in `registered` und später auch in 515. Die Reihenfolge in 515 ist `Spotify | YouTube` und `Audible | Spotify`. Eine Sortierregel ist daraus nicht ableitbar. **UNKNOWN**

Nach `am_dispose` von YouTube um 14:31:12 und `registered=[]` um 14:31:13 wird 515 bis Capture-Ende nicht mehr geschrieben. Ob Apps aus 515 entfernt werden, bleibt **UNKNOWN**.

In 143741 bleibt `Audible | Spotify` stehen, nachdem die Now-Playing-Modelle wieder Spotify zeigen. 515 folgt in diesem Fenster nicht dem aktiven Wiedergabetitel. **F20-MEASURED**

Die Aussage „515 ist direkt die AM-App-Liste“ ist **INFERENCE**. Gemessen ist eine Korrelation zwischen 515-Text und den in diesen Fenstern sichtbaren App-Namen.

---

## 5. Image / Binary Transport

Inline-IMAGEDATA auf Handle 24:

| Modell | Capture | MIME | Größe | Maß | Bytes | Kontext |
|--------|---------|------|-------|-----|-------|---------|
| 454 | 005 | PNG | 1 | 65×51 | 422 | erster Spotify-Now-Playing-Block |
| 455 | 005 | PNG | 1 | 65×51 | 864 | derselbe Block |
| 456 | 005 | JPEG | 5 | 320×320 | 23132, 20868, 18588, 15342, 13316 | Spotify-Coverwechsel |
| 456 | 005 | PNG | 1 | 320×320 | 66409 | YouTube |
| 456 | 005 | JPEG | 1 | 320×320 | 13316 | Rückkehr zu Spotify, gleicher Hash wie das vorherige Spotify-Cover |
| 456 | 143741 | JPEG | 3 verschiedene Hashes, 6 Writes | 320×320 | 22344, 7093, 11758 | Audible und Rückkehr |

454 und 455 sind kleine 65×51-PNGs und kein großes Cover. Das große Cover liegt auf 456. **F20-MEASURED**

Dateiebene, gruppiert nach SHA-256, siehe `forensic-image-payloads.json`:

| SHA-Gruppe | Bytes | Maß | Dateien | Captures | Zuordnung |
|------------|-------|-----|---------|----------|-----------|
| `6ed93a6c…` | 354 | PNG 65×51 | 206 + 37 + 99 | 005, 143542, 143741 | Toolbar-Zellen Modell 458, Dateiname `*-bg-m458-r1-c1.bin` |
| weitere 48×48-PNGs | 640–2800 | 48×48 | mehrere | 005, 143741 | App-Icons, darunter YouTube 735 B und Audible 2800 B |
| Cover-Hashes | 7093–66409 | 320×320 | je Hash wenige Dateien | 005, 143741 | Modell 456 |

IMAGEID kommt vor, unter anderem 122 auf Mirror-Modellen 521 und 563, sowie 158, 159 und 1015 auf der Music-Shell. Diese IDs sind gemessen. Welches Bild die HU daraus lädt, ist im Capture nicht enthalten. **UNKNOWN**

In `143542` gibt es kein `resourceData`, kein JPEG und keinen Payload über 354 Byte. Die 37 Ressourcendateien sind dasselbe 354-Byte-PNG.

Matrix, nur gemessene Zellen:

| Modell | Transport | Payload | Größe | Dimension | Kontext |
|--------|-----------|---------|-------|-----------|---------|
| 456 | rhmi_setData resourceData | JPEG oder PNG | 7–66 KiB | 320×320 | Now Playing, Handle 24 |
| 454 | rhmi_setData resourceData | PNG | 422 B | 65×51 | einmalig, 005 |
| 455 | rhmi_setData resourceData | PNG | 864 B | 65×51 | einmalig, 005 |
| 458 | dataTable plus Datei-PNG | PNG | 354 B | 65×51 | Toolbar, Handle 24 |
| 521 / 563 | resourceId | IMAGEID 122 | — | — | Handle 26, 143542 |
| 531 | — | — | — | — | in keinem untersuchten Bundle geschrieben |

---

## 6. Screen Mirror Forensics

HUMAN-OBSERVED: Screen Mirroring funktionierte, die App war auf der HU sichtbar. Ein Zeitstempel dieser Beobachtung liegt nicht im Capture.

F20-MEASURED in `143542`:

- RHMI Handle 26
- CDS visibleContext 50062, menuTitle `Screen Mirroring`, appType 4 um 14:35:47 und erneut 14:36:13
- `rhmi_setProperty` auf Komponenten 81–84 false und 77, 79 true, propertyId 3, bereits 14:35:42
- Modelle 511, 512, 513, 521, 563
- parallele Music-Shell auf Handle 24 mit Dynazty / The Dark Delight / Heartless Madness
- `rhmi_triggerEvent` auf Handle 26, eventId 1 und zweimal eventId 3

Gesucht wurde nach Binary-Werten, `bytes`, großen Payloads, unbekannten valueKinds, IMAGEDATA, `rhmi_setData`, dataTable, Dateien außerhalb `resources/rhmi`, `rpc_in`/`rpc_out` und wiederkehrenden Größen.

Ergebnis für `143542`:

- valueKinds auf RHMI_DATA: string, dataTable, resourceId, bool, int
- kein resourceData
- größter Byte-Knoten: 354 Byte, PNG 65×51, SHA `6ed93a6c…`, Quelle `rhmi_bg`, Modellkontext Toolbar Handle 24
- Modell 531: 0
- kein Payload, der mit einem Telefon-Frame vereinbar wäre
- zwischen 14:35:47 und 14:36:14 wiederholen sich nur triggerEvent und die laufende Music-Shell. Ein Burst großer Payloads fehlt.

Klassifikation: **UNKNOWN / LOGGER-GAP**. Das Capture zeigt keinen Frame-Transport. Daraus folgt nicht, dass Mirror keine Frames transportiert.

Modell 531 ist keine notwendige Voraussetzung dieser Suche. Der historische Pfad RaImageModel 531 / IMAGEDATA bleibt **SOURCE-DOCUMENTATION** aus dem Bericht vom 26.12. und ist durch `143542` weder bestätigt noch widerlegt.

Die Desk-Mirror-Captures enthalten ebenfalls kein Modell 531 und keinen großen Frame-Payload. Das ist eine Desk-Messung.

---

## 7. Handle Lifecycle

Handle-Nummern sind keine globale Identität. AV-Handle 1 und AM-Handle 1 sind verschiedene Domänen.

| Domäne | Handle | Capture | Erste / letzte Zeit | Beobachtung | Create im Fenster |
|--------|--------|---------|---------------------|-------------|-------------------|
| RHMI | 24 | 005 | 14:28:05–14:31:20 | Music-Shell, Ident music | nein |
| RHMI | 24 | 143542 | 14:35:42–14:36:18 | nur setData, kein Ident-Feld | nein |
| RHMI | 24 | 143741 | 14:37:41–14:39:38 | Music-Shell, Ident music | nein |
| RHMI | 26 | 005 | 14:28:16–14:31:13 | nur triggerEvent, rhmi_sync | nein |
| RHMI | 26 | 143542 | 14:35:42–14:36:14 | setProperty, setData, triggerEvent | nein |
| RHMI | 26 | 143741 | 14:37:54–14:39:32 | nur triggerEvent | nein |
| AV | 1 | 005 | 14:29:06–14:29:07 | request, granted, PLAY | request ist der erste AV-Aufruf |
| AM | 1 | 005 | 14:30:40–14:31:12 | YouTube register, dann dispose | create von Handle 1 nicht im Fenster |
| AM | 2 | 005 | 14:31:13 | am_create liefert 2, addAppEventHandler | ja, nach dispose von Handle 1 |
| AM | 1 | 143741 | 14:37:54 | Audible register | create nicht im Fenster |

Handle 1 wird in `005` zuerst als AV-Handle und später als AM-Handle verwendet. Das ist Wiederverwendung derselben Zahl in zwei Domänen, keine gemeinsame Identität. **F20-MEASURED**

AM-Handle 1 wird nach dispose nicht im selben Fenster erneut registriert. Stattdessen entsteht AM-Handle 2. Ob Handle 1 in einer späteren Session wiederverwendet wird, ist in diesen getrennten Captures **UNKNOWN**.

Desk-Sim verwendet AM-Handles 10 und 12 und RHMI-Handle 10. Diese Nummern sind nicht auf die F20-Handles 24 und 26 abzubilden.

---

## 8. Resource Plane

Beobachtete Kette, nur wo das Capture sie zeigt.

Desk-Sim `CAP-20261230-7T-SPOTIFY`, Handle 10, Quelle `rhmi_sync`:

1. `rhmi_create`, Rückgabe 10
2. `rhmi_checkResource`, Rückgabe false
3. RESOURCE DESCRIPTION, 13943 Byte
4. `rhmi_setResource`
5. `rhmi_initialize`
6. zweiter Create, checkResource erneut false, dann setResource
7. später checkResource true, true
8. `rhmi_setResourceCached` und `rhmi_setData` kommen im selben Capture vor

`rhmi_setResourceDescription` kommt als Methodenname nicht vor. Die DESCRIPTION liegt als RESOURCE-Event und Datei vor. **Desk-Messung**

HU-Captures `005`, `143542`, `143741`:

| Schritt | Music Handle 24 | Mirror Handle 26 | Map | CarInfo | Calendar | Notification |
|---------|-----------------|------------------|-----|---------|----------|--------------|
| rhmi_create | nicht im Fenster | nicht im Fenster | kein Ident | kein Ident | kein Ident | kein Ident |
| setResourceDescription | nicht im Fenster | nicht im Fenster | UNKNOWN | UNKNOWN | UNKNOWN | UNKNOWN |
| checkResource | nicht im Fenster | nicht im Fenster | UNKNOWN | UNKNOWN | UNKNOWN | UNKNOWN |
| cache hit/miss | UNKNOWN | UNKNOWN | UNKNOWN | UNKNOWN | UNKNOWN | UNKNOWN |
| setResource | nicht im Fenster | nicht im Fenster | UNKNOWN | UNKNOWN | UNKNOWN | UNKNOWN |
| initialize | nicht im Fenster | nicht im Fenster | UNKNOWN | UNKNOWN | UNKNOWN | UNKNOWN |
| setData | beobachtet, rhmi_bg | beobachtet, rhmi_sync, nur 143542 | UNKNOWN | UNKNOWN | UNKNOWN | UNKNOWN |

Die HU-Sessions waren beim Capture-Start bereits aktiv. Das Fehlen der Create-Aufrufe ist eine Fenster- und Logging-Lücke. Es ist kein Beleg, dass Music oder Mirror ohne Resource-Lifecycle laufen.

In den HU-Captures gibt es keinen Ident für Map, CarInfo, Calendar oder Notification. Notification erscheint nur in der Desk-Sim als `am_registerApp` `androidautoidrive.notification.readout`.

---

## 9. Logging Coverage / Gaps

`rhmi_setData` der Music-Shell ist in den HU-Captures als `rhmi_bg` sichtbar. Das gilt für 005, 143542 und 143741. **F20-MEASURED**

Handle 26 in 143542 wird über `rhmi_sync` erfasst, einschließlich setProperty, setData und triggerEvent. Dieser Pfad fehlt nicht. Er läuft über eine andere Quelle als die Music-Shell.

`setProperty` und `triggerEvent` sind für die beobachteten Handles vorhanden. Ob jeder Aufruf erfasst wird, lässt sich ohne zweiten unabhängigen Mitschnitt nicht prüfen. **UNKNOWN**

Exceptions als RHMI-Fehlerobjekte kommen in den HU-Captures nicht vor. Journalisiert sind `spotify_connect_failed` und ein CDS-`hmi.tts`-Payload. Ob eine nicht journalisierte Exception stattfand, ist **UNKNOWN**.

Notification-ACKs sind in den HU-Fenstern nicht beobachtbar, weil kein Notification-Ident vorkommt. **UNKNOWN**

Map, CarInfo und Calendar sind in diesen HU-Fenstern nicht als laufende RHMI-Apps sichtbar. Ihre Instrumentierung ist deshalb **UNKNOWN**, nicht schlechter gemessen.

Coverage-Matrix. Zellen sind Beobachtungen in den vorhandenen HU-Fenstern. `nicht im Fenster` heißt: der Aufruf kommt in diesem Capture nicht vor. `UNKNOWN` heißt: die vorhandenen Daten entscheiden die Frage nicht.

| Layer | Music | Notification | Map | CarInfo | Calendar | Mirror |
|-------|-------|--------------|-----|---------|----------|--------|
| RHMI create | nicht im Fenster | UNKNOWN | UNKNOWN | UNKNOWN | UNKNOWN | nicht im Fenster |
| resource | nicht im Fenster | UNKNOWN | UNKNOWN | UNKNOWN | UNKNOWN | nicht im Fenster |
| setData | beobachtet, rhmi_bg | UNKNOWN | UNKNOWN | UNKNOWN | UNKNOWN | beobachtet, rhmi_sync, 143542 |
| setProperty | beobachtet | UNKNOWN | UNKNOWN | UNKNOWN | UNKNOWN | beobachtet, rhmi_sync, 143542 |
| triggerEvent | beobachtet | UNKNOWN | UNKNOWN | UNKNOWN | UNKNOWN | beobachtet |
| actionEvent | beobachtet, Handle 24 | UNKNOWN | UNKNOWN | UNKNOWN | UNKNOWN | nicht beobachtet |
| ACK | ACK_SENT beobachtet, Zielzustand UNKNOWN | UNKNOWN | UNKNOWN | UNKNOWN | UNKNOWN | nicht beobachtet |
| AM | beobachtet | UNKNOWN | UNKNOWN | UNKNOWN | UNKNOWN | nicht beobachtet |
| AV | beobachtet nur in 005 | UNKNOWN | UNKNOWN | UNKNOWN | UNKNOWN | nicht beobachtet |
| CDS | beobachtet | UNKNOWN | UNKNOWN | UNKNOWN | UNKNOWN | 50062 beobachtet |

---

## 10. Error & Recovery

Keine RHMI-Exception, kein AM-Fehlercode und kein AV-Fehlercode wurden in den HU-Captures gefunden.

| Zeit | Capture | Schicht | Operation | Fehler | Danach | Recovery |
|------|---------|---------|-----------|--------|--------|----------|
| 14:28:20 bis 14:31:13 | 005 | music_discovery | spotify_connect_failed | UserNotAuthorizedException, Web-API | RHMI-Shell schreibt weiter | Session läuft weiter |
| 14:30:08 | 005 | RHMI | rhmi_ackActionEvent actionId 329 | ACK_SENT success false, Argument int 4 | weitere Action-Events und ACK_SENT success true | Session läuft weiter |
| 14:35:44 | 143542 | CDS | hmi.tts | Payload `{"error":401}` | Mirror-Kontext 50062 um 14:35:47 | Capture läuft weiter |
| 14:39:16 | 143741 | music_discovery | spotify_connect_failed | wie oben | Capture läuft weiter | Session läuft weiter |

Der ACK mit `success=false` ändert den Fortbestand der Session im Capture nicht. Ob die HU den fehlgeschlagenen ACK anders behandelt hat, ist **UNKNOWN**.

`spotify_connect_failed` ist kein RHMI-Abbruch. Die Now-Playing-Schreibvorgänge folgen trotzdem. **F20-MEASURED**

Dispose und Create von AM Handle 1 auf Handle 2 um 14:31:12–14:31:13 folgen dem Rückwechsel der Music-Shell in derselben Sekunde. Ein Fehlertext steht dabei nicht im Event. Ob der Dispose eine Fehlerfolge war, ist **UNKNOWN**.

---

## 11. Capture Integrity

| Capture | Sequenz lückenlos | eventCount = metadata | CDS-Zeilen = CDS_EVENT | Zeit rückwärts | Fehlende Referenzen |
|---------|-------------------|-----------------------|------------------------|----------------|---------------------|
| 005 | ja | ja, 5037 | ja, 210 | nein | keine |
| 143411 | ja | ja, 2 | kein CDS-Verzeichnis | nein | keine |
| 143542 | ja | ja, 598 | ja, 39 | nein | keine |
| 143741 | ja | ja, 2387 | ja, 86 | nein | 97, 98, 99 `*-bg-m458-r1-c1.bin` |
| 7T-SPOTIFY | ja | ja | ja | nein | keine |
| 7T-MIRROR-V3 | ja | ja | ja | nein | keine |
| SCREEN-MIRROR-TEST | ja | ja | kein CDS | nein | keine |
| SCREEN-MIRROR-TEST2 | ja | ja | kein CDS | nein | keine |

Audible: die drei fehlenden Referenzen zeigen im Event auf SHA-256 `6ed93a6cfd3e1d7510af46d0154eba5e17abf3ddda1be4a0ef42efed781d9c82`. Dieselbe 354-Byte-PNG liegt in `143741` unter 99 anderen Dateinamen. **F20-MEASURED**, Klasse `CAPTURE_ARTIFACT_REFERENCE_BUG`.

Vorschlag für den Exporter, nicht implementiert:

1. Bei CAPTURE_STOP jede `resources/rhmi/`-Referenz aus `capture.jsonl` gegen das Bundle prüfen.
2. Fehlt die Datei, den im selben Event stehenden SHA-256 gegen vorhandene Dateien suchen.
3. Treffer und Fehlschlag als `artifact_integrity_warning` mit Referenzname, SHA-256 und Ersatzdatei schreiben.
4. Den Capture nicht still als vollständig behandeln, wenn Referenzen fehlen.

---

## 12. Evidence Graph

Jede Kante trägt eine Evidenzklasse. Zeitliche Korrelation ist keine Faktkante.

```
MediaSession
    │
    ├── AM                         zeitlich korreliert, F20-MEASURED als Nähe
    │      └── model 515           INFERENCE
    │
    ├── CDS                        zeitlich korreliert, F20-MEASURED als Nähe
    │
    ├── AV                         nur Spotify-Fenster 005, einmalig
    │
    └── RHMI handle 24             direkt beobachtet, F20-MEASURED
           ├── 445                 direkt beobachtet
           ├── 446                 direkt beobachtet
           ├── 447                 direkt beobachtet
           ├── 456                 direkt beobachtet
           └── 458                 direkt beobachtet

CDS 50062                          F20-MEASURED, nur 143542
     │
     └── RHMI handle 26            zeitlich korreliert, einmalig
            ├── 512                direkt beobachtet
            ├── 513                direkt beobachtet
            ├── properties         direkt beobachtet
            └── frame transport    UNKNOWN
```

Maschinenlesbar in `forensic-evidence-graph.json`.

---

## 13. Neue Erkenntnisse

Nur Aussagen, die die Rohdaten tragen:

1. 445, 446, 447, 456 und 458 werden auf Handle 24 mit den oben genannten Inhalten geschrieben, wiederholt über Spotify, YouTube und Audible. **F20-MEASURED**
2. 515 kann sich ändern, ohne dass Spotify per `am_registerApp` registriert wird. **F20-MEASURED**
3. 515 bleibt `Audible | Spotify`, während die Now-Playing-Modelle wieder Spotify zeigen. **F20-MEASURED**
4. Nach YouTube-Dispose wird 515 im Restfenster von 005 nicht mehr geschrieben. **F20-MEASURED**
5. ACK_SENT ist journalisiert, einschließlich eines `success=false` für actionId 329. targetModel und targetState stehen nicht im ACK-Event. **F20-MEASURED**
6. Modell 570 wird in 005 zweimal als Aktionstabelle geschrieben. Eine Wirkung auf der HU ist damit nicht gemessen. **F20-MEASURED** nur der Schreibvorgang.
7. Modell 338 wechselt von 11 auf 24. `rhmi_setState` kommt in den HU-Captures nicht vor. **F20-MEASURED**
8. Music-setData ist als `rhmi_bg` sichtbar. Mirror-Handle 26 ist als `rhmi_sync` sichtbar. **F20-MEASURED**
9. HU-Fenster enthalten den Resource-Create-Pfad nicht. Desk-Sim enthält ihn. **F20-MEASURED** bzw. Desk-Messung.
10. In 143542 ist der größte Payload 354 Byte. Frame-Transport bleibt **UNKNOWN**.
11. Die drei fehlenden Audible-Dateien sind Referenzfehler mit vorhandenem Hash. **F20-MEASURED**
12. CDS menuTitle und RHMI-Quelle wechseln bei YouTube und Audible nicht in derselben Sekunde. **F20-MEASURED**

---

## 14. Hypothesen

Alle Punkte in diesem Abschnitt sind **INFERENCE**.

- Fehlende Mirror-Frames sind eine Logger-Lücke oder ein Transport außerhalb der erfassten RHMI-Events.
- 515 bildet die für die Music-Shell sichtbare App-Liste ab, einschließlich Spotify trotz `spotifyExcludedFromAm`.
- Die zeitliche Nähe von `am_registerApp` und dem RHMI-Quellenwechsel bei YouTube und Audible gehört zu einem gemeinsamen App-Start. Die Captures zeigen die Nähe, nicht den Auslöser.
- Schlüssel 5 im AM-Register, 464 bei YouTube und 607 bei Audible, hat eine App-spezifische Bedeutung.
- visibleContext 50062 ist der Mirror-Kontext auch außerhalb dieses einen Fensters.
- propertyId 3 auf den Mirror-Komponenten steuert Sichtbarkeit. Der Capture nennt den Property-Namen nicht.

---

## 15. Offene Fragen

- Wo liegen die Mirror-Frames, wenn die HU den Telefoninhalt zeigt?
- Wird 515 nach dem Entfernen einer AM-App aktualisiert, wenn das Fenster länger ist?
- Warum bleibt 515 bei `Audible | Spotify`, nachdem die Wiedergabe zu Spotify zurückkehrt?
- Was bedeuten die ACK-Felder targetModel und targetState auf der HU, und was folgt auf `success=false`?
- Welche HU-Wirkung haben die Schreibvorgänge von Modell 570 und Modell 338?
- Welche Property-Namen gehören zu propertyId 1, 2, 3, 6, 8 und 22?
- Nutzen YouTube und Audible AV außerhalb der kurzen Fenster?
- Werden Map, CarInfo, Calendar und Notification auf dieser HU-Session überhaupt geöffnet?
- Warum beginnt CDS in 143741 erst um 14:38:05, obwohl RHMI schon ab 14:37:41 schreibt?

---

## 16. Empfohlene nächste Feldtests

Höchstens fünf. Keine Mission ist mit diesem Bericht implementiert.

Die vorhandenen Daten machen keinen der fünf genannten Kandidaten überflüssig. Sie machen die Fragen enger.

### 1. MIRROR-FRAME-CAPTURE

- **Fragestellung:** Welcher Transport trägt den sichtbaren Telefoninhalt, nachdem 50062 und Handle 26 aktiv sind?
- **Warum die Daten nicht reichen:** 143542 enthält keinen Payload über 354 Byte und kein Modell 531. Die Human-Beobachtung hat keinen Zeitstempel im Capture.
- **Einzige Variable:** Mirror-Capture starten, sobald die HU den Telefoninhalt zeigt, und den Telefoninhalt einmal sichtbar wechseln.
- **Erwartete Beobachtung:** ein Payload oder ein Journal-Eintrag, der sich mit dem sichtbaren Wechsel ändert.
- **Positive Kontrolle:** Handle 26, 512/513 und CDS 50062 erscheinen erneut.
- **Negative Kontrolle:** dasselbe Fenster ohne Mirror, nur Music-Shell, darf keinen neuen großen Payload erzeugen.
- **F20-Erfolgskriterium:** Telefoninhalt ist auf der HU sichtbar, mit Zeitstempel der Beobachtung.
- **Wire-Erfolgskriterium:** ein wiederholbarer Payload oder ein ausdrücklich protokollierter Transport außerhalb von Modell 531.
- **Human observation required:** ja

### 2. E22-ACK-TARGET

- **Fragestellung:** Welche targetModel- und targetState-Werte gehören zu einem ACK, und was folgt auf `success=false`?
- **Warum die Daten nicht reichen:** ACK_SENT ist sichtbar, die Zielfelder fehlen. Ein false-ACK ist einmalig.
- **Einzige Variable:** eine HU-Aktion, die actionId 329 auslöst, gegenüber einer Aktion mit bisher `success=true`.
- **Erwartete Beobachtung:** ACK-Event mit Zielfeldern, oder weiterhin deren Fehlen bei gleichzeitig sichtbarer HU-Reaktion.
- **Positive Kontrolle:** ein bisher erfolgreicher ACK, etwa actionId 278, erscheint erneut.
- **Negative Kontrolle:** dieselbe Seite ohne Bedienung erzeugt keinen neuen ACK.
- **F20-Erfolgskriterium:** die HU zeigt die erwartete Reaktion oder bleibt unverändert, mit Zeitstempel.
- **Wire-Erfolgskriterium:** actionId, success, und falls vorhanden targetModel/targetState, plus das folgende RHMI-Event.
- **Human observation required:** ja

### 3. MODEL-515-REMOVE

- **Fragestellung:** Entfernt 515 eine App, nachdem sie aus AM verschwindet, und folgt 515 dem aktiven Now-Playing?
- **Warum die Daten nicht reichen:** nach YouTube-Dispose endet 005 nach 9 Sekunden ohne neuen 515-Write. Bei Audible bleibt 515 stehen, obwohl Now-Playing zu Spotify zurückkehrt.
- **Einzige Variable:** YouTube oder Audible beenden und die Music-Shell mindestens 30 Sekunden weiterlaufen lassen.
- **Erwartete Beobachtung:** 515 verliert den App-Namen, oder 515 bleibt unverändert.
- **Positive Kontrolle:** beim Start derselben App erscheint der Name erneut in 515.
- **Negative Kontrolle:** nur Spotify, ohne zweite App, 515 bleibt `Spotify`.
- **F20-Erfolgskriterium:** die App-Liste auf der HU ist sichtbar, vorher und nachher.
- **Wire-Erfolgskriterium:** am_dispose oder registered-Wechsel und der nächste 515-Text, mit Zeitabstand.
- **Human observation required:** ja

### 4. STATE18-570

- **Fragestellung:** Welche HU-Aktion gehört zu den zwei gemessenen 570-Tabellen, und ändert sich danach ein Zustand?
- **Warum die Daten nicht reichen:** 570 wird geschrieben. Eine Zustandsänderung der HU ist nicht im Capture. SETSTATE-VERIFY bleibt offen, weil Modell 338 die Werte 11 und 24 trägt und kein `rhmi_setState` vorkommt.
- **Einzige Variable:** die Aktionen-Seite öffnen, auf der 570 zuvor geschrieben wurde.
- **Erwartete Beobachtung:** 570-Write und eine sichtbare Aktionsliste, oder 570 ohne sichtbare Liste.
- **Positive Kontrolle:** Modell 470 `Aktionen` und CDS 50042 erscheinen wie in 005.
- **Negative Kontrolle:** Now-Playing ohne Aktionen-Seite schreibt 570 nicht erneut.
- **F20-Erfolgskriterium:** die Aktionsliste ist auf der HU sichtbar oder fehlt, mit Zeitstempel.
- **Wire-Erfolgskriterium:** 570-Inhalt, CDS 50042, und jedes folgende State- oder Modell-Event.
- **Human observation required:** ja

### 5. VISIBLE-PROPERTY

- **Fragestellung:** Welcher propertyId-Wert ändert die Sichtbarkeit einer Komponente auf der HU?
- **Warum die Daten nicht reichen:** setProperty ist gemessen, der Property-Name fehlt. Mirror setzt propertyId 3, Music setzt unter anderem 1, 2, 3, 8 und 22.
- **Einzige Variable:** eine Komponente, deren propertyId 3 im Mirror-Start bereits false oder true gesetzt wurde.
- **Erwartete Beobachtung:** die Komponente erscheint oder verschwindet, während derselbe setProperty-Aufruf im Capture steht.
- **Positive Kontrolle:** Handle 26 und die bekannten Komponenten 77, 79, 81–84 erscheinen erneut.
- **Negative Kontrolle:** Music-Shell ohne Mirror setzt andere Komponenten und darf die Mirror-Komponenten nicht schreiben.
- **F20-Erfolgskriterium:** Sichtbarkeit der Komponente ist beobachtet, mit Zeitstempel.
- **Wire-Erfolgskriterium:** componentId, propertyId, boolescher Wert und Zeitpunkt.
- **Human observation required:** ja

SETSTATE-VERIFY ist nicht gestrichen. Er ist in Test 4 eingeengt, weil die Captures Modell 338 und das Fehlen von `rhmi_setState` bereits zeigen.

---

## Abschlussklassifikation

| Aussage | Evidenz | Status |
|---------|---------|--------|
| Music RHMI handle 24 | Capture | F20-MEASURED |
| Mirror handle 26 | Capture | F20-MEASURED |
| Screen Mirror sichtbar | Human observation | HUMAN-OBSERVED |
| Model 531 für Mirror | Capture/Doku | UNKNOWN |
| Mirror Frame Transport | Capture | UNKNOWN |
| Spotify AV connection | Capture | F20-MEASURED |
| YouTube AV path | Capture | UNKNOWN |
| Audible AV path | Capture | UNKNOWN |
| 515 = AM projection | Correlation | INFERENCE |
| 456 = Cover channel | repeated capture | F20-MEASURED |
| ACK target-state chain | existing protocol documentation | SOURCE-DOCUMENTATION / F20 UNKNOWN |
| 445 = Artist text | repeated capture | F20-MEASURED |
| 446 = Album text | repeated capture | F20-MEASURED |
| 447 = Title text | repeated capture | F20-MEASURED |
| 458 = Toolbar table | repeated capture | F20-MEASURED |
| 454/455 = large cover | Capture | REJECTED |
| 50030 = YouTube only | Capture | REJECTED |
| Spotify am_registerApp in 005 | Capture | nicht beobachtet |
| ACK_SENT journalisiert | Capture | F20-MEASURED |
| ACK success false actionId 329 | Capture, einmalig | F20-MEASURED |
| LISTINDEX wirkt | Capture | UNKNOWN |
| State 18 / 570 wirkt | Capture | UNKNOWN |
| 570 Tabelle geschrieben | Capture | F20-MEASURED |
| VISIBLE property | Capture | UNKNOWN |
| Popup | Capture | UNKNOWN |
| Statusbar | Capture | UNKNOWN |
| Instrument Cluster | Capture | UNKNOWN |
| MultimediaInfo | Capture | UNKNOWN |
| rhmi_bg trägt Music setData | Capture | F20-MEASURED |
| HU Resource-Create im Fenster | Capture | nicht beobachtet |
| Audible 97/98/99 Payload verloren | Hash-Vergleich | REJECTED |
| Handle-Zahl 1 ist global eindeutig | Capture | REJECTED |

`capability-map.yaml` bleibt unverändert. Die Vorschläge stehen in `capability-update-proposed.json`.
