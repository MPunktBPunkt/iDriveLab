# RHMI lists: DATA · PROPERTIES · ACTIONS

**Stand:** 28.12.2026 · Normativ für Feldnachweise und PiDrive-Listen-Tests.

Dieses Dokument präzisiert, wie **Listen** auf der akzeptierten ID5-Shell funktionieren — getrennt von Toolbar-**IMAGEID** und Cover-**IMAGEDATA** auf **456**.

## Evidenzklassen (Listen)

| Klasse | Bedeutung |
|--------|-----------|
| **SOURCE-CODE-FACT** | Direkt aus AAIdrive / IDriveConnectKit (Pfad + Commit-Pin im Repo-Verweis) |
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

**Basic heute:** `rhmi_set_data` / `rhmi_set_data_image` / Shell-Listen über `RhmiDataTable.IconMenuRow` (**DATA**). **`rhmi_set_property` am Debug-RPC fehlt** (siehe §Debug-RPC). Selection-Handler in `RhmiMultimediaShell` (**ACTION**, Desk → F20 UNKNOWN bis Dist-Test).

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
| ID5 **audioHmiState 24** enthält List-Modell **570** (Aktionen) | DESCRIPTION / Map |
| Host/Basic hat **570** mit Textzeilen befüllt (28.12.) | F20-MEASURED (Text) |
| **„570 = CustomActionsView“** im AAIdrive-Code | **falsch** — nur **STRUKTURANALOGIE** |
| **570 + `57,0,*` + IMAGEDATA 48×48** verhält sich wie CustomActions | **F20 FIELD UNKNOWN** (geplanter Test A) |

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

Capability **`lists.state24.list_imagedata`** / **`lists.state24.column_layout`**: UNKNOWN bis Test A.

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

DESCRIPTION setzt auf Toolbar-Buttons **616–621** Properties **1/2 = false** (Semantik **UNKNOWN** — keine OEM-Legende).

**Offen:** `states.rhmi.state23.property_runtime_override` — **`rhmi_setProperty`** auf 616 (visible/enabled-Hypothese) **F20 UNTESTED**.

---

## Debug-RPC-Lücke

Protokoll: `rhmi_setProperty` in `protocol/etch/Etch.kt` bekannt.

**Nicht** im Basic-Debug-Kanal (Stand 0.3.13): `rhmi_set_property(handle, componentId, propertyId, value)`.

Geplant für kontrollierte Experimente:

- Liste **570**: `LIST_COLUMNWIDTH` → `"57,0,*"`
- State **23**: Property-Overrides **616** (erst nach Semantik-Klärung oder rein explorativ mit Operator-Notizen)

`raw_etch_send` bleibt Forensik/Fallback, nicht Primärpfad für PROPERTY-Forschung.

---

## Empfohlene Feldmissions

### Test A — Darstellung (Liste **570**)

- Profil: `id5-spotify-basic-rhmi` oder `id5-pidrive-basic-rhmi`
- APK **0.3.13+**, State **24**
- `LIST_COLUMNWIDTH` `"57,0,*"` (sobald RPC oder App-intern)
- Zeilen: **IMAGEDATA** JPEG **48×48**, `""`, `"Testaktion"` (×2, unterschiedliche Icons)
- Beobachten: Icon sichtbar, Größe, Text, Wire

Mission-Vorschlag: **`RHMI-LIST-IMAGEDATA-570-001`** (noch anzulegen).

### Test B — Interaktion

- Zeile 0 wählen → Selection, Index, **447/445**, ggf. Focus/State — **ohne** Host-`rhmi_shell_apply`
- Mission: **`RHMI-LIST-SELECT-STATE24`** (bestehend)

---

## Querverweise

- [ID5-DESCRIPTION-MAP](ID5-DESCRIPTION-MAP.md) — Toolbar vs Listen, CustomActionsView-Semantik  
- [PIDRIVE-RHMI-PROFILE.md](PIDRIVE-RHMI-PROFILE.md) — Listen **515/554/570/…**  
- [DEVELOPER-RHMI-GRAPHICS.md](../DEVELOPER-RHMI-GRAPHICS.md) — IMAGEDATA allgemein  
- [capability-map.yaml](capability-map.yaml) — aktualisierte Listen-Capabilities  
- AAIdrive: `carapp/music/views/CustomActionsView.kt`, `AppSwitcherView.kt`