# PiDrive RHMI profile (`id5-pidrive-basic-rhmi`)

**Stand:** 0.4.0 Capability Lab. **F20:** Path A **MEASURED**; experimentelle Pfade **UNKNOWN** bis Einzelmission.

Querverweise: [PIDRIVE-CAPABILITY-LAB.md](PIDRIVE-CAPABILITY-LAB.md), [RHMI-FIELD-PRIORITIES.md](RHMI-FIELD-PRIORITIES.md), Audits **A-2026-194/195/191/196**.

## 1. Ziel

Eigenständige **PiDrive**-Oberfläche auf der **nachgewiesenen ID5 State-24-Shell** (gleiche Spotify-SAS / DESCRIPTION wie E22), mit **DEMO-Inhalten** für Quellen, Medien, Aktionen, Diagnose, Aktuelle Wiedergabe und PiDrive-Einstellungen.

**Nicht** Ziel dieses Schritts: echte FM/DAB/Webradio/MP3/Airband/Scanner-Audio oder Fahrzeug-Audiosteuerung.

## 2. Architektur

```text
PiDrive-Konzept (Demo-Daten)
        │
        ▼
RhmiPidriveLab + RhmiMultimediaShell  (app-basic / feature-rhmi)
        │
        ├── Toolbar 465–475 (IMAGEID, State 24)
        ├── Listen 515 / 554 / 570 / 530 / 517 / 519
        └── Metadaten 447 / 445 / 446, Cover 456 / 455
        │
        ▼
F20 ID5 (lab.idrive.basic.rhmi)
```

| Ebene | Paket / Datei |
|--------|----------------|
| Profil-Registry | `BasicRhmiCatalog.PROFILE_ID5_PIDRIVE_BASIC_RHMI` |
| SAS-Bundle | `loadId5MenuBundle` — gleiche `rhmi/id5/*` Assets wie E22 |
| Shell-Bindings | `multimedia-shell-bindings-pidrive.json` (`pidriveMenu: true`) |
| Logik | `RhmiPidriveLab.kt`, `feature-rhmi/pidrive/*`, `RhmiPidriveDemoCatalog` |

### RHMI-Primitive (modelliert, nicht alle F20-fähig)

| Primitive | Desk-Status | Produkt `productEnabled` |
|-----------|-------------|--------------------------|
| State-24-Shell + Toolbar | MEASURED (F20) | ja (bestehend) |
| Listen mit layout-spezifischem Encoder | IMPLEMENTED | ja (Wire) |
| LISTINDEX in Session | IMPLEMENTED | unbekannt am F20 |
| CombinedAction setData+ACK (Debug) | IMPLEMENTED | F20 UNKNOWN |
| VISIBLE event 11 | dokumentiert | nein |
| Statusbar 8 / 638 | dokumentiert | nein (Flag) |
| MultimediaInfo 7 / 636–637 | dokumentiert | nein (Flag) |
| IC 540/539 vs 636/637 | getrennt | nein (Flags) |
| Popup 1/5 | dokumentiert | nein |
| linkAction 2/3 | STRUCTURAL_ONLY | nein |

## 3. Profil

| Feld | Wert |
|------|------|
| **ID** | `id5-pidrive-basic-rhmi` |
| **Identität** | `lab.idrive.basic` / `RhmiMeta.BASIC` (keine neue App-ID) |
| **SAS** | `secrets/sas-app-spotify.p7b` (wie E22) |
| **Policy** | `RhmiReferencePolicy.BASIC_LAB` (nicht E22-Feldticket) |
| **Menü-Tab** | DEBUG, F20 + Simulator |

## 4. State 24

Einstieg wie E22: `focus.json` aus ID5-Bundle. Toolbar- und Listenmodelle aus **audioHmiState 24** — siehe [ID5-DESCRIPTION-MAP](ID5-DESCRIPTION-MAP.md) und Feldbetrieb [lab-results-20261228-…](../lab-results/lab-results-20261228-f20-basic-state24-menu-lab-field.md).

**Nicht verwenden:** State-23-Toolbar **616–621** (DESCRIPTION-hidden, scoped **REJECTED**).

## 5. Toolbar (PiDrive)

| Modell | Bereich | Default IMAGEID (Demo) |
|--------|---------|-------------------------|
| 465 | Quellen | 1000 |
| 467 | Medien | 153 |
| 469 | Aktionen | 152 |
| 471 | Aktuelle Wiedergabe | 161 |
| 473 | Diagnose | 159 |
| 475 | PiDrive | 1007 |

Tooltips **464 / 466 / 468 / 470 / 472 / 474** werden aus `RhmiPidriveLab.TOOLBAR_TOOLTIPS` gesetzt.

## 6. Sechs Bereiche → ID5-Listen

| Screen | Titel-Modell | Listen-Modell | Toolbar-Actions (AAIdrive-Mapping) |
|--------|--------------|---------------|--------------------------------------|
| Quellen | 511 | **515** | 198, 238, 336 |
| Medien | 550 | **554** | 201, 239, 298 |
| Aktionen | 569 | **570** (`hmiState` **18**) | 207, 241 |
| Aktuelle Wiedergabe | 524 | **530** | 204, 240 |
| Diagnose | 511 | **517** | 210, 242 |
| PiDrive | 550 | **519** | 213, 243 |

## 7. Quellen & Medien (Demo)

`RhmiPidriveLab.SourceId`: **FM, DAB, WEBRADIO, MP3, AIRBAND, SCANNER** — synthetische Einträge (`FM Sender n`, `PiDrive Rock`, …).  
**UI ≠ Empfang:** Eintrag sichtbar ist **RHMI-Darstellung (INFERENCE/Desk)**, kein Nachweis für RF/Streaming.

Quellenwahl (Liste **515**) setzt `selectedSource` und wechselt in **Medien** (**554**).

## 8. Listen: DATA · PROPERTIES · ACTIONS

Normativ: [RHMI-LIST-MECHANICS.md](RHMI-LIST-MECHANICS.md).

**AAIdrive `CustomActionsView` (SOURCE-CODE-FACT, keine feste Modell-ID):** 3 Zellen — **IMAGEDATA** 48×48 (ggf. `isDark`-Invert), leer, Text; **`LIST_COLUMNWIDTH = "57,0,*"`**; Selection → Index → Callback; Dwell → `RHMIActionAbort`.

**F20 Modell 570:** **570 → hmiState 18** (DESCRIPTION-FACT). State-24-Fokus beim 28.12.-Wire = **kontaminierter** Befund — **nicht** „570 @ State 24 bewiesen“ (**A-2026-198**). **CustomActionsView** nur **STRUKTURANALOGIE**. State-18-570-Feldtest separat von State-24/458.

**Encoder ab 0.4.3:** `Id5ListWire` / `PidriveListEncoder` — **515** App-Switcher, **554/530/570** Custom-Actions-Tabelle, **517/519** App-Switcher-Spaltenlayout; Snapshot enthält **`allListCatalog`** (alle Toolbar-Seiten). **`LIST_COLUMNWIDTH`** am Produktpfad weiter ohne `rhmi_set_property` — **F20 UNKNOWN**.

Aktionen-Screenshot (Modell **570**): Symbol „30 ↶“ in der **Icon-Zelle**, nicht im String.

## 9. Selection

- **SelectAction**-IDs wie E22: `RhmiId5MenuLab.LIST_SELECT_ACTION_TO_MODEL` (z. B. **272→515**, **315→554**, **334→570**).  
- `RhmiPidriveLab.handleListSelection` aktualisiert Quelle, Medium, `lastActionId`, Screen.  
- `RhmiMultimediaShell` schreibt **447/445/446** und Cover **456/455**.

Feldnachweis **interaction.list.selection_to_metadata** bleibt bis APK-Dist-Test **UNKNOWN** (siehe `RHMI-LIST-SELECT-STATE24`).

## 10. Aktionen

`RhmiPidriveDemoCatalog.actions` — quellenspezifisch (Suchlauf, Genre, Scan, …).  
`ImplementationState.DEMO` / `NOT_IMPLEMENTED` — keine Behauptung über echte Hardware.

## 11. Aktuelle Wiedergabe

`RhmiPidriveLab.playbackState` liefert Titel, Quelle, Status-Label (`PLAYING · DEMO`, `SCANNING · DEMO`, …).  
MP3-Demo nutzt abstrakte Cover-Bytes (`RhmiPidriveCovers`).

## 12. Assets

| Asset | Zweck | Transport |
|-------|--------|-----------|
| Spotify IMAGEDB-IDs 153–161, 1000, 1007 | Toolbar + Listen-Icons (Demo) | **IMAGEID** (Toolbar **MEASURED** @24) |
| `RhmiPidriveCovers` | MP3-Demo-Cover | **IMAGEDATA** auf **456** (F20 teilweise **MEASURED** für Shell, Listen-IMAGEDATA **UNKNOWN**) |

Einheitliches 48×48-Line-Art-Set ist **INFERENCE** (AAIdrive); aktuell wiederverwendete IMAGEDB-IDs + Platzhalter-JPEG.

## 13. Profilvergleich

| | E22 `id5-spotify-basic-rhmi` | PiDrive `id5-pidrive-basic-rhmi` |
|--|------------------------------|-----------------------------------|
| DESCRIPTION / SAS | gleich | gleich |
| Shell | `RhmiId5MenuLab` | `RhmiPidriveLab` |
| Inhalte | Spotify-Demo | PiDrive-Quellen/Medien |
| Feldticket | E22_FIELD | BASIC_LAB |

## 14. Capability Map (Kandidaten, Status UNKNOWN)

- `pidrive.state24.ui`  
- `pidrive.list.dynamic_content`  
- `pidrive.list.image_data`  
- `pidrive.list.selection`  
- `pidrive.source_switching`  
- `pidrive.now_playing.metadata`  
- `pidrive.action_dispatch`  

Erst nach F20 **MEASURED** eintragen (kein Auto-Apply).

## 15. Feldtest / Repro

**Mission:** `tools/rhmi_lab/missions/RHMI-PIDRIVE-STATE24-001.json`

```bash
export RHMI_DEBUG_HOST=<phone-ip> RHMI_DEBUG_TOKEN=-
PYTHONPATH=. python3 -m tools.rhmi_lab.cli run tools/rhmi_lab/examples/pidrive-state24-toolbar.json
```

Voraussetzung: Profil **`id5-pidrive-basic-rhmi`**, `rhmiPhase=READY`, neue Dist mit Selection-Logik.

## 16. Bekannte Unknowns

- Listen-**IMAGEDATA**-Icons auf F20 (Spalte 1)  
- PiDrive-Profil gesamt **HU-sichtbar** (noch kein Feldlauf)  
- Echte Audioquellen / A2DP  
- FocusEvent **Arg 41** für Listenfokus (AAIdrive-Referenz, nicht Basic-nachgewiesen)

## 17. Nächste Schritte

1. Dist installieren, Mission `RHMI-PIDRIVE-STATE24-001`  
2. Selection → 447/445 ohne Host bestätigen  
3. Gezielter IMAGEDATA-Zeilen-Test auf **570**  
4. Capability Map nach Operator-**JA** aktualisieren