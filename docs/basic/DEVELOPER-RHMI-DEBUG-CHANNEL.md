# RHMI Lab Debug Channel (iDrive Basic)

**Stand:** 0.2.12 (Build 63) · Bezug **E21 / #33 READY** ([Run 33](../lab-results/lab-results-20261224-f20-basic-0211-run33-ready.md))

## Architektur

```
Cursor (Debian 192.168.178.187)
    ↓ JSON/TCP (VPN oder SSH-Reverse-Forward)
iDrive Basic (DebugChannel)
    ↓ bestehende EtchSession / BCL
F20-HU
```

Cursor spricht **nie** direkt mit Etch/HU. Basic bleibt alleiniger Writer der Produktiv-Sitzung.

| Schicht | Rolle |
|---------|--------|
| `RhmiDebugChannel` | Transport, Auth, ein Client, Trace-Tap |
| `RhmiDebugCommandRouter` | Allowlist-RPC |
| `RhmiDebugPort` / `AmMenuClient` | Ausführung auf dem Menu-Coroutine-Scope |
| `FieldJournal` / JSON-Export | Unverändert (`~/idrive-lab/inbox/basic-menu/`) |

Debug **aus** = identisches Verhalten wie #33-Pfad (keine SAS-/Init-Änderung).

## Modi

| Modus | Code | Wirkung |
|-------|------|---------|
| A Trace | `TRACE` | Nur `rhmi_event`-Stream (redigiert wie `BasicFieldEvent`) |
| B RPC | `RPC` | Trace + allowlist-Kommandos |
| C Transport | `VPN` / `SSH` | Gleiches Protokoll; SSH = `127.0.0.1` + `setPortForwardingR` auf Lab-Host |
| D Raw | `RAW_ETCH` | RPC + `raw_etch_send` (Base64-Frame via `session.send`) |

Raw ist im UI als experimentell markiert und vom Router technisch getrennt (`raw_command_requires_raw_mode`).

## Protokoll (v1)

Zeilenorientiertes JSON (eine Nachricht pro Zeile).

**Handshake:** Server sendet `debug_hello` mit `debugSessionId`. Client antwortet mit `debug_auth` + Token (EncryptedPrefs auf dem Telefon).

**Kommando:**

```json
{
  "protocol": 1,
  "type": "debug_command",
  "id": 1042,
  "command": "rhmi_ack_action",
  "source": "DEBUG_RPC",
  "args": { "handle": "21", "actionId": "336", "confirmId": "1", "success": "true" }
}
```

**Ergebnis:** `debug_result` mit gleicher `id`.

**Trace:** `rhmi_event` — Felder aus `BasicFieldEvent` plus `debugSessionId`, `rhmiPhase`, `transport`.

**Provenance (E22):** RPC setzt `LOCAL`/`DEBUG_WIRE` mit `source=DEBUG_RPC`. Normaler Basic-ACK bleibt `source=BASIC` bzw. ohne Debug-Marker.

## RPC-Allowlist

| command | Basic-Methode |
|---------|----------------|
| `rhmi_ack_action` | `rhmi_ackActionEvent` (optional `confirmId` für E22) |
| `rhmi_trigger_event` | `rhmi_triggerEvent` |
| `rhmi_set_state` | `rhmi_setState` |
| `rhmi_set_data` | `rhmi_setData` (String) |
| `rhmi_reregister_handlers` | `rhmi_addHmiEventHandler` + `rhmi_addActionEventHandler` |
| `rhmi_diagnose` | Session-Metadaten (kein Wire) |
| `raw_etch_send` | nur `RAW_ETCH` |

## Sicherheit

- Nur Debug-APK
- Token-Pflicht, **ein** aktiver Client
- VPN: Bind `0.0.0.0:18765` (Heimnetz); SSH: nur Loopback + Reverse-Forward
- Keine SAS-/SSH-Secrets über den Kanal

## Start

1. **Einstellungen** → Bereich **RHMI Debug**
2. Modus **Trace** oder **RPC** wählen, Transport **VPN** oder **SSH**
3. **Debug-Kanal öffnen**
4. Auf Debian: `scripts/rhmi-debug-client.sh <phone-ip> <token-aus-app>`

Token-Volltext: nur in der App (Einstellungen); UI zeigt Präfix.

## Feldtest (nach #33)

**Phase 1 (nur Beobachtung):** F20 → RHMI READY → Kanal **Trace** → Host sieht `rhmi_onActionEvent` / `actionId=336`.

**Phase 2 (E22, separat dokumentieren):** RPC `rhmi_ack_action` mit `confirmId=1` → HU-Antwort, `VIEW_OPENED`, Fokus — Provenance `DEBUG_RPC` im Export prüfen.

**#34:** Identität `id5-spotify-basic-rhmi` mit `actionId=-1` wie Run 33 — **ohne** Debug-RPC mischen.

## Grenzen

- Kein generisches Etch-RPC (nur Raw-Modus für undokumentierte Bytes)
- ACK-Latenz: HU darf nicht auf Cursor warten (RPC optional; kein Auto-ACK in 0.2.12)
- `confirmId` nur über Debug-/expliziten Wire-Pfad; Produkt-ACK in `AmMenuClient` unverändert

## Host-Helfer

[`scripts/rhmi-debug-client.sh`](../../scripts/rhmi-debug-client.sh) — interaktives `nc` + Auth + Live-Anzeige.

**7T + Sim (automatisierter Smoke):** [`scripts/lab-basic-rhmi-debug-channel.sh`](../../scripts/lab-basic-rhmi-debug-channel.sh) nach `lab-basic-idrivesim-rhmi-menu.sh`; nutzt `adb reverse tcp:18765` und Token aus logcat (`RhmiDebugChannel`, nur Debug-APK).