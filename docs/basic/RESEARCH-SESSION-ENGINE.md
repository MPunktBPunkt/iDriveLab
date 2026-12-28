# Research Session Engine (host)

**Stand:** 2026-12-28 · Forschungsintelligenz läuft auf dem **Host**; **iDrive Basic** bleibt die mobile Lab-Konsole (ein TCP-Client auf Port 18765).

## Ziel

Aus „Debug-Kanal offen“ wird eine nachvollziehbare **Feldforschungssitzung**: Planner wählt die nächste sichere Mission, die Session Engine führt deterministische Schritte aus, sammelt Wire- und HU-/Operator-Evidenz, klassifiziert konservativ und erzeugt **Vorschläge** für Research State und Capability Map (kein automatisches Apply).

## Drei getrennte Zustände

| Ebene | Modul | Inhalt |
|--------|--------|--------|
| **Research State** | `research-state.yaml` / `.json`, `capability-map.yaml` | FACT/MEASURED/UNKNOWN, offene Fragen, Mission History — nur via Review/`--apply-*` ändern |
| **Mission State** | Mission JSON + `MissionLifecycle` in `session.json` | aktueller Auftrag, Schritt, Operator-Instruction |
| **Connection State** | `ConnectionState` in `session.json` | TCP/Debug-Kanal unabhängig von Mission (z. B. `RECONNECTING` während `WAITING_OBSERVATION`) |

## Session State Machine

`tools/rhmi_lab/states.py` — u. a. `SESSION_STARTING` → `CONNECTED` → `READING_RESEARCH_STATE` → `MISSION_SELECTED` → `PREPARING` → `EXECUTING` → `WAITING_FOR_HU_OBSERVATION` → `CLASSIFYING` → `EVIDENCE_COMMIT` → `CAPABILITY_UPDATE_PROPOSED` → `MISSION_COMPLETE` → `NEXT_MISSION`. Abbruch: `ABORTED`; Kanalverlust: `CHANNEL_LOST` → `RESUME_REVIEW_REQUIRED` (kein blindes Retry).

Details: [RESEARCH-STATE-MACHINE.md](RESEARCH-STATE-MACHINE.md).

## Komponenten

| Komponente | Pfad |
|-----------|------|
| Session Engine | `tools/rhmi_lab/session_engine.py` |
| Legacy-Wrapper | `tools/rhmi_lab/research_session.py` → delegiert an Engine |
| Planner | `tools/rhmi_lab/planner.py` — siehe [RESEARCH-PLANNER.md](RESEARCH-PLANNER.md) |
| Event Journal | `tools/rhmi_lab/event_journal.py` |
| Persistenz | `tools/rhmi_lab/session_persist.py` → `~/idrive-lab/tmp/research-sessions/RS-YYYY-MM-DD-NNN/` |
| Operator Stale Guard | `tools/rhmi_lab/operator_guard.py` |
| Delivery Tracking | `tools/rhmi_lab/delivery.py` — `DELIVERY_UNKNOWN` nach Disconnect |
| CLI | `scripts/rhmi-research-session.sh` → `tools/rhmi_lab/session_cli.py` |
| Tests / Fake HU | `tools/rhmi_lab/fake_debug_client.py`, `test_session_engine.py` |

## Eine TCP-Verbindung

`SessionEngine` nutzt **einen** `RhmiDebugClient` für RPC, Trace-Drain, Operator (`debug_instruction` / `debug_user_response`) und passives Chat-Listening. Chat ist **kein** RPC (führt keine RHMI-Befehle aus).

## Operator (iDrive Basic LAB-Tab)

Anweisungen tragen `instructionId`, `experimentId`/`missionId`, `stepId`, `stepIndex`. Antworten auf alte Instructions werden verworfen (`OPERATOR_STALE` im Journal). Buttons: ERLEDIGT, JA, NEIN, KOMMENTAR, NÄCHSTES, ZURÜCK, BEENDEN — siehe [DEVELOPER-RHMI-DEBUG-CHANNEL.md](DEVELOPER-RHMI-DEBUG-CHANNEL.md).

**Wissenschaftliche Regel:** `debug_result.ok` = Frame gesendet; **HU-Sichtbarkeit** nur über menschliche JA/NEIN-Evidenz + Korrelation in `classification.py`.

## Evidence Bundles

Pro Mission unter `~/idrive-lab/inbox/basic-debug-probes/mission-<id>/`:

- `mission.json`, `commands.jsonl`, `responses.jsonl`, `trace.jsonl`
- `classification.json`, `capability-update-proposed.json`, `state-update-proposed.json`
- `session.json`, `events.jsonl`, optional `planner-decision.json`, `operator-observations.jsonl`

## CLI

```bash
export RHMI_DEBUG_TOKEN='-'

./scripts/rhmi-research-session.sh status
./scripts/rhmi-research-session.sh missions
./scripts/rhmi-research-session.sh leg-los --dry-run   # Planner + Mission ohne HU
./scripts/rhmi-research-session.sh leg-los             # Feld: Kanal muss offen sein
./scripts/rhmi-research-session.sh pause|resume|abort|current

# Autonomer Feldlauf (ohne JA/NEIN — Sichtprüfungen → Human Queue)
./scripts/rhmi-research-session.sh automatisch-messen
export RHMI_DEBUG_HOST=192.168.178.205   # VPN-Beispiel
./scripts/rhmi-research-session.sh automatisch-messen --max-duration-min 90
```

Legacy (einzelne Mission ohne Session-ID): `./scripts/rhmi-research-leglos.sh` — nutzt dieselbe Engine via `research_cli`.

## P0 Mission

Erste vollständige Session-Mission: **`RHMI-IMG-616-154`** (State 23, Model 616, IMAGEID 154). Nach zwei unabhängigen Feldläufen: **`RHMI-IMG-616-1000`** (Planner priorisiert P0).

## Feldtag

Eine **Session** (`RS-2026-12-28-001`) kann mehrere Missionen und Evidence Bundles umfassen. Resume liest `active.json` + `session.json`; bei `RESUME_REVIEW_REQUIRED` nach `DELIVERY_UNKNOWN` ist manuelle Prüfung nötig.

## Weiterführend

- [RESEARCH-MISSION.md](RESEARCH-MISSION.md) — Gesamtpipeline
- [CAPABILITY-DISCOVERY.md](CAPABILITY-DISCOVERY.md) — Map & granulare Capabilities
- [capability-map.yaml](capability-map.yaml)