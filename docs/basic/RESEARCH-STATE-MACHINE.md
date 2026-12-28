# Research State Machines

Host-seitige Zustandsmaschinen sind **bewusst getrennt**, damit Kanalabbruch und Missionsschritt nicht vermischt werden.

## SessionState (`tools/rhmi_lab/states.py`)

Steuert den Ablauf der **Research Session** (Planner → Mission → Evidenz).

| Zustand | Bedeutung |
|---------|-----------|
| `SESSION_STARTING` | Session-ID angelegt, Journal aktiv |
| `CONNECTED` | Debug-Kanal authentifiziert |
| `READING_RESEARCH_STATE` | Planner-Input (State, Map, Registry) |
| `MISSION_SELECTED` | Mission aus Registry gewählt |
| `PREPARING` | Preconditions, Diagnose |
| `EXECUTING` | Deterministische RPC-Schritte |
| `WAITING_FOR_HU_OBSERVATION` | Human checkpoint (LAB-Tab) |
| `CLASSIFYING` | Wire + Human korrelieren |
| `EVIDENCE_COMMIT` | Bundle schreiben |
| `CAPABILITY_UPDATE_PROPOSED` | Vorschlag, **kein** Auto-Apply |
| `MISSION_COMPLETE` / `NEXT_MISSION` | Feldtag: weitere Mission möglich |
| `CHANNEL_LOST` / `RECONNECTING` | TCP weg — **kein** automatisches Resend |
| `RESUME_REVIEW_REQUIRED` | Letzter Befehl: `DELIVERY_UNKNOWN` |
| `PAUSED` / `ABORTED` / `CLOSED` | Operator/CLI |

Ungültige Übergänge können mit `assert_session_transition` erkannt werden (Tests).

## MissionLifecycle

Lebenszyklus **eines** Experiments: `PROPOSED` → `SELECTED` → `PREPARING` → `RUNNING` → `WAITING_OBSERVATION` → `CLASSIFYING` → `REVIEW_REQUIRED` → (manuell) `APPLIED`. Zusätzlich: `BLOCKED`, `ABORTED`, `FAILED`.

## ConnectionState

Nur die **TCP/DebugChannel**-Seite: `DISCONNECTED` … `AUTHENTICATED` → `COMMAND_PENDING` → `STREAMING_EVENTS` / `WAITING_OPERATOR` → bei Fehler `RECONNECTING` oder `DEGRADED`.

Beispiel (zulässig): Mission `WAITING_OBSERVATION`, Connection `RECONNECTING`.

## DeliveryStatus (`delivery.py`)

Pro Wire-Schritt:

- `NOT_SENT` → `RESULT_RECEIVED` (ok/fail)
- Bei `ConnectionError` während RPC: **`DELIVERY_UNKNOWN`** — HU-Zustand unbekannt; Retry nur wenn Mission es explizit erlaubt.

## Persistenz

`session.json` + `state-transitions.jsonl` + `events.jsonl` unter `RESEARCH_SESSION_DIR` (Default: `~/idrive-lab/tmp/research-sessions/`). `active.json` zeigt auf die laufende Session für `resume` / `current`.