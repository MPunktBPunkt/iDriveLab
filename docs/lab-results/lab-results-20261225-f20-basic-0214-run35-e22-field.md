# F20 · iDrive Basic 0.2.14 — E22 Run **#35** (Passiv-Trace + DEBUG-ACK)

**Datum:** 25.12.2026 (~11:47–11:56 Ortszeit, längere HU-Bedienung; Export-Snapshot)  
**Export (kanonisch):** `~/idrive-lab/inbox/basic-menu/run-1798196192571-35-895b6b57-6931-4e21-bbc2-2db1d069c20c.json`  
**Diagnose:** `~/idrive-lab/inbox/basic-status/status-20261225-105645Z.json` (und frühere `104421Z` / `104755Z` / `105317Z`)  
**Referenz eingefroren:** [#34](lab-results-20261224-f20-basic-0212-run34-ready.md) (0.2.12, `CONTROLS_WORK=true`)  
**Normativ:** [E22-ACTION-RESEARCH](../basic/E22-ACTION-RESEARCH.md) · [RHMI-EVIDENCE](../basic/RHMI-EVIDENCE.md) · [DEVELOPER-RHMI-DEBUG-CHANNEL](../basic/DEVELOPER-RHMI-DEBUG-CHANNEL.md)

**Gerät:** OnePlus 12 (**CPH2581**), F20, Tunnel (z. B. **4007**), SAS `secrets/sas-app-spotify.p7b`.  
**Debug:** Host-RPC über VPN (`192.168.178.205:18765`) während Teilen der Session — **nicht** für E22-FIELD-Gate zählen; Provenance `DEBUG_HOST` / `DEBUG_WIRE` in Timeline.

**Fix aus dieser Auswertung:** **0.2.15** — ID5-Shell-Model-Bindings (`shell_bindings_empty` → explizite `audioHmiState`-IDs + Parser-Fallback).

---

## 1. Kernaussage

| Aspekt | #34 (Referenz) | **#35 (dieser Lauf)** |
|--------|----------------|------------------------|
| Build / Profil | 0.2.12 · `id5-spotify-basic-rhmi` | **0.2.14** · gleiches Profil |
| `rhmiPhase` / Handles | READY · am=1 rhmi=21 | **READY** · am=1 rhmi=21 |
| ID5-Ressourcen-SHA | DESCRIPTION `8e1d0b21…` (Bundle) | **identisch** |
| Operator | VIEW_OPENED, **CONTROLS_WORK=true** | VIEW_OPENED, **SPINNER**, **CONTROLS_WORK=false** |
| `onActionEvent`-Trace | 9 Events, 8 actionIds | **85 Events**, 12 actionIds (Superset) |
| Shell-Inhalt (RPC) | n/a (0.2.12) | **`shell_bindings_empty`** → keine `setData`/`setImage` |
| DEBUG `rhmi_ack_action` | — | TX **SENT**, RX **VOID 28 B** (`MISSING`) — **keine sichtbare HU-Wirkung** |

**E22 #35 (Passiv):** **FIELD** — reichhaltige `rhmi_onActionEvent`-Matrix für ID5 unter Basic-Identität; dokumentiert **Spinner/keine Bedienung** gegenüber #34 bei gleichem Bytepaket (Variable: Build 0.2.14 + Shell-Pfad + längere Session).

**E22 #36 (im selben Export vermischt):** Wire-ACK auf **239** und **198** (`confirmId=1`) technisch akzeptiert; **nicht** als geschlossenes E22-FIELD (fehlende HU-Reaktion + Vermischung mit #35-Provenance).

---

## 2. Run-Metadaten

| Feld | Wert |
|------|------|
| `number` | **35** |
| `version` | **0.2.14** (`versionCode` 65) |
| `launch` | **NORMAL** (Session zusätzlich DEBUG-RPC vom Host) |
| `profile` | **id5-spotify-basic-rhmi** |
| `sasAppAsset` | `secrets/sas-app-spotify.p7b` |
| `rhmiMetaAppId` | **lab.idrive.basic.rhmi** |
| `amAppId` | `lab.idrive.basic` |
| `amEventIdent` / `rhmiEventIdent` | `lab.idrive.basic.am` / `lab.idrive.basic.rhmi.events` |
| `category` | Multimedia |
| `focusEventId` / `stateId` | **6** / **24** |
| `amPhase` / `rhmiPhase` | REGISTERED / **READY** |
| `amHandle` / `rhmiHandle` | 1 / **21** |
| `presses` | 1 |
| `endReason` | EXPORT_SNAPSHOT |
| `droppedEvents` | 0 |
| `errors` | `[]` |
| Timeline | **145** Einträge; max. `offsetMs` **~784 s** (~13 min Aktivität) |
| `observations` (Export) | `ENTRY_VISIBLE`, `ICON_VISIBLE`, `VIEW_OPENED`, **`SPINNER=true`**, **`CONTROLS_WORK=false`** |

Ressourcen (SHA256, identisch #27/#33/#34):

| Typ | SHA256 (Präfix) | Bytes (`resourceBytes`) |
|-----|-----------------|-------------------------|
| DESCRIPTION | `8e1d0b21…` | 92085 |
| TEXTDB | `075b21ee…` | 393 |
| IMAGEDB | `bb927bab…` | 162483 |

---

## 3. RHMI-Bootstrap

Alle protokollierten Schritte **OK** / **CACHED**; `rhmi_setResource` **SKIPPED** (Cache).

| Schritt | Outcome | Typische elapsedMs (User-Log / Export) |
|---------|---------|----------------------------------------|
| rhmi_create | OK | ~62–78 |
| rhmi_checkResource ×3 | CACHED | ~77–113 |
| rhmi_initialize | OK | ~228–289 |
| rhmi_addHmiEventHandler | OK | ~74–134 |
| rhmi_addActionEventHandler | OK | ~100 (`actionId=-1`) |
| rhmi_triggerEvent (nach Open) | SENT | ~3–6 |

`analysis.handlerReplyMarkers`: `VOID_ACCEPT_28B` auf beiden Handlern (wie #34).

---

## 4. `rhmi_onHmiEvent` (8×)

Alle mit `componentId=24` (audioHmiState):

| eventId | Anzahl | Rolle (Interpretation) |
|---------|--------|-------------------------|
| **11** | 1 | Erstes Open (wie #34 seq 38) |
| **1** | 7 | Wiederholte State-/Focus-Callbacks während Session |

Kein zusätzlicher `eventId`-Typ gegenüber #34; höhere Anzahl durch längere Bedienung.

---

## 5. `rhmi_onActionEvent` — Matrix (#35)

Gesamt **85** RX-Events; gezählte `actionId` (Timeline `fields.actionId`):

| actionId | Anzahl | In #34? |
|----------|--------|---------|
| 239 | 12 | ja (1) |
| 240 | 10 | ja |
| 241 | 8 | ja (2) |
| 242 | 8 | ja |
| 238 | 7 | ja |
| 198 | 7 | ja |
| 201 | 6 | **neu** |
| 204 | 6 | **neu** |
| 210 | 6 | ja |
| 213 | 6 | **neu** |
| 207 | 5 | ja |
| 243 | 4 | **neu** |

**Nicht beobachtet in #35-Timeline:** Transport-IDs **272, 315, 334, 336** aus `multimedia-shell-bindings.json` (Play/Pause/Skip/App-Switch) — konsistent mit HU-Spinner statt interaktiver Shell.

`analysis.interaction`: `focusSent=true`, `focusReply=OK`, **`ackSent=false`** (kein Produkt-ACK in der automatischen Kette).

---

## 6. DEBUG-RPC (Host, Provenance #36-Anteil)

In derselben Timeline (nach langer HU-Bedienung):

| requestId | TX | actionId | confirmId | RX `_result_rhmi_ackActionEvent` |
|-----------|-----|----------|-----------|-----------------------------------|
| 57 | `rhmi_ackActionEvent` | **239** | 1 | `resultKind=MISSING`, body **28 B**, `BY_ID` |
| 58 | `rhmi_ackActionEvent` | **239** | 1 | dito |
| 59 | `rhmi_ackActionEvent` | **198** | 1 | dito |

Vorgelagert: `ACTION_ACCEPTED` (lokal) + `DEBUG_WIRE` mit `cmd=rhmi_ackActionEvent`, `source=DEBUG_HOST`.

**Operator:** keine sichtbare Änderung auf der HU nach ACK (bestätigt).

Weitere RPC-Versuche (Diagnose-Status, nicht vollständig in Export-Timeline): `rhmi_diagnose` **OK**; `rhmi_shell_apply` / `rhmi_shell_publish` → **`shell_bindings_empty`**.

---

## 7. Root Cause — `shell_bindings_empty`

**Symptom:** `RhmiMultimediaShell.currentSnapshot()` liefert leere `strings`/`images` → `publishShellSnapshot` bricht mit `shell_bindings_empty` ab (keine Model-IDs).

**Ursache:**

1. `multimedia-shell-bindings.json` hatte `"models": {}` und verließ sich auf **`modelPatterns`** gegen DESCRIPTION-`name`-Attribute.
2. ID5-`ui_description.xml` nutzt **`raDataModel` / `raImageModel`** ohne sprechende Namen; Metadaten stehen in **`audioHmiState`**:

```text
trackTextModel="447" artistTextModel="445"
coverImageModel="456" albumImageModel="455"  (state id="24", focus 6)
```

3. `RhmiShellBindings.resolveModel()` suchte nur `StringModel`/`ImageModel` → Pattern-Match scheitert → alle Model-IDs `null`.

**Remediation (0.2.15):**

- Explizite `models` in `app-basic/src/main/assets/multimedia-shell-bindings.json` (447/445/456/455).
- `RhmiDescriptionXml.audioHmiShellModels()` + Fallback in `RhmiShellBindings`; Kandidaten auch `raDataModel`/`raImageModel`.
- Tests: `RhmiId5ShellBindingsTest`.

---

## 8. E22-Status und nächste Läufe

| Schritt | Status | Notiz |
|---------|--------|--------|
| **#35 Passiv** | **FIELD** | Matrix + Spinner-Befund |
| **#36 ACK (Wire)** | **PARTIAL** | VOID-Akzept, keine HU-Wirkung |
| **#37 Repro + Shell** | **OFFEN** | **0.2.15** dist → `rhmi_shell_publish` → erneut ACK auf gemappte Control-ID bei laufendem Inhalt |
| Menü füllen (Phase C) | **BLOCKED → 0.2.15** | Shell-RPC soll nach Fix Titel/Cover setzen |

**Empfohlener Ablauf #37:** `launch=NORMAL`, Profil unverändert, nach READY `rhmi_shell_publish` (oder In-App-Shell) **vor** gezieltem ACK; Operator `CONTROLS_WORK` vs #34 erneut bewerten; Debug-Token **rotieren** (Token war in Session exponiert).

---

## 9. Sicherheit / Ops

- **Debug-Token** wurde in der geschlossenen Session geteilt — als kompromittiert behandeln; in der App neu erzeugen.
- Inbox-JSON und Token **nicht** ins Git-Repo committen.

---

## 10. Bezüge

- iDriveSim-Plan: `idrivesim/docs/PLAN-BASIC-RHMI-PARITAET-20261225.md` (Shell + ACK-Parität).
- 7T SSH-Regression: [0.2.14 Sim-Debug](lab-results-20261224-basic-7t-0214-sim-ssh-debug.md).
- Changelog: [0.2.15](../basic/CHANGELOG.md).