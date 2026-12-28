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
5. Echte **App-Discovery** / zweizeilige Browse-Zellen = separates Produktthema (AAIdrive-Parität).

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