# F20 E22 Toolbar — Desk-Korrelation Basic #38 / #39 ↔ AAIdrive

**Stand:** 25.12.2026  
**Zweck:** Semantik der sechs `audioHmiState`-Toolbar-Tasten, erwartete Wire-`actionId`s, AAIdrive-Referenz-ACKs und Ziel von **E22 #39** (noch offen).

**Quellen (nicht in Git):**

| Artefakt | Pfad |
|----------|------|
| Basic #38 (6 Exports) | `~/idrive-lab/inbox/basic-menu/run-1798215646214-38-…` … `run-1798215880006-38-…` |
| Basic „#39“ (Einzeldruck, kein ACK) | `~/idrive-lab/inbox/basic-menu/run-1798216219086-39-…`, `run-1798229376309-39-…` |
| AAIdrive labdbg Journal (Archiv) | `~/idrive-lab/inbox/aaidrive-lab-20261223-164530/upload-archive/20261223-162800/remoting-journal.jsonl` |

**Auswertung:** `python3 scripts/compare-basic-aaidrive-toolbar-acks.py`

---

## 1. Was E22 #39 auf der Leitung sucht (nicht „Apps-Feature fertig“)

| Messgröße | Erwartung / Interesse |
|-----------|------------------------|
| Nach `rhmi_onActionEvent` (z. B. **238**) | TX **`rhmi_ackActionEvent`** mit **`confirmId=1`** (Debug-RPC oder später Produkt) |
| HU → Phone | Oft **`_result_rhmi_ackActionEvent`** mit **`resultKind=MISSING`** (28 B Void-Accept) — kein Fehlschlag |
| Ohne vs. mit ACK | Zusätzliche **`rhmi_onHmiEvent`** / erneute **Actions**, sichtbare HU-Änderung |
| Basic #35 (Referenz) | Debug-ACK **`239`** / **`198`** mit **`confirmId=1`** in Timeline; **`_result_rhmi_ackActionEvent`** vorhanden |

AAIdrive befüllt Listen (Apps, Browse, Queue) per **`rhmi_setData`** — das ist **Produktlogik nach ACK**, nicht der E22-#39-Kern. #39 klärt zuerst die **ACK-Kette**; Datenfüllung folgt in späteren Phasen.

---

## 2. Toolbar `audioHmiState` 24 — IDs und Bedeutung

Normativ: [ID5-DESCRIPTION-MAP](../basic/ID5-DESCRIPTION-MAP.md).  
AAIdrive verkabelt die **ersten drei** Toolbar-Buttons in `PlaybackView.initWidgets` (`buttons[0..2]`); bei **ID5** `AudioHmiState` (6 Icons) zusätzlich **`customActionButton`**, **Shuffle**, **Repeat** an Index 3–5.

| Taste | Operator HU (#38) | Select | Druck | AAIdrive `PlaybackView` (Referenz) |
|-------|-------------------|--------|-------|-------------------------------------|
| 1 | erstes Icon / **Apps** | **238** | **198** | `buttons[0]` → **AppSwitcher** (`AppSwitcherView`, `MUSIC_APPLIST_TITLE`) |
| 2 | **Lupe** | **239** | **201** | `buttons[1]` → **Browse**-Wurzel (`BrowseView.pushBrowsePage`; Suche über `SearchInputView`) |
| 3 | **Notenliste** | **240** | **204** | `buttons[2]` → **Warteschlange** (`EnqueuedView`, `MUSIC_QUEUE_TITLE`) |
| 4 | **Buch** | **241** | **207** | `customActionButton` → **Custom Actions** (Buch-Icon per `musicImageIDs.ACTIONS`; nicht dieselbe View wie Taste 2) |
| 5 | **Aktionen** | **242** | **210** | **Shuffle** (`toggleShuffle`; wirft `RHMIActionAbort` — kein Screen-Wechsel) |
| 6 | **Play / Einstellungen** | **243** | **213** | **Repeat** (ID5) / Wiedergabe-Einstellungen |

**Hinweis:** Die HU-Bezeichnung „Bibliothek durchsuchen“ am **Buch** kann Browse-Inhalte betreffen, die der Operator über Taste 2 (Lupe) bzw. AAIdrive-Browse-Hierarchie erreicht. Am Wire unterscheiden sich Taste 2 (**201/239**) und Taste 4 (**207/241**) klar.

DESCRIPTION-Mechanik: Jeder Druck ist **`combinedAction`** — synchrones **`hmiAction`** (State/Modell auf der HU) plus **`raAction`** (Callback auf dem Telefon). Basic ohne Handler kann **lokale HU-Navigation** zeigen, aber **keine** gefüllten Listen wie AAIdrive.

Weitere States: **`hmiState` 11** enthält Listen **515–523** (`action` **256/260/263…**, `selectAction` **272–276**) — typisches Apps/Kategorien-Layout in der OEM-XML. AAIdrive **`AppSwitcherView`** hängt **`listApps`**-Callbacks an **`272`** u. a.; beim Öffnen der App-Liste erscheinen zusätzliche **`actionId=272`**-Events (siehe Journal **2026-12-23T11:45**).

---

## 3. Basic #38 — Feldbeweis Einzeldruck (25.12.)

Bericht: [lab-results-20261225-f20-basic-0215-run38-e22-toolbar.md](lab-results-20261225-f20-basic-0215-run38-e22-toolbar.md).

| Export-Kommentar | Neue `actionId` (Timeline-Delta) | Select+Druck-Paar |
|------------------|----------------------------------|-------------------|
| erstes Icon | **238**, **198** | Taste 1 ✓ |
| 2, Lupe | … **201** | Taste 2 ✓ |
| 3, Notenliste | **240**, **204** | Taste 3 ✓ |
| 4, Buch | **241**, **207** | Taste 4 ✓ |
| 5, Aktionen | **242**, **210** | Taste 5 ✓ |
| 6, Play-Einstellungen | **243**, **213** | Taste 6 ✓ |

Alle Exports: **`CONTROLS_WORK=true`**, **`ackSent=false`**, kein Produkt-ACK für Toolbar-IDs.

---

## 4. Basic Laufnummer „39“ — kein E22-ACK-Lauf

Zwei Exports **derselben Session** (`startedAtMs=1798216199950`):

| Datei | Serverzeit | `endReason` | Timeline |
|-------|------------|-------------|----------|
| `run-1798216219086-39-…` | 17:30 | `EXPORT_SNAPSHOT` | 52 Zeilen |
| `run-1798229376309-39-…` | 21:09 | `EOF` | 1144 Zeilen |

Inhalt: **`presses=1`**, ein **`rhmi_onActionEvent`** mit **`actionId=238`**, **`ackSent=false`**. Das ist ein **weiterer Einzeldruck** (Taste 1), nicht „eine Taste + **`rhmi_ackActionEvent` `confirmId=1`**“.

Details: [lab-results-20261225-f20-basic-run39-einzeldruck-clarification.md](lab-results-20261225-f20-basic-run39-einzeldruck-clarification.md).

---

## 5. AAIdrive labdbg — ACK-Muster (Archiv 23.12.)

Journal-Ausschnitt **F20 / ID5** (`rhmiHandle` **23**, Ident `me.hufman.androidautoidrive.music`):

| UTC | `onAction` | `rhmi_ackActionEvent` | Anmerkung |
|-----|------------|------------------------|-----------|
| 11:45:10 | **198** | success **true** | Toolbar Taste 1 Druck |
| 11:45:10 | **272** | success **true** | Listen-`selectAction` (App-Liste) |
| 16:25:08–17 | **238**, **239**, **201** | jeweils **true** | Toolbar Select/Druck gemischt |

**Beobachtungen:**

- Jede **`rhmi_onActionEvent`**-Zeile in `MusicApp.kt` wird mit **`rhmi_ackActionEvent(handle, actionId, 1, true)`** beantwortet (`confirmId=1` im Kit-Aufruf; im exportierten Journal steht **`confirmId` oft nicht** in `detail` — nur `actionId` + `success`).
- **`elapsedMs`** im Journal häufig **leer** (ältere labdbg-Zeilen); neuere Pfade nutzen `LabRhmiActionRegistry.elapsedAckMs`.
- **`actionKey`** (z. B. `targetModel=168`) erscheint, wenn Registry aus DESCRIPTION gefüllt ist — siehe [AAIdrive lab-music-diagnostics.md](file:///home/martin/projects/AAIdrive/docs/lab-music-diagnostics.md).
- Nach ACK **198** folgen u. a. **`rhmi_triggerEvent`** / List-Updates; **`_result_rhmi_ackActionEvent`** kann auf Basic-Seite in #35 sichtbar sein, im AAIdrive-Journal nicht immer als separate `rpc_in`-Zeile.

Code-Referenz (AAIdrive, **`~/projects/AAIdrive`**):

- `carapp/music/MusicApp.kt` — generischer ACK nach jeder Action  
- `carapp/music/views/PlaybackView.kt` — Toolbar 0–2 + Custom/Shuffle/Repeat  
- `carapp/music/views/AppSwitcherView.kt`, `BrowseView.kt`, `SearchInputView.kt` — Daten nach Navigation  

---

## 6. Nächster Feldlauf (normatives E22 #39)

Kurzcheckliste — vollständig in [E22-ACTION-RESEARCH.md](../basic/E22-ACTION-RESEARCH.md) § #39:

1. **READY**, Profil **`id5-spotify-basic-rhmi`**, Debug-Kanal **RPC** (VPN zum Telefon).
2. **Eine** Toolbar-Taste (empfohlen Taste 1 → **238** oder **198**).
3. **Ein** `rhmi_ack_action` … **`confirmId=1`** mit derselben **`actionId`**.
4. Export + Kommentar **`E22-#39-ACK`** (Laufnummer in der App kann **40+** sein).
5. Auswertung: ACK-TX, `_result_*`, HU-Foto/Notiz.

---

## 7. Evidenz-Update

| ID | Status |
|----|--------|
| **E22** | Einzeldruck **FIELD** (#38); ACK **`OPEN`** (deskgestützt durch AAIdrive + #35-Debug-ACK) |
| **E29** | Toolbar-ID-Karte **FIELD** (#38) + **DESK** (AAIdrive `PlaybackView` + DESCRIPTION) |