# RHMI Lab Executor (0.3.3)

Host-seitiger **Experiment-Layer** über den bestehenden Debugkanal. Er führt reproduzierbare Versuche mit **wait_until**, **Assertions**, **Vor/Nach-Diagnose** und **Evidenzpaketen** aus — ohne neue Allowlist-RPCs in der Android-App.

Kanal-Grundlagen: [DEVELOPER-RHMI-DEBUG-CHANNEL.md](DEVELOPER-RHMI-DEBUG-CHANNEL.md). Agent-Playbook: [CURSOR-REMOTE-RHMI-LAB.md](CURSOR-REMOTE-RHMI-LAB.md).

## Voraussetzungen

- Offener Debugkanal (Modus **RPC**), Token in `RHMI_DEBUG_TOKEN` (Lab oft `-`)
- Erreichbarkeit: `127.0.0.1:18765` (ADB-Forward / SSH) oder Telefon-IP (z. B. OnePlus-VPN)
- **Modus A (Standard):** Executor/`rhmi-probe` über kurze Verbindungen — **kein** paralleles `rhmi-lab-chat-bridge.sh` (ein TCP-Client; siehe [CURSOR-REMOTE-RHMI-LAB.md](CURSOR-REMOTE-RHMI-LAB.md))
- Menü **RHMI READY**, Profil z. B. `id5-basic-lab` oder **`id5-pidrive-basic-rhmi`** ([PIDRIVE-RHMI-PROFILE.md](PIDRIVE-RHMI-PROFILE.md)) (ohne READY: `rhmi_session_inactive` bei Bild-RPCs erwartbar)
- Für IMAGEID-Wire: `./gradlew` + JDK (Export via `RhmiImageIdWireTest.exportImageIdFromEnv`)

## Operator (Human-in-the-loop)

Experiment-RPCs laufen weiter über den Executor; **HU-Bedienung / Sicht** über den **LAB**-Tab und `debug_instruction` / `debug_user_response` / `debug_chat_message`. Für **Missionen** (RPC + Human in **einer** Session): [RESEARCH-MISSION.md](RESEARCH-MISSION.md). Siehe [DEVELOPER-RHMI-DEBUG-CHANNEL.md](DEVELOPER-RHMI-DEBUG-CHANNEL.md) § LAB Operator und [RHMI-LAB-OPERATOR-7T.md](RHMI-LAB-OPERATOR-7T.md).

## State 23 vs. 24 (Icon-Tests)

| State | XML-Typ | Sichtbar auf HU | Icon-Modelle (Beispiel) | Typischer Test |
|-------|---------|-----------------|-------------------------|----------------|
| **24** | `audioHmiState` | Spotify-Playback-Shell (`focus.json`: event **6**) | Toolbar **465–475** (Shuffle **473**, Repeat **475**) | `state24-imageid-473-159.json` oder Menü-Lab nach HU-Öffnen |
| **23** | `toolbarHmiState` | Zweite Toolbar (nicht aus `focus.json`) | **616–621** (`imageIdModel`) | `state23-imageid 616 154` bzw. `state23-imageid-616-154.json` |

Die Kotlin-Änderung an Dummy-Listen (**515**) betrifft nur Tabellen in State **24**; Felddoku: Zeilentext ja, Listen-Icon-Spalte oft **ohne** sichtbares Symbol. Für bewusst sichtbare Toolbar-Icons: State **24** + **`IMAGEID`** auf **473/475** (nicht JPEG auf 465–475).

`state23-imageid` akzeptiert optionalen dritten Parameter **stateId** (Default **23**); Modell **616** gehört zur State-**23**-Toolbar, nicht zur Hauptleiste in State 24.

## Schnellstart (Wire-Experimente)

```bash
export RHMI_DEBUG_TOKEN='…'
./scripts/rhmi-probe state23-imageid 616 154
./scripts/rhmi-experiment-run tools/rhmi_lab/examples/state23-imageid-616-154.json
# State-24-Toolbar (Shuffle-Icon):
./scripts/rhmi-experiment-run tools/rhmi_lab/examples/state24-imageid-473-159.json
```

Ausgabe: `RESULT: PASS|FAIL`, optional `PHOTO_REQUIRED`, Pfad unter  
`~/idrive-lab/inbox/basic-debug-probes/experiment-<id>/`.

## Evidenzpaket

| Datei | Inhalt |
|--------|--------|
| `manifest.json` | ID, RESULT, Profil, Klassifikation, `photoRequired` |
| `commands.jsonl` | Schritte mit OK/Fail |
| `results.jsonl` | Assertion-Ergebnisse |
| `rhmi-trace.jsonl` | gestreamte `rhmi_event`-Zeilen |
| `diagnosis-before.json` / `diagnosis-after.json` | `lab_rhmi_diagnose` + `rhmi_diagnose` (+ Logs bei Capture) |
| `logs.json` | letzter `lab_logs_snapshot` |
| `labels.json` | Vergleich Vor/Nach (`compare`) |
| `trace-diff.json` | optional, wenn `trace_diff: true` |

## Experiment-Spec (JSON)

Nur **bekannte** Debug-RPCs in `steps` — kein generischer Makro-Interpreter.

```json
{
  "id": "EXP-20261227-STATE23-IMAGEID-616-154",
  "profile": "id5-basic-lab",
  "photo_required": "Verify visible HU result for model 616.",
  "preconditions": [{"field": "rhmiPhase", "eq": "READY"}],
  "steps": [
    {"command": "rhmi_set_state", "handle": "$handle", "stateId": "23"},
    {"command": "wait", "wait_until": {"kind": "last_command_ok", "timeout_s": 15}},
    {"command": "raw_etch_imageid", "modelId": 616, "imageId": 154},
    {"command": "lab_logs_snapshot"}
  ],
  "assertions": [
    {"last_command_ok": true},
    {"trace_contains": {"operation": "rhmi_setData"}},
    {"menu_log_not_contains": "HU_EXCEPTION"}
  ],
  "on_failure": "recover_session",
  "classification": {
    "MEASURED": ["…"],
    "UNKNOWN": ["HU visible icon"]
  }
}
```

### `wait_until` (`command`: `wait`)

| `kind` | Bedeutung |
|--------|-----------|
| `diagnose` / `rhmi_phase` | Feld (default `rhmiPhase`) == `eq` |
| `last_command_ok` | letzter RPC `debug_result.ok` |
| `trace_event` | `rhmi_event` mit `operation` + `fields` |
| `trace_contains` | Substring im Trace-JSON |
| `assert` | einzelne Assertion-Spec |

### Assertions

- `field` + `eq` / `neq` / `matches`
- `last_command_ok`
- `trace_contains` / `trace_not_contains` (seit `trace_mark`)
- `menu_log_not_contains` (nach `lab_logs_snapshot`)
- `label_eq`: `["after", "rhmiPhase", "READY"]`

### Spezialschritte

| `command` | Rolle |
|-----------|--------|
| `capture_diagnose` | Snapshot unter `label` |
| `raw_etch_imageid` | Gradle IMAGEID-Frame + `raw_etch_send` |
| `raw_etch_phone_menu` | Gradle `PHONE_MENU_B64` oder `PLAYLIST_B64` (`kind`: `audio_playlist`, `labels`, `modelId`) |
| `recover_session` | `lab_profile_select` + `lab_menu_register` → READY |
| `assert` | Assertions ohne Abbruch des Plans (optional) |

`$handle` wird aus Diagnose aufgelöst.

## Sweep (P2)

```json
{
  "sweep": {
    "template": { "id": "SWEEP-IMAGEID", "steps": […] },
    "matrix": { "imageId": [154, 155, 156], "modelId": [616] },
    "pause_s": 2
  }
}
```

Jeder Schuss eigene Experiment-ID und frisches `trace_mark`.

## Trace-Vergleich

```bash
python3 -m tools.rhmi_lab.cli trace-diff baseline/rhmi-trace.jsonl test/rhmi-trace.jsonl
```

## Code

- Paket: [`tools/rhmi_lab/`](../../tools/rhmi_lab/)
- CLI: `python3 -m tools.rhmi_lab.cli`
- Offline-Tests: `python3 -m unittest tools.rhmi_lab.test_offline`

## Was bewusst nicht im Executor liegt

- Beliebiges Etch/BCL/XML
- Automatisches Retry bei unbekannten HU-Fehlern
- Schlussfolgerung **HU-Sicht** aus `ok:true` (nur `PHOTO_REQUIRED` + Klassifikation `UNKNOWN`)