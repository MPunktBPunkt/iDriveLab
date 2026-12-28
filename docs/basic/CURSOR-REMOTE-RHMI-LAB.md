# Cursor — Remote RHMI-Lab (offener Debugkanal)

**Ziel:** Kurze Autosessions. Sobald der Kanal offen ist (7T am Desk, Sim, oder Feldtelefon per SSH-Forward), **alles testen, was Wire und Allowlist hergeben** — Antworten sofort holen, auswerten, iterieren. Der Mensch im Auto bestätigt nur noch **Sicht** (HU-Foto), wenn nötig.

**Sicherheitsannahme (bewusst):** Lab-Basic auf dem Prüfstand, kein Produktiv-VIN-Pfad über den Kanal, keine SAS-/SSH-Passwörter im Protokoll. **Wir können praktisch nichts „kaputt“ machen**, das nicht durch App-Neustart / Kanal schließen / erneutes Anmelden behoben ist. **Keine sensiblen Daten** im Debug-RPC-Pfad — nur RHMI-Handle, Model-IDs, JPEG-Testbilder, Demo-Shell-Texte.

Normative Kanal-Details: [DEVELOPER-RHMI-DEBUG-CHANNEL.md](DEVELOPER-RHMI-DEBUG-CHANNEL.md).

**Lab-APK (ab 0.3.11 für stabile Cursor/LAB-Wire):** `~/idrive-lab/dist/iDriveBasic-debug.apk` nach
`./gradlew :app-basic:publishBasicDist` (Forschungshost, `JAVA_HOME` + `ANDROID_HOME`).
Auf dem Phone: **Einstellungen → Update holen** oder iDriveLab **iDrive Basic holen** (`versionCode` ≥ 87).
Release-Notiz mit RPC-Tabelle und Fehlercodes:
[lab-results-20261226-basic-031-release.md](../lab-results/lab-results-20261226-basic-031-release.md).

## Wann Cursor aktiv werden soll

| Situation | Aktion |
|-----------|--------|
| User schreibt „Kanal ist an“ / kurze Autopause | Sofort Probe-Suite + sinnvolle Einzel-RPCs; Ergebnis in Inbox ablegen |
| RHMI **READY** vermutet, aber unklar | `rhmi_diagnose` → Handle + Model-IDs parsen |
| M1 Vollbild / Cover | `rhmi_set_data_image` **456** (512×288-JPEG vom Host) — gleicher Wire-Kern wie Tab **Vollbild** |
| Toolbar / E22 offen | `rhmi_ack_action`, `rhmi_trigger_event` laut Landkarte — ein Parameter pro Schuss |
| Profil wechseln / von Host nachladen | `lab_profile_sync` → `lab_profile_select` → `lab_menu_register` |
| Logs sofort | `lab_logs_snapshot` (Menü-Log, Field-Runs, Image-Journal) parallel zu Wire-Tests |
| „Ins Blaue“ | **Allowlist**; `raw_etch_send` auch im Modus **RPC** (Cursor wählt bei IMAGEID/Playlist-Frames) |

**Nicht warten** auf „darf ich?“ — solange Kanal + Token (+ ggf. ADB für Token) da sind, **ausführen und loggen**.

## Ablauf pro Kurzsession (Mensch)

1. App: Menü **READY** (einmalig, wie T1).
2. **Einstellungen → RHMI Debug → RPC + SSH → Debug-Kanal öffnen** (oder Desk: `scripts/lab-basic-rhmi-debug-channel.sh`).
3. Optional eine Zeile an Cursor: „Kanal an, F20“ / „Sim“ / „nur Desk“.
4. **Cursor** übernimmt RPC + Auswertung; Mensch macht nur HU-Blick oder Foto, wenn Wire `ok` und Sicht unklar.

## Ablauf pro Session (Cursor / Agent)

### Modus C — Research Mission (Feld: «Leg los», eine Session)

Für **Capability Discovery mit Human Checkpoints** bevorzugt: [RESEARCH-MISSION.md](RESEARCH-MISSION.md) — `scripts/rhmi-research-leglos.sh` / `rhmi-research-run.sh`. **Eine** TCP-Session für RPC, Trace, `debug_instruction` und Chat-Drain. Nicht parallel zu Modus A oder alter Chat-Bridge.

### Modus A — Direkt-RPC (kurze Einzelschüsze)

Für **ad-hoc Wire-Probes** ohne LAB-Operator: kurze Verbindungen (`rhmi-debug-cmd.sh`, `rhmi-probe`, `rhmi-experiment-run`). **Nicht** parallel zu Modus C oder `rhmi-lab-chat-bridge.sh`.

| Umgebung | Beispiel |
|----------|----------|
| OnePlus 12 (VPN, ohne Token) | `export RHMI_DEBUG_HOST=192.168.178.205 RHMI_DEBUG_TOKEN=- RHMI_DEBUG_PORT=18765` |
| 7T / Desk (Forward) | `127.0.0.1:18765`, Token aus Einstellungen oder `-` wenn Lab-Token aus |

Vor der ersten Probe: Bridge beenden (`pkill -f 'tools/rhmi_lab/chat_bridge'`), sonst `duplicate_client` oder blockierte RPCs.

### Modus B — LAB-Chat-Bridge (optional, Koordination)

Nur wenn der Mensch im **LAB-Tab** mit Cursor chatten soll. Eine **dauerhafte** TCP-Session; `debug_chat_message` transportiert Text, **führt keine Allowlist-RPCs aus**. Siehe unten — **nie** parallel zu Modus A.

1. **Erreichbarkeit:** `127.0.0.1:18765` (SSH-Forward) oder Telefon-IP (VPN/LAN); `lab.mobile.agent` beendet (Port-Konflikt).
2. **Token:** aus Logcat (`lab-basic-rhmi-debug-channel.sh`), User aus Einstellungen, oder `-` (Lab ohne Token).
3. **Experimente (0.3.3+):** [RHMI-LAB-EXECUTOR.md](RHMI-LAB-EXECUTOR.md) — `scripts/rhmi-probe` / `scripts/rhmi-experiment-run` mit Assertions und Evidenzpaket (**Modus A**).
4. **Batch:** `scripts/rhmi-debug-remote-lab.sh` (Diagnose + dokumentierte Probes + optional M1-JPEG).
5. **Einzelkommandos:** `scripts/rhmi-debug-cmd.sh` nur wenn kein fertiger Experiment-Step existiert.
6. **Artefakt:** `experiment-<id>/` oder `session-*.jsonl` unter `~/idrive-lab/inbox/basic-debug-probes/`.
7. **HU-Sicht:** nie aus `ok:true` ableiten — `PHOTO_REQUIRED` + Klassifikation `UNKNOWN`.
8. **Human-in-the-loop:** Für HU-Bedienung oder Sichtfragen `debug_instruction` auf dem offenen Kanal senden; Antworten als `debug_user_response` lesen. Spontanes: `debug_chat_message` (führt **keine** RPC aus). Telefon-UI: Drawer-Tab **LAB** (vorletzter Tab). Harness: `scripts/rhmi-lab-operator-harness.sh`; **7T:** [RHMI-LAB-OPERATOR-7T.md](RHMI-LAB-OPERATOR-7T.md) / `rhmi-lab-operator-harness-7t.sh`; Python: `tools/rhmi_lab/operator.py`.

### Modus B — LAB-Tab-Konversation mit Cursor (optional)

Ablauf mit Mensch:

1. Konversation in **Cursor** starten (Ziel, Kontext).
2. Am Phone: Debug-Kanal öffnen, Tab **LAB**; kurz in Cursor: **„Kanal ist an“** (Gerät nennen, z. B. OnePlus 12 ohne Token).
3. Im **LAB** weiter schreiben; Antworten erscheinen als **cursor** solange eine Host-Session offen ist.

Technik: Eine TCP-Session muss **dauerhaft** offen bleiben (`cursorConnected` in der App). Dafür:

| Skript | Rolle |
|--------|--------|
| `scripts/rhmi-lab-chat-bridge.sh` | Verbindung halten; LAB → `~/idrive-lab/tmp/lab-chat-bridge/events.jsonl` |
| `scripts/rhmi-lab-chat-reply.sh '…'` | Antwort in die Queue (vom Agent/Cursor), Bridge sendet als `author: cursor` |

**OnePlus 12 (VPN, Lab ohne Token):** `RHMI_DEBUG_HOST=192.168.178.205 RHMI_DEBUG_TOKEN=- ./scripts/rhmi-lab-chat-bridge.sh` — nicht über ADB am 7T.

**Ein Client pro Kanal:** Parallel `rhmi-debug-cmd.sh` / Executor / zweite Bridge schlägt mit `duplicate_client` fehl. Feld-Missionen: Modus C; schnelle Desk-RPCs: Modus A nach Beenden der Mission-Session.

**0.3.11+ (APK ≥ 87):** kein Socket-Read-Timeout bei Idle; Disconnect eines alten Clients löscht einen neuen Host nicht; Chat nutzt authentifizierte Wire (`isWireReady`); Bridge sendet optional `debug_ping` alle 45 s.

## Experiment-Playbook (Pflicht)

| Regel | Inhalt |
|-------|--------|
| 1 — Erst Diagnose | Vor dem ersten Schreibzugriff: `lab_rhmi_diagnose` + `rhmi_diagnose` |
| 2 — Assertion statt Augenmaß | Kein „schau mal State 23“ — `assert` / Executor-`preconditions` |
| 3 — Ein Versuch = eine ID | z. B. `EXP-20261227-STATE23-IMAGEID-616-154` |
| 4 — Minimaler Test | Eine Hypothese, eine geänderte Variable pro Schuss |
| 5 — Klassifikation | Nach jedem Lauf: `FACT` / `MEASURED` / `INFERENCE` / `UNKNOWN` / `REJECTED` im Manifest |
| 6 — Kein HU aus Wire-OK | `debug_result.ok` belegt Transport/RPC, nicht sichtbare Darstellung |

## Aggressive, aber sinnvolle Probes

| Priorität | command | Warum |
|-----------|---------|--------|
| P0 | `rhmi_diagnose` | Handle, Phase, Shell-Model-IDs |
| P0 | `lab_logs_snapshot` | Wire + Menü-Log + Journal in einer Antwort |
| P1 | `fullscreen_send` `profile=standard_512_288` | Wie Vollbild-Tab inkl. `Id5LabImageJournal` |
| P1 | `rhmi_set_data_image` `modelId=456` | Low-level M1 (Provenance `DEBUG_RPC`) |
| P1 | `lab_profile_sync` + `lab_menu_register` `profileId=id5-basic-lab` | Neues RHMI-Bundle testen ohne UI |
| P1 | `rhmi_shell_apply` `trackIndex=1` | Bekannter ID5-Shell-Pfad |
| P2 | `rhmi_set_data` auf Titelmodell | harmloser String |
| P2 | `rhmi_set_state` | nur wenn State-ID aus Profil/Doku |
| P3 | `rhmi_ack_action` | nur mit dokumentierter `actionId` |
| — | `raw_etch_send` | Modus **RPC** oder **RAW_ETCH**; nur wenn kein Allowlist-RPC reicht (IMAGEID-Battery) |

**Parallel:** Nach jedem Schuss `lab_logs_snapshot` oder Trace-Zeilen lesen — nicht erst am Ende sammeln.

**Nicht** auf dem Kanal: SAS-Secrets; DESCRIPTION-Upload weiterhin nur über Profil-SFTP + Register, nicht als Roh-XML-RPC.

## Auswertung (Wire-first)

| Ergebnis | Deutung |
|----------|---------|
| `rhmi_not_ready` / `rhmi_session_inactive` | T1/Menü — kein weiterer Bild-RPC |
| `debug_result.ok=false` | Payload/Handle/Phase — nächster Schuss nur eine Variable ändern |
| `ok=true`, HU unverändert | Darstellung/Modell — M1-Matrix (Journal/Export) |
| `ok=true`, HU ändert sich | Feld-Hypothese **bestätigt** — Foto optional |

## Skripte

| Skript | Rolle |
|--------|--------|
| [`rhmi-probe`](../../scripts/rhmi-probe) | Builtin-Probe (z. B. `state23-imageid 616 154`) |
| [`rhmi-experiment-run`](../../scripts/rhmi-experiment-run) | JSON/YAML-Experiment + Evidenzbundle |
| [`rhmi-debug-remote-lab.sh`](../../scripts/rhmi-debug-remote-lab.sh) | Standard-Batch + JSONL-Log |
| [`rhmi-debug-cmd.sh`](../../scripts/rhmi-debug-cmd.sh) | Ein RPC (**Modus A**) |
| [`rhmi-lab-chat-bridge.sh`](../../scripts/rhmi-lab-chat-bridge.sh) | LAB ↔ Host Events (**Modus B**) |
| [`rhmi-lab-chat-reply.sh`](../../scripts/rhmi-lab-chat-reply.sh) | Cursor-Antwort in die Bridge-Queue |
| [`lab-basic-rhmi-debug-channel.sh`](../../scripts/lab-basic-rhmi-debug-channel.sh) | Kanal per UI + Auth-Smoke |
| [`rhmi-debug-shell-demo.sh`](../../scripts/rhmi-debug-shell-demo.sh) | Diagnose + Demo-Track |

## Agent-Regel (Kurzform)

> **Offener Debugkanal = Cursor führt aus.** Allowlist und Scripts nutzen, Ergebnisse persistieren, schnell iterieren. Keine Scheu wegen „Kaputtmachen“ oder Datenschutz im Lab-RPC — maximal Session/Handle zurücksetzen. Autoszeit nur für RHMI READY halten und HU-Sicht.