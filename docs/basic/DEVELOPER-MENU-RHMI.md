# Basic — HU-Menü & RHMI-Profile

Normative Übersicht zum Tab **Menü** in iDrive Basic. Ergänzt
[DEVELOPER-BASIC](DEVELOPER-BASIC.md) (Tab-Beschreibung) und
[DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION.md](../DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION.md)
(SAS-Whitelist).

## Stufen

| Stufe | Verhalten | F20 ohne `rhmi-authorized/` |
|-------|-----------|-------------------------------|
| **1** | Nur AM (`am_create` → Handler → `am_registerApp`) | Eintrag sichtbar, Tipp → `am_onAppEvent`, Ladekreis |
| **2** | AM + RHMI-Bootstrap (`rhmi_setResourceCached`-Kette) | Eigene Bytes: `setResource failed.`. ID5 + Spotify-SAS: Upload/READY/View **FIELD** (#27, #33, #34) |

Code: `:feature-rhmi` (`AmMenuClient`, `RhmiMenuProfile`), UI `MenuBody.kt`, Session `CarService.registerHuMenu()`.

**Lab (Debug-APK 0.2.16):** E22-Phase — Feld-Gate **`id5-spotify-basic-rhmi`** (#34–#38; **#39 ACK**). Parallel **`id5-basic-lab`** (Demo/Monitor ohne `vehicleFieldRun`). [E22-ACTION-RESEARCH.md](E22-ACTION-RESEARCH.md) · [ID5-BASIC-LAB-PROFILE.md](ID5-BASIC-LAB-PROFILE.md) · [ID5-DESCRIPTION-MAP.md](ID5-DESCRIPTION-MAP.md) · [PROFILE-FIELD-STEERING.md](PROFILE-FIELD-STEERING.md) · [DEVELOPER-RHMI-DEBUG-CHANNEL.md](DEVELOPER-RHMI-DEBUG-CHANNEL.md).

## Menü-Profile (ab 0.2.3)

Vor **Menüeintrag anmelden** wählt die App ein **Profil**:

| Profil-ID | Quelle | SAS-Asset (→ `sas-app.p7b`) | RHMI |
|-----------|--------|-----------------------------|------|
| `am-only` | eingebaut | `secrets/sas-app.p7b` (Smartthings) | nein |
| `am-custom-icon` | Debug, 48×48-PNG | Smartthings | nein |
| `am-alternative-category` | Debug, `VehicleInformation` | Smartthings | nein |
| `basic-minimal` | `rhmi/rhmi_basic_minimal_description.xml` | Smartthings | eigene DESCRIPTION |
| `basic-static` | Debug, statische Labels | Smartthings | ohne Live-`setData` |
| `basic-focus-only` | wie `basic-minimal` | Smartthings | nur Fokus |
| `basic-vehicle` | `rhmi/rhmi_basic_vehicle_description.xml` | Smartthings | Live-CDS, Aktion 101 |
| `multimedia-reference` | APK `rhmi/id5/` oder Cache/ZIP | Smartthings | ID5 + **`lab.idrive.basic.rhmi`** (Kontrolle E18); [Shell](#multimedia-shell-0267) |
| `id5-spotify-basic-rhmi` | APK `rhmi/id5/` | **`sas-app-spotify.p7b`** | E22-Feldprofil: ID5 + **`lab.idrive.basic.rhmi`**; READY/View #34; [E22](E22-ACTION-RESEARCH.md) |
| `id5-basic-lab` | APK `rhmi/id5/` (gleiche Bytes) | **`sas-app-spotify.p7b`** | F20 RHMI Lab Console; `vehicleFieldRun=false`; UI `Id5LabConsole`; [Profil-Doku](ID5-BASIC-LAB-PROFILE.md) |
| `id5-spotify-music-am` | wie oben | **`sas-app-spotify.p7b`** | E21-Variante: AM + RHMI **`me.hufman.androidautoidrive.music`** (0.2.9+) |
| weitere | SFTP `basic-rhmi/` | Smartthings | laut `menu.json` |

Gebündelte Keys/Bytes und W0-Tabelle: [BUNDLED-LAB-ASSETS.md](BUNDLED-LAB-ASSETS.md).

Persistenz: `BasicPrefs.menu_profile_id`. Nach Verbindungsabbruch erneut anmelden; bei
`RHMI application was already connected` Verbindung trennen und neu starten.

### Multimedia-Referenz (Experiment)

Das Profil testet das ID5-Spotify-**Layout** (A-2026-190 / [Inventar](BUNDLED-LAB-ASSETS.md))
unter **`lab.idrive.basic`** AM-Eintrag und **`lab.idrive.basic.rhmi`**. Keine MediaSession, kein Spotify-OAuth.
Ab **0.2.6.8** kommen die drei Ressourcen **aus der APK** (`assets/rhmi/id5/`); Cache/ZIP
und `lab-basic-multimedia.py` bleiben für iDriveSim-Isolation. Smartthings-SAS → HU lehnt Upload
ab (E18); Spotify-SAS → Paarung wie AAIdrive Musik (E17, Feld 23.12.).

### ID5-Feldplan Digest-Paarung (abgeschlossen) {#id5-feldplan-027}

**Fragestellung (0.2.7):** Spotify-APP-Leaf + unveränderte ID5-Bytes unter Basic-Identität —
**beantwortet ja** in Lauf **#27** ([Auswertung](../../lab-results/lab-results-20261224-f20-basic-028-id5.md)):
MISS×3 → `setResource` OK×3 → `initialize` OK. **E16b = FIELD.**

Upload-Kontrolle Smartthings: **`multimedia-reference`** (#25, MISS → reject). Kein separates
`id5-smartthings-control`-Profil mehr (Cache-Läufe nach #27 waren nicht interpretierbar).

### E21 Handler-Feldplan (0.2.10) {#e21-handler-feldplan}

**E21d/e FIELD:** A/B #31 vs [#33 READY](../lab-results/lab-results-20261224-f20-basic-0211-run33-ready.md)
(`actionId` fehlend → `-1`). [#34](../lab-results/lab-results-20261224-f20-basic-0212-run34-ready.md)
READY + View unter Basic-Identität. **P2 E22** (`confirmId`, Einzeldruck) folgt nach der View,
nicht davor.

| Priorität | Profil | Zweck |
|-----------|--------|--------|
| erledigt **#34** | `id5-spotify-basic-rhmi` | E21e FIELD — [Run 34](../lab-results/lab-results-20261224-f20-basic-0212-run34-ready.md) |
| erledigt #33 | `id5-spotify-music-am` | E21d A/B, READY |

**Auswertung (Pflicht):** nach `initialize` nur noch

```text
rhmi_addHmiEventHandler  → outcome
rhmi_addActionEventHandler → outcome
```

Export-Felder: `amAppId`, `amEventIdent`, `rhmiEventIdent`; Handler-TX: `ident`, `actionId` (ab 0.2.11).  
`resultKind=MALFORMED` am Handler ≠ „syntaktisch kaputt“ — Feldbefund ist **`HU_EXCEPTION`** auf diesem Schritt (E21).

### ID5 Spotify-Profile (Historie) {#id5-spotify-profile-0268}

Ab **0.2.13** am Fahrzeug nur noch **`id5-spotify-basic-rhmi`** als ID5-Feldprofil; **`id5-spotify-music-am`** archiviert (#33). **`multimedia-reference`** nur noch auf **iDriveSim**. Älter entfernt: `id5-spotify`, `id5-smartthings-control`.

**Schnelltest am 7T (Simulator):** weiterhin optional `python3 scripts/lab-basic-multimedia.py`
mit AAIdrive-Tree; APK enthält dieselben Bytes unter `rhmi/id5/`.

```bash
REF="$HOME/projects/AAIdrive/app/src/main/assets/carapplications/spotify/rhmi"
python3 scripts/lab-basic-multimedia.py --check "$REF"  # rein lokal, zeigt State- und Fokus-IDs
./gradlew :app-basic:assembleDebug
export ADB_SERIAL=e095fdd8  # bei abweichendem Gerät anpassen
adb -s "$ADB_SERIAL" install -r app-basic/build/outputs/apk/debug/app-basic-debug.apk
python3 scripts/lab-basic-multimedia.py "$REF"
```

Das Skript prüft Größe und SHA-256 aller drei Dateien, überträgt sie in den privaten
Debug-Cache und startet **Basic neu**. Nur dieser Prozess nutzt `adb reverse tcp:43804 tcp:4004`,
ohne Rückfall auf myBMW-Ports oder Fahrzeugmeldungen. Basic prüft die Dateien erneut gegen
das mitgelieferte Inventar. Die normale Profilauswahl wird nicht überschrieben.

1. Tab **Menü**: „Nur iDriveSim“ und „Multimedia-Referenz (Experiment)“ prüfen, sobald
   die drei Ressourcen geladen sind. **Menüeintrag anmelden** drücken.
2. Drei `checkResource`-Ergebnisse, ggf. `setResource`, `initialize` und `ready` protokollieren.
3. In iDriveSim **Media/Radio → iDrive Basic** öffnen. Basic fokussiert den Audio-/Playback-State
   oder sonst den ersten State der XML. Optional [Shell-Bedienung](#multimedia-shell-0267) (Prev/Next,
   Demo-Titel/Cover). Mit `--state-id N` und `--focus-id N` lassen sich andere IDs aus der XML
   auswählen. Sichtbare Ansicht und `/api/rhmi/preview-model` getrennt prüfen; ein erfolgreicher
   Fokusversand garantiert keine sichtbare Wiedergabeansicht.
4. Für den normalen Betrieb Basic vollständig beenden und ohne Skript neu starten.
   Nur die für den Test eingerichtete Weiterleitung bei Bedarf entfernen:
   `adb -s "$ADB_SERIAL" reverse --remove tcp:43804`.

### Multimedia-Shell (0.2.6.7, Debug) {#multimedia-shell-0267}

Ziel: nach erfolgreichem RHMI-Bootstrap die **ID5-Spotify-Oberfläche** unter Basic-Identität mit
**lokalen Demo-Daten** füttern und typische HU-Aktionen bestätigen — Vorbereitung für spätere echte
Medienquellen, **ohne** AAIdrive-Bytes oder SAS-Freigabe zu ersetzen.

| Datei | Rolle |
|-------|--------|
| [`multimedia-shell-bindings.json`](../../app-basic/src/main/assets/multimedia-shell-bindings.json) | Aktion-IDs (272/334/315/298/336, optional `entry` 100), `searchEventIds`, Modell-IDs per `models` oder `modelPatterns` gegen die DESCRIPTION-XML |
| [`multimedia-demo-playlist.json`](../../app-basic/src/main/assets/multimedia-demo-playlist.json) | Drei Demo-Titel mit generierten Cover-JPEGs |
| Cache `rhmi-reference/` | `DESCRIPTION`, `TEXTDB`, `IMAGEDB`, `focus.json` — wie beim Sichttest |

Aktivierung: Debug-APK, Referenz-Bundle vollständig und inventarkonform, Profil
`multimedia-reference`. `CarService` erzeugt dann `RhmiMultimediaShell` (`:feature-rhmi`).
Nach AM-Tipp und `READY` sendet die Shell beim Öffnen und nach bestätigten Transportaktionen
`rhmi_setData` (String + JPEG). Cover erscheinen im Feldtrace nur als **`bytes=<n>`** auf
dem TX-Event, nicht als Payload.

**Abgrenzung**

- Kein `am_registerApp` für Spotify, kein `av_*`, keine OAuth-/Web-API-Suche.
- F20 ohne passendes APP-Leaf (Smartthings + ID5) endet bei `setResource failed.` — die Shell läuft **nicht**. Unter Spotify-SAS + ID5 läuft die Shell nach READY (#34, #36/#37).
- Ein exportiertes `rhmi_ackActionEvent` oder `rhmi_setData` ist **kein** Abnahme-Nachweis wie
  Aktion **101** bei `basic-vehicle` (siehe [F20-Feldtest](#f20-feldtest)).

**Auswertung:** In `timeline` nach `LOCAL ACTION_ACCEPTED` mit passender `actionId`, danach
`rhmi_setData` mit `modelId`; bei Bildern zusätzlich `bytes` in den sicheren Feldern. Suche:
`rhmi_onHmiEvent` mit Text in `text` oder `hmiEventDetail`, gefolgt von aktualisiertem Titel-`setData`.

### F20-Feldtest

**Ab 0.2.16 (67).** ID5-Bytes in der APK (`rhmi/id5/`); ZIP optional.
Am F20-Feldtest ist **`id5-spotify-basic-rhmi`** das einzige ID5-Gate (`vehicleFieldRun`).
Parallel **`id5-basic-lab`** (Demo/Monitor, kein Feldlauf-Gate): [ID5-BASIC-LAB-PROFILE](ID5-BASIC-LAB-PROFILE.md).
Bewegung (`Geschwindigkeit ≠ 0`) sperrt nicht (Beifahrer).
**Upload / READY / View:** #27, #33, #34. **Shell-Wire 0.2.15:** #36/#37. **Toolbar:** [#38](../lab-results/lab-results-20261225-f20-basic-0215-run38-e22-toolbar.md).
**Offen:** E22 **#39 ACK** — [E22](E22-ACTION-RESEARCH.md),
[Tagesauswertung 25.12.](../lab-results/lab-results-20261225-f20-basic-0215-dec25-tagesauswertung.md),
[Lab-Profil Desk](../lab-results/lab-results-20261225-f20-id5-basic-lab-profile-0216.md).

Ziel bleibt eine sichtbare Basic-Ansicht und eine bestätigte Bedienaktion, keine
Musiksteuerung. Am [22.12.](../lab-results/lab-results-20261222-f20-basic-tagesauswertung.md)
waren Eintrag, eigenes Icon und Tipp belegt. Alle sechs Versuche mit eigenen Layouts
endeten vor `initialize` bei `DESCRIPTION → MISS → setResource failed.`. Die
[AAIdrive-Messung vom 23.12.](../lab-results/lab-results-20261223-f20-aaidrive-music-deep-analysis.md)
belegt drei Ressourcen und Aktion 336 für AAIdrive, keine Berechtigung für Basic.

1. Fahrzeug parken, nur Basic als Testclient aktiv lassen, myBMW beibehalten.
   Debug-App normal starten. Auf `AUTHENTICATED` warten.
2. Profil wählen und **Menüeintrag anmelden**. Unter Media/Radio Eintrag und Tipp prüfen.
   Ein Ladekreis ohne RHMI ist hier kein Bediennachweis.
3. Beobachtungen im Assistenten einzeln markieren, Ungeprüftes leer lassen. Nach einem
   Fehlschlag kann dasselbe oder ein anderes Profil erneut angemeldet werden.
   **Nächster Versuch – neu verbinden** beendet den Lauf und verbindet neu.
4. **Optional `multimedia-reference`:** ZIP mit `DESCRIPTION`, `TEXTDB`, `IMAGEDB`
   importieren oder den Simulator-Cache nutzen. Nach `READY` öffnen und den sichtbaren
   State dokumentieren. Ab **0.2.6.7** kann die [Demo-Shell](#multimedia-shell-0267)
   zusätzliche Aktionen bestätigen und Demo-Metadaten senden — das zählt **nicht** als
   Bediennachweis für F20-Abnahme.
5. **Bedienversuch `basic-vehicle`:** eingebautes Fahrzeuglayout oder geprüftes ZIP.
   Nach `READY` öffnen, sichtbare Ansicht bewerten, **Aktualisieren** drücken. Nur eine
   reale Aktion 101 mit passender positiver Bestätigung zählt. `SENT` allein bleibt offen.
6. **Stopp** bei Ablehnung, unklarer Antwort, Timeout, Abbruch, unerwarteter HU-Reaktion
   oder Bewegung. Ersten Fehler mit Ressource und Schritt notieren. Den Lauf lokal
   exportieren. Keine persönlichen Angaben in Kommentaren.

**Privates Paket vorbereiten:** Profil `multimedia-reference` oder `basic-vehicle`
wählen und **ZIP auswählen und privat importieren**. Flaches ZIP bis 512 KiB, keine
Ordner, Zusatzdateien oder Manifestdateien. Für `basic-vehicle` nur `DESCRIPTION`,
bytegleich mit [dem Fahrzeuglayout](../../app-basic/src/main/assets/rhmi/rhmi_basic_vehicle_description.xml)
(Einstieg 100, Button 16 → 101, Modelle 41–45). Für die Referenz `DESCRIPTION`,
`TEXTDB`, `IMAGEDB` exakt nach [ID5-Inventar](../../app-basic/src/debug/assets/multimedia-reference.json);
Fokus und State werden aus der geprüften XML abgeleitet. Basic speichert privat ohne
Backup. Fehlend oder ungültig bleibt nicht anmeldbar. Die Dateiprüfung erteilt **keine**
Fahrzeugfreigabe. Der optionale Schalter **F20-Feldtest starten** bleibt für den
bisherigen Telefonmodus; der normale Debug-Start braucht ihn nicht.
[Feldvorlage](../lab-results/lab-results-TEMPLATE-basic-f20-hu-menu.md).

#### Bisheriger Rechnerstart und Katalogvergleich

Seit **0.2.6.4 (52)** bieten die Debug-Skriptstarts die eingebauten Profile ohne SFTP-Einträge.
Ab **0.2.13** ist am Fahrzeug nur noch `id5-spotify-basic-rhmi` das ID5-Feldprofil
(siehe [Historie](#id5-spotify-profile-0268)). Kein automatischer Versand beim Start oder Profilwechsel.

**Nur geparkt.** AAIdrive und andere Lab-Clients trennen, myBMW aktiv lassen. Den
Debug-Build mit der gewohnten lokalen Basic-Konfiguration installieren (siehe oben).
Nur für diesen Test freigegebene Dateien verwenden. Die Prüfung gegen das Inventar
bestätigt die Dateiversion, nicht die Freigabe durch das Fahrzeug.

```bash
# REF und ADB_SERIAL wie beim Schnelltest, kein laufender Simulator erforderlich
python3 scripts/lab-basic-multimedia.py --f20 "$REF"
# Alternative ohne ID5-Dateien: sieben Basic-Profile, Referenz bleibt gesperrt
python3 scripts/lab-basic-multimedia.py --f20 --without-reference
```

Das Skript prüft und überträgt die Dateien einmalig und startet Basic neu. Es legt keine
Portweiterleitung an und bricht bei `adb reverse` auf Geräteports 4004–4008 ab. Ohne
`--f20` bleibt es beim isolierten Simulator. Der F20-Start nutzt den **normalen myBMW-Tunnel**
und ändert weder Basic-Identität noch SAS-Anmeldung. Das Startkennzeichen gilt nur für
diesen Prozess. Wenn Android ihn beendet, ist für die Referenz ein neuer Skriptstart nötig.

1. Im Tab **Menü** das Banner **F20-Feldtest** und `AUTHENTICATED` prüfen. Die Auswahl
   beginnt bei `am-only`, enthält keine SFTP-Profile und wird nicht gespeichert.
2. Ein Profil wählen und **Menüeintrag anmelden**. Bei gemeldeter Geschwindigkeit
   ungleich null ist die Anmeldung gesperrt. Ohne Messwert kann Basic den Stillstand
   nicht prüfen. Nicht losfahren, solange der Versuch läuft.
3. Auf das Ergebnis warten. Unter **Feldtest-Assistent** den Eintrag, das Icon, den
   Ladekreis, die geöffnete Ansicht und die Bedienung einzeln mit **Ja** oder **Nein**
   bewerten. Nicht geprüft = frei lassen. Nochmaliges Tippen hebt die Auswahl auf.
   Im **Kommentar** z. B. „Gelber Ladekreis für 4 s“ notieren. Bei einer unerwarteten
   HU-Abschaltung den Test beenden und nur noch den Verlauf ergänzen.
   **Senden · Versuch #…** überträgt genau den gewählten Versuch. **Kopieren** ist optional.
   `launch=F20` bezeichnet den gewählten Modus, keinen Nachweis der Gegenstelle.
4. **Nächster Versuch – neu verbinden** unter der Anmeldung beendet die bisherige Verbindung
   ohne App-Neustart. Auf die neue
   Authentifizierung warten und das nächste Profil manuell wählen. Erst die
   neue Anmeldung setzt Protokoll, Fehler und Tippzähler zurück. Keine automatische Testfolge.
   Bei Fehler 204, Verbindungsproblemen oder auffälliger HU-Reaktion abbrechen.
5. Optional **Alle Versuche als JSON speichern** und den Zielordner wählen. Nach dem letzten Lauf
   Basic vollständig beenden (auch den Hintergrunddienst). AAIdrive nur separat starten.

Historische Vergleichsmatrix für Skriptstarts, **keine** Aufforderung zur Wiederholung im F20:

| Lauf | Profil | Beobachtung |
|------|--------|-------------|
| A | `am-only` | Eintrag unter Media/Radio, ein Tipp → `am_onAppEvent`, kein RHMI |
| B | `am-custom-icon` | Wie A, aber cyanfarbenes Basic-Symbol statt transparentem Pixel. Position und Symbol fotografieren. |
| C | `am-alternative-category` | Wie A, aber `VehicleInformation` statt `Multimedia`. Wo erscheint der Eintrag? Kategorie aus [AAIdrive](https://github.com/BimmerGestalt/AAIdrive/blob/cc81d8e44563fa3fcd60ffe7f8be32c6e5a63940/app/src/main/java/me/hufman/androidautoidrive/carapp/carinfo/CarInfoApp.kt), Annahme im F20 offen. |
| D | `basic-minimal` | Kontrolle für F. Bei `ready` einmal öffnen, Text prüfen. [Frühere Ablehnung](../lab-results/lab-results-20261222-f20-basic-0.2.4-checkresource.md). |
| E | `basic-static` | Bei `ready` öffnen: feste Textzeile zwischen zwei Trennlinien, keine Live-Daten. |
| F | `basic-focus-only` | Nur sinnvoll, wenn D `ready` erreicht. Identische XML, gleicher Fokus, kein `setData`. Sichtbare Ansicht mit D vergleichen. |
| G | `basic-vehicle` | Bei `ready` öffnen, fünf Anzeigen mit der Fahrt-Ansicht vergleichen, einmal „Aktualisieren“ testen. |
| H | `multimedia-reference` | Drei geprüfte Dateien; bei `ready` öffnen, State dokumentieren. Ab **0.2.6.7** optional Shell (Transport + Demo-Metadaten) nur auf iDriveSim — keine echte Wiedergabe. |

Bei RHMI für jede tatsächlich erreichte Ressource `checkResource`, ggf. `setResource`
mit Ergebnis und Laufzeit, dann `initialize`, `ready`, Tipp und **sichtbare Ansicht**
getrennt erfassen. Bei Ablehnung endet die Kette, keine erzwungene Initialisierung.
Ein Cache-Treffer belegt keine Upload-Freigabe. `setResource failed.` allein belegt
keine bestimmte Ursache. [Feldvorlage](../lab-results/lab-results-TEMPLATE-basic-f20-hu-menu.md).

Im Tab **Feldtest-Assistent** zeigt Basic ab **0.2.6.4** zusätzlich `endReason`,
fehlende oder noch offene HU-Antworten sowie die Zahl nur gesendeter Schreibvorgänge
(siehe [Deep Logging](#deep-logging-0264)).

### Deep Logging (0.2.6.4) {#deep-logging-0264}

Ziel: jede Menü-Anmeldung als **chronologische, protokollnahe Evidenz** auswertbar machen
(F20, iDriveSim, später Simulator-Vergleich), ohne Rohframes, Payload-Bytes, CDS-Werte,
SAS-Material oder freie Anzeigetexte zu exportieren. Das JSON-Schema bleibt
`idrive.basic.field-runs.v1`; ältere Exporte ohne `timeline`/`analysis` bleiben gültig.

#### Pipeline

| Schicht | Rolle |
|---------|--------|
| `:protocol` — `EtchCorrelationReader` | Liest `_messageId` / `_inReplyTo` (SDBM-Hashes `0xd347ba08` / `0xa4881074`) nur aus der **obersten** Etch-Struktur; keine Heuristik in Byte-Arrays oder verschachtelten Custom-Feldern |
| `:idrive-runtime` — `EtchSession` | `observeDecoded` liefert jedes dekodierte `StreamItem` synchron **vor** dem Collector (verhindert verlorene letzte Antwort vor `EOF`); `closeInfo` mit Transportgrund; `callCorrelated` filtert `_result_*` nach `inReplyTo` |
| `:feature-rhmi` — `MenuTrace` | Wandelt TX/RX und lokale Outcomes in `BasicFieldEvent` um (`AmMenuClient.onTrace`) |
| `:app-basic` — `FieldTrace` / `FieldJournal` | Pro Versuch: Zustand, Korrelation, `analysis`, Schreiben in `*.jsonl`; Zusammenführung nur bei **Senden** oder **Alle Versuche als JSON speichern** |

#### Lokale Dateien (`files/field-runs/`)

| Datei | Inhalt |
|-------|--------|
| `<n>.json` | Zusammenfassung des Versuchs (Phasen, `steps`, `errors`, `observations`, `comment`, `analysis`, optional ohne volle `timeline`) |
| `<n>.jsonl` | Eine JSON-Zeile pro `BasicFieldEvent` (append-only während des Laufs) |

`droppedEvents` zählt nicht geschriebene oder nicht lesbare Zeilen. Ein Hinweis im Assistenten bedeutet:
die Auswertung kann unvollständig sein.

#### Richtungen und Operationen

| `direction` | Bedeutung |
|-------------|-----------|
| `TX` | Geplanter Schreibversuch auf dem Wire (`requestId` = Etch-Request des Clients) |
| `RX` | Dekodierte HU-Nachricht (`am_*`, `rhmi_*`, `_result_*`, sonst `UNKNOWN` / `DECODER_FAULT`) |
| `LOCAL` | App-seitiges Ergebnis oder Lebenszyklus (`SESSION_START`/`SESSION_END`, `CONNECTION`, Schritt-`outcome`) |

Sichere `fields` (Auszug): `handle`, `modelId`, `state`, `actionId`, `eventId`, `componentId`,
`amEventCode`, `resultKind`, numerisches oder boolesches `result`, ab 0.2.6.5
`exceptionText` als `HU_EXCEPTION`, ggf. `typeHash` / `bodyLength`. **Nicht** enthalten:
Rohbytes, `logDetail()`, CDS, Zertifikate, VIN, freie Strings aus Ressourcen.

Bei `_result_*` auf RX-Zeilen zusätzlich:

| `correlation` | Bedeutung |
|---------------|-----------|
| `BY_ID` | `_inReplyTo` trifft eine offene Anfrage |
| `METHOD_ONLY` | Kein `_inReplyTo`, genau eine passende offene Operation |
| `LATE_BY_ID` | Antwort nach lokalem `TIMEOUT`/`CLOSED` |
| `UNMATCHED` | Keine sichere Zuordnung |

`elapsedMs` auf korrelierten RX-Zeilen = Zeit von TX bis Antwort (`offsetMs`-Differenz).

Nur gesendete Runtime-Schritte (ohne HU-Bestätigung): `rhmi_triggerEvent`, `rhmi_setData`,
`rhmi_ackActionEvent` — in `analysis.unconfirmedWrites` gezählt, sobald lokales `outcome`
`SENT` ist. Das ist **kein** Nachweis, dass die HU den Fokus oder die Daten übernommen hat.

Ab 0.2.6.5 enthält `analysis.interaction` den letzten Fokus (`focusRequestId`, `focusSent`,
`focusReply`) und die letzte akzeptierte Aktualisierung (`actionSequence`, `handle`,
`actionId`, `ackRequestId`, `ackSent`, `ackReply`). `LOCAL ACTION_ACCEPTED` bindet die
positive TX-Bestätigung über `fields.actionSequence`, Handle und Aktions-ID an diesen
Versuch. Nur ein passendes `BY_ID` liefert eine Rückmeldung, auch wenn sie vor dem
lokalen Schreibabschluss ankommt. Neue Aktion, neuer Fokus oder neue Sitzung übernehmen
keine alte Bestätigung. Fehlende Felder in v1-Altberichten bedeuten **unbekannt**.
`LOCAL EARLY_PRESS` kennzeichnet einen zu frühen Tipp; er wird nicht nachgeholt.
Nur explizit zugeordnete Antworten treiben die Installation voran: gültige leere
Antworten sind bei Upload, Initialisierung und Handlern erlaubt, nicht als Handle oder
Cache-Aussage. `CACHED` überspringt den Upload dieser Ressource, `MISS` führt zum Upload.

#### `steps` vs. `timeline`

- `timeline`: vollständige Ereigniskette (Export).
- `steps`: kompakte Messtabelle — RHMI-Bootstrap wie bisher **plus** ab 0.2.6.4 AM-Schritte
  (`am_create`, `am_addAppEventHandler`, `am_registerApp`) mit Roundtrip-`elapsedMs`, sofern
  eine HU-Antwort korreliert wurde.
- `sendOnly=true`: weiterhin nur lokale Schreibdauer (`SENT`), keine HU-Roundtrip-Zeit.

#### `endReason` (Versuchsende)

| Wert | Typische Ursache |
|------|------------------|
| `MENU_ENDED` | Ab 0.2.6.5 auch bewusster Abschluss per **Nächster Versuch – neu verbinden** nach dem Bootstrap |
| `MANUAL_RECONNECT` | Verbindungswechsel während des Laufs, auch ältere manuelle Wechsel |
| `EOF` / `READ_ERROR` / `DECODER_ERROR` | Transport-Leseende oder Decoder-Abbruch |
| `LOCAL_CLOSE` | Socket lokal geschlossen |
| `CANCELLED` | Coroutine/Job abgebrochen |
| `UNKNOWN` | Kein `SessionCloseInfo` verfügbar |

`SESSION_END` in der `timeline` trägt dieselbe Information in `fields.reason` und optional
`fields.transport` (Rohtransportcode).

#### `analysis` (automatische Kurzauswertung)

| Feld | Bedeutung |
|------|-----------|
| `lastStep` | Letzte gestartete Wire-Operation vor Ende |
| `missingReplies` | Offene Anfragen nach Ende oder nach `TIMEOUT`/`CLOSED` |
| `pendingReplies` | Offene Anfragen im laufenden Versuch |
| `unconfirmedWrites` | Anzahl `SENT` ohne passende `_result_*` je Operation |
| `unknownMessages` / `decoderFaults` | Zähler aus `RX` |

Die Karte **HU-Fehler** und die Felder `errors`/`failure` bleiben für Operatoren lesbar;
die `timeline` ist die maschinenlesbare Quelle für Latenz und Antwortlücken.

#### Mini-Beispiel (gekürzt)

```json
{
  "direction": "RX",
  "operation": "_result_am_create",
  "inReplyTo": 10,
  "correlation": "BY_ID",
  "requestId": 10,
  "elapsedMs": 84,
  "fields": { "resultKind": "INT", "result": "3" }
}
```

### Senden im Menü

Einmalig in **Einstellungen** SSH-Ziel und Passwort speichern. Nur im vertrauenswürdigen
Heimnetz oder über eine geprüfte VPN-Verbindung zum Lab-Host verwenden: Der vorhandene
Debug-SFTP-Client prüft den SSH-Hostschlüssel nicht. Die App baut selbst kein VPN auf.
Die HU-Verbindung ist für den Upload nicht erforderlich.

**Senden · Versuch #…** schreibt eine JSON-Datei unter `idrive-lab/inbox/basic-menu/`
auf dem gespeicherten SFTP-Server. Erst nach dem vollständigen Transfer wird `.part`
in `.json` umbenannt. Enthalten sind nur der ausgewählte Versuch, dessen Messungen,
`timeline`, `analysis`, `endReason`, HU-Fehler, Bewertung und Kommentar (bis 1000 Zeichen).
Keine Rohframes, Diagnose-SAS oder CDS. Keine allgemeine Gerätediagnose,
Zugangsdaten, SAS-Protokolle oder anderen Versuche. Keine persönlichen Angaben eintragen.
Nach einer fehlgeschlagenen Übertragung bleibt der Versuch lokal. Nummer auswählen,
ggf. ergänzen und nochmals senden. Jeder Versand erzeugt eine eigene Datei; kein
automatischer Versand und kein automatischer Verbindungswechsel.

### Vergleich mit iDriveSim

Ohne Fahrzeugverbindung dieselben Profile über `python3 scripts/lab-basic-multimedia.py "$REF"`
oder `python3 scripts/lab-basic-multimedia.py --without-reference` starten. **Nur iDriveSim**
prüfen. Pro Versuch dieselben Tipps und Beobachtungen wie im F20 verwenden. Ein Wechsel
des Skriptmodus startet den Prozess neu; die lokalen Ergebnisse bleiben erhalten.

Der Verlauf nummeriert alle manuellen Debug-Anmeldungen gemeinsam, auch im normalen
Start (`NORMAL`, wird im Vergleich ignoriert). Über die Nummer lassen sich
frühere Versuche nachbewerten, auch nach normalem Debug-Neustart. Die Fortschrittsanzeige
zählt unterschiedliche versuchte Profile je Modus, nicht erfolgreiche Installationen.
**Leeren** löscht nur die aktuelle Logansicht. Der private Verlauf unter `files/field-runs/`
bleibt bis zum Löschen der App-Daten erhalten. Der Export ist lokal und unabhängig von
„Diagnose senden“. Er enthält Prüfsummen, keine XML-/ZIP-Dateien, Rohframes oder CDS-Werte.
Vor Weitergabe HU-Fehlertexte prüfen.

`idrive.basic.field-runs.v1` enthält in `runs` die Versuchsnummer, Zeitstempel (Unix-ms),
App-Version, Startmodus, Profil, AM-Parameter, `resourceBytes`, `sasAppAsset`,
`rhmiMetaAppId` (ab **0.2.7**), Handles, Phasen, Fehler, `endReason`,
Tippzähler, letzte 80 Ereignisnamen, Messungen und die getrennten manuellen
`observations` und `comment`. Ab **0.2.6.4** zusätzlich:

- `timeline`: chronologische Menü-Ereignisse mit `direction` (`TX`/`RX`/`LOCAL`),
  `operation`, sicheren `fields` (Handles, IDs, `resultKind`, `exceptionText` kurz),
  optional `requestId`/`inReplyTo`/`correlation` und `offsetMs` relativ zum Versuchsstart.
- `analysis`: `lastStep`, `missingReplies`, `pendingReplies`, `unconfirmedWrites`,
  Zähler für `UNKNOWN`/`DECODER_FAULT`.
- `droppedEvents`: abgeschnittene oder nicht lesbare Zeilen in der lokalen `*.jsonl`.

`steps` enthält RHMI-Bootstrap und ab 0.2.6.4 auch AM-Anmeldung mit HU-Antwortzeiten.
Bei `sendOnly=true` ist nur die lokale Schreibdauer gemessen, keine HU-Antwort.
`SENT` und `unconfirmedWrites` sind kein Sichtnachweis. Die vollständige `timeline` wird
erst beim **Senden** oder **JSON speichern** materialisiert, nicht bei jedem Kommentar.

```bash
# Eine gemeinsame Datei oder getrennte Exporte von zwei Geräten
python3 scripts/compare-basic-field-runs.py basic-field-runs-16.json
python3 scripts/compare-basic-field-runs.py f20.json sim.json
python3 scripts/compare-basic-field-runs.py --include-normal alt.json f20.json sim.json
python3 scripts/compare-basic-field-runs.py ~/idrive-lab/inbox/basic-menu/run-*.json
```

Das Tool vergleicht den jeweils jüngsten Lauf je Profil und Modus und fasst unter `groups`
alle Wiederholungen mit identischen Eingaben zusammen (Latenz-Min/Median/Max, variable
Outcomes, `endReason`, Interaktionsmuster aus `timeline`). Bei erneutem Versand desselben
Versuchs zählt die letzte Fassung (`exportedAtMs`). Reihenfolge in Paaren: F20, Simulator.
`--include-normal` ergänzt nur den separaten Abschnitt `normal`. Ein `NORMAL`-Lauf ist
nie ein F20- oder Simulatorpartner. Parallel zu `numbers` stehen `launchSource`,
`runStatus` (`COMPLETE`, `FAILED`, `ABORTED`, `INCOMPLETE`) und `refreshStatus`.
`NO_ACTION`, `ACK_OPEN` und `SENT_ONLY` sind kein Nachweis, `REPLY_ERROR` ist keine
positive Antwort. Auch `REPLY_OK` belegt allein keine sichtbare Ansicht.
`MISSING_PEER`, `DIFFERENT_INPUTS` und `INCOMPLETE` markieren fehlende Vergleichbarkeit.
`interactions` vergleicht die RX/TX-Sequenz ohne Handles und Uhren. `SAME_PROTOCOL`/
`DIFFERENT_PROTOCOL` beziehen sich auf Phasen, Fehler und Bootstrap inklusive AM-Schritte.
Klicks, Beobachtungen (`null` = nicht geprüft) und `errors` separat lesen.
Latenzen und Handle-Nummern entscheiden nicht über Gleichheit.
Abweichungen mit redigierten Belegen im Simulator nachstellen, nicht als generelle
HU-Regel übernehmen.

Unter `groups[].interactionPatterns` vergleicht das Skript wiederholte Läufe mit gleichen
Eingaben (`SETTINGS`: Version, Kategorie, Icon-/Ressourcen-Hashes, Fokus-/State-/Label-IDs).
`variable` listet Felder mit unterschiedlichen Outcomes oder Endgründen; `stepLatenciesMs`
fasst Roundtrips pro `(operation, resource)` zusammen (Median/Min/Max über Wiederholungen).

### RHMI-Öffnen nach Tipp

Bei Minimal, Static und Fahrzeugdaten sendet `AmMenuClient` nach **ready** beim Tipp `rhmi_triggerEvent` und `rhmi_setData`
als eigene Log-Schritte gemäß `RhmiOpenBehavior` (für `basic-minimal`: IDs aus
`BasicRhmiMinimal` / Asset-XML). Bei `rhmi_onActionEvent` muss der Handle oder der registrierte
Ident passen; widersprüchliche oder fehlende Zuordnungen werden ignoriert. Bei den Basic-Layouts bestätigt Basic
den Einstieg (100) und bei laufender Live-Anzeige die Aktualisierung (101) mit `success=true`.
Fremde oder nicht unterstützte Aktionen werden ignoriert. Ein Fehler danach beendet die AM-Anmeldung nicht.

### Basic · Fahrzeugdaten (0.2.6)

`CarService` verwendet den `CarTelemetry`-Stand der Fahrt-Ansicht, ohne weitere CDS-Abos.
`VehicleRhmi.kt` formatiert ausschließlich Geschwindigkeit (41), Drehzahl (42), Gang (43),
Tankinhalt (44) und Reichweite (45). `—` bedeutet fehlender Wert, `0` bleibt sichtbar.
Nur Gang-Code 2 wird als R angezeigt. Bei neuer Authentifizierung wird die Telemetrie geleert.

Erst nach `ready` und dem AM-Tipp setzt Basic den Fokus und den Text der Schaltfläche
„Aktualisieren“ (Modell 444). `RhmiLiveModels` sendet alle fünf Zeilen, danach Änderungen
in Abständen von mindestens 500 ms. Ein erneuter Tipp oder Aktion 101 ersetzt den laufenden
Versand und sendet den gesamten aktuellen Stand erneut. Das liest keine Properties neu aus.
Der Versand endet bei Linkverlust oder lokalem Sendefehler. Ein Wechsel des HU-Bildschirms
stoppt ihn noch nicht; dafür fehlt der Nachweis des Fokusverlust-Events.

### Abnahme 0.2.6.5 — Simulator und Fahrzeug getrennt

**7T + iDriveSim, keine Fahrzeugverbindung.** Voraussetzungen wie bei der
[0.2.5-Abnahme](../lab-results/lab-results-20261222-basic-7t-idrivesim-accept-025.md),
deutsche Android-Oberfläche, Debug-APK aus diesem Stand. Mit `ADB_SERIAL` das Lab-Gerät wählen.

```bash
./gradlew :app-basic:assembleDebug
export BASIC_APK="$PWD/app-basic/build/outputs/apk/debug/app-basic-debug.apk"
./scripts/lab-basic-idrivesim-accept-025.sh  # Regression basic-minimal
BASIC_RHMI_PROFILE=basic-vehicle ./scripts/lab-basic-idrivesim-rhmi-menu.sh
python3 scripts/lab-basic-idrivesim-accept-vehicle.py --help
python3 scripts/lab-basic-idrivesim-accept-vehicle.py sim-101.json
```

1. `rhmi/bootstrap` mit `profile=basic-vehicle` und `rhmi/ready` prüfen. Unter Media/Radio
   „iDrive Basic“ wählen und OK drücken. `rhmi/snapshot_sent` allein beweist keine Anzeige.
2. **E14:** `driving.speedActual` im Simulator z. B. von 0 auf 37 km/h ändern, ohne zu tippen.
   Für beide Werte Fahrt-Tab, sichtbare HU und Modell 41 aus `/api/rhmi/preview-model`
   mit Zeitstempel vergleichen. Unveränderte Modelle sollen keine erneuten Sends auslösen.
3. **E13:** Auf der HU „Aktualisieren“ drücken. Sim-Wire für `rhmi_onActionEvent`
   (`actionId=101`, Handle oder Ident) und eingehendes `rhmi_ackActionEvent` für denselben
   Handle und Aktion mit `success=true` sichern. Der Telefon-Log `rhmi/ack_sent` allein reicht
   nicht. Ohne HU-Aktion oder Rückkanal bleibt E13 offen. Der neue Snapshot enthält fünf Modelle.
4. Verbindung trennen und ohne Geschwindigkeitswert neu anmelden: Modell 41 zeigt `—`,
   nicht 37. Separat `am-only` prüfen: kein RHMI-Bootstrap. Nur redigierte Belege ins Git.

Für E13 **vor** dem Anmelden die Erhebung aus `--help` einrichten. Der Fahrzeugprofil-Start
nutzt den isolierten Simulatorport und prüft das Banner. Der Offline-Prüfer liest eine
manuell redigierte Beobachtung, keinen Telefonexport: in einer Lab-Sitzung und auf einem
Handle die Modelle 41–45, dann Simulator-TX Aktion 101, RX positive Bestätigung und erneut
alle fünf Modelle ohne zwischenzeitliche Wertänderung. `OPEN` (2) bei fehlendem oder
widersprüchlichem Beleg; `PASS` (0) bestätigt nur die Konsistenz. E13 und E14 erst nach
manueller Prüfung aktualisieren. Den [F20-Test mit Basic](#f20-feldtest) getrennt durchführen.

**Historischer Sichtvergleich, nur AAIdrive.** Basic getrennt lassen, bekannte AAIdrive-Musikkonfiguration
verbinden und die Musikquelle im iDrive öffnen. Foto und Zeitstempel mit dem AAIdrive-Protokoll
korrelieren. Referenz aus Audit A-2026-190: `ui_description_multimedia_v3.xml`, 92 085 B,
MD5 `e9e31c31110680e13b7a112a7d77eb55`. `checkResource` je Ressource, eventuellen Upload,
`initialize` und sichtbare Ansicht separat festhalten. Ohne Paketnachweis nur die sichtbare
Musikansicht dokumentieren. Der B3-Cache-Treffer belegt keine Upload-Freigabe für Basic.

### Protokoll & Diagnose

- Eingehende Frames werden **vor** dem nächsten ausgehenden Schritt geloggt.
- `_result_rhmi_checkResource`: `result=0/1` oder bool — fehlendes `result` bricht mit
  „unklares result“ ab (kein stilles `setResource`).
- Handles: AM und RHMI erscheinen in der UI und im Kopier-Export (`menuLogText`).
- Tags: `rhmi/bootstrap`, `rhmi/handle`, `rhmi/ready`, `rhmi/failed`.

## SFTP-Katalog (Debug)

Gleiche Zugangsdaten wie Theme-Update (`ServerStore`). Standardpfad:

`idrive-lab/dist/basic-rhmi/`

Struktur:

```text
basic-rhmi/
  catalog.json
  <dir>/
    menu.json
    description.xml
    …
```

**catalog.json** (Beispiel):

```json
{
  "profiles": [
    { "dir": "basic-minimal", "title": "Basic minimal" }
  ]
}
```

**menu.json** (Beispiel):

```json
{
  "id": "lab-menu",
  "title": "Lab Menü",
  "version": "0.1",
  "mode": "rhmi_minimal",
  "resources": {
    "DESCRIPTION": "description.xml"
  },
  "sha256": {
    "DESCRIPTION": "abcdef…"
  }
}
```

Modus `am_only` / `am-only` lädt keine RHMI-Ressourcen. Keys unter `resources` sind
`RhmiResourceType`-Namen (`DESCRIPTION`, `TEXTDB`, …).

Nach Sync liegen Bundles unter `files/basic-rhmi/<dir>/`. Profil-Liste:
`BasicRhmiCatalog.allProfiles(context)`.

Host-Sync (auch automatisch mit `publishBasicDist`):

```bash
./scripts/sync-basic-rhmi-dist.sh
```

Ziel: `~/idrive-lab/dist/basic-rhmi/`. Nicht ins APK packen, bis SHA in SAS freigegeben ist.

Sim-Regression (erwartet `rhmi/ready`):

```bash
./scripts/lab-basic-idrivesim-rhmi-menu.sh   # Default: id5-spotify-basic-rhmi (E22)
BASIC_RHMI_PROFILE=basic-minimal ./scripts/lab-basic-idrivesim-rhmi-menu.sh
```

## Autorisierte Bundles

Für erfolgreiches `setResource` auf dem F20 braucht die HU passende SHA-256-Einträge im
SAS-APP-Zertifikat für `lab.idrive.basic.rhmi` (bzw. konfigurierte `applicationId`).
Freigegebene XML/Assets gehören in `rhmi-authorized/` (siehe AAIdrive-Doku), nicht in den
öffentlichen SFTP-Katalog, bis die Whitelist passt.

## Tests

```bash
./scripts/check-basic-release.sh
./gradlew :protocol:test :feature-rhmi:testDebugUnitTest :app-basic:testDebugUnitTest
./gradlew -PbasicFieldProfiles=true :app-basic:testDebugUnitTest
```

Relevante Unit-Tests: `RhmiInstallationTest` (Cache vs. setResource, unklares checkResource),
`HuMenuStateTest`.

## Feldmessungen

- Stufe 1: [lab-results-20261221-f20-basic-0.2.1-hu-menu.md](../lab-results/lab-results-20261221-f20-basic-0.2.1-hu-menu.md)
- Stufe 2 minimal: [lab-results-20261221-f20-basic-0.2.2-hu-menu-rhmi.md](../lab-results/lab-results-20261221-f20-basic-0.2.2-hu-menu-rhmi.md)

Vorlage weiterhin: [lab-results-TEMPLATE-basic-f20-hu-menu.md](../lab-results/lab-results-TEMPLATE-basic-f20-hu-menu.md).