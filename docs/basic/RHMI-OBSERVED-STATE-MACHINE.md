# Observed RHMI State Machine (E22)

**Stand:** 29.12.2026 · **iDrive Basic** Profil `id5-spotify-basic-rhmi` (E22-Feld)

## Zweck

Die HU besitzt eine interne RHMI-Zustandsmaschine, die wir nicht vollständig kennen.
Basic implementiert deshalb eine **Beobachtungs- und Evidenzmaschine** (`feature-rhmi/e22/*`),
die aus Wire-Events, Session-Lebenszyklus, Debug-RPCs und optional menschlichen Antworten
einen nachvollziehbaren Verlauf rekonstruiert.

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

`DISCONNECTED` → observed HU **UNKNOWN**, Visibility **UNKNOWN** (kein stale State).

## ACK-Lifecycle

Debug-ACK optional `targetModelId` + `targetStateId` → `setData` → `ackActionEvent`.
Journal: `TARGET_DATA_SET`, `ACK_SENT`. **HU-Akzeptanz bleibt UNKNOWN**, bis gemessen.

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