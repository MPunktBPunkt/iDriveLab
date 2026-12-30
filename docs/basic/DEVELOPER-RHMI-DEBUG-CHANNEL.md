# RHMI Lab Debug Channel (iDrive Basic)

**Stand:** **0.3.4** · LAB Operator + Chat · E22 + Lab-RPC · 7T/Sim-Notiz [0.3.2](../lab-results/lab-results-20261226-basic-7t-idrivesim-032.md) · Executor [RHMI-LAB-EXECUTOR](RHMI-LAB-EXECUTOR.md) · Referenz [#34](../lab-results/lab-results-20261224-f20-basic-0212-run34-ready.md) · [id5-basic-lab](ID5-BASIC-LAB-PROFILE.md)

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

Debug **aus** = identisches Verhalten wie der #34-Feldpfad (keine SAS-/Init-Änderung).

## Modi

| Modus | Code | Wirkung |
|-------|------|---------|
| A Trace | `TRACE` | Nur `rhmi_event`-Stream (redigiert wie `BasicFieldEvent`) |
| B RPC | `RPC` | Trace + allowlist-Kommandos |
| C Transport | `VPN` / `SSH` | Gleiches Protokoll; SSH = `127.0.0.1` + `setPortForwardingR` auf Lab-Host |
| D Raw | `RAW_ETCH` | wie RPC, UI warnt zusätzlich vor Session-Störung |

Ab **0.3.1:** `raw_etch_send` ist auch im Modus **RPC** erlaubt (Cursor entscheidet). UI-Modus **RAW_ETCH** bleibt für explizite Feld-Batterie.

## Protokoll (v1)

Zeilenorientiertes JSON (eine Nachricht pro Zeile).

**Handshake:** Server sendet `debug_hello` mit `debugSessionId` und `tokenRequired` (Standard **false** im Lab). Bei `tokenRequired: true` antwortet der Client mit `debug_auth` + Token (EncryptedPrefs); bei **false** authentifiziert der Server sofort (`debug_auth_result` ohne Client-Token). Host: `rhmi-debug-cmd.sh <ip> - <cmd>` wenn kein Token.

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

### LAB Operator (0.3.4, Human-in-the-loop)

Der **LAB**-Drawer-Tab (vorletzter Tab, nur Debug-APK) ist **kein** RHMI-State auf der HU. Er zeigt Anweisungen und Chat; Forschungslogik bleibt auf dem Host ([Executor](RHMI-LAB-EXECUTOR.md), Cursor).

| Richtung | `type` | Zweck |
|----------|--------|--------|
| Host → Phone | `debug_instruction` | Aktuelle Operator-Anweisung (`instructionId`, `experimentId`, `stepId`, `text`, `responses[]`, optional `expectedHint`) |
| Host → Phone | `debug_instruction_clear` | Anweisung zurücksetzen (optional `experimentId`) |
| Host → Phone | `debug_chat_message` | Chat (`author`: `cursor`) — **führt keine RPC aus** |
| Phone → Host | `debug_user_response` | Operator-Taste (`response`: `ERLEDIGT`/`JA`/`NEIN`/`KOMMENTAR`/`NÄCHSTES`/`ZURÜCK`/`BEENDEN`) + `comment?`, `timestamp`, optional `rejected: stale_instruction` |
| Phone → Host | `debug_chat_message` | Chat (`author`: `operator`) |

**Semantik:** `ERLEDIGT` = Operator behauptet, die **angewiesene Handlung** ausgeführt zu haben — **nicht** Wire-/HU-Erfolg. `debug_result.ok` bleibt unabhängig (nur Basic-interner RPC-Pfad).

**Stale:** Pro Antwort muss `instructionId` zur **aktuell aktiven** Anweisung passen. Verspätete Antworten sendet Basic mit `rejected: stale_instruction` (keine Zuordnung zum neuen Schritt).

**Reconnect:** Nach Disconnect bleibt die letzte Anweisung sichtbar, Cursor-Status **getrennt**; Operator-Buttons deaktiviert. **Chat** ist aktiv, sobald der **Debug-Kanal offen** ist (unabhängig von Auto-Anmeldung / RHMI); Nachrichten werden lokal angezeigt und bei fehlendem Host in die Warteschlange gestellt, bis Cursor per TCP authentifiziert ist. Alte `instructionId` wird **nicht** automatisch reaktiviert — Host sendet bei Bedarf erneut `debug_instruction`.

**Limits:** Kommentar max. **2000** Zeichen, Chat max. **4000**; lokale Chat-Historie max. **120** Zeilen (Host ist führendes Log).

**Harness:** `scripts/rhmi-lab-operator-harness.sh` (Mensch am Phone) · **7T Desk:** [`RHMI-LAB-OPERATOR-7T.md`](RHMI-LAB-OPERATOR-7T.md) + `scripts/rhmi-lab-operator-harness-7t.sh` (Kanal + LAB + UIAutomator). **Feld-Capability:** [`RESEARCH-MISSION.md`](RESEARCH-MISSION.md) + `scripts/rhmi-research-leglos.sh` (eine TCP-Session). Token-Datei optional (`-` wenn Auth aus): `~/idrive-lab/tmp/basic-debug-token.txt`. Optional Token in der App für geteiltes WLAN; kein Token/Passwort in Chat.

**Provenance (E22):** RPC setzt `LOCAL`/`DEBUG_WIRE` mit `source=DEBUG_RPC`. Normaler Basic-ACK bleibt `source=BASIC` bzw. ohne Debug-Marker.

## RPC-Allowlist

| command | Basic-Methode |
|---------|----------------|
| `rhmi_ack_action` | `rhmi_ackActionEvent` (optional `confirmId` für E22) |
| `rhmi_trigger_event` | `rhmi_triggerEvent` |
| `rhmi_set_state` | `rhmi_setState` |
| `rhmi_set_data` | `rhmi_setData` (String) |
| `rhmi_set_data_image` | `rhmi_setData` (JPEG, `imageBase64`) |
| `rhmi_set_property` | `rhmi_setProperty` — `propertyId` **1/2/3/6**; F20-HUD-Wirkung **UNKNOWN** (A-2026-198) |
| `rhmi_shell_apply` | Demo-Playlist (`trackIndex`) oder `title`+`artist` (+ optional `imageBase64`) → ID5-String/Image-Modelle |
| `rhmi_shell_publish` | aktuellen Shell-Snapshot erneut an die HU senden |
| `rhmi_set_phone_menu` | `modelId` + pipe-getrennte `labels` → Listenzeilen (Shell + Wire) |
| `rhmi_reregister_handlers` | `rhmi_addHmiEventHandler` + `rhmi_addActionEventHandler` |
| `rhmi_diagnose` | Session-Metadaten (kein Wire) |
| `raw_etch_send` | Base64-Etch-Frame (`session.send`); Modus **RPC** oder **RAW_ETCH** |
| `lab_profile_list` | Menü-Profile (id, title, selected) |
| `lab_profile_select` | `profileId` → Prefs + optional SAS-Asset |
| `lab_profile_sync` | SFTP `idrive-lab/dist/basic-rhmi/` (gleiche SSH-Daten wie Einstellungen) |
| `lab_menu_register` | `profileId` optional; wartet auf **RHMI READY**; Sim: E22-Ticket auto |
| `lab_rhmi_diagnose` | Menü/RHMI-State ohne aktiven `RhmiDebugPort` |
| `lab_logs_snapshot` | Menü-Log-Tail, letzte Field-Runs, `Id5LabImageJournal` |
| `fullscreen_send` | `profile=standard_512_288` oder `imageBase64`; `modelId` default **456** |

### Args und `debug_result.data` (Detail)

**RHMI (aktive Menü-Session nötig, sonst `rhmi_session_inactive`):**

| command | Pflicht-args | Optional |
|---------|--------------|----------|
| `rhmi_ack_action` | `handle`, `actionId` | `success`, `confirmId` |
| `rhmi_trigger_event` | `handle`, `eventId`, `stateId` oder `targetStateId` | — |
| `rhmi_set_state` | `handle`, `stateId` | — |
| `rhmi_set_data` | `handle`, `modelId`, `text` | — |
| `rhmi_set_data_image` | `handle`, `modelId`, `imageBase64` | — |
| `rhmi_set_property` | `handle`, `modelId` oder `componentId`, `propertyId`, `value` | Property 1/2/3/6; Wire ≠ HU semantics |
| `rhmi_shell_apply` | — | `trackIndex`, `title`, `artist`, `imageBase64` |
| `rhmi_shell_publish` | — | — |
| `rhmi_set_phone_menu` | `handle`, `modelId`, `labels` (pipe-separated) | Shell + wire list rows on `raListModel` |
| `rhmi_reregister_handlers` | `handle`, `eventIdent`/`ident` | `actionId` |
| `rhmi_diagnose` | — | — → `data`: `rhmiHandle`, `rhmiReady`, Model-IDs, … |
| `raw_etch_send` | `frameBase64` | — |

**Lab (App-Host, kein `RhmiDebugPort` nötig):**

| command | args | `data` (Auszug) |
|---------|------|----------------|
| `lab_profile_sync` | — | `profilesSynced` |
| `lab_profile_list` | — | `selectedProfileId`, `profile_N_id`, `profile_N_title` |
| `lab_profile_select` | `profileId` | `selectedProfileId` |
| `lab_menu_register` | `profileId?`, `confirmFieldRun=true?` | `registeredProfileId`, `menuPhase`, `rhmiPhase`, `rhmiHandle` |
| `lab_rhmi_diagnose` | — | `menuPhase`, `rhmiPhase`, `rhmiHandle`, `menuProfileId` |
| `lab_logs_snapshot` | `maxImageJournal` | `menuLogTail`, `fieldRunsJson`, `imageJournalJson`, `rhmiPhase` |
| `fullscreen_send` | `profile` *oder* `imageBase64` | `jpegBytes`, `sendDurationMs`, `wireRequestId` |

**Profile-Werte für `fullscreen_send`:** `standard_512_288`, `display_800_480`, `small_256_144`, `minimal_128_72` (auch Kurzform `512x288`).

**Lab-Fehler:** `lab_host_unavailable`, `sftp_password_missing`, `unknown_profile`, `field_run_ticket_missing`.

## Sicherheit

Lab-Annahme: kein Datenschutz-Risiko auf dem Kanal (keine SAS-Passwörter, keine VIN). Störungen: App-Neustart, Kanal schließen, Menü neu registrieren. Siehe [CURSOR-REMOTE-RHMI-LAB.md](CURSOR-REMOTE-RHMI-LAB.md).

- Nur Debug-APK
- Token-Pflicht, **ein** aktiver Client
- VPN: Bind `0.0.0.0:18765` (Heimnetz); SSH: nur Loopback + Reverse-Forward
- Keine SAS-/SSH-Secrets über den Kanal

## Start

1. **Einstellungen** → Bereich **RHMI Debug**
2. Modus **Trace** oder **RPC** wählen, Transport **SSH** (7T-Desk ohne VPN) oder **VPN** (Feldtelefon im Heimnetz)
3. **Debug-Kanal öffnen** — bei **SSH** gespeichertes Lab-Passwort in den SSH-Einstellungen nötig (Host **192.168.178.187**); das Telefon setzt **Reverse-Forward** auf dem Research-Host (`127.0.0.1:18765`)
4. Auf Debian: `RHMI_DEBUG_PORT=18765 scripts/rhmi-debug-cmd.sh 127.0.0.1 "$TOKEN" rhmi_diagnose` (SSH) oder `scripts/rhmi-debug-cmd.sh <phone-ip> <token> …` (VPN/LAN)

**Feld-Batterie (Toolbar IMAGEID + Playlist 458 + Shell):** `scripts/rhmi-debug-field-battery.sh <phone-ip> <token>` — nutzt `raw_etch_send`; Modus **RPC** oder **RAW_ETCH** (0.3.1+). Frames aus `:protocol:test` (`RhmiImageIdWireTest`).

**Port-Konflikt 7T:** **`lab.mobile.agent`** nutzt ebenfalls **`127.0.0.1:18765`** (HTTP). Vor dem Debug-Kanal `adb shell am force-stop lab.mobile.agent` oder Agent deinstallieren/beenden — sonst startet Basic den Kanal nicht.

Token-Volltext: nur in der App (Einstellungen); UI zeigt Präfix.

## Feldtest (nach #34 / #35–#37)

**#38a/#38b:** #34 auf 0.2.12 bzw. 0.2.15 reproduzieren, Debug **aus**, normaler Publisher.

**#39:** eine Toolbar-Taste, erwartete `actionId` aus der [Landkarte](ID5-DESCRIPTION-MAP.md)
(Select 238–243, Druck 198–213). Danach **ein** RPC `rhmi_ack_action` mit `confirmId=1`.
Provenance `DEBUG_RPC` im Export prüfen. `actionId=336` ist die AAIdrive-App-Switcher-ID,
nicht der Default der sichtbaren Audio-Toolbar.

Details: [E22-ACTION-RESEARCH.md](E22-ACTION-RESEARCH.md). Toolbar-Semantik und AAIdrive-ACK-Referenz:
[lab-results-20261225-f20-e22-toolbar-aaidrive-basic-desk-correlation.md](../lab-results/lab-results-20261225-f20-e22-toolbar-aaidrive-basic-desk-correlation.md).

## Cursor / kurze Autosessions

Wenn der Kanal offen ist, sollen Agents **proaktiv** RPCs fahren und Antworten loggen
(Lab ohne sensible Kanal-Daten; Störungen durch Neustart/Kanal zu beheben).
Playbook: [CURSOR-REMOTE-RHMI-LAB.md](CURSOR-REMOTE-RHMI-LAB.md) · Executor (0.3.3): [RHMI-LAB-EXECUTOR.md](RHMI-LAB-EXECUTOR.md) · Batch:
[`rhmi-debug-remote-lab.sh`](../../scripts/rhmi-debug-remote-lab.sh).

## Grenzen

- Kein generisches Etch-RPC (nur Raw-Modus für undokumentierte Bytes)
- ACK-Latenz: HU darf nicht auf Cursor warten (RPC optional; kein Auto-ACK in 0.2.12)
- `confirmId` nur über Debug-/expliziten Wire-Pfad; Produkt-ACK in `AmMenuClient` unverändert

## ID5-Inhalt (Cover + Metadaten)

Profile **`id5-spotify-basic-rhmi`** und **`id5-basic-lab`** (0.2.15+): `shellBindings` aktiv — explizite Model-IDs in `multimedia-shell-bindings.json` (447/445/**446**/456/455, Playlist **458**) bzw. Fallback `audioHmiState` in der ID5-DESCRIPTION (`trackTextModel`, `coverImageModel`, …); ab 0.2.14 war leeres `models` + Namensmuster auf `StringModel` der Grund für Feld-`shell_bindings_empty` ([#35](../lab-results/lab-results-20261225-f20-basic-0214-run35-e22-field.md)). **Lab-Profil:** dieselben Ops über Menü-UI (`Id5LabConsole`) statt nur Host-RPC — [0.2.16 Desk](../lab-results/lab-results-20261225-f20-id5-basic-lab-profile-0216.md).

1. Menü **READY**, Kanal **RPC+TRACE**, HU-Ansicht geöffnet.
2. `rhmi_diagnose` → `titleModelId`, `artistModelId`, `albumArtBigModelId` in `data`.
3. `rhmi_shell_apply trackIndex=1` oder `title=… artist=…` → HU zeigt Titel/Künstler/Cover (JPEG aus Demo-Playlist oder Base64).
4. Einzelnes Modell: `rhmi_set_data` / `rhmi_set_data_image` mit `handle` aus Diagnose.

**Listen/Einträge** (`raListModel` **458**): 25.12. DEBUG-Wire OK; Zeilentext auf dem HU-Foto in Zeile 1–2 sichtbar. Produkt-RPC und Spaltenencoding nach E22. Toolbar-Icons 465–475 nur **IMAGEID**.

## Host-Helfer

| Skript | Zweck |
|--------|--------|
| [`rhmi-debug-client.sh`](../../scripts/rhmi-debug-client.sh) | Live-Trace (stdin offen lassen) |
| [`rhmi-debug-cmd.sh`](../../scripts/rhmi-debug-cmd.sh) | Ein RPC von Debian/Cursor (`rhmi_shell_apply`, …) |
| [`rhmi-debug-shell-demo.sh`](../../scripts/rhmi-debug-shell-demo.sh) | Diagnose + Demo-Track 1 pushen |
| [`rhmi-debug-remote-lab.sh`](../../scripts/rhmi-debug-remote-lab.sh) | Cursor-Batch → `inbox/basic-debug-probes/` |
| [`lab-basic-rhmi-debug-channel.sh`](../../scripts/lab-basic-rhmi-debug-channel.sh) | Kanal per UI + Auth-Smoke |

Token: **Einstellungen → RHMI Debug → Token kopieren** (0.2.14).

**7T + Sim (automatisierter Smoke):** Zuerst [`scripts/lab-basic-idrivesim-rhmi-menu.sh`](../../scripts/lab-basic-idrivesim-rhmi-menu.sh) (Default-Profil **E22** / `id5-spotify-basic-rhmi`; Sim-Minimal: `BASIC_RHMI_PROFILE=basic-minimal`), optional danach [`scripts/lab-basic-rhmi-debug-channel.sh`](../../scripts/lab-basic-rhmi-debug-channel.sh) — Standard **RPC+SSH**, Token aus logcat; Host **`127.0.0.1:18765`** via SSH-Forward (optional `ADB_REVERSE_PORT=28765` nur für USB-Loopback ohne WLAN). Ergebnisbericht: [lab-results-20261224-basic-7t-0214-sim-ssh-debug.md](../lab-results/lab-results-20261224-basic-7t-0214-sim-ssh-debug.md).