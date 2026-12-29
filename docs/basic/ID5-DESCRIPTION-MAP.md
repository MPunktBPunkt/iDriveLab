# ID5-DESCRIPTION — Landkarte (Desk)

**Stand:** 29.12.2026 · Quelle: [`app-basic/src/main/assets/rhmi/id5/ui_description.xml`](../../app-basic/src/main/assets/rhmi/id5/ui_description.xml)
(92 085 B, SHA-256 `8e1d0b21f6d7d554683e341d47d57aa50768a81679d9846c2b02306dfefafd76`).
Inventar: [`inventory.json`](../../app-basic/src/main/assets/rhmi/id5/inventory.json).
**IMAGEDB-Icons (32 PNGs, referenziert vs. runtime):** normatives Inventar
[technology-audit `IMAGEDB-ICON-INVENTORY.md`](https://github.com/MPunktBPunkt/technology-audit/blob/main/technologies/bmw-rhmi/IMAGEDB-ICON-INVENTORY.md)
— Rekonstruktion: [`tools/rhmi-imagedb-inventory.py`](../../tools/rhmi-imagedb-inventory.py).
Feldkontext: [Tagesauswertung 25.12.](../lab-results/lab-results-20261225-f20-basic-0215-dec25-tagesauswertung.md),
[#34](../lab-results/lab-results-20261224-f20-basic-0212-run34-ready.md).

Diese Datei ist die akzeptierte Spotify-ID5-Struktur. Basic beschreibt vorhandene Modelle.
Eine frei definierte neue Menühierarchie ist mit diesem APP-Leaf derzeit nicht belegt.
Telefon-Publisher für die Shell (Debug): Profil [`id5-basic-lab`](ID5-BASIC-LAB-PROFILE.md).

## Sichtbare Shell: `audioHmiState` 24

Fokus der App: `focusEvent` **6** → `rhmi_triggerEvent` mit State **24** ([#34](../lab-results/lab-results-20261224-f20-basic-0212-run34-ready.md)).
Die HU-Fotos vom 25.12. zeigen diese Shell, nicht `toolbarHmiState` 10.

| Rolle | Modell | Typ |
|-------|--------|-----|
| Titel / Track | 447 | `raDataModel` (`trackTextModel`) |
| Artist | 445 | `raDataModel` |
| Albumtext | 446 | `raDataModel` |
| Cover groß | 456 | `raImageModel` |
| Album-Bild | 455 | `raImageModel` |
| Artist-Bild | 454 | `raImageModel` |
| Provider-Logo | 457 | `raImageModel` |
| Playlist links | 458 | `raListModel` `modelType=PlayList` |
| Playlist-Fokuszeile | 459 | `raIntModel` |
| Playlist-Text | 449 | `raDataModel` |

**Zeilenformat 458 (SOURCE-DOCUMENTATION-FACT):**  
`[isAnimationEnabled, leftImage, firstText, firstRightImage, firstRightImageVisible, secondRightImage, secondRightImageVisible, secondText, secondTextVisible, isItemEnabled]` — siehe [RHMI-PROTOCOL-REFERENCES.md](RHMI-PROTOCOL-REFERENCES.md).

### Navigations-`hmiState`s (Listen außerhalb von 24)

| hmiState | Titel-Modell | List-Modell | AAIdrive-Analog (Desk) |
|----------|--------------|-------------|-------------------------|
| **11** | 511 | **515** | AppSwitcher |
| **16** | 550 | **554** | Browse / Suche |
| **12** | 524 | **530** | Enqueued / Queue |
| **18** | 569 | **570** | CustomActions (`action` **328**, `selectAction` **334**) |

`audioHmiState` **24** zeigt die **Mitte** über **458**, nicht die Vollbild-Listen **515/554/530/570**.

## Event-API (acht Events, Haupt-`pluginApp`)

**DESCRIPTION-FACT** — vollständige Liste in [`ui_description.xml`](../../app-basic/src/main/assets/rhmi/id5/ui_description.xml) `<events>`:

| ID | Typ | Bindung | Kurz |
|----|-----|---------|------|
| 1 | `popupEvent` | State **13** | Popup mit zwei Listen |
| 2 | `actionEvent` | `linkAction` **641** → Modell **571** (`Address`) | `actionType=navigate` |
| 3 | `actionEvent` | `linkAction` **642** → Modell **572** (`Phonenumber`) | `actionType=call` |
| 4 | `notificationIconEvent` | **643** (`imageId` **162**) | System-„now playing“-Icon |
| 5 | `popupEvent` | State **19** | Zwei-Label-Popup |
| 6 | `focusEvent` | `targetModel` **635** | Fokus/State-Trigger (Feld: → **24**) |
| 7 | `multimediaInfoEvent` | **636**, **637** | Multimedia-Info (Protokoll: v. a. Kombi) |
| 8 | `statusbarEvent` | **638** | Statuszeilen-Text |

Overlay-Popups (**1**, **5**) wechseln laut Doku den Basis-State nicht — anders als `rhmi_trigger_event` mit neuer `stateId`.

**Klassifikation `linkAction`:** STRUCTURALLY AVAILABLE in XML — **kein** Beweis, dass F20 Nav/Telefonie für Multimedia-Apps ausführt ([RHMI-FIELD-PRIORITIES.md](RHMI-FIELD-PRIORITIES.md) P3).

## Instrument Cluster (`instrumentCluster` **146**)

**DESCRIPTION-FACT:** Element auf App-Ebene (nicht unter einem `hmiState`) — potenziell **globale** Fläche parallel zum Center-Display-State.

| Attribut | Modell | `modelType` / Notiz |
|----------|--------|---------------------|
| `textModel` | **540** | `raDataModel` |
| `additionalTextModel` | **539** | `raDataModel` |
| `playlistModel` | **535** | `EntICPlaylist` |
| `detailsModel` | **534** | `EntICDetails` |
| `useCaseModel` | **536** | `raDataModel` (B3/AAIdrive: String z. B. `"EntICPlaylist"` — Referenzwire, nicht Basic-F20) |
| `skipForward` / `skipBackward` | **542** / **541** | Lenkrad/IC-Bedienung (Desk) |
| `action` / `setTrackAction` | **283** / **284** | `raAction`, ohne `hmiAction` |

**Nicht vermischen:** Event **7** nutzt **636/637** — in XML **keine** Referenz auf **540/539**. Zwei Testpfade IC-A / IC-B: [RHMI-PROTOCOL-REFERENCES.md](RHMI-PROTOCOL-REFERENCES.md) §11.

## Statusleiste vs. Shell-Statusbild

| Mechanismus | Modell | Rolle |
|-------------|--------|--------|
| `statusbarEvent` **8** | **638** | Systemweiter Statustext (Protokollmuster) |
| `notificationIconEvent` **4** | **643** | System-App-Icon |
| `audioHmiState` `statusBarImageModel` | **461** | Icon in der **Now-Playing**-Shell State **24** |

Shell-Bindings der App: [`multimedia-shell-bindings.json`](../../app-basic/src/main/assets/multimedia-shell-bindings.json)
(`title=447`, `artist=445`, `albumArtBig=456`, `albumArtSmall=455`).

## Audio-Toolbar (State 24)

Sechs Tasten. Icon-Modelle sind `imageIdModel` mit Default-IMAGEID 154–159.
`rhmi_setData` mit JPEG/`IMAGEDATA` auf 465–475 ist der falsche Typ (Feld 25.12.: Toolbar leer, RX `MALFORMED`).

| Taste | Button | Icon-Modell | Default IMAGEID | Tooltip | Druck → Phone | Select → Phone |
|-------|--------|-------------|-----------------|---------|---------------|----------------|
| 1 | 644 | 465 | 154 | 464 | **198** | **238** |
| 2 | 645 | 467 | 155 | 466 | **201** | **239** |
| 3 | 646 | 469 | 156 | 468 | **204** | **240** |
| 4 | 647 | 471 | 157 | 470 | **207** | **241** |
| 5 | 648 | 473 | 158 | 472 | **210** | **242** |
| 6 | 649 | 475 | 159 | 474 | **213** | **243** |

Druck läuft über `combinedAction` (197/200/203/206/209/212) mit innerer `raAction`.
Die Phone-sichtbare `actionId` ist die innere `raAction`.

**Desk-Zuordnung, kein Einzeldruck-Feldbeweis.** #34 sah direkt nach dem Öffnen `actionId=238`
(~170 ms nach `rhmi_triggerEvent`). Das kann der automatische Fokus von Taste 1 sein.
#35 sah das Superset inklusive 201, 204, 213, 243. **#38 (25.12.)** bestätigte alle sechs
Select/Druck-Paare am F20 mit Operator-Kommentaren (Apps, Lupe, …) —
[Tagesauswertung](../lab-results/lab-results-20261225-f20-basic-0215-run38-e22-toolbar.md).

## AAIdrive-Referenz (Semantik, kein Basic-Feldbeweis)

Quelle: `~/projects/AAIdrive` · `PlaybackView.initWidgets` für ID5-`AudioHmiState` (6 Toolbar-Buttons).

| Taste | AAIdrive-Ziel (Code) | Kurz |
|-------|----------------------|------|
| 1 | `AppSwitcherView` | Audio-App-Liste (`MUSIC_APPLIST_TITLE`) |
| 2 | `BrowseView` / `SearchInputView` | Hierarchie + Suche (`MUSIC_BROWSE_TITLE`) |
| 3 | `EnqueuedView` | Warteschlange (`MUSIC_QUEUE_TITLE`) |
| 4 | `CustomActionsView` | Buch-Icon = Custom Actions (nicht Taste 2) |
| 5 | Shuffle-Handler | `toggleShuffle` |
| 6 | Repeat (ID5) | Wiedergabe-Modus |

### Toolbar 5–6: Toggle (keine `raListModel`-Liste)

**Häufige Verwechslung:** Long-Press **„Zufallswiedergabe …“** (Modell **472**) ist **kein** Eintrag in einer
App-/Bibliotheks-**Liste**. Es sind genau **zwei** gebundene Modelle am Toolbar-Button:

| Rolle | Modell | Typ | AAIdrive / Basic-Menü-Lab |
|-------|--------|-----|---------------------------|
| Tooltip | **472** | `raDataModel` | `MUSIC_TURN_SHUFFLE_ON/OFF` (DE: *Zufallswiedergabe aktivieren/deaktivieren*) |
| Icon | **473** | `imageIdModel` | **IMAGEID** **152** / **159** (`MusicImageIDsSpotify`) |
| Tooltip Repeat | **474** | `raDataModel` | Repeat-Modus-Texte |
| Icon Repeat | **475** | `imageIdModel` | **1007** / **1008** / **1015** |

Die DESCRIPTION enthält für **210** zwar ein **`combinedAction`** mit **`hmiAction`** (Ziel-Int-Modell **184** —
gleiche Klasse wie Custom Actions), aber AAIdrive bricht nach `toggleShuffle()` mit **`RHMIActionAbort`** ab, damit
die HU **nicht** den Custom-Actions-**Listen**-Screen (**570**) öffnet. Wenn auf einem Foto eine **Liste mit Icons**
sichtbar ist, gehört sie fast immer zu **Apps (515)**, **Browse (554)**, **Queue (530)** oder **Custom Actions (570)** —
nicht zur Shuffle-Taste.

**Listen mit Symbolen** sind **`raListModel`**-Tabellen (**515**, **554**, **570**, …). Spaltenbedeutung ist **view-spezifisch**
(siehe [RHMI-LIST-MECHANICS.md](RHMI-LIST-MECHANICS.md)): z. B. **AppSwitcherView** — Checkmark-**IMAGEID** / **IMAGEDATA** 48×48 / Text;
**CustomActionsView** — **IMAGEDATA** / leer / Text plus **`LIST_COLUMNWIDTH "57,0,*"`**. Modell **570** ist **STRUKTURANALOG** zu Custom Actions, nicht im AAIdrive-Code hardcodiert.

Toolbar-`combinedAction`: Protokoll-Doku beschreibt **`rhmi_setData(targetModel, hmiStateId)` vor `rhmi_ackActionEvent`** für sichtbaren State-Wechsel ([RHMI-PROTOCOL-REFERENCES.md](RHMI-PROTOCOL-REFERENCES.md)). AAIdrive setzt `targetModel`-Ints in `PlaybackView` und quittiert in `MusicApp` mit **`rhmi_ackActionEvent(..., confirmId=1, true)`**. Desk-Korrelation mit Basic #38/#39 und labdbg-Journal:
[lab-results-20261225-f20-e22-toolbar-aaidrive-basic-desk-correlation.md](../lab-results/lab-results-20261225-f20-e22-toolbar-aaidrive-basic-desk-correlation.md).

Menü-Lab-Verhalten ab **0.2.20.0**: [Dummy-Listen](lab-results-20261226-idf5-menu-dummy-lists.md) ·
[Gesamtbericht](lab-results-20261226-idf5-menu-lab-gesamtbericht.md).

`toolbarHmiState` **10** hat eine andere Achter-Toolbar (Buttons 49–56, Icon-Modelle 496–510).
Diese IDs gehören nicht zur sichtbaren Audio-Shell der Fotos.

## Weitere States

| State | Typ | Inhalt (Kurz) |
|-------|-----|----------------|
| 9 | `hmiState` | eine Label-Zeile, `textModel` 438 |
| 10 | `toolbarHmiState` | Achter-Toolbar 496–510; `raImageModel` **441/442/453** |
| 11, 16, 20, 21, 22 | `hmiState` | je fünf Listen + Labels |
| 12 | `hmiState` | `raImageModel` **528/529**, Liste **530** |
| 13, 19 | `popupHmiState` | Popup |
| 14, 15 | `hmiState` | Eingabe |
| 17, 18 | `hmiState` | Liste / Button |
| 23 | `toolbarHmiState` | zweite Toolbar + Listen 624–626; `raImageModel` **615** |
| 24 | `audioHmiState` | sichtbare ID5-Shell |

### State-Erreichbarkeit (Desk vs. Feld)

**MEASURED:** `rhmi_triggerEvent` mit `stateId=24` über `focus.json` (`focusEventId=6`) — F20/Lab [#34](../lab-results/lab-results-20261224-f20-basic-0212-run34-ready.md).

**FACT (XML):** Weitere `hmiState`-/`toolbarHmiState`-IDs existieren (z. B. **11**, **12**, **14**, **15**, **23**).

**TEST PENDING:** Ob Browse-, Such- oder State-**23**-Toolbar direkt per `rhmi_triggerEvent(..., stateId=…)` am F20 erreichbar sind — nicht aus `focus.json` allein.

**FACT (XML, Layout):** Alle geprüften `<condition>` in dieser DESCRIPTION sind `conditionType="LAYOUTBAG"` (responsives Layout), keine Button→State-Navigation in diesen Conditions.

### Suche — `hmiState` 14 vs. 15 (Desk)

**FACT:** State **15** enthält ein `<input>` mit `textModel=548` `action=298`, `suggestModel=546` `suggestAction=290`, `resultModel=549` `resultAction=294`.

**FACT:** State **14** enthält `<input textModel=544 action=289 resultModel=545 resultAction=285>` — **ohne** `suggestModel` / `suggestAction`.

**INFERENCE:** State **15** ist für Text + Vorschläge + Ergebnisliste angelegt; State **14** für Text + Ergebnis ohne Suggest-Pfad.

**UNKNOWN:** Konkretes Wire-/Tipp-Verhalten am F20 (Tastendruck → Actions, Spotify-API, Latenz).

Scope: diese `ui_description.xml` ist die **Spotify**-Plugin-RHMI-Oberfläche (Logo/TEXTDB), nicht der übergeordnete BMW-„Apps“-Hub — **INFERENCE** aus Ressourcen + AAIdrive-Architektur, Hub-Session hier nicht separat belegt.

State 11 Listen: Modelle 515, 517, 519, 521, 523; Select-Aktionen 272–276.

### Zweite `pluginApp` (`basecoreLink0`)

**DESCRIPTION-FACT:** `applicationType=OnlineServices` — **0** `hmiState`, **0** `linkAction`, nur `entryButton` **656** (`action` **335**) und Events **659–661** (Focus + multimediaInfo + statusbar auf Modellen **652–655**). Harmloser Zusatz-Eintrag, kein zweites Menü mit eigener State-Matrix.

Haupt-App Multimedia `basecore`: **16** States (inkl. `audioHmiState` **24**, zwei `toolbarHmiState`, zwei `popupHmiState`) · **232** Modelle · **129** `raAction` (+ **2** `linkAction`) — Feld-Fokus bisher ~State **24** + Toolbar; restliche Shelf-Labels strukturell analog **11**, nicht einzeln inventarisiert ([RHMI-FIELD-PRIORITIES.md](RHMI-FIELD-PRIORITIES.md)).

TEXTDB-Eintrag **163** = `Spotify` (`bmw/texts.zip`).

## Modelltypen in der DESCRIPTION

| Typ | Anzahl | `rhmi_setData`-Wert |
|-----|--------|---------------------|
| `raDataModel` | 122 | String |
| `raImageModel` | 10 | `IMAGEDATA` (JPEG) oder `IMAGEID` |
| `imageIdModel` | 32 | **`IMAGEID`**, nicht JPEG |
| `raListModel` | 37 | `RHMIDataTable` |
| `raIntModel` | 31 | Int |
| `raAction` | 127 | Event an das Phone |

## Arbeitsgrenze

Mit dem aktuellen Spotify-APP-Leaf kann Basic die vorhandene RHMI-Struktur nutzen und
deren Datenmodelle beschreiben. Neue `hmiState`-, Component- oder Action-Strukturen zur
Laufzeit sind damit nicht gezeigt. Eigene DESCRIPTION-Bytes ohne passenden Digest
scheitern weiter am Upload (E6, E18).

## Desk-Regression (iDriveSim)

Paritätsplan im Simulator-Repo: [`PLAN-BASIC-RHMI-PARITAET-20261225.md`](https://github.com/MPunktBPunkt/iDriveSim/blob/main/docs/PLAN-BASIC-RHMI-PARITAET-20261225.md) (**M2b** Shell-`setData`, **M3** Action-Handler).

```bash
# idrivelab — Wire-Helfer
./gradlew :protocol:test --tests 'lab.idrive.protocol.RhmiImageIdWireTest'

# idrivesim — Stub f20-field (Profil oder Tests)
cd /home/martin/projects/idrivesim
dotnet test tests/iDriveSim.Bcl.Tests -c Release --filter 'FullyQualifiedName~RhmiM2b|FullyQualifiedName~RhmiM3'
```

7T-Smoke: `./scripts/lab-basic-parity-m5.sh` (Verify + RHMI-Menu Default + `basic-minimal`). Golden-Traces: `idrivesim/fixtures/golden/basic-id5-run34-etch.jsonl`.
