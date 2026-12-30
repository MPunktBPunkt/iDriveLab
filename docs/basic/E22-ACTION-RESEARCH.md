# E22 — Action-Semantik und ACK (nach #34)

**Stand:** 29.12.2026 · Referenzlauf [#34](../lab-results/lab-results-20261224-f20-basic-0212-run34-ready.md) bleibt **eingefroren**. Feldpriorität P0: [RHMI-FIELD-PRIORITIES.md](RHMI-FIELD-PRIORITIES.md).
Feld: [#35](../lab-results/lab-results-20261225-f20-basic-0214-run35-e22-field.md),
[Tagesauswertung #35–#37](../lab-results/lab-results-20261225-f20-basic-0215-dec25-tagesauswertung.md).
Desk-Zuordnung der Toolbar: [ID5-DESCRIPTION-MAP.md](ID5-DESCRIPTION-MAP.md).

Authorization → RHMI READY → ID5-View (**E21d/e, E23 = FIELD**; **E24 n=1**) sind abgeschlossen.
Offen: **E22** (`rhmi_ackActionEvent`, **`confirmId`**, Einzeldruck → erwartete `actionId`) und
danach reproduzierbare dynamische Inhalte.

**Leitfrage:** Die akzeptierte ID5-Instanz läuft unter `lab.idrive.basic`. Wie funktionieren
Interaktions- und Datenmodell auf dieser Shell?

Überblick: [ROADMAP.md](ROADMAP.md) (Abschnitt **RHMI Forschungsphase 2**).

**0.3.15:** Beobachtungsmaschine [RHMI-OBSERVED-STATE-MACHINE.md](RHMI-OBSERVED-STATE-MACHINE.md) (E22 State Inspector, ACK-/VISIBLE-Journal, generisches `rhmi_set_property`).

**A-2026-198 (labdbg, ≠ Basic):** `actionId` **329** in Capture **161554** — Wire-`rhmi_ackActionEvent` journalisiert (`success` gemischt); **kein** `targetModel`/`targetState` im Log → **ACK_SENT** ohne HU-Semantik. P0-Feldtest auf Basic: **E22-ACK-TARGET** ([RHMI-OBSERVED-STATE-MACHINE.md](RHMI-OBSERVED-STATE-MACHINE.md)).

## Menü-Tab (Debug-APK)

| Modus | Profile im Dropdown |
|--------|---------------------|
| **Normal am Telefon** | **`am-only`**, **`id5-spotify-basic-rhmi`** (E22), **`id5-basic-lab`**, **`id5-pidrive-basic-rhmi`** (+ SFTP) |
| **F20-Feldtest** | **`id5-spotify-basic-rhmi`**, **`id5-basic-lab`**, **`id5-pidrive-basic-rhmi`** |
| **iDriveSim** | volle Lab-Matrix (`basic-minimal`, `basic-vehicle`, Smartthings-Referenz, AM-Varianten, …) |

`basic-minimal` / `basic-vehicle` nur noch Simulator/CI — [DEVELOPER-MENU-RHMI](DEVELOPER-MENU-RHMI.md).

**Entfernt aus dem Menü** (Historie bleibt in Git/Exports): `id5-spotify-music-am` (#33), Smartthings-**multimedia-reference** am Fahrzeug, E21-Matrix-Profile auf dem Telefon.

## Feld vs Debug (Provenance)

| Ebene | `launch` | Debug-RPC | Zweck |
|-------|----------|-----------|--------|
| **Feldbeweis** (E21/E23/E24, E22 FIELD) | `NORMAL` | aus | HU-Verhalten ohne Host-Eingriff; JSON-Export Assistent |
| **Forschungslauf** | `DEBUG` oder NORMAL + Kanal | TRACE / RPC erlaubt | Live-Korrelation, gezieltes ACK, `setData`/`setState` |

**Regel:** E22-FIELD nicht mit Debug-ACK in einem Export vermischen. RPC-Acks tragen `source=DEBUG_RPC` — sie belegen Wire-Semantik, nicht automatisch Produkt-`AmMenuClient`-ACK.

## Was #35–#37 geschlossen haben

| Lauf | Build | Ergebnis |
|------|-------|----------|
| **#35** | 0.2.14 | Passiv-Trace **FIELD**: 85× `rhmi_onActionEvent`, Superset von #34 (+ 201, 204, 213, 243). `VIEW_OPENED=true`, **`SPINNER=true`**, **`CONTROLS_WORK=false`**. Shell-RPC `shell_bindings_empty`. |
| **#36** | 0.2.15 | Shell-`setData` auf **447/445/456/455** **FIELD** (Wire). |
| **#37** | 0.2.15 | 70× `onActionEvent`; DEBUG-Inhalt sichtbar (hello world, Cover, Lab Static Shell). Toolbar-Restore per **IMAGEID**. Playlist **458** Wire OK. Operator weiter `CONTROLS_WORK=false`. |

HU-Fotos 14:38–14:53: [Tagesauswertung §9](../lab-results/lab-results-20261225-f20-basic-0215-dec25-tagesauswertung.md#9-hu-fotos).

**Produkt-ACK (Code, 0.2.15):** `AmMenuClient.ackAction` bestätigt im Referenzmodus nur die
gebundenen Shell-Aktionen **100 / 272 / 334 / 315 / 298 / 336**. Die Audio-Toolbar der sichtbaren
Shell (Druck **198/201/204/207/210/213**, Select **238–243**) liegt außerhalb dieser Menge.
Produkt-`rhmi_ackActionEvent` sendet **kein** `confirmId`. AAIdrive nutzt `confirmId=1`.

**Desk, kein Einzeldruck-Beweis:** Taste 1 der `audioHmiState`-Toolbar ist Select **238** /
Druck **198**. #34 sah **238** ~170 ms nach dem Öffnen — das kann der automatische Fokus sein.

## Combined-action-Paradigma (BMWConnectedAnalysis, Desk)

**SOURCE-DOCUMENTATION-FACT** ([RHMI-PROTOCOL-REFERENCES.md](RHMI-PROTOCOL-REFERENCES.md), Quelle
[BimmerGestalt/BMWConnectedAnalysis `rhmi-events.md`](https://github.com/BimmerGestalt/BMWConnectedAnalysis/blob/main/docs/rhmi-events.md)):

```text
rhmi_onActionEvent(raActionId)
  → rhmi_setData(hmiAction.targetModel, gewünschte hmiState-ID)
  → rhmi_ackActionEvent(...)
  → HU zeigt Ziel-hmiState
```

**Relevanz für bisherige E22-ACK-Versuche (#35 Debug-ACK auf **239/198**):** Wenn **kein** vorheriges
`setData` auf das jeweilige `targetModel` der `combinedAction` erfolgte, war der Test **methodisch
unvollständig** — nicht zwingend „ACK wirkungslos“.

**SOURCE-CODE-FACT (AAIdrive):** `PlaybackView` befüllt Toolbar-`hmiAction`-`targetModel`s beim Init
(Apps/Browse/Queue/Custom Actions). `MusicApp` ACKt trotzdem immer mit `confirmId=1`.

**Nächster normativer E22-Feldlauf (P0 vor breitem Listen-Test):**

1. Aus DESCRIPTION: `combinedAction` zu Druck/Select (**198/238**, …) → `hmiAction` → `targetModel` + Ziel-State.
2. `rhmi_setData(targetModel, stateId)`.
3. `rhmi_ackActionEvent(..., confirmId=1)`.
4. Optional: `wait_until` `rhmi_onHmiEvent` **VISIBLE** (eventId **11**, param **23**) — **F20 FIELD UNKNOWN**.

## #38 — Toolbar-Sweep 25.12.2026 (FIELD, Einzeldruck)

**Bericht:** [lab-results-20261225-f20-basic-0215-run38-e22-toolbar.md](../lab-results/lab-results-20261225-f20-basic-0215-run38-e22-toolbar.md)

- **0.2.15**, `launch=NORMAL`, sechs Exports einer Session (je ein Toolbar-Icon + Senden).
- Timeline-Delta: Select/Druck **238/198** … **243/213** passend zu [ID5-DESCRIPTION-MAP](ID5-DESCRIPTION-MAP.md).
- Operator: **`CONTROLS_WORK=true`**, `VIEW_OPENED=true`, **`SPINNER=true`**.
- Kein `rhmi_ackActionEvent` · `ackSent=false`.
- Entspricht fachlich **#38b-Einzeldruck** (0.2.15), nicht dem strikten **#38a**-Build 0.2.12.

## Phase A — E22 schließen (nächste Läufe)

Ziel: minimale Kette **eine Taste → erwartete `actionId` → ein ACK → HU-Reaktion**. Einzeldruck: **erledigt (#38)**. Offen: **#39 ACK**.

### #38a — #34 reproduzieren (Goldpfad)

- Build **0.2.12**, Profil **`id5-spotify-basic-rhmi`**, `launch=NORMAL`, Debug **aus**.
- Normalen Publisher behalten. Kein RPC-Schreiben.
- Messen: READY, View, `CONTROLS_WORK`, ob **238** ohne Tastendruck kommt.

### #38b — derselbe Pfad auf 0.2.15

- Gleicher Ablauf wie #38a auf dem aktuellen Dist-Build.
- Trennt die #34-Bedienung von der 0.2.15-Shell-/Debug-Sitzung.

### #39 — eine Taste, dann ein ACK

- Nach stabilem READY/View: **eine** Toolbar-Taste.
- Zuerst ohne ACK: kommt die Desk-`actionId` (z. B. Select **238** oder Druck **198**)?
- Danach **ein** `rhmi_ackActionEvent` mit **`confirmId=1`** (Debug-RPC, Provenance `DEBUG_RPC`).
- Messen: ACK-TX → HU-Antwort → folgende HMI-/Action-Events → sichtbare Änderung.

**Welche Antworten wir suchen (Wire, nicht „Apps fertig bauen“):**

| Signal | Bedeutung |
|--------|-----------|
| TX `rhmi_ackActionEvent` + `confirmId=1` | Basic/Host sendet dieselbe Semantik wie AAIdrive `MusicApp.kt` |
| RX `_result_rhmi_ackActionEvent` / `resultKind=MISSING` | HU akzeptiert ACK (Void-Accept, vgl. #35-Debug-ACK) |
| Folge-`rhmi_onHmiEvent` / weitere Actions | Optional: HU wartet auf Phone-ACK vs. nur lokales `hmiAction` |
| Operator HU | Sichtbare Änderung oder explizit „keine“ — Ergänzung zum Wire |

**Nicht verwechseln:** App-Laufnummer **39** am 25.12. war ein **Einzeldruck ohne ACK**
([Klärungsbericht](../lab-results/lab-results-20261225-f20-basic-run39-einzeldruck-clarification.md)).
Normatives E22-#39: Kommentar z. B. `E22-#39-ACK` — Laufzähler kann **40+** sein.

**AAIdrive-Referenz:** Toolbar-Bedeutung (Apps, Browse/Suche, Queue, …) und immer-ACK mit `confirmId=1`:
[Desk-Korrelation](../lab-results/lab-results-20261225-f20-e22-toolbar-aaidrive-basic-desk-correlation.md) ·
Auswertung `python3 scripts/compare-basic-aaidrive-toolbar-acks.py`.

**E22 FIELD** ist erfüllt, wenn zwei getrennte Läufe dieselbe Einzeldruck-`actionId` und dieselbe
HU-Reaktion nach ACK zeigen.

### Danach (Phase C, nicht vor E22)

Playlist **458** (10 Spalten, Reihenfolge SOURCE-DOCUMENTATION-FACT in [RHMI-PROTOCOL-REFERENCES.md](RHMI-PROTOCOL-REFERENCES.md)) erst nach E22. Toolbar-Icons nur als **IMAGEID** auf
`imageIdModel` 465–475. JPEG/`IMAGEDATA` auf diesen Modellen leerte die Toolbar (25.12.).

## Phase B — Live-RHMI-Debug (Infrastruktur)

Telefon hält die HU-Session; Research-Host (`192.168.178.187`) beobachtet über SSH/VPN:

- **Lesen:** SESSION, HANDLE, RHMI-Phase, HMI/Action-Events, TX/RX, Ressourcen, Focus.
- **Schreiben (Allowlist):** `rhmi_ack_action`, `rhmi_trigger_event`, `rhmi_set_data` / `rhmi_set_data_image`, `rhmi_set_state`, `rhmi_shell_apply` / `rhmi_shell_publish`.
- **Nicht** Standard: `raw_etch_send` (nur explizite Gefahrenstufe). IMAGEID-Restore am 25.12. lief über diesen Pfad und bleibt DEBUG.

Desk-Ziel: ein grüner Kettenlauf **`rhmi/ready` → SSH-Kanal → `rhmi_diagnose` ok → optional `rhmi_shell_apply`** ([lab-results-20261224-basic-7t-0214-sim-ssh-debug.md](../lab-results/lab-results-20261224-basic-7t-0214-sim-ssh-debug.md)).

## Bewusst zurückstellen

Kein paralleles Sweep auf: neue Zertifikate, weitere APP-Leafs, Identitäts-Matrix, DESCRIPTION-Änderungen, `setResource`-Experimente, mehrere Variablen in einem Feldlauf. Upload/READY/View ist **FIELD** (#27, #33, #34).

## Provenance

- Feldbefund: JSON-Export über Assistent.
- Live-Korrelation: [DEVELOPER-RHMI-DEBUG-CHANNEL.md](DEVELOPER-RHMI-DEBUG-CHANNEL.md) · `scripts/rhmi-debug-client.sh` · `scripts/rhmi-debug-cmd.sh`
