# F20 · iDrive Basic **0.3.12** — State-24-Menü-Lab (Icons, Texte, Listen)

**Datum:** 28.12.2026 (Nachmittag, Ortszeit)  
**Profil:** `id5-spotify-basic-rhmi` (E22-Feld)  
**Host:** Research Session Engine / RHMI Lab Executor · Debug-Kanal `192.168.178.205:18765` (Token `-`)  
**APK auf dem Phone während des Laufs:** **0.3.12** (`versionCode` 88) — Listenwahl-Reaktion **erst in frisch gebauter Dist** (gleiche Versionsnummer, neuer Bytecode)

**Normativ:** [ID5-DESCRIPTION-MAP](../basic/ID5-DESCRIPTION-MAP.md) · [RESEARCH-SESSION-ENGINE](../basic/RESEARCH-SESSION-ENGINE.md) · Menü-Lab [Gesamtbericht 26.12.](lab-results-20261226-idf5-menu-lab-gesamtbericht.md)

---

## 1. Kernaussage

| Thema | Wire | HU (Operator) | Klassifikation |
|--------|------|----------------|----------------|
| **IMAGEID** auf Toolbar **465–475** in **State 24** | PASS | **JA** — alle sechs Icons getauscht; zwischendurch „zweite Lupe“ nach partiellem Tausch | **MEASURED** — sichtbarer Pfad = `audioHmiState` 24, nicht State 23 / Modell **616** |
| **IMAGEID** Mission **616/154 @ State 23** (P0 `leg-los`) | WIRE_CONFIRMED (autonom + manuell) | **NEIN** (kein sichtbares Icon) | **HU_REJECTED** für `rendering.model_616…` vs. **MEASURED** für 465–475 |
| **Toolbar-Tooltips** `rhmi_set_data` **464–474** | PASS | **JA** — „LAB: Quellen, Suche, …“ | **MEASURED** |
| **`rhmi_shell_apply`** (Titel/Künstler) | PASS | **JA** — geänderte Überschrift nach „Punkt 1“ | **MEASURED** (Modelle **447/445**) |
| **Listen** `raw_etch_phone_menu` **515/554/530/570** mit „Titel – Beschreibung“ | PASS | Tooltips/Listentexte bestätigt; **Zeilenwahl** ohne Inhalt | Listen **sichtbar**; **Select → Reaktion** **nicht** auf alter APK |
| **Spaltenköpfe** **513/514** | PASS | nicht einzeln bestätigt | Wire only |

**Fazit:** Das, was der Operator in der **Spotify-ID5-Shell** sieht, wird über **State 24** und die **Toolbar-`imageIdModel`s 465–475** sowie **String-Modelle 464–474 / 447–446** zuverlässig beschrieben. **State-23-Leiste (616)** und Planner-P0 sind für **Sichtbarkeit** die falsche Achse. **Listen-Inhalt** ist per Host setzbar (3-Spalten-Tabelle); **Leben** (Zeile wählen → Metadaten) erfordert Telefonlogik + gemeinsame Shell-State (siehe §6).

---

## 2. Session-Verlauf

1. **Autonomous / P0** (`RS-2026-12-28-001`): `RHMI-IMG-616-154`, Operator **NEIN**; `set_state` 23 → ggf. FM-Radio-Detour; Recovery über Basic/E22-Profil.
2. **Executor State 24:** Toolbar-Icon-Tausch (154↔155…), danach vollständiger Ersatz durch IMAGEDB-IDs **1000, 153, 160, 161, 152, 1007**.
3. **Beschriftungen:** `rhmi_shell_apply`, Tooltips, Playlist **458**, Apps-Liste **515**.
4. **HU kurz aus** → Profil **E22** neu gesendet → Diagnose wieder **READY**, Handle **21**, neuer `debugSessionId`.
5. **Listen mit Beschreibungen** (zweimal gesendet auf Anforderung).
6. Operator wählt **ersten Punkt** — **keine** sichtbare Reaktion; Host **`rhmi_shell_apply`** für „Punkt 1 – Suche in Bibliothek“ → **Überschrift sichtbar**.

Engine-Snapshot beim Session-Ende: `WAITING_FOR_HU_OBSERVATION` auf Mission **616-154** (historisch; inhaltlich durch State-24-Evidenz überholt).

---

## 3. Experiment-Bundles (Inbox, nicht in Git)

Basis: `~/idrive-lab/inbox/basic-debug-probes/`

| Experiment-ID | Ergebnis | HU-Observation |
|---------------|----------|----------------|
| `EXP-STATE24-TOOLBAR-ALL-NEW-ICONS` | PASS | `hu-observation.json` — JA, alle getauscht |
| `EXP-STATE24-LABELS` | PASS | `hu-observation.json` — LAB Tooltips JA |
| `EXP-STATE24-LIST-DESCRIPTIONS` | PASS | `hu-observation-shell-reaction.json` — Überschrift nach shell_apply JA |

Executor-Specs (Referenz im Repo): `tools/rhmi_lab/examples/state24-*.json`.

### 3.1 Toolbar IMAGEID (State 24)

Nach `rhmi_trigger_event` **6 → 24**:

| Taste | Modell | IMAGEID (neu) |
|-------|--------|----------------|
| 1 | 465 | 1000 |
| 2 | 467 | 153 |
| 3 | 469 | 160 |
| 4 | 471 | 161 |
| 5 | 473 | 152 |
| 6 | 475 | 1007 |

### 3.2 Listen-Beschriftung (3-Spalten-Phone-Menü)

Pro Zeile **eine** String-Zelle: `Punkt N – Beschreibung` (kein separates Untertitel-Feld im Wire-Encoder).

- **515** (Apps): 10 Zeilen, Köpfe **513/514** per `rhmi_set_data`
- **554** (Suchen), **530** (Queue), **570** (Aktionen): jeweils Demo-Zeilen

---

## 4. Abgrenzung 616 / State 23 vs. 465–475 / State 24

| Pfad | Operator | Interpretation |
|------|----------|----------------|
| **616 + State 23 + IMAGEID 154** | NEIN | Desk-Toolbar State 23 ≠ sichtbare Audio-Shell der Fotos ([#34](lab-results-20261224-f20-basic-0212-run34-ready.md)) |
| **465–475 + State 24 + IMAGEID** | JA | Korrekt für E22-Sicht |

Planner-P0 **`RHMI-IMG-616-154`** sollte für **Sichtbarkeits-Claims** nicht vor State-24-Toolbar-Missionen priorisiert werden.

**Desk-Ergänzung (DESCRIPTION-Querschnitt, siehe §9):** Die Negativ-Beobachtung zu **616** ist vermutlich **nicht IMAGEID-abhängig**, sondern **strukturell** — die State-23-Toolbar-Buttons **616–621** sind in der signierten DESCRIPTION mit Eigenschafts-Flags versehen, die **Sichtbarkeit/Bedienbarkeit auf `false`** setzen. Weitere IMAGEID-Sweeps auf diesen Modellen liefern voraussichtlich keine neue Erkenntnis.

---

## 5. Executor / Host-Fixes (dieser Push)

| Änderung | Zweck |
|----------|--------|
| `tools/rhmi_lab/runner.py` | `modelId`/`imageId` wieder an `rhmi_set_data` durchreichen (Bug `missing_modelId`) |
| `tools/rhmi_lab/wire.py` | Gradle-Export `PHONE_MENU_B64`, `PLAYLIST_B64` |
| `raw_etch_phone_menu` | Host-Listen ohne neue APK-RPC |
| `rhmi_set_phone_menu` (Debug-RPC) | `labels` pipe-getrennt, synchronisiert Shell + Wire |
| `RhmiMultimediaShell` | Overrides für Listenzeilen; **272/278/315/334** → `setMetadata` aus gewählter Zeile |
| `probes.py` | State-23-Probe ohne festes `id5-basic-lab`-Precondition (Feldprofil) |

---

## 6. Offen / nächste Fahrt

1. **Dist installieren:** `~/idrive-lab/dist/iDriveBasic-debug.apk` (Build 28.12. ~16:30, enthält Listenwahl-Logik).
2. **`rhmi_set_phone_menu`** oder Executor-Spec erneut ausführen (nach HU-Reset sind Laufzeit-Strings/Icons weg).
3. **Punkt wählen** → Titel springt **ohne** manuelles `shell_apply` vom Host.
4. Capability Map / `research-state.yaml` nach Review im Repo nachgezogen (616-Sicht **REJECTED**, State-24 **MEASURED**, P0 **RHMI-LIST-SELECT-STATE24**).
5. Echte **App-Discovery** / zweizeilige Browse-Zellen = separates Produktthema (AAIdrive-Parität, Mechanismus **§11**).
6. **State 23** erneut nur über **Inhaltsbereich** (Listen **624–626**, Bild **615**, Label **622**) — nicht über Toolbar **616–621**; vorher **§9.2** und FM-Radio-Risiko **§10** lesen.

---

## 7. Reproduktion

```bash
export RHMI_DEBUG_HOST=<phone-ip> RHMI_DEBUG_TOKEN=-
PYTHONPATH=. python3 -m tools.rhmi_lab.cli run tools/rhmi_lab/examples/state24-toolbar-all-new-icons.json
PYTHONPATH=. python3 -m tools.rhmi_lab.cli run tools/rhmi_lab/examples/state24-list-descriptions.json
```

Voraussetzung: `rhmiPhase=READY`, Profil `id5-spotify-basic-rhmi`, ein TCP-Client (kein paralleler `leg-los` während Executor-Läufe).

---

## 8. Audit- und Planner-Einordnung (Nachzug)

- **technology-audit A-2026-191** / **C-ID5-POST-007** (Menü-Lab 0.2.18–0.2.21 ohne F20 `versionCode` ≥ 69): dieser Lauf (**0.3.12**, `versionCode` 88, Nachmittag 28.12.) liefert die fehlende **F20-Feld-Evidenz** für dynamische State-24-Beschreibung (Icons, Texte, Listen).
- **Capability Map** (Commit nach `0b7506d`): **616/State-23-Sichtbarkeit → REJECTED** (scoped); **465–475 @ 24 → MEASURED**; **IMAGEID 1000** auf **465** MEASURED; **interaction.list.selection_to_metadata** bleibt UNKNOWN bis Dist-Feldtest.
- **Planner-P0** wechselt von `RHMI-IMG-616-154` auf **`RHMI-LIST-SELECT-STATE24`** (Listenwahl → Titel ohne Host).

---

## 9. DESCRIPTION-Querschnitt: State-23-Toolbar vs. State 24 (Desk)

**Quelle:** ID5 **DESCRIPTION** (Spotify-SAS, vorliegende F20-Referenz); Abgleich mit Feldtag 28.12. Keine Legende für Property-IDs in der Ressource — Semantik unten **INFERENCE**, keine FACT.

### 9.1 Toolbar-Buttons: Properties nur bei State 23

Vergleich der Toolbar-Button-Definitionen über `toolbarHmiState` / `audioHmiState`:

| State | Buttons (Feld) | `<properties>` auf Buttons |
|-------|----------------|----------------------------|
| **10** | 8, **sichtbar** bestätigt | **keine** |
| **24** | 6, **sichtbar** bestätigt (465–475) | **keine** |
| **23** | Buttons **139–144**, Modelle **616–621** | **jeder** Button: `property id="1"` → **false**, `property id="2"` → **false** |

**INFERENCE (übliche Komponentenschemata, hier nicht aus Legende bestätigt):** Property **1** = sichtbar, **2** = aktiv/bedienbar. Dann sind die sechs State-23-Toolbar-Buttons in der **signierten DESCRIPTION statisch als unsichtbar und deaktiviert** markiert — unabhängig von Laufzeit-`IMAGEID`.

**Passt zur Feldbeobachtung:** `rhmi_setData` auf Modell **616** wurde **vom Draht akzeptiert**, auf der HU erschien **kein** Icon. Ihr habt vermutlich die **Bildquelle** eines Buttons beschrieben, der laut Ressource **nicht gerendert** werden soll — **nicht** primär ein IMAGEDB-/IMAGEID-Problem.

**Capability-Einordnung:** `rendering.model_616.imageid_* .runtime_visible` bleibt **REJECTED** (scoped State **23** / Toolbar **616–621**). Nicht als „weitere IMAGEIDs testen“ (**UNKNOWN**) führen, sondern als **strukturell blockiert (DESCRIPTION)** dokumentieren. Das schließt **IMAGEID auf 465@24** (MEASURED) und andere Achsen nicht aus.

### 9.2 State 23: Inhaltsbereich (bisher nicht als Lab-Ziel)

Neben der blockierten Toolbar hat State **23** einen **eigenen Komponentenbereich** (Shelf-ähnlich, kompakter):

| Komponente | id | Modell | Rolle (Desk) |
|----------|-----|--------|----------------|
| list | 133 | **624** | Liste |
| list | 134 | **625** | Liste |
| separator | 135 | — | Trenner |
| label | 136 | **622** | Text |
| image | 137 | **615** | Bild (`raImageModel` **615** im Berichtsjargon) |
| list | 138 | **626** | Liste |

Diese Elemente tragen **nicht** die `property 1/2 = false`-Kombination der Toolbar-Buttons **616–621**. **INFERENCE:** Laufzeit-**`setData`** / Listen auf **624–626** und **IMAGEID/IMAGEDATA** auf **615** sind **vielversprechender** als weitere Toolbar-IMAGEID-Versuche auf **616** — entspricht der ursprünglichen Suche nach **Menüebene mit Text+Bild**, nur über den **Hauptbereich** von State **23**, nicht über die Leiste.

**Status:** **UNKNOWN** / kein F20-Nachweis in diesem Lauf; optional eigene Mission nach Abschluss **Listen-Selection @ 24**.

---

## 10. Methodik und State-23-Risiken

### 10.1 Toolbar-Icons: atomar setzen

Die **„zweite Lupe“** beim **Teiltausch** der sechs Toolbar-Icons ist sehr wahrscheinlich ein **Rendering-Timing-Artefakt**: Icons **nacheinander** → HU zeigt **inkonsistenten Zwischenstand**.

**Methodik (ab nächstem Icon-Test):** alle **sechs** `IMAGEID`s setzen, **danach erst** Operator-Foto / **JA/NEIN** — keine Bewertung von Zwischenständen.

### 10.2 `set_state` 23 → FM-Radio / Session-Destabilisierung

Beim P0-Lauf führte **`set_state` 23** zeitweise in eine **FM-Radio-Ansicht**; Recovery über **E22/Basic-Profil** war nötig.

**Interpretation (INFERENCE):** Wechsel nach State **23** aus der laufenden Spotify-Shell kann die **App-Bindung** kurzzeitig verlieren und die HU auf eine **native Quelle** fallen lassen.

**Offen:** Ursache (State-23-Inhalt vs. Transition vs. Handler) **ungeklärt**. Vor erneuten State-23-Experimenten (**§9.2**): **stehend**, Recovery-Schritte bereit, nicht parallel mit kritischen State-24-Läufen.

| Punkt | Status |
|-------|--------|
| State 23 per RPC erreichbar | **MEASURED** (Wire) |
| State 23 ohne native FM-Detour | **UNKNOWN** |

---

## 11. Listen füllen und Selektion (AAIdrive-Referenz, Desk)

**Normativ (29.12. Nachzug):** [RHMI-LIST-MECHANICS.md](../basic/RHMI-LIST-MECHANICS.md) · [RHMI-PROTOCOL-REFERENCES.md](../basic/RHMI-PROTOCOL-REFERENCES.md) — DATA/PROPERTY/ACTION; **570 ≠ CustomActionsView** als Source-Fact; Modell **570** = **`hmiState` 18** (nicht `audioHmiState` 24).

### 11.0 Epistemik 28.12.: `setData(570)` bei Session-Fokus 24

Inbox `experiment-EXP-STATE24-LIST-DESCRIPTIONS`: nach `rhmi_trigger_event(6→24)` wurden **515/554/530/570** per `raw_etch_phone_menu` beschrieben. `rhmi-trace.jsonl` zeigt in dieser Phase `rhmi_onHmiEvent` **FOCUS** mit `componentId=24`, **kein** Nachweis `hmiState=18` beim Schreiben auf **570**.

| Aussage | Klassifikation |
|---------|----------------|
| Wire akzeptiert List-`setData` auf **570** | **WIRE-MEASURED** |
| Operator bestätigte Listentexte | **F20-MEASURED** (ohne State-Zeitstempel) |
| Text beweist **570** sichtbar bei **aktivem State 24** | **OFFEN** — Navigation zu State **18** vs. lockere HU-Bindung |
| Nächster IMAGEDATA-Test | **State 18** + `wait_until` / `VISIBLE` **11** (Protokoll-Doku) |

**Referenz:** AndroidAutoIdrive (`CustomActionsView.kt`, `AppSwitcherView.kt`, `BrowseView.kt`). Modelle **515/554/530/570** gehören zu **`hmiState` 11/16/12/18** (Apps/Suche/Queue/Aktionen), nicht zur Mitte von **audioHmiState 24** (**458** = `playListModel`). **CustomActionsView** erkennt States per `fits()` (eine List-Komponente), **ohne** Modellnummer **570** im Code.

### 11.1 Drei Zellen pro Zeile (`rhmi_setData` auf List-Modell)

AAIdrive setzt pro Liste einen **`RHMIListAdapter`**; das Kit serialisiert **`rhmi_setData`** auf dem **List-Modell**. Jede Zeile hat **drei Zellen**:

1. **Checkbox-Spalte:** `IMAGEID` des Häkchens (aktive App) oder Leerstring  
2. **Icon-Spalte:** `RHMIResourceData(IMAGEDATA, …)` — App-Icon **PNG 48×48**, **roh am Draht**, **kein** IMAGEDB-Slot nötig  
3. **Text-Spalte:** App-Name / Titel  

**Bezug zum Feldlauf:** Format **`Punkt N – Beschreibung`** nutzt dieselbe **3-Spalten-Tabelle**, mit Text in Spalte **3** und leeren Spalten **1–2** — deshalb waren Listentexte **sichtbar**. **Icons in Listen** für Basic: Spalte **2** mit **IMAGEDATA** füllen (Toolbar weiterhin IMAGEDB-**IMAGEID**, dort u. a. **1000/1007** MEASURED).

### 11.2 Inhaltsquellen (Produktlogik, nicht HU)

| Liste | Modell (ID5) | AAIdrive-Quelle |
|-------|----------------|-----------------|
| **Apps** | **515** | `MusicAppDiscovery` — installierte Medien-Apps (+ Bluetooth-Pseudo-Eintrag); bei Fokus **redraw** |
| **Aktionen** | **570** | Vom Controller gemeldete **CustomAction**s, wieder 3-Spalten + IMAGEDATA |
| **Durchsuchen** | **554** | **BrowseState**-Stack, `MusicBrowser.subscribe`; **getNextState()** rotiert Browse-States |

**iDriveLab-Feldlauf:** Demo-Zeilen per Host (`raw_etch_phone_menu` / `rhmi_set_phone_menu`), **kein** MediaBrowser — belegt **Host → sichtbare Liste**, nicht App-Discovery.

### 11.3 Selektion (fehlte auf alter APK, Ziel der neuen Dist)

AAIdrive registriert **zwei** getrennte Actions pro Liste:

```kotlin
listApps.getSelectAction()?.asRAAction()?.rhmiActionCallback = RHMIActionListCallback { onClick(it) }
listApps.getAction()?.asHMIAction()?.getTargetModel()?.asRaIntModel()?.value = playbackView.state.id
```

- **SelectAction → `rhmiActionCallback`:** Zeilenindex zurück ans Telefon → Metadaten / Logik (entspricht Basic **272/278/315/334** → `setMetadata` / `rhmi_shell_apply` auf **447/445**).  
- **HMIAction:** Ziel-**State** (Navigation).  

**Fokus / Häkchen:** AAIdrive setzt den Cursor nicht nur per `setData`, sondern per **FocusEvent**: `triggerEvent(mapOf(0 to listApps.id, 41 to rowIndex))` — Komponenten-ID **Arg 0**, Zeilenindex **Arg 41**. Für Basic relevant: **Event-Typ 6→24** kannte das Lab bereits; **Arg 41 auf Liste** ist dieselbe Familie, andere Semantik (**UNKNOWN** am F20 für Basic-eigene Nutzung).

### 11.4 Übertrag auf iDrive Basic (nächste Dist / Feldfahrt)

1. Zeilen wie AAIdrive: **3 Spalten**, optional **IMAGEDATA** in Spalte 2.  
2. **`rhmiActionCallback`** auf **SelectAction** der Listen **515 / 554 / 570 / 530** (Basic: Overrides + Action-IDs aus DESCRIPTION).  
3. Aus Index **Shell-Zeile** lesen → **`rhmi_shell_apply`** auf **447/445** (ohne Host manuell — Ziel **`RHMI-LIST-SELECT-STATE24`**).  

Damit ist die Kette **identisch zur AAIdrive-Architektur**, mit eigenem State statt MediaBrowser-Stack.

---

## 12. Listenzeile: Icon-Zelle vs. Text (Aktionen / Modell 570)

**Bezug:** OEM-Screenshot „Aktionen“ (Skip Backward mit „30 ↶“ links vom Text) — **INFERENCE** aus Operator-Foto + Desk-Schema, kein neuer F20-Wire-Lauf.

| Spalte | Inhalt |
|--------|--------|
| 0 | optional leer |
| 1 | **IMAGEDATA** oder **IMAGEID** — „30 ↶“ sitzt im **Bild**, nicht im String |
| 2 | Text, z. B. `Skip Backward_morris_miniplay` |

Unser Feldlauf mit Text in Spalte 3 und leeren Spalten 1–2 (`Punkt N – Beschreibung`, Basic-Encoder) erklärt **Text sichtbar, Symbole fehlend**. Nächster gezielter Nachweis: **State 18**, **`LIST_COLUMNWIDTH "57,0,*"`**, **IMAGEDATA** in Spalte **0** auf **570** (CustomActions-Referenz) → **UNKNOWN** bis F20.

**Toolbar vs. Liste:** Toolbar **465–475** = **IMAGEID** / IMAGEDB (**MEASURED** @24). Listenzeilen = bevorzugt **IMAGEDATA** (AAIdrive), ohne freien IMAGEDB-Slot pro Aktion.