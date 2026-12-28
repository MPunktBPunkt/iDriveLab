# Research Mission Layer — F20 ID5 Capability Discovery

**Stand:** 0.3.12 · Research Layer **host-seitig** (Cursor); APK bleibt Lab-Konsole.

## Rolle von iDrive Basic (Lab Console)

**iDrive Basic** ist **nicht** das Endprodukt der Forschung und **kein** Research-Monolith. Es hat iDriveLab als **mobile Lab- / Field-Operator-Konsole** abgelöst: Verbindung, Debug-Kanal, Status, Instructions, menschliche Antworten, Chat, thematisch gekapselte Tabs (Fahrt, Fahrzeug, Menü/RHMI, LAB, Einstellungen, …).

| Ebene | Verantwortung |
|-------|----------------|
| **iDrive Basic (Phone)** | DebugChannel, Operator-UI, Feldbedienung, kontextbezogene Lab-Tabs |
| **Host / Research Layer** | Forschungsstand, Capability Map, Missions, Orchestrierung, RPC/Trace, Evidenz, Klassifikation, nächster Test |
| **F20-HU** | Forschungsobjekt — sichtbares Verhalten, RHMI-Runtime |
| **Spätere Apps** | Eigenständige Projekte aus der Capability Map — **nicht** „alles in Basic“ |

Pipeline: `iDrive Basic + Research Layer → F20 → Capability Map → eigene RHMI-Apps`.

Neue Forschungsthemen = neue **Host-Missionen** und ggf. schlanke **Tabs** in Basic — nicht mehr Logik in der APK.

## Ziel

Die **reale F20-ID5-HU** systematisch erforschen: welche UI-, Daten- und Interaktionsfähigkeiten **experimentell belegt** sind — als Grundlage für eigene Apps (Medien, Fahrzeugdaten, Vollbild, Navigation, …).

E22, Toolbar und ImageIDs sind **Teilbereiche**, nicht das Gesamtziel.

## Architektur

```text
research-state.yaml (FACT / MEASURED / UNKNOWN / Capability Matrix)
         │
         ▼
   Research Planner  ←── registry.json (open_question → mission file)
         │
         ▼
   Research Mission  (JSON: rpc + human_checkpoint steps)
         │
         ▼
   ResearchSession   (eine TCP-Session auf Port 18765)
         │
    ┌────┴────┐
    ▼         ▼
  RPC      LAB Operator (debug_instruction / debug_user_response)
    └────┬────┘
         ▼
   Mission Evidence  →  ~/idrive-lab/inbox/basic-debug-probes/mission-<id>/
         │
         ▼
   state-update-proposed.json  (optional --apply-state → research-state.yaml)
```

**LAB-Tab (Phone):** nur Anzeige, ERLEDIGT/JA/NEIN/KOMMENTAR, Chat — **keine** Forschungslogik. Siehe [DEVELOPER-RHMI-DEBUG-CHANNEL.md](DEVELOPER-RHMI-DEBUG-CHANNEL.md) § LAB Operator.

**Eine TCP-Verbindung:** `ResearchSession` nutzt `RhmiDebugClient` + `OperatorSession` gemeinsam. Nicht parallel `rhmi-experiment-run` und `rhmi-lab-chat-bridge.sh` starten.

| Komponente | Pfad |
|------------|------|
| Forschungsstand | [research-state.yaml](research-state.yaml) (+ [research-state.json](research-state.json) ohne PyYAML) |
| Mission-Registry | `tools/rhmi_lab/missions/registry.json` |
| Erste Mission | `tools/rhmi_lab/missions/RHMI-IMG-616-154.json` |
| Session / CLI | `tools/rhmi_lab/research_session.py`, `research_cli.py` |
| Executor-RPCs (wiederverwendet) | `tools/rhmi_lab/runner.py` |

## Schnellstart (Feld / Desk)

1. **iDrive Basic** Debug-APK, Menü **RHMI READY**, Profil z. B. `id5-basic-lab`.
2. **Debug-Kanal öffnen** (RPC + SSH/VPN) — [DEVELOPER-RHMI-DEBUG-CHANNEL.md](DEVELOPER-RHMI-DEBUG-CHANNEL.md).
3. Drawer **LAB** (für Human Checkpoints).
4. Research-Host:

```bash
export RHMI_DEBUG_TOKEN='-'   # wenn Lab ohne Token
./scripts/rhmi-research-plan.sh
./scripts/rhmi-research-leglos.sh
# oder eine Mission direkt:
./scripts/rhmi-research-run.sh tools/rhmi_lab/missions/RHMI-IMG-616-154.json
```

Evidenz: `~/idrive-lab/inbox/basic-debug-probes/mission-<missionId>/` (`manifest.json`, `steps.jsonl`, `rhmi-trace.jsonl`, `state-update-proposed.json`).

Optional Fortschreibung des Stands:

```bash
./scripts/rhmi-research-leglos.sh --apply-state
```

## «Leg los» (Phase 1 — kontrolliert)

1. `research-state.yaml` lesen  
2. höchste **OPEN**-Frage mit **Mission-Template** wählen (`planner.py`)  
3. Mission ausführen (`leglos`)  
4. bei **human_checkpoint** im **LAB** antworten  
5. Wire ≠ HU klassifizieren  
6. Evidence + Patch vorschlagen  
7. **Stoppen**, wenn Human unklar, Preconditions fehlen, oder kein Template

Kein freier RPC-Fuzzer. Kein Planner ohne registrierte Mission.

**Beispielablauf**

```text
Martin: Debugkanal offen. Leg los.
Host:   LEGLOS → RHMI-IMG-616-154
        RPC: diagnose → state 23 → IMAGEID 616/154
        LAB: «Sichtbare Änderung?» → Martin: JA/NEIN/KOMMENTAR
        Classification: MEASURED | UNKNOWN (wire ok, HU nein)
        Bundle + state-update-proposed.json
```

## Mission-Format

Schritte:

| `kind` | Bedeutung |
|--------|-----------|
| `rpc` | Allowlist-RPC wie im Executor (`command`, `wait_until`, `raw_etch_imageid`, …) |
| `human_checkpoint` | `debug_instruction` → wartet auf `debug_user_response` (`instructionId`, stale-Schutz) |
| `chat_listen` | Passiv: Operator-Chat in `chat-observations.jsonl` (ändert State-Machine nicht) |

`classification.rules`: Bedingungen auf `wire_ok` + `human` (JA/NEIN/…) → MEASURED / UNKNOWN / FAIL / ABORTED.

## Testauswahl-Policy (Planner / später)

1. Offene Frage vor Wiederholung  
2. Diskriminierende Hypothesen bevorzugen  
3. Ein wesentlicher Parameter pro Lauf  
4. Reversible Runtime-Änderungen  
5. Keine DESCRIPTION-/SAS-Experimente für Exploration  
6. Allowlist vor RAW_ETCH  
7. `debug_result.ok` ≠ HU-sichtbar  
8. Human Checkpoint bei Sichtfragen  
9. Menschliche Antworten sind Evidenz, nicht Auto-FACT  
10. Ausreichend belegte Tests nicht wiederholen  

## Capability Matrix

In `research-state.yaml` unter `capabilities:` — Bereiche u. a. `images`, `text`, `lists`, `interaction`, `states`, `streaming`, `audio`. **UNKNOWN** ist gültig.

Langfristig: Composition Discovery (Kombinationen) und Application Design **nach** belegter Matrix.

## Sicherheit / Feld

- Keine automatisierten fahrkritischen Bedienungen  
- Bei unklaren Preconditions stoppen  
- Keine signierten Ressourcen für Exploration ändern  
- Chat als asynchrone Beobachtung, nicht als deterministischer Schritt  

## Tests

```bash
python3 -m unittest tools.rhmi_lab.test_research tools.rhmi_lab.test_offline
```

## Bewusst nicht in Phase 1

- Freie LLM-RPC-Sequenzen  
- Vollautonomer Planner ohne Mission-Library  
- Zweite Debug-TCP-Verbindung  
- LAB-Tab-UI-Umbau  

## Erweiterungen (Phase 2+)

- Weitere Missions in `missions/` + `registry.json` (E22 #34-Repro, ImageID 1000, Listen, State 15, Audio A2DP)  
- Agentischer Planner wählt aus Library  
- TA-Claims / lab-results-Indexer für `research-state.yaml`  
- `ResearchSession` Multi-Mission-Kette mit explizitem Stop  

## Verwandte Doku

- Kanal: [DEVELOPER-RHMI-DEBUG-CHANNEL.md](DEVELOPER-RHMI-DEBUG-CHANNEL.md)  
- Executor: [RHMI-LAB-EXECUTOR.md](RHMI-LAB-EXECUTOR.md)  
- Cursor-Playbook: [CURSOR-REMOTE-RHMI-LAB.md](CURSOR-REMOTE-RHMI-LAB.md)  
- 7T Harness: [RHMI-LAB-OPERATOR-7T.md](RHMI-LAB-OPERATOR-7T.md)  