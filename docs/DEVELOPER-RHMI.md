# RHMI & App Manager

Stand: **0.4.5**. Grafik und DESCRIPTION im Detail: [DEVELOPER-RHMI-GRAPHICS.md](DEVELOPER-RHMI-GRAPHICS.md). Feldlauf 16.12.: [lab-results/lab-results-20261216-f20-idrivelab-044-hu-menu-cds.md](lab-results/lab-results-20261216-f20-idrivelab-044-hu-menu-cds.md).

## Zwei Pfade in iDriveLab

### 1. Legacy „Menü senden“ (Labor / Sim)

- `am_create` → Handle → `am_registerApp` + vier `rhmi_setData` auf Musik-Modelle **444–447**, Handle **23** (B3-Spine, `SIMULATOR`/Fremdapp-Beleg).
- Kein eigenes RHMI-`DESCRIPTION`-Set; kein vollwertiger Medienlisten-Eintrag mit eigener Car-App.

### 2. Auto-HU-Menü & RHMI Shell (0.4.x, F20-Ziel)

Nach **AUTHENTICATED** (Schalter **Auto-HU-Menü**, Tab **Lab**):

1. **`am_create` / `am_registerApp`** — Eintrag **iDriveLab** in der HU-Liste (Feld OK, A-2026-189).
2. **`rhmi_create`** mit `RHMIMetaData` (eigene App-ID).
3. **`rhmi_setResource`** — DESCRIPTION-XML (`assets/lab/rhmi_lab_menu_description.xml` bzw. minimal für Tests).
4. Warten auf **`_result_rhmi_setResource`** (ab **0.4.2** vor `rhmi_initialize`).
5. **`rhmi_initialize`**, Event-Handler, **`rhmi_setState`** / Content-Updates.
6. Screens: Logo (IMAGEDATA), Live-Values (CDS-Anbindung), Control mit `rhmi_ackActionEvent` zurück zur App.

Fehler aus der HU erscheinen in `exceptionText` auf `_result_rhmi_*` (Decoder ab 0.4.2).

**Feldblocker (F20, Dez 2026):** `_result_rhmi_setResource` → **`setResource failed.`** für **Lab-DESCRIPTION** (~4 KiB) und seit **0.4.5** auch für **`rhmi_minimal_description.xml`** (~1 KiB) — Session `20261216-080626`, `LAB_DIAG rhmi_description_fallback` ohne Erfolg. Kein `rhmi_initialize` → Menü-Spinner bei `am_onAppEvent` (0.4.4: `hu_menu_blocked`). **OPEN** in A-2026-189 — nächster Schritt: AAIdrive-Car-App/IMAGEDB/`setResourceCached`.

## Capabilities

- `rhmi_getCapabilities` liefert eine große String-Map (~**176** Merkmale am F20-Typ, **SIMULATOR** bis Dekodierung in Session).
- Dekodierung füllt `capabilities.json` mit `items[]`; leere Datei bedeutet nicht „keine HU-Antwort“, sondern oft „noch nicht angefragt/dekodiert“.

## Ereignisse

- RHMI-Etch-Namen mit bekanntem Hash → zusätzlich `rhmi/events.jsonl`.
- `rhmi_onHmiEvent` / `rhmi_onActionEvent` erkannt; Payload-Felder für Replay noch nicht voll ausgepackt — Rohbytes bleiben in `events.jsonl` / `packets.bin`.

## Darstellung

Kein Pixel-genaue HU-Vorschau in der App: `rhmi/resources.json` dokumentiert die Lesart der Console, nicht das Fahrzeugdisplay.

---

## HU-Menü: gelber Kreis („lädt“) — was die HU erwartet

**Symptom:** Nach Tipp auf den registrierten Listen-Eintrag **iDriveLab** dreht die HU einen gelb/orangen Fortschrittskreis. Das heißt in der Praxis: die HU hat eine **Remoting-Rückmeldung** vom Telefon erwartet (RHMI/AM sichtbar schalten, Action bestätigen) und bekommt sie nicht rechtzeitig oder nicht in der erwarteten Form.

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

Vergleich mit AAIdrive: **`aaidrive-lab-*`** → `files/lab/remoting-journal.jsonl` (labdbg) listet dieselben Methodennamen chronologisch; Paarung per `compare-aaidrive-idrivelab-inbox.sh`.

### Nächste Schritte (Menü — ohne auf die Fahrt zu warten)

**Nach deiner Session (Priorität):**

1. **Triage** anhand der `rg`-Zeilen oben: Kam **`am_onAppEvent`** beim Kreis? War **`labRhmiReady`** erreichbar (`_result_rhmi_initialize` ok)?
2. Falls **`am_onAppEvent` ja**, aber kein sichtbarer Screen: **`rhmi_triggerEvent`** (Focus) + optional **`focusEvent`** in DESCRIPTION aus Kit-Beispiel (`IDriveConnectKit/.../ui_layout.xml`) nachziehen.
3. Falls **`rhmi_onActionEvent` actionId=100** ohne Follow-up: expliziten Zweig wie State **100** + Content-Frames (wie bei `openHuLabSurfaceIfReady`).
4. **`rhmi_onHmiEvent`** dekodieren (`componentId`, `eventId`) und minimal loggen — Replay gegen AAIdrive journal.

**Code/Protokoll-Backlog (kurz):**

- `RhmiCalls.rhmiTriggerEvent` + Aufruf aus `am_onAppEvent` (State **100**).
- DESCRIPTION: `focusEvent` an `hmiState` **100** koppeln (nach Kit-Vorbild).
- Decoder: `AMEvent`-Typ und `appId` strukturiert statt nur `amEventDetail`.
- Feldziel **A-2026-189** / **C-POST-RHMI-002**: Menüeintrag öffnet RHMI-Lab-Oberfläche ohne Endlos-Spinner.

Operator-Ablauf unverändert: [FIELD-F20-DATA.md](FIELD-F20-DATA.md), [PRODUCT-UI.md](PRODUCT-UI.md) (Auto-HU-Menü).