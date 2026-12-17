# Session-Format

Schema `idrive-lab-session`, Version 1. Stand App **0.4.6** — Layout unverändert; RHMI- und CDS-Nebenfiles wie unten.

**Referenz im Git-Repo** (ohne Research-Host): [examples/reference-sessions/](examples/reference-sessions/) — u. a. `session-20261216-080626` (breites CDS, 0.4.5) und `session-20261216-075256` (HU-Menü/`LAB_DIAG`, 0.4.4). Vollständige Inbox-Kopie inkl. `packets.bin`.

```
session-<id>/
├── manifest.json
├── metadata.json
├── events.jsonl
├── packets.bin
├── packets.jsonl
├── capabilities.json
├── cds.jsonl
└── rhmi/
    ├── resources.json
    └── events.jsonl
```

`<id>` ist UTC `yyyyMMdd-HHmmss`, bei Kollision mit `-2`, `-3`, …

## manifest.json

`state` ist `recording`, `complete` oder `partial`. `partial` setzt der nächste Start, wenn die App eine Aufnahme nicht geschlossen hat. `endedAt` fehlt, bis die Aufnahme geschlossen wurde.

## metadata.json

Telefon, Bluetooth-Name, Adresse, Kanal, App-Version. `headUnit` und `linkProfile` klassifizieren den Peer: `idrivesim` (BMW 38304 / Lab-MAC), `vehicle-bmw` (anderer BMW-Name), `unknown`. Kein VIN-Feld. Kein Passwortfeld.

## packets.bin und packets.jsonl

`packets.bin` ist die Verkettung der Socket-Lesungen und -Schreibungen. `packets.jsonl` nennt Offset, Länge, Richtung und Zeit. Das ist die Evidenz. Parser dürfen sie nicht ersetzen.

## events.jsonl

Eine JSON-Zeile pro Ereignis:

- `seq`, `timestamp` (UTC), `direction` (`PHONE_TO_HU`, `HU_TO_PHONE`, `LOCAL`)
- `name`
- `unknown`
- `evidence` (`OBSERVED`, `SIMULATOR`, `UNVERIFIED`, `UNKNOWN`)
- `protocol`: Rahmenfelder, zum Beispiel Befehl, Ports, `knownFraming`
- `semantic`: Deutung, zum Beispiel Handshake-Zahlen oder Methodenname
- `rawHex`: vorhanden, solange die Rohbytes klein sind oder die Nachricht unbekannt ist. Größere bekannte Nachrichten bleiben in `packets.bin` (`packetSeq`)

Eine abgerissene letzte Zeile wird beim Lesen übergangen und bleibt in der Datei. Eine beschädigte Zeile in der Mitte wird als `TORN_RECORD` sichtbar gemacht.

## capabilities.json

Vor der ersten Antwort: `evidence=UNKNOWN`, `items=[]`. Nach `_result_rhmi_getCapabilities`: dekodierte Map in `items`, `entryCount`, `linkProfile` wie in `metadata.json`, `evidence=OBSERVED` (auf der Leitung empfangen). Rohbytes bleiben in `events.jsonl` / `rhmi/events.jsonl`.

## cds.jsonl

Ereignisse, deren Name mit `cds_` beginnt. Keine Property-Idents. Die sechs Ergebniswerte für eine spätere Discovery stehen im Code: `RESPONSE`, `NO_RESPONSE`, `REJECTED`, `INVALID`, `PLACEHOLDER`, `UNKNOWN`.

## LAB_DIAG (HU-Menü / RHMI, ab 0.4.4)

`LAB_DIAG`-Zeilen in `events.jsonl` sind **lokale** App-Entscheidungen (Richtung `LOCAL`), zusätzlich zu dekodiertem Etch in `PHONE_TO_HU` / `HU_TO_PHONE`.

| `semantic.step` | Bedeutung |
|-----------------|-----------|
| `hu_am_onAppEvent` | HU hat Listen-Tap gemeldet (`amAppId`, `amEventDetail`, `labRhmiReady`) |
| `hu_menu_blocked` | Keine Oberfläche gesendet (`reason=lab_rhmi_not_ready` …) |
| `rhmi_description_fallback` | Lab-DESCRIPTION abgelehnt → erneuter Upload `rhmi_minimal_description.xml` (**0.4.5+**) |
| `rhmi_experiment_bundle` | RHMI-Tab: gewähltes Bündel (`mode`, `descriptionSha256`, `descriptionBytes`) |
| `rhmi_check_result` | Antwort auf `rhmi_checkResource` (`cached=true/false`, ggf. `exceptionText`) |
| `rhmi_set_result` | Antwort auf `rhmi_setResource` (`exceptionText`) |
| `rhmi_initialize_result` | Antwort auf `rhmi_initialize` |
| `rhmi_bootstrap_ready` / `rhmi_bootstrap_failed` | Kette abgeschlossen oder abgebrochen |
| `rhmi_am_register_start` | `am_create` für Connected-Drive-Eintrag angefordert |
| `rhmi_am_register_skip` / `rhmi_am_register_timeout` | AM schon da oder keine HU-Antwort |
| `cds_probe_f20_lab_overlay` | F20-Tunnel: CDS nutzt gebündeltes `probe-f20-lab.json` trotz Sim-Probe auf dem Gerät |
| `auto_capabilities_write_failed` | `rhmi_getCapabilities` nach SAS nicht auf den Socket geschrieben (Retry folgt) |
| `hu_menu_surface_opened` | `rhmi_triggerEvent` + `rhmi_setState` + Content raus |
| `hu_rhmi_onActionEvent` | Eingehende Button-/Entry-Action (`actionId`) |
| `hu_rhmi_onHmiEvent` | Fokus/Rotary (`componentId`, `eventId`) — ab 0.4.4 im Decoder |
| `hu_rhmi_action_reply` | Ack + Follow-up-Frames nach Action |

Menü-Tap triage:

```bash
rg 'LAB_DIAG|am_onAppEvent|rhmi_onActionEvent|rhmi_triggerEvent|rhmi_ackActionEvent' session-*/events.jsonl
```

## rhmi/

`resources.json` ist leer und sagt, dass eine spätere Darstellung die Lesart dieser Console ist, nicht das Bild im Fahrzeug. `events.jsonl` enthält Ereignisse, deren Name mit `rhmi_` beginnt, einschließlich unbekannter Hashes nicht: ohne bekannten Methodennamen bleibt das Ereignis nur in `events.jsonl`.

## Import und Export

Export kopiert das Verzeichnis. Symbolische Links werden abgelehnt. Import verlangt Schema und Version 1 und überschreibt keine vorhandene Session. **Senden** in der App kopiert dasselbe Verzeichnis per SFTP nach `idrive-lab/inbox/session-<id>/` im Home des SSH-Kontos. Das ist eine ausdrückliche Handlung.
