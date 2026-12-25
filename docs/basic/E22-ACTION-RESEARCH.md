# E22 — Action-Semantik und ACK (nach #34)

**Stand:** 0.2.15 · Referenzlauf [#34](../lab-results/lab-results-20261224-f20-basic-0212-run34-ready.md) bleibt **eingefroren**. Feld #35: [Auswertung](../lab-results/lab-results-20261225-f20-basic-0214-run35-e22-field.md).

Authorization → RHMI READY → ID5-View (**E21d/e, E23, E24 = FIELD**) sind abgeschlossen. Offen: **E22** (`rhmi_ackActionEvent`, **`confirmId`**, Zuordnung `rhmi_onActionEvent` ↔ Bedienung) und danach **dynamische Menüinhalte** (Phase C).

**Neue Leitfrage (nach #34):** Nicht mehr „bekommen wir Basic-ID5-RHMI auf der HU?“, sondern: *Wir haben eine akzeptierte ID5-Instanz unter `lab.idrive.basic` — wie funktionieren Interaktions- und Datenmodell?*

Überblick Forschungsebenen: [ROADMAP.md](ROADMAP.md) (Abschnitt **RHMI Forschungsphase 2**).

## Menü-Tab (Debug-APK)

| Modus | Profile im Dropdown |
|--------|---------------------|
| **Normal / F20 am Telefon** | `am-only`, `basic-minimal`, `basic-vehicle`, **`id5-spotify-basic-rhmi`** (Standard) |
| **F20-Feldtest** | nur **`id5-spotify-basic-rhmi`** |
| **iDriveSim** | volle Lab-Matrix (AM-Experimente, Referenz Smartthings, ID5-Basic) |

**Entfernt aus dem Menü** (Historie bleibt in Git/Exports): `id5-spotify-music-am` (#33), Smartthings-**multimedia-reference** am Fahrzeug, E21-Matrix-Profile auf dem Telefon.

## Feld vs Debug (Provenance)

| Ebene | `launch` | Debug-RPC | Zweck |
|-------|----------|-----------|--------|
| **Feldbeweis** (E21/E23/E24, E22 FIELD) | `NORMAL` | aus | HU-Verhalten ohne Host-Eingriff; JSON-Export Assistent |
| **Forschungslauf** | `DEBUG` oder NORMAL + Kanal | TRACE / RPC erlaubt | Live-Korrelation, gezieltes ACK, `setData`/`setState` |

**Regel:** E22-FIELD (#35 ohne RPC-Schreiben; #37 reproduziert #36 ohne neue Variablen) nicht mit Debug-ACK aus #36 in einem Export vermischen. RPC-Acks tragen `source=DEBUG_RPC` — sie beweisen Wire-Semantik, nicht automatisch Produkt-`AmMenuClient`-ACK.

## Phase A — E22 schließen (Runs #35–#37)

Ziel: minimale Kette **HU → `onActionEvent` → Basic ACK → HU Folgeevent/State** als **E22 FIELD** dokumentieren.

### #35 — E22-A · Passiv-Trace (kein RPC-Schreiben)

- Profil: **`id5-spotify-basic-rhmi`**, bevorzugt `launch=NORMAL` + Assistent-Export; alternativ TRACE ohne RPC.
- **Rhmi-Debug:** TRACE an, **RPC aus** (kein `rhmi_ack_action`, kein `setData`).
- Ablauf: READY → Menü auf HU → View offen → **einen** definierten Eintrag/Control tippen → gesamte `rhmi_onActionEvent`-Kette erfassen.
- Ziel-Matrix (Referenzspur): Zeitstempel · `actionId` · `componentId` · `eventId` · `handle` · Event-Payload · Sequenz · sichtbares UI-Element · HMI-State unmittelbar davor/danach.
- Nicht `336` aus #33 als Default annehmen — #34-Kontext nutzen.

Bekannte IDs aus #34 (Ausgangspunkt): **238** (direkt nach Open), später **198, 207, 210, 239–242**.

**#35 FIELD (25.12.2026, 0.2.14):** **FIELD** für Passiv-Trace — 85× `rhmi_onActionEvent`, Superset von #34 (+ **201, 204, 213, 243**); Operator `VIEW_OPENED=true`, **`SPINNER=true`**, **`CONTROLS_WORK=false`** (Regression zu #34). Kein automatisches `rhmi_ackActionEvent` im Produktpfad (`analysis.interaction.ackSent=false`). Shell-RPC scheiterte mit **`shell_bindings_empty`** (Model-IDs fehlten) → Fix **0.2.15**.

### #36 — E22-B · ein gezieltes ACK

- **Separater Lauf**; **nicht** #34/#35 überschreiben.
- Debug: **RPC + TRACE**, genau **ein** `rhmi_ackActionEvent` mit **`confirmId=1`** für die in #35 gemappte `actionId` (Host: `rhmi-debug-cmd.sh` / [DEVELOPER-RHMI-DEBUG-CHANNEL.md](DEVELOPER-RHMI-DEBUG-CHANNEL.md)).
- Messen: ACK-TX → HU-Antwort (RX) → folgende HMI-/Action-Events → Operator-Assistent (Verhaltensänderung sichtbar?).

### #37 — E22-C · ACK-Reaktion reproduzieren

- **Wieder separater Lauf** (eigene Run-Nummer, eigener Export).
- Gleiches Profil und gleiche Bediensequenz wie #36; **dieselbe** `actionId` und **`confirmId=1`**.
- Ziel: dieselbe RX-/Folgeevent-Signatur wie #36 (Reproduzierbarkeit für E22 FIELD).
- Optional zweiter Versuch nur mit Produkt-ACK-Pfad, wenn in Basic explizit aktiviert und von DEBUG-RPC getrennt dokumentiert — sonst FIELD-Gate = zwei übereinstimmende DEBUG-RPC- oder NORMAL-Läufe nach Runbook.

**E22 FIELD** ist erfüllt, wenn #35 die Referenzmatrix liefert und #36+#37 (oder äquivalent zwei konsistente ACK-Läufe) dieselbe HU-Reaktion zeigen.

### Danach (Phase C, nicht vor E22)

Menüinhalt (leere Einträge, TEXTDB/DESCRIPTION/IMAGEDB ↔ Liste, `rhmi_setData`, States, Focus) — siehe [ROADMAP.md](ROADMAP.md) Phase C und Debug-RPC `rhmi_shell_apply` (Titel/Cover; `raListModel` noch offen).

## Phase B — Live-RHMI-Debug (Infrastruktur)

Telefon hält die HU-Session; Research-Host (z. B. `192.168.178.187`) beobachtet und steuert über SSH/VPN:

- **Lesen:** SESSION, HANDLE, RHMI-Phase, HMI/Action-Events, TX/RX, Ressourcen, Focus.
- **Schreiben (Allowlist):** `rhmi_ack_action`, `rhmi_trigger_event`, `rhmi_set_data` / `rhmi_set_data_image`, `rhmi_set_state`, `rhmi_shell_apply` / `rhmi_shell_publish`.
- **Nicht** Standard: `raw_etch_send` (nur explizite Gefahrenstufe).

Desk-Ziel: ein grüner Kettenlauf **`rhmi/ready` → SSH-Kanal → `rhmi_diagnose` ok → optional `rhmi_shell_apply`** ([lab-results-20261224-basic-7t-0214-sim-ssh-debug.md](../lab-results/lab-results-20261224-basic-7t-0214-sim-ssh-debug.md)).

## Bewusst zurückstellen (nach #34)

Kein paralleles Sweeps auf: neue Zertifikate, weitere APP-Leafs, Identitäts-Matrix, DESCRIPTION-Änderungen, `setResource`-Experimente, mehrere Variablen in einem Feldlauf — Gatekeeper Upload/READY/View ist **FIELD** belegt (#27, #33, #34).

## Provenance

- Feldbefund: JSON-Export über Assistent (wie bisher).
- Live-Korrelation: [DEVELOPER-RHMI-DEBUG-CHANNEL.md](DEVELOPER-RHMI-DEBUG-CHANNEL.md) · `scripts/rhmi-debug-client.sh` · `scripts/rhmi-debug-cmd.sh`