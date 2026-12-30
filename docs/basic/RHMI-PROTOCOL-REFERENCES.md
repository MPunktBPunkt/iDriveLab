# RHMI — normative Protokoll-Referenzen (Desk)

**Stand:** 30.12.2026

Dieses Dokument bündelt **protokollsemantische** Fakten aus der Reverse-Engineering-Dokumentation des BimmerGestalt-Teams — unabhängig von Einzel-Feldläufen. App-Quellcode (AAIdrive / IDriveConnectKit) und F20-Messungen werden **explizit getrennt** verlinkt.

## Evidenzklassen (erweitert)

| Klasse | Bedeutung |
|--------|-----------|
| **SOURCE-DOCUMENTATION-FACT** | [BMWConnectedAnalysis](https://github.com/BimmerGestalt/BMWConnectedAnalysis) (`docs/rhmi-*.md`) — normative Protokollbeschreibung desselben Ökosystems |
| **SOURCE-CODE-FACT** | AAIdrive / IDriveConnectKit (Pfad + Commit im Repo) |
| **DESCRIPTION-FACT** | `app-basic/.../ui_description.xml` (signierte Struktur, keine Laufzeitgarantie) |
| **WIRE-MEASURED** | Etch-Journal / `rhmi-trace.jsonl` akzeptiert TX/RX |
| **F20-MEASURED** | Operator- oder Wire-Nachweis am Fahrzeug |
| **STRUKTURANALOGIE** | Desk-Muster passt zu F20-DESCRIPTION; keine feste Modellnummer im Referenzcode |
| **INFERENCE** | Abgeleitet, noch ohne Gegenprobe |
| **F20 FIELD UNKNOWN** | Mechanismus desk-seitig belegt; eigener Basic-Pfad am F20 offen |

**Leseregel:** SOURCE-DOCUMENTATION-FACT + SOURCE-CODE-FACT ⇒ Hypothese für den nächsten Feldtest. Erst **F20-MEASURED** schließt die Kette.

Primärquelle (Web-Mirror): [bimmergestalt.github.io/BMWConnectedAnalysis](https://bimmergestalt.github.io/BMWConnectedAnalysis/).  
Lokaler Upstream-Snapshot (Forschungshost): `/home/martin/projects/BMWConnectedAnalysis` @ `9e96ac6` — siehe [BMWConnectedAnalysis-analysis](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/bmw-connected-analysis-coverage-2026-12/SOURCE-SNAPSHOT.md).

Technology-Audit:

| Audit | Inhalt |
|-------|--------|
| **[A-2026-196](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/bmw-connected-analysis-coverage-2026-12)** | Vollständiger Desk-Index: 16 BCA-Seiten, **68** Etch-Kommandos (`command-inventory.yaml`), Events/Properties/Models, Coverage-Matrix, F20-Evidenz, Missionen |
| [A-2026-194](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/bmw-rhmi-connected-analysis-desk-2026-12) | RHMI-Protokollsemantik (Teilmenge, geschlossen) |
| [A-2026-195](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/bmw-rhmi-id5-events-entic-desk-2026-12) | ID5 Events + Instrument Cluster |
| PiDrive 0.4.0 Capability Lab | [PIDRIVE-CAPABILITY-LAB.md](PIDRIVE-CAPABILITY-LAB.md) — Operator-Mapping zu Missions aus A-2026-196 |
| **[A-2026-198](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/f20-rhmi-deep-audit-2026-12)** | F20 Deep Audit (Mirror-Ebenen, 570/State 18, Logger, 515/Spotify, Properties — **keine** Capability-Hochstufung ohne Claim) |

---

## 1. Combined actions: `setData(targetModel)` vor `rhmi_ackActionEvent`

**SOURCE-DOCUMENTATION-FACT** ([`rhmi-events.md`](https://github.com/BimmerGestalt/BMWConnectedAnalysis/blob/main/docs/rhmi-events.md)):

Bei Toolbar- oder Entry-`combinedAction`:

1. HU → `rhmi_onActionEvent` mit `actionId` der inneren **`raAction`**.
2. App → `rhmi_setData(model = targetModel der hmiAction, value = gewünschte hmiState-ID)`.
3. App → `rhmi_ackActionEvent`.
4. **Erst dann** zeigt iDrive den gewählten `hmiState`.

Variation: `hmiAction` mit `target="…"` statt `targetModel` (direkte State-ID).

**SOURCE-CODE-FACT (AAIdrive):** `PlaybackView.initWidgets` setzt vor Nutzeraktionen die `targetModel`-Int-Modelle der Toolbar-`hmiAction`s auf Ziel-**State-IDs** (Apps, Browse, Queue, Custom Actions). `MusicApp.kt` quittiert **jede** Action mit `rhmi_ackActionEvent(handle, actionId, confirmId=1, true)` — unabhängig davon, ob `targetModel` zuvor befüllt wurde.

**F20-MEASURED (scoped):** ACK mit `confirmId=1` wird akzeptiert (`resultKind=MISSING`). **F20 FIELD UNKNOWN:** State-Wechsel **nur** nach explizitem `setData` auf das passende `targetModel` + ACK (bisherige E22-Versuche ohne `targetModel`-Schritt).

→ Feldtest-Design: [E22-ACTION-RESEARCH.md](E22-ACTION-RESEARCH.md) § Combined-action-Paradigma.

---

## 2. Listen-Selection: Zeilenindex als Parameter

| Param-ID | Name | Klasse |
|----------|------|--------|
| **1** | `ACTION_PARAM_LISTINDEX` | SOURCE-DOCUMENTATION-FACT |
| **41** | `HMIEVENT_PARAM_LISTINDEX` | SOURCE-DOCUMENTATION-FACT |

**SOURCE-CODE-FACT:** `CustomActionsView` / `AppSwitcherView` — `RHMIActionListCallback { index -> … }` auf `selectAction` bzw. `action`.

**Programmatischer Listenfokus** (SOURCE-DOCUMENTATION-FACT):

```text
rhmi_triggerEvent(appHandle, focusEventId, { 0: listComponentId, 41: selectedIndex })
```

AAIdrive-Beispiel: `AppSwitcherView.show()` — `FocusEvent` mit `41 → index`.

---

## 3. `action` vs. `selectAction` auf List-Komponenten

**DESCRIPTION-FACT (F20 ID5, Modell 570 @ State 18):** `action="328"`, `selectAction="334"`.

**SOURCE-CODE-FACT (AAIdrive Custom Actions):** Callback auf **`listComponent.getAction()`** (nicht `selectAction`) — bei Selection: `customAction`, ggf. `RHMIActionAbort` (Dwell), sonst `FocusEvent` zurück zu Playback.

**SOURCE-CODE-FACT (AppSwitcher):** `selectAction` zählt Änderungen; `action`/`hmiAction` trägt Navigation (`targetModel` = Playback-State).

**F20 FIELD UNKNOWN:** welche der F20-Action-IDs (328 vs. 334) bei reiner Host-Liste ohne Shell-Handler ankommen und ob Basic sie quittiert.

---

## 4. Component properties (Runtime)

**SOURCE-DOCUMENTATION-FACT** + **SOURCE-CODE-FACT** (Kit `RHMIProperty.PropertyId`, identisch zur Analyse-Doku):

| ID | Name | Typische Werte |
|----|------|----------------|
| 1 | `ENABLED` | `true` / `false` |
| 2 | `SELECTABLE` | `true` / `false` |
| 3 | `VISIBLE` | `true` / `false` |
| 6 | `LIST_COLUMNWIDTH` | z. B. `57,0,*`, `57,100,*` |

Listen-Komponenten (Doku): Properties `SELECTABLE`, `VISIBLE`, `LIST_COLUMNWIDTH`.  
Toolbar-Buttons (Doku): `ENABLED`, `SELECTABLE`.

**DESCRIPTION-FACT (State 23, F20):** Buttons **616–621** — Property **1** und **2** = `false` (**ENABLED** + **SELECTABLE** aus); **VISIBLE (3)** nicht gesetzt → Default vermutlich sichtbar.

**F20-MEASURED (scoped):** `IMAGEID` auf **616@23** unter getesteter Konfiguration nicht sichtbar trotz Wire — erklärt durch Property-Semantik **allein** nicht; Override-Test offen.

**Basic:** `rhmi_setProperty` im Protokoll; Debug-RPC **`rhmi_set_property`** implementiert (`RhmiDebugCommandRouter`, 0.4.x).

**F20:** Tatsächliche **semantische Wirkung** von Properties (insbesondere **3 = VISIBLE**) auf der HU ist **nicht vollständig bewiesen**. Rohdaten: labdbg **161554** sendet `rhmi_setProperty` auf Musik-Handle **24** (Properties 1/2/3/6/8/22, async, ohne `result`-Feld). Mirror-Handle **26** Property **3** steht in **143542** mit `result=ok`. Beides belegt TX, nicht den HUD-Effekt. Nicht als „F20 visibility control funktioniert“ dokumentieren ohne kontrollierten Feldtest ([A-2026-198](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/f20-rhmi-deep-audit-2026-12), [End-to-End-Flow](../lab-results/f20-end-to-end-protocol-flow-20261230.md)).

---

## 5. HMI-Event `VISIBLE` (Beobachtungssignal)

**SOURCE-DOCUMENTATION-FACT:**

| Event-ID | Name | Beispiel-Args |
|----------|------|----------------|
| **11** | `VISIBLE` | `{23: true}` (`HMIEVENT_PARAM_VISIBLE`) |

**INFERENCE für Executor:** `wait_until` auf `rhmi_onHmiEvent(eventId=11, visible=true)` ist präziser als nur `rhmiPhase==READY` — **F20 FIELD UNKNOWN** bis korreliert mit State-Wechsel nach ACK-Kette.

---

## 6. `audioHmiState` — `playListModel` (Modell **458**)

**SOURCE-DOCUMENTATION-FACT** — Zeilenformat `playListModel` (10 Felder, Reihenfolge):

```text
[isAnimationEnabled, leftImage, firstText, firstRightImage, firstRightImageVisible,
 secondRightImage, secondRightImageVisible, secondText, secondTextVisible, isItemEnabled]
```

**DESCRIPTION-FACT:** State **24** bindet `playListModel="458"`.

**F20-MEASURED:** Host-`setData` auf **458** Wire ok (28.12.); vollständige Spaltensemantik am F20 nicht einzeln verifiziert.

---

## 7. Statusbar / Notification-Icon (F20 Spotify-Bundle)

**SOURCE-DOCUMENTATION-FACT** (Muster) + **DESCRIPTION-FACT** (`ui_description.xml`, Haupt-`pluginApp`):

| Schritt | API | F20-ID5 |
|---------|-----|---------|
| Statuszeilen-Text | `setData` → `statusbarEvent` | Modell **638** → Event **8** → `rhmi_triggerEvent(8, {0: null})` |
| System-App-Icon | `notificationIconEvent` | Modell **643** (`imageIdModel`, Default **IMAGEID 162**) → Event **4** → `{0: true}` |

**Getrennt von State-24-Shell:** `audioHmiState` **24** bindet `statusBarImageModel` **461** (`imageIdModel`) — In-Shell-Statusleiste, nicht automatisch dieselbe Semantik wie Event **8**.

**F20 FIELD UNKNOWN:** ob Text/Icon am F20 sichtbar erscheinen.

---

## 8. State ↔ Modell (F20 DESCRIPTION vs. Laufzeit)

**DESCRIPTION-FACT (ID5 Spotify-Bundle, Auszug):**

| hmiState | textModel (Titel) | List-Modell | Rolle (AAIdrive-Analog) |
|----------|-------------------|-------------|-------------------------|
| **11** | 511 | **515** | App-Liste |
| **12** | 524 | **530** | Warteschlange |
| **16** | 550 | **554** | Suche |
| **18** | 569 | **570** | Custom Actions |
| **24** | — (`audioHmiState`) | **458** (Mitte) | Now-Playing-Playlist |

**570 gehört zu State 18**, nicht zu State 24.

**WIRE-MEASURED (28.12., `EXP-STATE24-LIST-DESCRIPTIONS`):** Nach `rhmi_trigger_event(6→24)` wurden `setData` / `phone_menu` auf **515/554/530/570** gesendet; `rhmi_onHmiEvent` zeigt **FOCUS** mit `componentId=24` — kein Nachweis `state=18` zum Zeitpunkt von Modell **570**.

**REJECTED (normativ nach A-2026-198):** „570 als sichtbare State-24-Liste bewiesen“. Historischer 28.12.-Operator-Text bleibt scoped; nächster Test: `wait_until` State **18** / VISIBLE-11 vor Custom-Actions-IMAGEDATA auf **570** ([RHMI-LIST-MECHANICS.md](RHMI-LIST-MECHANICS.md)).

**SOURCE-CODE-FACT (AAIdrive):** Keine Laufzeit-Prüfung „aktiver State“ vor `listComponent.getModel().value = …`; Views binden States einmalig per `fits()` an DESCRIPTION-States. Das verbietet **nicht**, dass die HU strenger ist.

---

## 9. AAIdrive `fits()` — strukturelle View-Zuordnung (Music)

**SOURCE-CODE-FACT** — Erkennung ohne Modellnummern (`MusicApp.kt` claimed States der Reihe nach):

| View | `fits()`-Kriterium (Kurz) |
|------|---------------------------|
| `PlaybackView` | `AudioHmiState` |
| `AppSwitcherView` | `PlainState` + List |
| `EnqueuedView` | `PlainState` + List + Image ohne POSITION_X, ohne Separator |
| `BrowsePageView` | `PlainState` + ≥2 Lists + Labels, keine Images |
| `CustomActionsView` | genau **eine** List-Komponente |

**STRUKTURANALOGIE F20:** State **18** (eine List **570**) ↔ `CustomActionsView`; State **11** (List **515**) ↔ `AppSwitcherView`; State **12** ↔ `EnqueuedView`; Browse-Hierarchie ↔ States mit mehreren Listen (z. B. **16**).

Detail-Listenlayouts: [RHMI-LIST-MECHANICS.md](RHMI-LIST-MECHANICS.md).

---

## 10. DESCRIPTION-Event-API (Haupt-`pluginApp`, acht Events)

**DESCRIPTION-FACT** — vollständige `<events>`-Sektion (keine weiteren Event-Typen in dieser App):

| ID | XML-Typ | Ziel / Modelle | Rolle (Protokoll) | F20 |
|----|---------|----------------|-------------------|-----|
| **1** | `popupEvent` | State **13** | Overlay | UNKNOWN |
| **2** | `actionEvent` | `linkAction` **641** navigate → **571** | Adresse → Fahrzeug-Nav (generisch) | STRUCTURAL / UNKNOWN |
| **3** | `actionEvent` | `linkAction` **642** call → **572** | Rufnummer | STRUCTURAL / UNKNOWN |
| **4** | `notificationIconEvent` | **643** | System-App-Icon | UNKNOWN |
| **5** | `popupEvent` | State **19** | einfaches Popup | UNKNOWN |
| **6** | `focusEvent` | `targetModel` **635** | State-Fokus (Lab: → **24**) | MEASURED (Trigger) |
| **7** | `multimediaInfoEvent` | **636**, **637** | Multimedia-Kurzinfo (Doku: v. a. Kombi / EntIC) | UNKNOWN |
| **8** | `statusbarEvent` | **638** | Statuszeilen-Text | UNKNOWN |

**INFERENCE (zu schwach für FACT):** „Spotify kann navigieren/telefonieren.“ Korrekt ist: die **signierte Ressource** enthält `linkAction`-Primitive — ob die HU sie für **lab.idrive.basic** ausführt, ist **F20 FIELD UNKNOWN**. Feldtest Nav/Anruf nur mit Vorsicht (keine Fahrt).

Zweite `pluginApp` (`OnlineServices`, `basecoreLink0`): **0** `hmiState`, **0** `linkAction`; nur `entryButton` **656** + drei Events (**659** focus, **660** multimediaInfo, **661** statusbar) — kein verstecktes zweites Menü.

---

## 11. Instrument Cluster (`instrumentCluster` **146**)

**DESCRIPTION-FACT** (global im XML, nicht Kind eines `hmiState`):

| Slot | Modell | Typ |
|------|--------|-----|
| `textModel` | **540** | `raDataModel` |
| `additionalTextModel` | **539** | `raDataModel` |
| `playlistModel` | **535** | `raListModel` `EntICPlaylist` |
| `detailsModel` | **534** | `raListModel` `EntICDetails` |
| `useCaseModel` | **536** | `raDataModel` |
| `skipForward` / `skipBackward` | **542** / **541** | (Komponenten-IDs) |
| `action` / `setTrackAction` | **283** / **284** | `raAction` (Rückkanal HU→Phone, Desk) |

**Pfad A (direkt):** `setData` auf **540/539** — **kein** `triggerEvent`. Ob ohne Event sichtbar: **nicht** von State-24-`setData` abgeleitet; **F20 FIELD UNKNOWN**.

**Pfad B:** `setData(636/637)` + `rhmi_triggerEvent(7, …)` — **keine** XML-Verknüpfung zu **540/539**; zwei unabhängige Kandidaten für dieselbe physische Fläche.

**SOURCE-DOCUMENTATION-FACT:** `multimediaInfoEvent` ist „primarily“ Instrument Cluster, „may“ an **EntICPlaylist** gekoppelt — daher **IC-A** und **IC-B** getrennt testen ([RHMI-FIELD-PRIORITIES.md](RHMI-FIELD-PRIORITIES.md)).

**EntIC-Struktur (A-2026-195):** `EntICPlaylist` **535** — AAIdrive-Referenzadapter **7 Felder/Zeile** (`GlobalMetadata.showQueue`); `useCaseModel` **536** = String `"EntICPlaylist"` (B3-Wire + AAIdrive). `EntICDetails` **534** — Spaltenlayout **OPEN**.

---

## 12. Querverweise

| Thema | Dokument |
|-------|----------|
| Feldprioritäten P0–P3, Folge-Audit | [RHMI-FIELD-PRIORITIES.md](RHMI-FIELD-PRIORITIES.md) |
| Listen DATA/PROPERTY/ACTION | [RHMI-LIST-MECHANICS.md](RHMI-LIST-MECHANICS.md) |
| F20 Modell-Landkarte | [ID5-DESCRIPTION-MAP.md](ID5-DESCRIPTION-MAP.md) |
| E22 / ACK / Feldtests | [E22-ACTION-RESEARCH.md](E22-ACTION-RESEARCH.md) |
| Capabilities | [capability-map.yaml](capability-map.yaml) |
| 28.12. Feld + Epistemik 570 | [lab-results-20261228-…](../lab-results/lab-results-20261228-f20-basic-state24-menu-lab-field.md) §11a |
| Technology sheet | [technology-audit `bmw-rhmi` SHEET](https://github.com/MPunktBPunkt/technology-audit/blob/main/technologies/bmw-rhmi/SHEET.md) |