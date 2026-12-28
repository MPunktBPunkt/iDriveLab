# Research Planner

Der Planner entscheidet **was** als Nächstes erforscht wird — nicht **wie** Befehle an die HU gehen (dafür: Mission JSON + `runner.execute_step`).

## Implementierung

`tools/rhmi_lab/planner.py` — `plan_next()` liefert `PlannerDecision` mit:

- `selected` (`PlannedMission`)
- `reasons` (nachvollziehbare Priorität)
- `alternatives` / `skipped`

Legacy-Alias: `select_next_mission()` → `plan_next().selected`.

## Eingaben

- `docs/basic/research-state.yaml` — offene Fragen, `completed_missions`
- `docs/basic/capability-map.yaml` — UNKNOWN / REJECTED / MEASURED pro Capability-ID
- `tools/rhmi_lab/missions/registry.json` — `openQuestionId` → Missionsdatei

## Priorisierung (heuristisch)

1. Hohe Informationsausbeute, klare Hypothesentrennung  
2. Geringes Risiko, reversibel, eine Variable  
3. P0-Missionen (z. B. `RHMI-IMG-616-154`)  
4. Keine Wiederholung bei `completed_missions` oder linked capabilities `MEASURED`  
5. Keine Mission ohne Template (`BLOCKED` in `list_registry_status()`)

## Planner-Entscheidung dokumentieren

Pro Lauf: `planner-decision.json` in Session-Verzeichnis und Evidence Bundle, z. B.:

```json
{
  "selected": "RHMI-IMG-616-154",
  "reasons": ["P0 UNKNOWN", "open_question=RHMI-IMG-616", "low risk", "single variable"]
}
```

## Dry Run

```bash
./scripts/rhmi-research-session.sh dry-run-plan
./scripts/rhmi-research-session.sh leg-los --dry-run
```

Kein TCP zur echten HU; Fake-Client + optional `dry_run_operator: JA` pro `human_checkpoint`.

## Mission Registry Status

`./scripts/rhmi-research-session.sh missions` — `AVAILABLE`, `BLOCKED`, `COMPLETED`, `MEASURED`, `REJECTED`.

Bekannte Templates: `RHMI-IMG-616-154`, `RHMI-IMG-616-1000` (nach P0-Feldnachweis).