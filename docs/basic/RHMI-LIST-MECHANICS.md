# RHMI lists: DATA · PROPERTIES · ACTIONS

**Stand:** 28.12.2026 · Normativ für Feldnachweise und PiDrive-Listen-Tests.

Dieses Dokument präzisiert, wie **Listen** auf der akzeptierten ID5-Shell funktionieren — getrennt von Toolbar-**IMAGEID** und Cover-**IMAGEDATA** auf **456**.

## Evidenzklassen (Listen)

| Klasse | Bedeutung |
|--------|-----------|
| **SOURCE-DOCUMENTATION-FACT** | [BMWConnectedAnalysis](https://github.com/BimmerGestalt/BMWConnectedAnalysis) — Listen-Parameter, Properties, ACK-Paradigma ([RHMI-PROTOCOL-REFERENCES.md](RHMI-PROTOCOL-REFERENCES.md)) |
| **SOURCE-CODE-FACT** | Direkt aus AAIdrive / IDriveConnectKit (Pfad + Commit-Pin im Repo-Verweis) |
| **DESCRIPTION-FACT** | `ui_description.xml` — State/Modell-Zuordnung |
| **WIRE-MEASURED** | Etch-Trace; kein Operator-HU |
| **STRUKTURANALOGIE** | F20-DESCRIPTION + AAIdrive-View passen zusammen; **keine** feste Modellnummer im AAIdrive-Code |
| **F20-MEASURED** | Operator- oder Wire-Evidenz am realen Fahrzeug |
| **F20 FIELD UNKNOWN** | Mechanismus aus Referenz bekannt; eigener Basic-Pfad noch nicht nachgewiesen |

AAIdrive-Pin für Zitate unten: `~/projects/AAIdrive` · `CustomActionsView.kt` (upstream).

---

## Drei Laufzeitmechaniken

```text
RHMI (Listen)
├── DATA      rhmi_setData → RHMIDataTable / Zellen (TEXT, IMAGEDATA, IMAGEID)
├── PROPERTIES rhmi_setProperty → z. B. LIST_COLUMNWIDTH
└── ACTIONS   SelectAction / HMIAction → Callback, FocusEvent, RHMIActionAbort
```

Ein **korrektes `setData` auf das List-Modell** reicht nicht, wenn **Spaltenbreiten** oder **Action-Handler** fehlen — das erklärt teils frühere „Wire ok, HU anders“-Beobachtungen.

**Basic heute:** `rhmi_set_data` / `rhmi_set_data_image` / Shell-Listen über `RhmiDataTable.IconMenuRow` (**DATA**). **`rhmi_set_property`** über Debug-RPC (seit 0.3.15/0.4.1 allowlist + PiDrive-Executor); **F20-Wirkung UNKNOWN**. Model **570** ↔ CustomActionsView = **STRUCTURAL ANALOGY**, nicht feste ID-FACT (AAIdrive).

---

## SOURCE-CODE-FACT: AAIdrive `CustomActionsView`

Strukturelle Erkennung — **keine** Hardcodierung von Modell **570**:

```kotlin
// CustomActionsView.kt — fits()
state.componentsList.size == 1 && state.componentsList[0] is RHMIComponent.List
```

Zeilenaufbau (`RHMIListAdapter`, 3 Zellen, **0-basiert**):

| Index | CustomActionsView | Inhalt |
|-------|-------------------|--------|
| 0 | Icon | `graphicsHelpers.compress(icon, 48, 48, invert?)` → **IMAGEDATA** |
| 1 | — | leerer String `""` |
| 2 | Text | Action-Name |

**PROPERTY (SOURCE-CODE-FACT):** `listComponent.setProperty(LIST_COLUMNWIDTH, "57,0,*")`.

**ACTION (SOURCE-CODE-FACT):**

- `rhmiActionCallback` auf **Listen-Action** → `actionList[index]` → `musicController.customAction(action)`
- Nicht-Dwell: `FocusEvent.triggerEvent(mapOf(0.toByte() to playbackView.state.id))` (Ziel-**State-ID** in Arg **0**)
- `CustomActionDwell`: `throw RHMIActionAbort()` — Navigation unterdrücken, Liste offen lassen

**Spalten sind view-spezifisch:** `AppSwitcherView` nutzt dieselben drei Zellen **anders** (Spalte 0 = Checkmark-**IMAGEID**, Spalte 1 = **IMAGEDATA** 48×48, Spalte 2 = Name). `EnqueuedView` setzt `LIST_COLUMNWIDTH` auf `"57,90,10,*"`. Es gibt **keinen** globalen RHMI-Vertrag „immer Icon / leer / Text“.

---

## STRUKTURANALOGIE: F20 Modell **570** ↔ Custom Actions

| Aussage | Klasse |
|---------|--------|
| AAIdrive hat eine **CustomActionsView** mit obigem DATA/PROPERTY/ACTION-Muster | SOURCE-CODE-FACT |
| ID5 **`hmiState` 18** enthält List-Modell **570** (`action=328`, `selectAction=334`) | **DESCRIPTION-FACT** |
| **audioHmiState 24** enthält **458** (`playListModel`), **nicht** 570 | **DESCRIPTION-FACT** |
| Host hat **570** mit Textzeilen befüllt (28.12., nach `event 6→24`) | **WIRE-MEASURED** + Operator-Text (**scoped**, siehe §28.12-Epistemik) |
| **„570 = CustomActionsView“** im AAIdrive-Code | **falsch** — nur **STRUKTURANALOGIE** |
| **State 18 + 570 + `57,0,*` + IMAGEDATA 48×48** | **F20 FIELD UNKNOWN** (Test A) |

PiDrive bindet Aktionen an **570** (`RhmiPidriveLab`, `PIDRIVE-RHMI-PROFILE.md`) — das ist ein **guter Testkandidat**, kein bewiesenes AAIdrive-1:1-Mapping.

---

## Warum der 28.12.-Feldlauf Text ohne Icons zeigte

Host/`rhmi_set_phone_menu` mit Format **`Punkt N – Beschreibung`** entspricht `IconMenuRow(label)` **ohne** `iconJpeg` / `iconImageId`:

- `RhmiDataTable.encodePhoneMenuRow`: Spalte Icon = Platzhalter-Bytes, Spalte Text = Label  
- Entspricht AAIdrive-Zeile **ohne** Icon: `arrayOf("", "", name)` in CustomActionsView  
- **Kein** `LIST_COLUMNWIDTH = "57,0,*"` am Basic-Debug-Pfad (PROPERTY fehlte)

→ **F20-MEASURED:** Listentext in Spalte Text. **F20 FIELD UNKNOWN:** List-**IMAGEDATA** und Custom-Actions-Layout.

Siehe [lab-results-20261228-f20-basic-state24-menu-lab-field.md](../lab-results/lab-results-20261228-f20-basic-state24-menu-lab-field.md) §11–12.

---

## IMAGEID vs IMAGEDATA (Listen vs Toolbar)

| Pfad | Mechanismus | F20 (Basic) |
|------|-------------|-------------|
| Toolbar **465–475** | **IMAGEID** → IMAGEDB | MEASURED @ State 24 |
| Cover **456** | **IMAGEDATA** | MEASURED |
| Listen-Zelle | **IMAGEDATA** (Referenz 48×48) oder **IMAGEID** | SOURCE-CODE-SUPPORTED / **F20 FIELD UNKNOWN** |

Capability **`lists.state18.list_imagedata`** / **`lists.state18.column_layout`**: UNKNOWN (normativer Testpfad für **570**).

State-24-Listen **458** (10-Spalten-`playListModel`, SOURCE-DOCUMENTATION-FACT) sind ein **anderer** Mechanismus als Custom-Actions-**570**.

---

## 28.12.-Epistemik: Modell 570 vs. aktiver State

Feldlauf `EXP-STATE24-LIST-DESCRIPTIONS` (`~/idrive-lab/inbox/basic-debug-probes/…/commands.jsonl`):

1. `rhmi_trigger_event(6 → 24)`
2. `raw_etch_phone_menu` auf **515 / 554 / 530 / 570**

`rhmi-trace.jsonl` im selben Bundle: `rhmi_onHmiEvent` **FOCUS** mit `componentId=24` während der List-`setData`-Phase — **kein** Journal-Eintrag `state=18` beim Schreiben auf **570**.

| Interpretation | Status |
|----------------|--------|
| Wire akzeptiert `setData` auf **570** während Fokus-Komponente **24** | **WIRE-MEASURED** |
| Operator sah Listentexte (inkl. Aktionen) | **F20-MEASURED** (ohne State-Zeitstempel) |
| Text beweist Darstellung **570** bei **aktivem State 24** | **REJECTED** — ungeklärt (Navigation zu State **18** vs. lockere HU-Bindung) |
| Nächster Test: `wait_until` State **18** / `VISIBLE` **11** vor IMAGEDATA auf **570** | P0-Methodik |

---

## iDrive Basic — bereits im Code

`protocol/etch/RhmiDataTable.kt` (`IconMenuRow`):

| Zelle (0-basiert) | Basic `encodePhoneMenuRow` heute | AAIdrive `CustomActionsView` |
|-------------------|----------------------------------|------------------------------|
| 0 | `bool false` | **IMAGEDATA** oder `""` |
| 1 | Icon (**IMAGEDATA** / IMAGEID / Platzhalter) | `""` |
| 2 | Text | Text |

**INFERENCE:** Unser Encoder folgt eher **AppSwitcher**-Nähe (Icon in **mittlerer** Spalte) als **CustomActions** (Icon in **erster** Spalte bei `"57,0,*"`). Test A auf **570** mit CustomActions-Referenz kann **`encodePhoneMenuRow` anpassen** oder eine zweite Zeilenform brauchen — vor dem Feldtest im Repo verifizieren (Unit-/Sim-Wire).

**Fehlt zusätzlich:** Laufzeit-**`LIST_COLUMNWIDTH`** (`rhmi_set_property`) und Feldnachweis.

---

## Selection — Capability-Aufteilung (Forschung)

Statt eines Sammel-UNKNOWN **`interaction.list.selection_to_metadata`**:

| Capability-ID | Frage | Status |
|-----------------|-------|--------|
| `interaction.list.selection` | HU meldet SelectAction / App erhält Event | UNKNOWN |
| `interaction.list.selection.index` | Korrekter Zeilenindex | UNKNOWN |
| `interaction.list.selection.callback` | App-Callback / Shell-Handler läuft | CODE / UNKNOWN F20 |
| `interaction.list.selection_to_metadata` | **447/445/446** ohne Host-`shell_apply` | UNKNOWN (P0) |
| `interaction.list.selection_to_state` | FocusEvent / Ziel-State | UNKNOWN |
| `interaction.list.selection_abort` | Abbruch-Navigation (AAIdrive-Dwell-Muster) | UNKNOWN |

**Test B** (nach Test A): Zeile wählen → Index, Callback, Metadaten, optional Focus — getrennt protokollieren.

---

## State 23 / Modell 616 — scoped REJECTED

**F20-MEASURED (scoped):** State **23**, Modell **616**, **IMAGEID 154** → Wire ok, **kein** sichtbares Toolbar-Icon.

**Nicht ableiten:** „616 kann nie Bilder“ oder „State 23 erledigt“.

DESCRIPTION setzt auf Toolbar-Buttons **616–621** Property **1** und **2** = `false`.

**SOURCE-DOCUMENTATION-FACT:** Property **1 = ENABLED**, **2 = SELECTABLE**, **3 = VISIBLE** ([RHMI-PROTOCOL-REFERENCES.md](RHMI-PROTOCOL-REFERENCES.md)). Damit: deaktiviert und nicht auswählbar — **nicht** automatisch unsichtbar.

**Offen:** `states.rhmi.state23.property_runtime_override` — gezielt **1/2/3** per **`rhmi_setProperty`** (Debug-RPC fehlt) **F20 UNTESTED**.

---

## Debug-RPC-Lücke

Protokoll: `rhmi_setProperty` in `protocol/etch/Etch.kt` bekannt.

**Debug-RPC (0.4.x):** `rhmi_set_property` mit `componentId`/`modelId`, `propertyId` **1/2/3/6**, `value` — Journal + ObservedSession; **F20-MEASURED** fehlt noch.

Geplant für kontrollierte Experimente:

- Liste **570**: `LIST_COLUMNWIDTH` → `"57,0,*"`
- State **23**: Property-Overrides **616** (erst nach Semantik-Klärung oder rein explorativ mit Operator-Notizen)

`raw_etch_send` bleibt Forensik/Fallback, nicht Primärpfad für PROPERTY-Forschung.

---

## Empfohlene Feldmissions

### Test A — Darstellung (Liste **570** @ State **18**)

- Profil: `id5-spotify-basic-rhmi` oder `id5-pidrive-basic-rhmi`
- APK **0.3.13+**
- **Vor** Datentest: Navigation zu **hmiState 18** (Toolbar Custom-Actions / `hmiAction`-Kette oder dokumentierter `focusEvent`; **Event 6→24 allein reicht nicht**)
- Harte Assertion: `wait_until` State **18** oder `rhmi_onHmiEvent` **VISIBLE** (eventId **11**, param **23**)
- `LIST_COLUMNWIDTH` `"57,0,*"` (sobald `rhmi_set_property`-RPC oder App-intern)
- Zeilen (**CustomActions-Referenz**, nicht `encodePhoneMenuRow`): `[IMAGEDATA 48×48, "", Text]` × N
- Beobachten: Icon sichtbar, Spalte 0, Text Spalte 2, Wire

Mission-Vorschlag: **`RHMI-LIST-IMAGEDATA-570-001`** (State **18**, noch anzulegen).

### Test B — Interaktion

- Zeile 0 wählen → Selection, Index, **447/445**, ggf. Focus/State — **ohne** Host-`rhmi_shell_apply`
- Mission: **`RHMI-LIST-SELECT-STATE24`** (bestehend)

---

## Querverweise

- [ID5-DESCRIPTION-MAP](ID5-DESCRIPTION-MAP.md) — Toolbar vs Listen, CustomActionsView-Semantik  
- [PIDRIVE-RHMI-PROFILE.md](PIDRIVE-RHMI-PROFILE.md) — Listen **515/554/570/…**  
- [DEVELOPER-RHMI-GRAPHICS.md](../DEVELOPER-RHMI-GRAPHICS.md) — IMAGEDATA allgemein  
- [RHMI-PROTOCOL-REFERENCES.md](RHMI-PROTOCOL-REFERENCES.md) — BMWConnectedAnalysis, ACK, LISTINDEX, Property-IDs  
- [capability-map.yaml](capability-map.yaml) — aktualisierte Listen-Capabilities
- [RHMI-FIELD-PRIORITIES.md](RHMI-FIELD-PRIORITIES.md) — P0–P3 Feldkette (E22, 570-Trace, IC-A/B)  
- AAIdrive: `carapp/music/views/CustomActionsView.kt`, `AppSwitcherView.kt`