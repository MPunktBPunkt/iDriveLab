# RHMI & App Manager

Stand: **Lab 0.4.13**, **Basic 0.2.15**. Grafik: [DEVELOPER-RHMI-GRAPHICS.md](DEVELOPER-RHMI-GRAPHICS.md). [Feldbericht Lab 16.12.](lab-results/lab-results-20261216-f20-idrivelab-044-hu-menu-cds.md). **Basic-ID5 am F20:** Upload #27, READY #33/#34, View #34, Shell-Wire #36/#37 — [Gesamtbericht](lab-results/lab-results-20261224-rhmi-gesamtbericht.md), [Landkarte](basic/ID5-DESCRIPTION-MAP.md), [E22](basic/E22-ACTION-RESEARCH.md). **AAIdrive-Autorisierung:** [DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION.md](DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION.md). **Feld/W0–W2:** [DEVELOPER-RHMI-EXPERIMENTS.md](DEVELOPER-RHMI-EXPERIMENTS.md) (Tab **RHMI** ab 0.4.10).

iDriveLab-eigene Lab-XML bleibt am F20 bei `setResource failed.`. Basic öffnet die unveränderte ID5-DESCRIPTION unter Spotify-SAS und `lab.idrive.basic.rhmi`.

Der App Manager (AM) macht einen Eintrag auswählbar. Das Remote Human Machine Interface
(RHMI) stellt die Oberfläche auf der Head Unit (HU) dar. Eine erfolgreiche Registrierung
ist weder eine Bestätigung für das Layout noch eine eigene Audioquelle.

## Warum `setResource failed.` vor dem Menü-Tap entscheidend ist

- [075256, Ereignisse](examples/reference-sessions/session-20261216-075256/events.jsonl):
  `rhmi_create` liefert Handle 21 (Sequenz 81). Die HU lehnt die DESCRIPTION bereits
  um 07:53:03,066 UTC ab (86). Erst 10,32 s später meldet sie `am_onAppEvent`
  für `lab.idrive.console` (89). Lokal folgen `labRhmiReady=false` und `hu_menu_blocked`
  (90–91). Der Rückkanal funktioniert; ein Action-Ack für diesen AM-Callback wäre falsch.
- [080626, RHMI](examples/reference-sessions/session-20261216-080626/rhmi/events.jsonl):
  wieder Handle 21 (722), dann 737→785 und 807→872 mit derselben Exception.
  4119 und 986 Bytes sind Etch-Bodygrößen, nicht die XML-Größen (4063/930 Bytes).
  Auch die Minimalversion scheitert. Kein `rhmi_initialize`, kein belegter Tap in diesem Lauf.
  Damit wurde die Anzeige eines Bildes in **keiner** der beiden Aufnahmen getestet.

**Ursache (Quellenanalyse AAIdrive, 17.12.2026):** RHMI-Uploads werden HU-seitig gegen
**SHA-256-Digests** im SAS-APP-Zertifikat (`SAS.Digests.*`) geprüft (`verifyResource`);
`rhmi_checkResource` nutzt nur **MD5** als Cache. AAIdrive sendet **unveränderte**
OEM-Pakete aus `assets/carapplications/<slot>/` mit dem **passenden** `*.p7b` pro Slot
(Musik=`multimedia`, Karte=`smartthings`, …). iDriveLab-XML — auch minimal — steht in
keiner Digest-Liste für `lab.idrive.console.rhmi`. Details, Inventar und Matrix
„verwenden/modifizieren“: [DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION.md](DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION.md).
Audit: [bimmergestalt-rhmi-checkresource](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/bimmergestalt-rhmi-checkresource-2026-11-17).
B3 `resource_checks.json` belegt nur Cache-Hits, **keine** iDriveLab-Freigabe.

## Zwei Pfade in iDriveLab

### 1. Historisch: „Menü senden“ (Labor / Sim, kein Fahrzeugablauf)

- `am_create` → Handle → `am_registerApp` + vier `rhmi_setData` auf Musik-Modelle **444–447**, Handle **23** (B3-Spine, `SIMULATOR`/Fremdapp-Beleg).
- Kein eigenes RHMI-`DESCRIPTION`-Set; kein vollwertiger Medienlisten-Eintrag mit eigener Car-App.

### 2. Auto-HU-Menü: Vertrag für das Fahrzeug

Nach **AUTHENTICATED** (Schalter **Auto-HU-Menü**, Tab **Lab**):

1. Nur ein für die eigene Anwendung freigegebenes, unverändertes Paket nutzen.
   Das Map-Muster (DESCRIPTION und IMAGEDB) ist ein Beispiel, keine Lizenz.
   `assets/lab/rhmi_*description.xml` und die festen Lab-IDs sind Simulator-Testdaten.
2. AM-Handler und Registrierung von `rhmi_create` unterscheiden. Nur den aktuell
   zurückgelieferten RHMI-Handle verwenden, niemals 21 oder 23 fest einbauen.
3. Pro Paketbestandteil (DESCRIPTION, ggf. TEXTDB und IMAGEDB) auf das Ergebnis warten:
   `boolean rhmi_checkResource(byte[] hash, int handle, int size, string name, RHMIResourceType type)`.
   `hash` = MD5 der unveränderten Bytes, `size` = deren Länge, `name` = `""`.
   Bei `true` weiter zum nächsten Bestandteil. **Nur** bei explizitem `false`
   `void rhmi_setResource(int handle, byte[] data, RHMIResourceType type)` senden und
   Erfolg abwarten. `setResourceCached` bezeichnet diese Client-Logik, keinen neuen RPC.
   Cache-Identifikation ist keine Autorisierung.
4. Erst nach allen Ressourcen `rhmi_initialize` senden. Erst nach dessen Erfolg
   HMI- und Action-Handler anmelden. Bei Exception, unklarer Antwort oder Linkverlust
   nicht auf Verdacht fortsetzen. Eine neue Verbindung benötigt neue Handles.
5. Beim Start den Fokus auf den zur DESCRIPTION passenden State setzen und die
   gebundenen Modelle aktualisieren. Action-Callbacks separat bestätigen.
   `exceptionText` und Ergebnisse pro Aufruf prüfen: Schreiben allein beweist keine Anzeige.

### Konfiguration und aktueller Funktionsumfang

[RhmiAssets.kt](../app/src/main/kotlin/lab/idrive/console/lab/RhmiAssets.kt) erwartet
für `vehicle-bmw` das lokale, nicht mitgelieferte Verzeichnis
`app/src/main/assets/rhmi-authorized/`. Nur Dateien einsetzen, deren Nutzung
und Auslieferung für die eigene App erlaubt sind. Die Dateien landen im APK.

- `description.xml`: unveränderte UTF-8-DESCRIPTION, ein `pluginApp` unter
  `pluginApps`, keine DTD. Das aktuell unterstützte Layout ist bewusst eng gefasst.
- `layout.properties`: UTF-8, maximal 4096 Bytes, eine Zeile `Name=Wert` pro
  Eintrag, keine doppelten oder unbekannten Namen. `descriptionSha256` ist die
  hexadezimale SHA-256-Prüfsumme der lokalen Datei, **keine** Freigabe.
  `stateId`, `focusEventId`, `textModelId`, `imageModelId` sind positive Ganzzahlen
  aus genau dieser XML. Der Zielzustand muss Text (Titel oder Label) und Bild binden.
- `textdb.zip` bzw. `imagedb.zip` nur bei Bedarf mit `textdbSha256` bzw.
  `imagedbSha256` im selben Manifest. Nicht deklarierte Zusatzdateien werden nicht gesendet.

Fehlt die Zuordnung oder ist sie widersprüchlich, endet der Start lokal mit
`rhmi_blocked`. Es gibt keinen Fahrzeug-Fallback auf die Lab-XML.
[RhmiInstallation.kt](../protocol/src/main/kotlin/lab/idrive/protocol/etch/RhmiInstallation.kt)
wartet pro Schritt auf die passende Antwort (`inReplyTo`, Ergebnistyp und ggf.
Handle). Die Console setzt ein Zeitlimit von 15 Sekunden pro Schritt.
Erst nach Bestätigung beider Handler fordert sie beim Menüpfad die AM-Registrierung an.
Der reine Shell-Aufruf braucht keinen Listeneintrag. Der Fahrzeugpfad zeigt zunächst
Text und ein lokal erzeugtes JPEG (240 × 100). Beim AM-Start werden Fokus und Inhalte
erneut angefordert. Eine bedienbare Seitenleiste ist noch **kein** Bestandteil dieses
Mappings. Unbelegte Fahrzeugaktionen werden nicht als erfolgreich bestätigt.

## Capabilities

- `rhmi_getCapabilities` liefert eine große String-Map (~**176** Merkmale am F20-Typ, **SIMULATOR** bis Dekodierung in Session).
- Dekodierung füllt `capabilities.json` mit `items[]`; leere Datei bedeutet nicht „keine HU-Antwort“, sondern oft „noch nicht angefragt/dekodiert“.

## Ereignisse

- RHMI-Etch-Namen mit bekanntem Hash → zusätzlich `rhmi/events.jsonl`.
- `rhmi_onHmiEvent` / `rhmi_onActionEvent` erkannt; Payload-Felder für Replay noch nicht voll ausgepackt — Rohbytes bleiben in `events.jsonl` / `packets.bin`.

## Darstellung

Kein Pixel-genaue HU-Vorschau in der App: `rhmi/resources.json` dokumentiert die Lesart der Console, nicht das Fahrzeugdisplay.

---

## HU-Menü: gelber Kreis („lädt“) — historische Diagnose 0.4.4/0.4.5

**Symptom:** Nach Tipp auf den registrierten Listen-Eintrag **iDriveLab** dreht die HU einen gelb/orangen Fortschrittskreis. Die folgenden Namen, festen IDs und Logmeldungen beschreiben den damaligen Stand und die Lab-XML, nicht die neue Fahrzeugzuordnung.

Es gibt **zwei getrennte Ereignisketten** (oft beides in einer Session):

| Auslöser | Etch-Callback (Telefon ← HU) | Typische AAIdrive-Reaktion | iDriveLab (0.4.4+, `ConsoleViewModel`) |
|----------|------------------------------|----------------------------|--------------------------------------|
| Nutzer wählt **App in der Medienliste** | **`am_onAppEvent`** (`appId`, `AMEvent`, z. B. Start) | Fokus auf RHMI-State: **`rhmi_triggerEvent`** (Kit: `FocusEvent`) + ggf. AV-Kontext; Music: siehe unten | **`openHuLabSurfaceIfReady`**: **`rhmi_triggerEvent(1→100)`** + **`rhmi_setState(100)`** + Content; **`LAB_DIAG`** wenn `!labRhmiReady` |
| Nutzer tippt **Button / Entry** in der RHMI-Oberfläche | **`rhmi_onActionEvent`** (`actionId`, optional `args`) | Action-Callback im Kit, dann **`rhmi_ackActionEvent(handle, actionId, …, success)`** | **`handleRhmiActionEvent`**: Ack + State/Data (**100** = Hauptmenü, **101–104**, **201–202**); **`LAB_DIAG`** `hu_rhmi_action_reply` |

**`rhmi_onHmiEvent`** (Fokus, Rotary, Komponenten) ist ein dritter Strang: AAIdrive leitet `componentId` / `eventId` an States/Komponenten weiter; iDriveLab protokolliert, reagiert aber noch nicht vollständig.

### Ablauf in AAIdrive (Quell-Review, `/home/martin/projects/AAIdrive`)

Referenz-Apps nutzen dasselbe Muster über **IDriveConnectKit** (`io.bimmergestalt.idriveconnectkit.rhmi`):

1. **`rhmi_addActionEventHandler` / `rhmi_addHmiEventHandler`** nach erfolgreichem **`rhmi_initialize`** (sonst keine Actions/HMI-Events).
2. Bei **`rhmi_onActionEvent`**: Lookup `app.actions[actionId]` → `onActionEvent(args)` → synchron **`rhmi_ackActionEvent(..., success=true|false)`** (MusicApp, CarInfoApp, MapApp, …).
3. Bei **`am_onAppEvent`**: mindestens **`appId`**; häufig **`AMEvent.AM_APP_START`** in Tests.
   - **CarInfoApp** (einfach): `focusTriggerController.focusState(infoState.state, true)` — das ruft intern `FocusEvent.triggerEvent(mapOf(0 → state.id))` auf → Wire: **`rhmi_triggerEvent`** (`RHMIApplicationEtch`).
   - **MusicApp** (komplex): `av_requestContext`, dann erstes **`RHMIEvent.FocusEvent`** mit Ziel-State der Playback-Ansicht; bei Fehler ggf. RHMI-App neu erzeugen und erneut triggern.

**`FocusTriggerController`** (`AAIdrive/.../FocusTriggerController.kt`): einziger Zweck — beim Listen-Tap die HU auf den richtigen **`hmiState`** zu fokussieren. Ohne Fokus-Event bleibt die Oberfläche oft leer oder hängt im Ladezustand, auch wenn `rhmi_setData` schon gelaufen ist ([DEVELOPER-RHMI-GRAPHICS.md](DEVELOPER-RHMI-GRAPHICS.md) §9.3).

**`combinedAction` in DESCRIPTION** (`rhmi_lab_menu_description.xml`): Menü-Buttons nutzen `raAction` **+** `hmiAction` (`sync="false"`). Die HU kann lokal den State wechseln (`hmiAction`), sendet aber parallel **`rhmi_onActionEvent`** für die **`raAction`** — das Telefon **muss** `rhmi_ackActionEvent` liefern, sonst wartet die UI. iDriveLab bestätigt Actions **101–104** und **201–202** und setzt den passenden State nach.

**Entry-Button** (`raAction` **100**): ab **0.4.4** öffnet wie Listen-Tap das Hauptmenü (Trigger + State + Content). Unbekannte `actionId` werden nur ge-ackt.

### Logging (0.4.4)

| Quelle | Menü-relevant |
|--------|----------------|
| **`events.jsonl`** `HU_TO_PHONE` | `am_onAppEvent` (`amAppId`, `amEventDetail`), `rhmi_onActionEvent` (`actionId`), `rhmi_onHmiEvent` (`componentId`, `eventId`) |
| **`events.jsonl`** `PHONE_TO_HU` | `rhmi_triggerEvent`, `rhmi_ackActionEvent`, `rhmi_setState` (`state`), `rhmi_setData` |
| **`LAB_DIAG`** `LOCAL` | App-Entscheidung: `hu_menu_blocked`, `hu_menu_surface_opened`, `hu_rhmi_action_reply` — siehe [DEVELOPER-SESSION-FORMAT.md](DEVELOPER-SESSION-FORMAT.md) |

Vor **0.4.4** fehlten strukturierte `rhmi_onHmiEvent`-Felder und **`LAB_DIAG`** bei blockiertem Menü; Outbound-Etch war vorhanden, aber ohne lokale „warum keine Antwort“-Zeile.

### Offene Lücken

| Thema | Status | Wirkung am F20 |
|-------|--------|----------------|
| **`labRhmiReady`** nur nach **`rhmi_initialize` ohne Exception** | Gate für `am_onAppEvent` + Live-Value-Push | War **`initialize` 204 / setResource failed** (0.4.1): Listen-Tap → **keine** Antwort, Kreis dreht |
| **`rhmi_onHmiEvent`** nicht **beantwortet** | Nur Capture + `LAB_DIAG` | Rotary/Focus auf Komponenten ggf. unbeantwortet |
| AM-Map **`mainstateId`** (AAIdrive Key **8**, oft `-1` oder State-ID) | iDriveLab-Register prüfen in `EtchCalls` / AM-Map | Kann HU-Erwartung an „Haupt-State“ beeinflussen — mit nächster Session vergleichen |

### Session lesen: „Was hat die HU angefordert?“

Nach **Senden** auf dem Research-Host (`~/idrive-lab/inbox/session-<id>/`):

```bash
# AM-Start vs. RHMI-Actions (Zeitstempel um den Menü-Tap herum)
rg 'am_onAppEvent|rhmi_onActionEvent|rhmi_onHmiEvent' session-*/events.jsonl session-*/rhmi/events.jsonl

# RHMI-Bootstrap erfolgreich?
rg '_result_rhmi_setResource|_result_rhmi_initialize|exceptionText|setResource failed' session-*/events.jsonl

# Hat iDriveLab geantwortet?
rg 'rhmi_ackActionEvent|rhmi_setState|rhmi_setData|rhmi_triggerEvent' session-*/events.jsonl
```

| Feld in `events.jsonl` | Bedeutung |
|------------------------|-----------|
| `am_onAppEvent` → `amEventDetail` | Grobe Token aus dem Etch-Body (App-ID / Event-Strings) — **kein** vollständiges `AMEvent`-Enum yet |
| `rhmi_onActionEvent` → `actionId` | z. B. **100** (Entry), **101** (Logo), **102** (Values), … siehe `LabRhmiIds` |
| `_result_rhmi_*` → `exceptionText` | HU lehnt DESCRIPTION/Initialize ab |

Vergleich mit AAIdrive: **`aaidrive-lab-*`** → `files/lab/remoting-journal.jsonl` (labdbg) listet dieselben Methodennamen chronologisch; Paarung per `compare-aaidrive-idrivelab-inbox.sh`. Musik/AM/AV: im AAIdrive-Repo `docs/lab-music-diagnostics.md` und `scripts/analyze-lab-music-journal.py` (`type=music_discovery` in derselben Journal-Datei).

### Abnahme im Stand

1. Zuerst ohne breites CDS-Abo: Paket und Modellzuordnung prüfen, pro Typ Cache-Ergebnis
   bzw. Upload-Erfolg und danach Initialisierung und Handler belegen. Bei Ablehnung hier stoppen.
2. Eintrag antippen: AM-Callback, Fokus und zunächst **ein** statisches Bild nachweisen.
   Ansicht schließen und nochmals öffnen. Sichtbarkeit auf der HU separat bestätigen.
3. Zielbild, sofern das freigegebene Layout es erlaubt: links „Übersicht“ und „Motor“,
   rechts eine statische Grafik mit Außentemperatur oder Drehzahl. Für eine bedienbare
   Liste sind echte Komponenten und Aktionen nötig; gezeichnete Zeilen sind keine Buttons.
4. Erst danach einen CDS-Wert zuschalten. Bei Fehler, veraltetem Wert oder fehlendem
   Signal „—“ zeigen. Link trennen und erneut aufbauen; keine alten Handles weiterverwenden.

Operator-Ablauf unverändert: [FIELD-F20-DATA.md](FIELD-F20-DATA.md), [PRODUCT-UI.md](PRODUCT-UI.md) (Auto-HU-Menü).