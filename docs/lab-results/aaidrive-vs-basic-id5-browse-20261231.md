# AAIdrive vs iDrive Basic — ID5 Browse & wählbare Listen (Desk, 31.12.2026)

**Gesamtbericht:** [lab-results-20261231-gesamtbericht-f20-aaidrive-basic-sim.md](lab-results-20261231-gesamtbericht-f20-aaidrive-basic-sim.md)  
**Referenz HU:** [AAIdrive-Fotos 31.12.](../basic/screenshots/README.md#f20--31122026--aaidrive) · [Capture 30.12.](lab-results-20261230-f20-aaidrive-hu-captures.md)  
**AAIdrive-Quellen:** `/home/martin/projects/AAIdrive` (`BrowsePageView.kt`, `PlaybackView.kt`, `values-de/strings.xml`)

## Kernaussage

| Thema | AAIdrive | Basic **0.5.5** | Basic **0.5.6** (Ziel) |
|--------|----------|-----------------|-------------------------|
| „Durchsuchen“-Titel | `MUSIC_BROWSE_TITLE` → State-Textmodell | Tooltips **466**; Titel **550** bei Navigation | unverändert + Browse-Zeilen **554/556** |
| Navigation Toolbar | `setData(raIntModel)` → Browse-`hmiState` **vor** ACK | `sendCombinedActionTarget` **168/172/176/180** | wie **0.5.4+** |
| Browse-Zeilen | `RHMIListAdapter` 4-Spalten, Icons, `requestDataCallback` | `Id5ListWire` / `PidriveListEncoder` auf **554** | **554 + 556** (Suche/Filter), AAIdrive-ähnliche Demo-Labels |
| List-Select Wire | `selectAction` → `rhmiActionCallback` + `listIndex` | `LIST_SELECT_ACTION_TO_MODEL` **315→554** usw. | **+280→532** (Popup), **316→556** |
| Quellen-Popup | App-spezifisch / MediaBrowser | nur Diagnose **popup 13** | **PiDrive:** Toolbar **Quellen** → Popup **532** (FM, DAB, …) |
| Metadaten nach Wahl | Controller / Browse-Stack | `applyId5ListSelection` / `handleListSelection` | Cover aus Zeilen-Icon, Popup → `selectedSource` |

## Fester String „Durchsuchen“

| Ressource | Datei |
|-----------|--------|
| `MUSIC_BROWSE_TITLE` = **Durchsuchen** | `app/src/main/res/values-de/strings.xml` |
| Seitentitel Browse-State | `BrowsePageView.initWidgets` → `getTextModel()` |
| Toolbar-Tooltip Lupe | `PlaybackView.initWidgetsLater` → `buttons[1]` |
| Wire (30.12.) | `rhmi_setData` **modelId 466** = `Durchsuchen` |

Listenzeilen („Guten Tag“, „Deine Bibliothek“, …) kommen aus **Spotify `browse()`**, nicht aus einem einzelnen String.

## AAIdrive Browse-Pipeline (kurz)

```text
Toolbar Lupe (239/201)
  → pushBrowsePage(null)
  → setData(targetModel, browseState.id)
BrowsePageView.show()
  → musicController.browseAsync(...)
  → RHMIListAdapter(4 cols) → list component
  → FocusEvent {0: listComponentId, 41: rowIndex}
  → Action / SelectAction → onClick / onSelectAction
```

## Basic-Pipeline (E22 / PiDrive)

```text
rhmi_onActionEvent (actionId, listIndex?)
  → sendCombinedActionTarget (int model → hmiState)
  → shell.onAction → LIST_SELECT / LIST_SCROLL
  → RhmiMultimediaPublisher → rhmi_setData (strings + dataTables)
```

**Lücke 0.5.5:** Popup-Listen **532/533** hatten keine `LIST_SELECT`-Zuordnung (**280/282**); Browse-Hilfsliste **556** fehlte; **listIndex** bei Scroll teils ignoriert.

**0.5.6:** Popup-Quellen (PiDrive), Browse-Katalog **554+556** (E22), verbesserte Zeilenwahl → Shell **447/445/446**.

## Epistemik

HU-Fotos **31.12.** = **HUMAN-OBSERVED** (AAIdrive). Code-Vergleich = **DESK**. Feld für Basic **0.5.6** = **offen** bis F20-Lauf.