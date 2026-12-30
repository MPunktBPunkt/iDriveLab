# Observed RHMI State Machine (E22)

**Stand:** 30.12.2026 · **iDrive Basic** Profil `id5-spotify-basic-rhmi` (E22-Feld)

**Evidence:** [A-2026-198](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/f20-rhmi-deep-audit-2026-12)

## Zweck

Die HU besitzt eine interne RHMI-Zustandsmaschine, die wir nicht vollständig kennen.
Der Research-Stack rekonstruiert einen **beobachteten Zustand** aus empfangenen/erfassten Ereignissen
(`feature-rhmi/e22/*`, PiDrive-Observation) — nicht aus impliziter Vollständigkeit.

**Nicht:** „Wir wissen jederzeit den RHMI-State der HU“; keine Annahme von `rhmiGetData` / `rhmiGetProperty`-Readback.
**Nicht:** DESCRIPTION oder gesendete Kommandos als „aktueller HU-State“ ausgeben.

## Ebenen

| Ebene | Bedeutung |
|--------|-----------|
| DESCRIPTION-FACT | `ui_description.xml` / Desk-Audit |
| APP_SENT | Basic hat Frame gesendet (z. B. ACK, setProperty) |
| WIRE_OBSERVED | `rhmi_on*` vom Wire dekodiert |
| HUMAN_OBSERVATION | Operator-Antwort (Research) |
| F20-MEASURED | Nur nach Feld-Korrelation in Capability Map |

## Parallel geführte Zustände

1. **Connection** — `DISCONNECTED` … `READY` (`READY` ≠ sichtbarer HU-State)
2. **Observed HU state** — `UNKNOWN` oder `STATE_N` nur nach Wire/validierter Beobachtung
3. **Visibility** — `UNKNOWN` / `VISIBLE` / `NOT_VISIBLE` (Event **11** vorbereitet)
4. **Interaction** — Action, LISTINDEX, ACK_SENT (≠ ACK_ACCEPTED), …

## Request vs. Observation

`rhmi_set_state` / Debug-RPC setzen **`requestedState`**, nicht `observedHuState`.
Erst Wire- oder HMI-Event bestätigt einen Wechsel.

## Reconnect

`DISCONNECTED` → observed HU **UNKNOWN**, Visibility **UNKNOWN**, Interaction **UNKNOWN** (kein stale State).

## ACK-Lifecycle

Debug-ACK optional `targetModelId` + `targetStateId` → `setData` → `ackActionEvent`.
Journal: `TARGET_DATA_SET`, **`ACK_SENT`**. **`ACK_SENT` ≠ HU accepted / Ziel-State erreicht** — bis Feld-Korrelation.

**AAIdrive labdbg (scoped, kein Basic-Beweis):** Capture **161554** — `actionId` **329**: Wire-ACK gemischt (`success=false`/`true`); `targetModel`/`targetState` fehlen im Log → semantische Bedeutung **UNKNOWN** (Test **E22-ACK-TARGET** auf Basic).

## Events (DESCRIPTION-FACT, Dispatcher journalisiert)

| ID | Typ |
|----|-----|
| 1 / 5 | Popup |
| 2 / 3 | linkAction (STRUCTURAL — nicht ausführen) |
| 6 | focusEvent |
| 7 | multimediaInfo (636/637 — ≠ 540/539) |
| 8 | statusbar (638 — ≠ 461) |
| 11 | VISIBLE |

## Debug-RPC

- `rhmi_set_property` — generisch (`componentId`/`modelId`, `propertyId`, `value`)
- Properties **1/2/3/6** = ENABLED / SELECTABLE / VISIBLE / LIST_COLUMNWIDTH (Doku-FACT; F20 UNKNOWN)

## UI

Menü-Tab (Debug): **E22 State Inspector** bei Profil E22.

## Research Missions

Vorlagen unter `tools/rhmi_lab/missions/E22-*.json` (P0 ACK, VISIBLE, State-18/570, …).

## Querverweise

- [E22-ACTION-RESEARCH.md](E22-ACTION-RESEARCH.md)
- [RHMI-FIELD-PRIORITIES.md](RHMI-FIELD-PRIORITIES.md)
- [ID5-DESCRIPTION-MAP.md](ID5-DESCRIPTION-MAP.md)
- PiDrive-Produktlogik: getrennt in `RhmiPidriveLab` / `pidrive/*`