# RHMI Lab Debug Channel (iDrive Basic)

**Stand:** 0.2.15 · E22 Inhalt per RPC · Referenz [#34](../lab-results/lab-results-20261224-f20-basic-0212-run34-ready.md) · Tageslog [#35–#37](../lab-results/lab-results-20261225-f20-basic-0215-dec25-tagesauswertung.md)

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
| `rhmi_set_data_image` | `rhmi_setData` (JPEG, `imageBase64`) |
| `rhmi_shell_apply` | Demo-Playlist (`trackIndex`) oder `title`+`artist` (+ optional `imageBase64`) → ID5-String/Image-Modelle |
| `rhmi_shell_publish` | aktuellen Shell-Snapshot erneut an die HU senden |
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
2. Modus **Trace** oder **RPC** wählen, Transport **SSH** (7T-Desk ohne VPN) oder **VPN** (Feldtelefon im Heimnetz)
3. **Debug-Kanal öffnen** — bei **SSH** gespeichertes Lab-Passwort in den SSH-Einstellungen nötig (Host **192.168.178.187**); das Telefon setzt **Reverse-Forward** auf dem Research-Host (`127.0.0.1:18765`)
4. Auf Debian: `RHMI_DEBUG_PORT=18765 scripts/rhmi-debug-cmd.sh 127.0.0.1 "$TOKEN" rhmi_diagnose` (SSH) oder `scripts/rhmi-debug-cmd.sh <phone-ip> <token> …` (VPN/LAN)

**Feld-Batterie (Toolbar IMAGEID + Playlist 458 + Shell):** `scripts/rhmi-debug-field-battery.sh <phone-ip> <token>` — erfordert Modus **RAW_ETCH**, Frames aus `:protocol:test` (`RhmiImageIdWireTest`).

**Port-Konflikt 7T:** **`lab.mobile.agent`** nutzt ebenfalls **`127.0.0.1:18765`** (HTTP). Vor dem Debug-Kanal `adb shell am force-stop lab.mobile.agent` oder Agent deinstallieren/beenden — sonst startet Basic den Kanal nicht.

Token-Volltext: nur in der App (Einstellungen); UI zeigt Präfix.

## Feldtest (nach #33)

**Phase 1 (nur Beobachtung):** F20 → RHMI READY → Kanal **Trace** → Host sieht `rhmi_onActionEvent` / `actionId=336`.

**Phase 2 (E22, separat dokumentieren):** RPC `rhmi_ack_action` mit `confirmId=1` → HU-Antwort, `VIEW_OPENED`, Fokus — Provenance `DEBUG_RPC` im Export prüfen.

**#34:** Identität `id5-spotify-basic-rhmi` mit `actionId=-1` wie Run 33 — **ohne** Debug-RPC mischen.

## Grenzen

- Kein generisches Etch-RPC (nur Raw-Modus für undokumentierte Bytes)
- ACK-Latenz: HU darf nicht auf Cursor warten (RPC optional; kein Auto-ACK in 0.2.12)
- `confirmId` nur über Debug-/expliziten Wire-Pfad; Produkt-ACK in `AmMenuClient` unverändert

## ID5-Inhalt (Cover + Metadaten)

Profil **`id5-spotify-basic-rhmi`** (0.2.15+): `shellBindings` aktiv — explizite Model-IDs in `multimedia-shell-bindings.json` (447/445/456/455) bzw. Fallback `audioHmiState` in der ID5-DESCRIPTION (`trackTextModel`, `coverImageModel`, …); ab 0.2.14 war leeres `models` + Namensmuster auf `StringModel` der Grund für Feld-`shell_bindings_empty` ([#35](../lab-results/lab-results-20261225-f20-basic-0214-run35-e22-field.md)).

1. Menü **READY**, Kanal **RPC+TRACE**, HU-Ansicht geöffnet.
2. `rhmi_diagnose` → `titleModelId`, `artistModelId`, `albumArtBigModelId` in `data`.
3. `rhmi_shell_apply trackIndex=1` oder `title=… artist=…` → HU zeigt Titel/Künstler/Cover (JPEG aus Demo-Playlist oder Base64).
4. Einzelnes Modell: `rhmi_set_data` / `rhmi_set_data_image` mit `handle` aus Diagnose.

**Listen/Einträge** (`raListModel` in ID5): noch nicht per RPC — nächste Stufe nach E22 Action-Mapping.

## Host-Helfer

| Skript | Zweck |
|--------|--------|
| [`rhmi-debug-client.sh`](../../scripts/rhmi-debug-client.sh) | Live-Trace (stdin offen lassen) |
| [`rhmi-debug-cmd.sh`](../../scripts/rhmi-debug-cmd.sh) | Ein RPC von Debian/Cursor (`rhmi_shell_apply`, …) |
| [`rhmi-debug-shell-demo.sh`](../../scripts/rhmi-debug-shell-demo.sh) | Diagnose + Demo-Track 1 pushen |

Token: **Einstellungen → RHMI Debug → Token kopieren** (0.2.14).

**7T + Sim (automatisierter Smoke):** Zuerst [`scripts/lab-basic-idrivesim-rhmi-menu.sh`](../../scripts/lab-basic-idrivesim-rhmi-menu.sh) (Default-Profil **E22** / `id5-spotify-basic-rhmi`; Sim-Minimal: `BASIC_RHMI_PROFILE=basic-minimal`), optional danach [`scripts/lab-basic-rhmi-debug-channel.sh`](../../scripts/lab-basic-rhmi-debug-channel.sh) — Standard **RPC+SSH**, Token aus logcat; Host **`127.0.0.1:18765`** via SSH-Forward (optional `ADB_REVERSE_PORT=28765` nur für USB-Loopback ohne WLAN). Ergebnisbericht: [lab-results-20261224-basic-7t-0214-sim-ssh-debug.md](../lab-results/lab-results-20261224-basic-7t-0214-sim-ssh-debug.md).