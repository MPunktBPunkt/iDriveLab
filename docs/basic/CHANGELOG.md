# iDrive Basic — Changelog (Debug / Lab-Dist)

Normative Details: [DEVELOPER-BASIC](DEVELOPER-BASIC.md). Nur **feld- und versionsrelevante**
Zeilen; vollständige Git-Historie auf `main`.

## 0.6.2k

`versionCode` 122. **Navi (6c):** verschachteltes Scrollen entfernt (Tab-Crash), Geo-Dialog-Format, Map-Lifecycle/Touch, Simulation 50 km/h für GPS-Test; Robolectric Tab-Smoke + Platzhalter-Tests. Berichte: [lab-results-20270102-basic-062k.md](../lab-results/lab-results-20270102-basic-062k.md), [7T-Desk](../lab-results/lab-results-20270102-basic-062k-7t-desk.md).

## 0.6.2j

`versionCode` 121. **Navi (6b):** `geo:`-Deferral/Dialog, Map-Follow, `PositionSource`/GPS-Test, Entfernung HU-Navigate-Wire. Bericht: [lab-results-20270102-basic-062j.md](../lab-results/lab-results-20270102-basic-062j.md).

## 0.6.2i

`versionCode` 120. Tab **Navi** (Telefon-Routing): Valhalla FOSSGIS, `PositionSource` Auto/Simulation, GPS-Messung, gemerkte Ziele — **kein** HU-`linkAction`. Bericht: [lab-results-20270102-basic-062i.md](../lab-results/lab-results-20270102-basic-062i.md).

## 0.6.2h

`versionCode` 119. Tab **Navi** (Zwischenstand HU-Ziel — durch 0.6.2i ersetzt). Bericht: [lab-results-20270102-basic-062h.md](../lab-results/lab-results-20270102-basic-062h.md).

## 0.6.2g

`versionCode` 118. E22-Listenicons (U1–U3): vollständige 48×48-PNGs, Modell **570** rohe Bytes; Vollbild: eigenes Bild → **456**/**528**, Mirror-`onTrace` + HU-Outcome je Wire-Schritt. Bericht: [lab-results-20270102-basic-062g.md](../lab-results/lab-results-20270102-basic-062g.md).

## 0.6.2f

`versionCode` 117. Tab **Vollbild** (`id5-mirror-lab`): **State-12-Probe** — Event-1-Fokus Gate, Chrome ausblenden (Variante A/B für Liste 70), Layout **71** Stufen 1–5, Raster-JPEG, Journal/Export; `rhmi_setProperty` **9/10/20/21** als Etch-**int**; kein Auto-Cover-456 beim Mirror-Register. Bericht: [lab-results-20270102-basic-062f.md](../lab-results/lab-results-20270102-basic-062f.md).

## 0.6.2e

`versionCode` 116. **E22 Spotify (`id5-spotify-basic-rhmi`):** Tabellen **515/530/554/556/570** erst nach HU **Event 1** Fokus auf State **11/12/16/18** (Properties → Überschrift → Tabelle); AAIdrive-messige Spalten für **530** (4×) und **570** (PNG 48×48); kein Start-Broadcast der Listen; Markieren aktualisiert **447/445/446** nicht ohne Zeilendruck. PiDrive/id5-basic-lab unverändert. Bericht: [lab-results-20270101-basic-062e.md](../lab-results/lab-results-20270101-basic-062e.md).

## 0.6.2a

`versionCode` 112. **Desk (vor F1–F13):** `HuActionXmlParser` liest alle `*Action`-Attribute + `combinedAction` (u. a. **336**, **234**, **298**); `ACTION_UNKNOWN`-Spur; Fokus aus HU-Event **1** + Stapel (`RhmiObservedStateStore`, Event **6** nur Legacy-Journal); PiDrive **210/213** → **184/188** (State **11**); **329** ohne Nav-`setData` auf **331**; `MenuTrace`-Export: `confirmId`, `listIndex`, `requestFrom`/`requestCount`, ACK-`success`; G-Kraft-Label in **g** (÷ 9,80665). **Offen in 0.6.2b:** Listen/`setProperty` (B4), Hu-Teardown/Tunnel (B6), Fahrerprofil-Grafik B7c–d, `f20-rhmi-contract.json`, Rohbytes-Export. Plan: [lab-results-20270102-basic-062-plan.md](../lab-results/lab-results-20270102-basic-062-plan.md).

## 0.6.1

`versionCode` 111. **Debug:** RHMI-RPC **`lab_driver_trips_dump`** + [`scripts/pull-basic-driver-trips.sh`](../../scripts/pull-basic-driver-trips.sh) (ADB `run-as` oder Debug) für Fahrerprofil-`trips.json` ins Repo ([Beispiel-README](../examples/f20-field-20270101-basic-driver-trips/README.md)).

`versionCode` 110. **Teil A (Desk, vor F1–F7):** `HuActionMap` aus installierter `ui_description.xml` (DOM-Parser, Cache je SHA-256); Drücken vs. Markieren in `AmMenuClient`/`RhmiMultimediaShell` (ACK `confirmId=1`, Navigation **336→24**, **300→15**, **257→24**); ACK auch ohne Shell bei bekannter Aktion; Debug-Shell-Overlay entfernt; Publisher behält Snapshot-Deltas über Neustarts (`RhmiMultimediaPublisher.reset` bei neuem Handle); E22-Sichtbarkeit je State (Event 11/6, kein globales `rhmi_on*`-State). Tests: `HuActionMapTest` (T1), `AmMenuClientTest` t2/t3/t7, `RhmiObservedStateStoreTest` t8. **Noch nicht in diesem Build:** typisiertes `setProperty`/Listen-Paging (A5–A6), Export-Schema A10, Hu-Teardown A7/A11, Decoder-T13, Sim `f20-field`, F1–F7. Details: [lab-results-20270101-basic-0.6.1-part-a.md](../lab-results/lab-results-20270101-basic-0.6.1-part-a.md).

## 0.6.0

`versionCode` 109. **RHMI-Protokoll (Teil A, Desk):** `args`-Dekodierung → `listIndex` / `visible` / `requestFrom` / `requestCount` / `focused` / `arg99` ([`ResearchStreamDecoder`](../../protocol/src/main/kotlin/lab/idrive/protocol/stream/ResearchStreamDecoder.kt)); Event **11** nutzt `componentId` als `hmiState`; Navigation `combinedAction` als **`rhmi_setData` Int**; **`HuActionMap`** (Drücken vs. Markieren, Browse **554** Aktionen / **556** Inhalte); `RHMIDataTable` mit `virtualTable`/`fromRow`/`total*`; ACK nicht mehr an `AmAppSpec.BASIC` gekoppelt; Shell-Bindings ohne falsch gemappte Listen-Aktionen **272/315/334**. **F20-Feld:** List UX, PiDrive-Tab, HuAppHost, CDS-Ausbau, Vollbild-Leiter, UI I2 — **ausstehend** (siehe Cursor-Prompt 0.6.0).

## 0.5.8

`versionCode` 108. Gradle-/Dist-Version angeglichen (zuvor fälschlich unter 0.5.7). **Vollbild FS-2/FS-2b/FS-3:** `Id5RaImageSlot` (nur `raImageModel`), automatische `setProperty` vor IMAGEDATA, `triggerEvent(6→state)` für 441/453/528/615, Event-11-Fokus-Gate + „ungesichert senden“; Korrektur **443**=`imageIdModel` in [ID5-MIRROR-LAB-PROFILE-CONCEPT](ID5-MIRROR-LAB-PROFILE-CONCEPT.md). **F20-MEASURED:** ausstehend (`lab-results-20270101-f20-vollbild-fs3-model-*.md`).

`versionCode` 107. **SOURCE-CODE-FACT:** PiDrive Toolbar **240/241** ↔ Screens **Aktionen** / **Aktuelle Wiedergabe** korrigiert; Suche nur noch über **`searchActionId`** (298), `searchEventIds` geleert. **PiDrive:** dynamische Screen-Titel, IMAGEDB-Toolbar-Icons (1006/1007/1009), NOT_IMPLEMENTED-Aktionen aus Wire-Liste, Diagnose zeigt letzten **LISTINDEX**. **Fahrerprofil:** CDS-Dashboard auf State-24-Modellen **451/452/462/463/455/456** plus G-Kraft-JPEG (`TelemetryGForceChart`) und Debug-Zeilen **636/637/638** — **F20-MEASURED** erst nach [FIELD-VERIFY-RHMI-DYNAMIC](FIELD-VERIFY-RHMI-DYNAMIC-20270101.md). **INFERENCE:** Tank-%-Balken nutzt **52 l** Kapazitätskonstante.

## 0.5.6

`versionCode` 106. **E22:** Browse **Durchsuchen** mit AAIdrive-ähnlichen Demo-Zeilen auf **554** plus Aktionen **556** (Suche/Filter); Zeilenwahl aktualisiert Shell-Metadaten **447/445/446**. **PiDrive:** Toolbar **Quellen** öffnet Popup (State **13**, Liste **532**) mit FM/DAB/Webradio/MP3/Airband/Scanner; Wahl setzt Quelle + Metadaten. **Wire:** `LIST_SELECT` **280→532**, **316→556**; Scroll nutzt `listIndex` vom HU. Desk: [aaidrive-vs-basic-id5-browse-20261231.md](../lab-results/aaidrive-vs-basic-id5-browse-20261231.md).

## 0.5.5

`versionCode` 105. **Vollbild:** SAS-Wechsel auf Spotify vor `id5-mirror-lab` löst wie beim Menü-Tab einen **Tunnel-Reconnect** aus (ohne Re-Auth bleibt ID5-`setResource` an Smartthings-SAS hängen). **Diagnose:** Feld `mirrorHu` für die Mirror-Session.

## 0.5.4

`versionCode` 104. **Menü Fahrerprofil:** Debug-Dist nutzt wie PiDrive **Spotify-SAS** + **ID5-Referenz** (`id5-fahrerprofil-basic-rhmi`); CDS-Live auf State-24-Shell **447/445/446** (`cdsLiveOnId5Shell`), Preload bei **RHMI READY**. Release weiter minimal DESCRIPTION. Doku: [FAHRERPROFIL.md](FAHRERPROFIL.md).

## 0.5.3

`versionCode` 103. **PiDrive:** Demo-Start **MP3** mit eingebautem Cover (nicht FM Sender 1 + blaues Playlist-Placeholder); Shell-`setData` bereits bei **RHMI READY** vor dem HU-Tipp (Listen/Metadaten).

## 0.5.2

`versionCode` 102. **Fix:** SAS-Profilwechsel (z. B. Fahrerprofil → PiDrive) löst wieder einen echten Tunnel-Reconnect aus (`reconnectTunnel`), nicht nur `retry()` bei ERROR. **Menü-Anmeldung** wendet `sasAppAsset` vor RHMI an; Hinweise bei `setResource failed` (Smartthings vs Spotify-SAS).

## 0.5.1

`versionCode` 101. **Fix:** Sofort-Crash beim Start — `DriverProfileTripStore` nicht mehr im `CarService`-Konstruktor (Context erst nach `attach()` gültig). **Doku:** [Fahrerprofil End-to-End-Review](../lab-results/driver-profile-end-to-end-review-20261231.md).

## 0.5.0

`versionCode` 100. **Fahrerprofil:** Drawer-Tab mit LIVE/FAHRT/VERBRAUCH/MOTOR/HISTORIE/TECHNIK; `VehicleDataProvider`, `TripRecorder`, lokale Fahrt-Historie; Menü-Profil `id5-fahrerprofil-basic-rhmi` (RHMI LiveModels wie `basic-vehicle`); +5 CDS-Keys (`DRIVER_EXTENDED`). Doku: [FAHRERPROFIL.md](FAHRERPROFIL.md), Bericht [fahrerprofil-implementation-20261231.md](../lab-results/fahrerprofil-implementation-20261231.md).

## 0.4.3

`versionCode` 98. **ID5 Shell-Inhalte (E22 + PiDrive):** Toolbar-`combinedAction` (`rhmi_setData` auf **168/172/176/180** bzw. PiDrive **184/188**) vor **`rhmi_ackActionEvent(confirmId=1)`**; Listen als **`dataTables`** über **`Id5ListWire`** (App-Switcher **515…523**, Custom-Actions **554/530/570**); voller Demo-Katalog im Snapshot (**E22:** `entireLabCatalog`; **PiDrive:** `allListCatalog`); Zeilenwahl mit **`listIndex`** aus `rhmi_onActionEvent`. Feld **29.12.:** Nachmittag [042](../lab-results/lab-results-20261229-f20-basic-042-e22-pidrive-debug-field.md) (0.4.2); Abend [043](../lab-results/lab-results-20261229-f20-basic-043-pidrive-evening-field.md) — **447/445** sichtbar, **Nav-Listen 11/16/18** am HU **REJECTED**. Dist: `./gradlew :app-basic:publishBasicDist`.

## 0.4.2

`versionCode` 97. **Analyse-Nachzug (29.12.):** Mirror-Events → `RhmiMirrorObservedSession`; ACK-Journal-Phasen (ACTION_RECEIVED … ACK_ACCEPTED_UNKNOWN); SETSTATE-Journal; State-18/570 via **triggerEvent(6)**; Diagnose **SETSTATE-VERIFY**; Missionen **SETSTATE-VERIFY**, **FS-0**; Doku LIST-MECHANICS/capability-map (set_property implementiert, 570 STRUCTURAL ANALOGY).

## 0.4.1

`versionCode` 96. **PiDrive Capability Lab — Execution Layer:** `PidriveCapabilityLabExecutor` führt Wire-Pläne über `AmMenuClient`/Debug-RPC aus (`setData`, `setProperty`, `triggerEvent` mit Args, ACK+setData); `PidriveResearchJournal`; Diagnose/Event-Explorer ausführbar; `rhmi_trigger_event` RPC-Args; Mission-IDs vereinheitlicht (`E22-VISIBLE-001`, …). F20-Capabilities weiterhin UNKNOWN außer Path-A-MEASURED. Doku: [PIDRIVE-CAPABILITY-LAB.md](PIDRIVE-CAPABILITY-LAB.md).

## 0.4.0

`versionCode` 95. **PiDrive Capability Lab:** Profil `id5-pidrive-basic-rhmi` mit `ResearchTechnique`/`ActionResearchMode`, Event-Explorer-Diagnose, erweiterter Capability Summary (defaults UNKNOWN), `requestedState` vs. `observedState`, Mission-Mapping zu **A-2026-196**. Path-A State-24 unverändert MEASURED. Doku: [PIDRIVE-CAPABILITY-LAB.md](PIDRIVE-CAPABILITY-LAB.md).

## 0.3.18

`versionCode` 94. **Vollbild:** **Beenden · Menü-Tab** beendet die Mirror-Registrierung und wechselt in die App direkt zum Tab **Menü**. **Doku:** Technology-Audit **A-2026-196** (BMWConnectedAnalysis Command Inventory) in [RHMI-PROTOCOL-REFERENCES.md](RHMI-PROTOCOL-REFERENCES.md).

## 0.3.17

`versionCode` 93. **Tab Vollbild (FS-0):** **Vollbild aktivieren** meldet Profil **`id5-mirror-lab`** mit eigenem AM-Namen und RHMI-Leaf **`lab.idrive.basic.mirror.rhmi`** an (eigene `AmMenuClient`-Session); **Beenden** beendet nur den Vollbild-Eintrag — Tab **Menü** unabhängig. Bildsendung nutzt Mirror-Handle. Policy **`RhmiReferencePolicy.MIRROR`**. Plan: [ID5-VOLLBILD-PLAN.md](ID5-VOLLBILD-PLAN.md).

## 0.3.16

`versionCode` 92. **Menü-Tab aufgeräumt:** Phone-Dropdown nur noch **`am-only`** + die drei ID5-Profile (E22, Lab, PiDrive); `basic-minimal`/`basic-vehicle` nur **iDriveSim**. Feld-Assistent: Operator-Chips auf **Ansicht / Ladekreis / Bedienung** (legacy `ENTRY_VISIBLE`/`ICON_VISIBLE` nur in alten Exporten). Kompakter AM-Status, E22-Karte verkürzt, RHMI-Install-Schritte nur bei Bootstrap/Fehler; Profil-Metadaten für ID5 gestrafft. Doku [E22-ACTION-RESEARCH](E22-ACTION-RESEARCH.md).

## 0.3.15

`versionCode` 91. **E22 Observed RHMI State Machine** (`feature-rhmi/e22/*`): Connection/HU/Visibility/Interaction,
Transition- und Event-Journal, DESCRIPTION vs. Wire-Trennung, E22 State Inspector UI, Mission-Vorlagen
`E22-ACK-SETDATA-001`, `E22-VISIBLE-011`, `E22-STATE18-570-RENDER`. **Debug-RPC `rhmi_set_property`**
(generisch: `componentId`/`modelId`, `propertyId` **1/2/3/6**, `value`; Wire `rhmi_setProperty` values[0]).
Doku [RHMI-OBSERVED-STATE-MACHINE.md](RHMI-OBSERVED-STATE-MACHINE.md). F20-Fähigkeiten weiter **UNKNOWN**
bis Feldtest.

## 0.3.14

`versionCode` 90. **PiDrive-Architektur:** `feature-rhmi/pidrive/*` (DESCRIPTION-IDs, List-Layouts, RHMI-Primitive/Feature-Gates, LISTINDEX-Session, getrennte Playback-Pfade A/B/C); **570→hmiState 18**; CustomActions-/AppSwitcher-Wire-Encoder; Debug-ACK optional `targetModelId`+`targetStateId` vor `rhmi_ack_action`; Capability Map `pidrive.arch.*`. F20-Status unverändert UNKNOWN außer bestehende State-24-MEASURED-Teile.

## 0.3.13

`versionCode` 89. **PiDrive-Profil** `id5-pidrive-basic-rhmi` in Menü-Dropdown (Dist nach 0.3.12/88-PiDrive-Desk-Stand).
Feldnachweis Selection/Metadaten weiter **UNKNOWN** — siehe PiDrive RHMI profile unten.

**Doku (29.12. Nachzug):** [RHMI-PROTOCOL-REFERENCES.md](RHMI-PROTOCOL-REFERENCES.md) — BMWConnectedAnalysis-Audit (ACK-Kette, LISTINDEX, Property-IDs, `playListModel` 458); [RHMI-LIST-MECHANICS.md](RHMI-LIST-MECHANICS.md) korrigiert (**570 @ hmiState 18**, 28.12.-Epistemik); [E22-ACTION-RESEARCH.md](E22-ACTION-RESEARCH.md) § Combined-action; Capability Map `lists.state18.*`, `interaction.combined_action.setdata_before_ack`. Technology-Audit **A-2026-194**. Debug-RPC `rhmi_set_property` weiterhin offen.

**Doku (29.12. Abend):** [RHMI-FIELD-PRIORITIES.md](RHMI-FIELD-PRIORITIES.md) (P0–P3, IC-A/IC-B); [ID5-DESCRIPTION-MAP.md](ID5-DESCRIPTION-MAP.md) Event-API (8), `instrumentCluster` 146, `linkAction`/`basecoreLink0`; PROTOCOL-REFERENCES §7/10/11; Capability Map IC/Popup/Statusbar/Focus/linkAction; `research-state` offene Fragen E22-SETDATA-ACK, IC-DUAL-PATH, 570-Trace. Technology-Audit **A-2026-195** (Events/EntIC desk).

## PiDrive RHMI profile (2026-12-28, Desk)

**Profil `id5-pidrive-basic-rhmi`:** `RhmiPidriveLab`, Demo-Quellen/Medien/Aktionen auf State-24-Shell;
`multimedia-shell-bindings-pidrive.json`; Doku [PIDRIVE-RHMI-PROFILE.md](PIDRIVE-RHMI-PROFILE.md);
Mission `RHMI-PIDRIVE-STATE24-001`, Executor `pidrive-state24-toolbar.json`. **F20: UNKNOWN.**

## F20 State-24 Menü-Lab (2026-12-28, Feld)

**Auswertung:** [lab-results-20261228-f20-basic-state24-menu-lab-field.md](../lab-results/lab-results-20261228-f20-basic-state24-menu-lab-field.md).
**MEASURED:** State-24-Toolbar **IMAGEID** (465–475), Tooltips **`rhmi_set_data`**, **`rhmi_shell_apply`** sichtbar.
**HU_REJECTED:** Modell **616** / State 23 (P0). **Executor:** `raw_etch_phone_menu`, `rhmi_set_phone_menu`; Shell reagiert auf
Listen-**selectAction** (272/278/315/334) in frisch gebauter Dist (gleiches `versionCode` 88).
**Capability Map / Planner:** State-24-Toolbar, Tooltips, Listen-Host **MEASURED**; **616 @ State 23** Sichtbarkeit **REJECTED** (scoped, DESCRIPTION-Struktur **§9**); P0 **`RHMI-LIST-SELECT-STATE24`**; Mission **`RHMI-LIST-SELECT-STATE24`**. Feldbetrieb **§10–11** (Icon-Methodik, AAIdrive-Listen/Selection Desk).

## Research Session Engine (2026-12-28, host, neben APK 0.3.12)

**Session Engine:** `tools/rhmi_lab/session_engine.py` — getrennte Zustände (Session / Mission /
Connection), Event Journal, `DELIVERY_UNKNOWN` bei Reconnect, Operator-Stale-Schutz, Planner-Entscheid
als JSON. CLI: `scripts/rhmi-research-session.sh` (`leg-los`, `--dry-run`, `status`, `missions`, …).
`ResearchSession` delegiert an die Engine. Mission-Registry: `RHMI-IMG-616-1000`. Tests:
`test_session_engine.py`. Doku: [RESEARCH-SESSION-ENGINE.md](RESEARCH-SESSION-ENGINE.md),
[RESEARCH-STATE-MACHINE.md](RESEARCH-STATE-MACHINE.md), [RESEARCH-PLANNER.md](RESEARCH-PLANNER.md),
[CAPABILITY-DISCOVERY.md](CAPABILITY-DISCOVERY.md).

## Research host (2026-12-28, neben 0.3.12)

**Capability Map:** `docs/basic/capability-map.yaml` — granulare F20-ID5-Fähigkeiten mit Evidenz,
Scope und UNKNOWN-Einträgen; Mission `RHMI-IMG-616-154` verknüpft. Outcomes
`BOTH_CONFIRMED` / `HU_REJECTED` / …; Bundles inkl. `classification.json` und
`capability-update-proposed.json`. `--apply-capability-map` nur nach Review.

## 0.3.12

`versionCode` 88. **Research Mission Layer (Host):** `research-state.yaml`, Planner, `ResearchSession`
(eine TCP-Session für RPC + LAB-Operator), erste Mission `RHMI-IMG-616-154`, Skripte
`rhmi-research-leglos.sh` / `rhmi-research-run.sh`. Doku: [RESEARCH-MISSION.md](RESEARCH-MISSION.md).
Keine APK-LAB-Änderung — Dist-Version für Feldparität.

## 0.3.11

`versionCode` 87. **LAB Cursor stabil:** Debug-TCP ohne Read-Timeout (kein Idle-Disconnect nach ~2 min);
alter Client-Disconnect überschreibt neuen Host nicht mehr; Chat-Wire wenn Session authentifiziert
(nicht nur UI-Flag); Kanal-Stop schließt TCP. Bridge: `debug_ping` alle 45 s.

## 0.3.10

`versionCode` 86. **LAB-Chat:** `debug_chat_message` / Operator-Wire nicht mehr vom UI-Thread
(Crash beim Senden); Ausgabe serialisiert auf IO.

## 0.3.9

`versionCode` 85. **LAB Cursor-Anzeige:** entprellte RHMI-Trace-Updates überschreiben
`cursorConnected` nicht mehr (kurz „verbunden“, dann „getrennt“ trotz offener Bridge); Connect-Status
kommt aus Session/`_live`.

## 0.3.8

`versionCode` 84. **Stabilität LAB:** Debug-Host-Callbacks (Auth, Chat, Instructions) nur noch auf dem
Main-Thread ins LAB-UI; RHMI-Trace-Status entprellt (~350 ms), sofort bei Connect/Disconnect.
0.3.7-Fixes bleiben erhalten.

## 0.3.7

`versionCode` 83. **Stabilität LAB/Debug:** kein Dauer-`statusFlow.collect` mehr (vermeidet UI-Updates
vom IO-Thread und Crash beim LAB-Tab); Session meldet Live-Status gezielt auf dem Main-Thread.
0.3.6-Fix (Cursor-Anzeige) bleibt erhalten.

## 0.3.6

`versionCode` 82. **LAB-Tab:** Cursor-Status folgt dem Debug-Host sofort nach TCP-Auth
(`statusFlow` → Meta), nicht erst nach RHMI-Feldereignissen; getrennte Zeilen Debug-Kanal /
Cursor mit Hinweis bei offenem Kanal ohne Host; leerer Chat-Hinweis. Host-Bridge unverändert
(`rhmi-lab-chat-bridge.sh`).

## 0.3.5

`versionCode` 81 (Dist nach LAB-Chat-Fix). **Debugkanal:** Token-Auth standardmäßig **aus** (Lab); optional „Token verlangen“ in Einstellungen · `debug_hello.tokenRequired` · Host `rhmi-debug-cmd.sh` mit `-` statt Token. **LAB-Tab:** Compose-Crash beim Öffnen behoben (`LazyColumn` in der bereits
scrollbaren `BasicScreen` → normale `Column`; Chat scrollt mit dem Tab). **LAB-Chat:** nicht mehr
an Cursor-TCP gebunden — aktiv bei offenem Debug-Kanal, ohne Auto-Anmeldung; Warteschlange bis Host
verbunden. **`id5-basic-lab`:** Registrierung schaltet am Phone automatisch **`launch=F20`** (BASIC_LAB, kein `reference_unavailable` unter NORMAL).

## 0.3.4

`versionCode` 79. **LAB-Tab** (vorletzter Drawer, Debug-APK): generische Operator-Console +
Cursor-Chat über Debugkanal (`debug_instruction`, `debug_user_response`, `debug_chat_message`);
stale-`instructionId`-Schutz; getrennter Operator-/Chat-State. Host: `tools/rhmi_lab/operator.py`,
`tools/rhmi_lab/harness_7t.py`, `scripts/rhmi-lab-operator-harness.sh`,
`scripts/rhmi-lab-operator-harness-7t.sh` (Kanal + LAB + UIAutomator). Doku:
[DEVELOPER-RHMI-DEBUG-CHANNEL](DEVELOPER-RHMI-DEBUG-CHANNEL.md) § LAB Operator,
[RHMI-LAB-OPERATOR-7T](RHMI-LAB-OPERATOR-7T.md).

## 0.3.3

**RHMI Lab Executor (Host):** `tools/rhmi_lab/` — `wait_until`, Assertions, Experiment-IDs,
Evidenzpakete (`experiment-<id>/`), Builtin-Probe `state23-imageid`, Vor/Nach-Diagnose,
`recover_session`, Trace-Diff. Skripte: `scripts/rhmi-probe`, `scripts/rhmi-experiment-run`.
Doku: [RHMI-LAB-EXECUTOR.md](RHMI-LAB-EXECUTOR.md); Playbook-Regeln in
[CURSOR-REMOTE-RHMI-LAB.md](CURSOR-REMOTE-RHMI-LAB.md). Gradle-Helfer:
`RhmiImageIdWireTest.exportImageIdFromEnv`. Keine neuen Android-Debug-RPCs.

## 0.3.2

`versionCode` 78. **Debugkanal:** `lab_menu_register` wartet auf **RHMI READY**; Sim auto **E22-Ticket**;
`lab_rhmi_diagnose` ohne offenen Menü-Port; `rhmi-debug-cmd.sh` eindeutige IDs + längerer Timeout.
**RHMI:** `AmMenuClient` Debug-RPC mit korrektem `ProducerScope`. Desk-Notiz:
[lab-results-20261226-basic-7t-idrivesim-032.md](../lab-results/lab-results-20261226-basic-7t-idrivesim-032.md).

## 0.3.1

`versionCode` 77. **Debugkanal:** Lab-RPC (`lab_profile_sync/select/register`, `lab_logs_snapshot`,
`fullscreen_send`); `raw_etch_send` auch im Modus **RPC** (Cursor entscheidet). Playbook:
[CURSOR-REMOTE-RHMI-LAB.md](CURSOR-REMOTE-RHMI-LAB.md). Feld-/Dist-Notiz:
[lab-results-20261226-basic-031-release.md](../lab-results/lab-results-20261226-basic-031-release.md).

## 0.3.0

`versionCode` 76. **Version** dreistellig; Tab **„Vollbild“** in allen Builds (vorletzter Drawer).
**Einstellungen → Update holen:** SFTP `iDriveBasic-debug.apk` wie iDriveLab (`publishBasicDist`).
0.2.23.0-Funktionen: Vollbild-Panel, Journal, UI-Spec.

## 0.2.23.0

`versionCode` 75. **Tab „Vollbild“** (vorletzter Drawer): aktivieren → Datei **oder** Testprofil →
`FullScreenImageRequest` → `rhmi_setData` IMAGEDATA (**456**, Provenance `FULLSCREEN_TAB`) +
`Id5LabImageJournal`; unten **Diagnose senden**. UI: [ID5-VOLLBILD-UI-SPEC.md](ID5-VOLLBILD-UI-SPEC.md).

## 0.2.22.0

`versionCode` 74. **Mirror-Lab POC (Image Lab):** Testkarte **512×288** (`ID5 MIRROR LAB`), pro Frame
`imageJournal` im Evidence-Export (`frameId`, Größe, JPEG-Bytes, `sendDurationMs`, `setDataOk`,
optional `huVisible`). Feldprotokoll T1 BASIC_LAB READY:
[lab-results-20261226-t1-id5-basic-lab-ready-protocol.md](../lab-results/lab-results-20261226-t1-id5-basic-lab-ready-protocol.md).

## 0.2.21.0

`versionCode` 73. **ID5-Menü-Lab:** **10** Listeneinträge je Menü (**1–4**) mit IMAGEID-Icon-Spalte;
bei **Apps** zusätzlich alle fünf OEM-Listen **515/517/519/521/523** (Spaltenlayout State **11**).

## 0.2.20.0

`versionCode` 72. **ID5-Menü-Lab:** Toolbar **5/6** (Shuffle/Wiederholen) wie AAIdrive — **keine**
`raListModel`-Navigation mehr; dynamische Tooltips **472/474** („Zufallswiedergabe …“) und **IMAGEID**
auf **473/475** (`MusicImageIDsSpotify`). Nur Tasten **1–4** öffnen Dummy-Listen. Doku:
[Gesamtbericht](../lab-results/lab-results-20261226-idf5-menu-lab-gesamtbericht.md) § Listen vs. Toggle.

## 0.2.19.0

`versionCode` 71. **ID5-Menü-Lab:** Listen-`rhmi_setData` ab **READY** (Standardziel Apps, **515** Action1…5);
Sidebar-**458** mit AAIdrive-**10-Spalten**-Playlist (**Zurück** / Titel / **Nächster**, IMAGEID 160/161,
`skipNext` bei Ziel „Warteschlange“ aus). Toolbar-Wechsel aktualisiert jeweilige `raListModel`-Tabelle.

## 0.2.18.0

`versionCode` 70. **ID5-Menü-Lab** (`id5MenuLab` in `multimedia-shell-bindings.json`): nach AAIdrive-Analyse
Toolbar-Tooltips **464–474** (Apps … Wiederholen) per `rhmi_setData`; pro Toolbar-Ziel beim Öffnen
Titel-`textModel` + Listen-`raListModel` mit Dummyzeilen **Action1…Action5** (Browse/Queue eigene
Präfixe). Toolbar-/Listen-`actionId` werden quittiert (`confirmId=1` wo AAIdrive-Pattern). Profile:
`id5-spotify-basic-rhmi`, `id5-basic-lab`. Doku:
[lab-results-20261226-idf5-menu-dummy-lists](../lab-results/lab-results-20261226-idf5-menu-dummy-lists.md).

## 0.2.17.0

`versionCode` 69. **`RhmiReferencePolicy`:** `id5-basic-lab` startet am F20 unter Menü **`launch=F20`**
(BASIC_LAB), nicht unter `NORMAL` (`reference_unavailable`, siehe Feldtag #41). E22 bleibt
**E22_FIELD** mit Feldfreigabe. Feldexport: `referencePolicy`. **Id5 Lab Console:** IMAGEDATA-Testbild
+ Slideshow (456/455), Action-Monitor mit **ACK** (confirmId=1 / ohne). `ackSent` im Assistenten
wertet gesendete `rhmi_ackActionEvent` aus.

## 0.2.16.1

`versionCode` 68. **Fix:** Menü-Tab — Profil **`id5-basic-lab`** crashte beim Auswählen (verschachteltes `verticalScroll` in `Id5LabConsole` im bereits scrollbaren Tab).

## 0.2.16

`versionCode` 67. **Profil `id5-basic-lab`:** ID5-Shell wie E22 (`id5-spotify-basic-rhmi`), aber **kein**
`vehicleFieldRun` — Demo/Forschung getrennt von E22-Feldläufen. Menü-Tab (Debug, F20): Metadata +
Cover (`ShellApply` → 447/445/446/456/455), Playlist (`SetPhonePlaylist` / Modell **458**),
Action-Monitor (Toolbar/ACK-Filter), Evidence-JSON unter `files/id5-lab-evidence/`. Bindings:
`album` **446**, `playList` **458**. Doku: [ID5-BASIC-LAB-PROFILE](ID5-BASIC-LAB-PROFILE.md).

## 0.2.15

`versionCode` 66. **Fix:** ID5 **E22-Shell**-Bindings — `multimedia-shell-bindings.json` mit
`audioHmiState`-Model-IDs (447/445/456/455); Parser-Fallback `RhmiDescriptionXml.audioHmiShellModels`
und `raDataModel`/`raImageModel` für Namensmuster. Behebt Debug-RPC `shell_bindings_empty` und leere
`rhmi_set_data`/`rhmi_set_image` auf dem Feld (#35). Tests: `RhmiId5ShellBindingsTest`.
Feldauswertung: [Run #35](../lab-results/lab-results-20261225-f20-basic-0214-run35-e22-field.md).
Tagesbericht #35–#37 + Debug: [25.12. Gesamtauswertung](../lab-results/lab-results-20261225-f20-basic-0215-dec25-tagesauswertung.md).
DESCRIPTION-Landkarte: [ID5-DESCRIPTION-MAP](ID5-DESCRIPTION-MAP.md).
Protocol/Lab: `RhmiDataTable`, `RhmiResourceWire`, `rhmi-debug-field-battery.sh` (Host-Playlist/Toolbar-Frames).

## 0.2.14

`versionCode` 65. RHMI-Debug-RPC: `rhmi_set_data_image`, `rhmi_shell_apply`, `rhmi_shell_publish`.
E22-Profil mit ID5-**Shell** (Titel/Künstler/Cover). Host: `rhmi-debug-cmd.sh`, Token kopieren in der App.
Doku: **Forschungsphase 2** nach #34 — E22 Run-Plan #35–#37, FIELD vs DEBUG — [ROADMAP](ROADMAP.md), [E22-ACTION-RESEARCH](E22-ACTION-RESEARCH.md).

## 0.2.13

`versionCode` 64. **E22-Phase:** Menü-Tab fokussiert auf `id5-spotify-basic-rhmi` (#34 Referenz).
`id5-spotify-music-am` und Fahrzeug-`multimedia-reference` aus dem Telefon-Dropdown;
volle Matrix nur **iDriveSim**. F20-Feldmodus: ein Profil. UI: E22-Karte (#35 Trace, #36 ACK).
Doku: [E22-ACTION-RESEARCH](E22-ACTION-RESEARCH.md).

## 0.2.12

`versionCode` 63. **RHMI-Lab-Debugkanal:** Trace, RPC, SSH-Reverse-Forward, Raw-Etch.
Feld **#34** READY + View unter `lab.idrive.basic.rhmi`
([Run 34](../lab-results/lab-results-20261224-f20-basic-0212-run34-ready.md)).
Doku: [DEVELOPER-RHMI-DEBUG-CHANNEL](DEVELOPER-RHMI-DEBUG-CHANNEL.md).

## 0.2.11.1

`versionCode` 62. Export-`analysis.handlerReplyMarkers` (z. B. `VOID_ACCEPT_28B` vs.
`HU_EXCEPTION_80B` auf Handler-RX). Feldbefund **#33 READY** dokumentiert
([E21d A/B #31 vs #33](../lab-results/lab-results-20261224-f20-basic-0211-run33-ready.md)).

## 0.2.11

`versionCode` 61. **Wire-Parität:** `rhmi_addActionEventHandler` inkl. **`actionId=-1`**
(`RhmiCalls.RHMI_ACTION_HANDLER_WILDCARD`, AAIdrive-Parität). Feldexport-TX: `ident`,
`actionId` auf dem Handler-Schritt. Desk: `RhmiActionHandlerWireTest` (Etch -1, Feldreihenfolge).
Feldplan P0: [0.2.11 #33](lab-results/lab-results-20261224-f20-basic-0211-plan.md).

## 0.2.10

`versionCode` 60. **E21-Feldplan:** Menü nur noch die interpretierbaren ID5-Paare
`id5-spotify-basic-rhmi` (Baseline #27) und `id5-spotify-music-am` (eine Variable:
AM/RHMI-Identität); `id5-spotify` / `id5-smartthings-control` aus dem Katalog
(IDs geschützt). `FIELD_RUN`-Gate: `basic-vehicle`, `multimedia-reference`, beide ID5-Profile.
Feldexport: `amEventIdent`, `rhmiEventIdent`. Musik-AM: `shellBindings=false` (Parität zur Baseline).
Doku: [E21 Handler-Feldplan](DEVELOPER-MENU-RHMI.md#e21-handler-feldplan), [#25–#29](../lab-results/lab-results-20261224-f20-basic-028-id5.md).

## 0.2.9

`versionCode` 59. **AAIdrive-Paritätsprofil** `id5-spotify-music-am`: `am_registerApp` +
RHMI mit **`me.hufman.androidautoidrive.music`** (nur Spotify-SAS + ID5, nicht OEM
`com.spotify.music`). Feldexport: `amAppId`. Doku: [Feld #25–#29](../lab-results/lab-results-20261224-f20-basic-028-id5.md).

## 0.2.8

`versionCode` 58. **Fix:** ID5-Feldprofile (`id5-spotify-basic-rhmi`, `id5-spotify`, …)
scheiterten mit `reference_unavailable`, weil nur das Standard-AM-Icon als
`AmAppSpec.BASIC`-Identität galt — Custom-Icon bleibt erlaubt. **Feldtest:**
keine Sperre mehr bei `Geschwindigkeit ≠ 0` (Beifahrer); Fahrzeugfreigabe-Dialog
unverändert.

## 0.2.7

`versionCode` 57. **W0-Feldplan (Digest-Paarung):** neues Primärprofil
`id5-spotify-basic-rhmi` = **Spotify-SAS** + **`lab.idrive.basic.rhmi`** + dieselben
ID5-Bytes wie W0 (ohne AAIdrive-Musik-Metadaten). Kontrolle unverändert über
`multimedia-reference` (Smartthings-SAS + Basic-RHMI) und
`id5-smartthings-control` (Smartthings-SAS + Musik-Metadaten). Evidenz **E16** von
Basic-Upload getrennt (**E16b OPEN**). Feldexport: `resourceBytes`, `sasAppAsset`,
`rhmiMetaAppId`, Timeline-Ereignis `RHMI_RESOURCES` — Auswertung zuerst
`checkResource` je Typ, dann Byte-Längen / `setResource` / `initialize` (nicht
Cache-Hit als Upload-Beweis). Ablauf: [DEVELOPER-MENU-RHMI → ID5-Feldplan](DEVELOPER-MENU-RHMI.md#id5-feldplan-027).

## 0.2.6.8

`versionCode` 56. **Lab = Auto:** SAS-P7B und ID5-Spotify-RHMI **im Repo/APK**
([BUNDLED-LAB-ASSETS.md](BUNDLED-LAB-ASSETS.md)) — kein Pflicht-Kopieren aus `~/idrive-lab/dist/`
vor dem Build. **Profil → SAS:** `SasProfileSync` setzt `sas-app.p7b` aus dem gewählten Asset
und reconnectet.

**Neue Menü-Profile (Debug, alle Experiment-Profile immer im Dropdown):**

| ID | Kurz |
|----|------|
| `id5-spotify` | ID5-Layout + **Spotify-SAS** + `me.hufman.androidautoidrive.music` + eigenes AM-Icon → Spotify-Shell (Fokus, keine eigene XML) |
| `id5-smartthings-control` | **Dieselben** ID5-Bytes + **Smartthings-SAS** (W0-Kontrolllauf, erwartbar `setResource failed`) |
| `multimedia-reference` | ID5 aus APK-Assets, Basic-`rhmi_create`, Smartthings-SAS; optional [Shell](DEVELOPER-MENU-RHMI.md#multimedia-shell-0267) |

ID5-/Referenz-Profile: **Feld-Bestätigung** im Tab Menü (stehend, Session-Ticket) vor
**Menüeintrag anmelden**. W0 Desk: E17/E18 (`tools/rhmi-digest-matrix.py`, 24.12.).

Dist **2026-12-24:** `~/idrive-lab/dist/iDriveBasic-debug.apk` (~20,3 MiB) für **iDrive Basic holen**.

## 0.2.6.7

`versionCode` 55. **Multimedia-Referenz-Shell (Debug):** bei geladenem
[`multimedia-shell-bindings.json`](../../app-basic/src/debug/assets/multimedia-shell-bindings.json)
und vollständigem ID5-Bundle im Cache bestätigt `multimedia-reference` auf iDriveSim
AAIdrive-typische Aktionen (272/334/315/298/336) und sendet Demo-Metadaten
(`multimedia-demo-playlist.json`: Titel, Artist, Cover-JPEG). Keine MediaSession-/AV-Steuerung;
Cover im Feldtrace nur als Byte-Länge. F20 weiter nur nach `READY` und freier HU-RHMI-Kette —
kein Ersatz für `rhmi-authorized/`. Details: [DEVELOPER-MENU-RHMI → Multimedia-Shell](DEVELOPER-MENU-RHMI.md#multimedia-shell-0267).

## 0.2.6.6

`versionCode` 54. **Senden** schließt offene Feld-Läufe mit `endReason=EXPORT_SNAPSHOT`, wenn vor
**Feldtest beenden** exportiert wurde — Auswertung (`runStatus`) wird eindeutiger. Host:
`scripts/analyze-inbox-f20-day.py`.

## 0.2.6.5

`versionCode` 53. [F20-Feldtest am OnePlus 12](DEVELOPER-MENU-RHMI.md#f20-feldtest)
direkt im Debug-Tab **Menü**: neue Verbindung und einmalige Standbestätigung je Versuch,
privater ZIP-Import für `multimedia-reference` (Sichttest) oder `basic-vehicle`
(Aktualisieren, Aktion 101). Keine neue Fahrzeugfreigabe.

- Erster Installationsabbruch, früher Tipp, Fokus, Aktion und Bestätigung getrennt sichtbar.
- v1-Export ergänzt `launchSource` und `analysis.interaction`; `--include-normal`
  wertet normale Starts separat aus. Separater Simulatorprüfer für Aktion 101.

## 0.2.6.4

`versionCode` 52. **Deep Logging** für den [F20-Feldtest](DEVELOPER-MENU-RHMI.md#f20-feldtest):
normative Beschreibung unter [DEVELOPER-MENU-RHMI → Deep Logging](DEVELOPER-MENU-RHMI.md#deep-logging-0264).
Richtungszeitleiste je Versuch (`TX`/`RX`/`LOCAL`), strukturierte HU-Antwortfelder,
`_messageId`/`_inReplyTo`-Korrelation, AM-Anmeldeschritte mit Laufzeit, Verbindungsende
und automatische Auswertung fehlender Antworten. Gesendet/Export enthält die vollständige
`timeline`; lokaler Verlauf speichert sie in `files/field-runs/*.jsonl`.
`scripts/compare-basic-field-runs.py` vergleicht jetzt auch mehrere Wiederholungen je Profil
(`groups`, Interaktionsmuster, Latenzstatistik).

- Labor-Opt-in `-PbasicFieldProfiles=true`: acht Testprofile auch bei `MenuLaunch.NORMAL`
  (`EXPOSE_FIELD_TEST_PROFILES`, optional Dist `iDriveBasic-debug-8profiles.apk`).

## 0.2.6.3

`versionCode` 51. [Acht Testprofile](DEVELOPER-MENU-RHMI.md#f20-feldtest) für F20 und
iDriveSim: zusätzlich eigenes AM-Icon, Kategorie Fahrzeuginfo, statische Anzeige und Fokus
ohne `setData`. Sieben Profile auch ohne Referenzdateien (`--without-reference`).

- Debug-Menü: lokaler Verlauf je Anmeldung, Schrittdauer und Ergebnis pro Ressource,
  Bewertung, Kommentar und [SFTP-Einzelversand](DEVELOPER-MENU-RHMI.md#senden-im-menü).
  Neue Verbindung für das nächste Profil ohne App-Neustart.
- JSON-Gesamtexport und [Simulatorvergleich](DEVELOPER-MENU-RHMI.md#vergleich-mit-idrivesim).
  Fahrzeugabnahme offen.

## 0.2.6.2

`versionCode` 50. [F20-Feldtest](DEVELOPER-MENU-RHMI.md#f20-feldtest) per
`lab-basic-multimedia.py --f20`: vier manuell wählbare Debug-Profile, Bestätigung im Stand,
eigene Verbindung und Protokoll je Versuch. Standard bleibt iDriveSim beim Skriptstart
ohne `--f20`. Keine bestätigte RHMI-Freigabe, Fahrzeugtest offen.

## 0.2.6.1

`versionCode` 49. **Menü → Multimedia-Referenz (Experiment)**: zusätzlicher Debug-Eintrag für
das lokal bereitgestellte ID5-Layout. Der [Schnelltest](DEVELOPER-MENU-RHMI.md#multimedia-referenz-experiment)
startet einen isolierten iDriveSim-Prozess. Keine Freigabe für den F20; Sichtprüfung am 7T offen.

## 0.2.6

Version **0.2.6** / `versionCode` 48. [7T-Abnahme E13/E14 und separater AAIdrive-Feldtest](DEVELOPER-MENU-RHMI.md#abnahme-026--zwei-getrennte-läufe) offen.

- **Menü → Basic · Fahrzeugdaten** (`basic-vehicle`): fünf Zeilen aus der Fahrt-Ansicht, automatische Änderungen und „Aktualisieren“ im RHMI. Ziel ist iDriveSim, keine F20-Freigabe.
- **Aktionen:** Zuordnung über Handle oder Ident, positive Bestätigung nur für unterstützte Aktionen.
- **CDS:** Neue Anmeldung startet ohne Messwerte aus der letzten Verbindung. [22 Properties mit F20-Quellen](CDS-CORPUS.md).

## 0.2.5

Version **0.2.5** / `versionCode` 47. **Simulator-Abnahme E10–E12** am 7T: [accept-025](../lab-results/lab-results-20261222-basic-7t-idrivesim-accept-025.md) (E13 offen).

- **Roadmap:** [RHMI-PLAN-032.md](RHMI-PLAN-032.md) trennt Simulator-Funktion, Fahrzeugfreigabe und Simulationsparität. 0.2.5 zielt auf E10–E13, nicht nur auf `rhmi/ready`.
- **Evidenz:** E6 bleibt der gemessene MISS-Pfad. 56 ms sind `MEASURED`. Die Ursache bleibt Hypothese. E7 ist `UNREADABLE`, nicht `NO`.
- **W0:** `tools/rhmi-digest-matrix.py` meldet `MATCH` / `NO_MATCH` / `UNREADABLE` / `NOT_AVAILABLE`.
- **Menü:** `triggerEvent` und `setData` erscheinen als eigene Schritte. `rhmi_onActionEvent` wird mit `rhmi_ackActionEvent` bestätigt. Ablehnungen tragen `elapsedMs`.
- **Feld 22.12.:** [checkResource F20](../lab-results/lab-results-20261222-f20-basic-0.2.4-checkresource.md).
- **7T+Sim 22.12.:** [RHMI `rhmi/ready`](../lab-results/lab-results-20261222-basic-7t-idrivesim-rhmi-menu.md).

## 0.2.4

- **Menü-Profile:** Dropdown (wahl ohne Fahrzeugverbindung), Metadaten, **Aktual.**, RHMI-Schrittekarte,
  Hinweis „Fahrzeugfreigabe: ungeklärt“.
- **SFTP:** Validierung (SHA, Größe, sichere Pfade), geschützte Builtin-IDs, Staging-Sync; Beispielkatalog unter
  [`assets/basic-rhmi/`](assets/basic-rhmi/).
- **Diagnose-Upload:** JSON-Feld `menuHu` mit Profil- und RHMI-Snapshot.

## 0.2.3

- **Tab „Menü“:** Menü-**Profile** (`am-only`, `basic-minimal`, SFTP unter **Einstellungen → Update**);
  AM-/RHMI-Handle, letztes `checkResource` inkl. `resultKind`.
- **Protokoll:** `EtchResultField` dekodiert BOOL/INT in `_result_*`; `RhmiResourceCacheFlag.MALFORMED`;
  `RhmiInstallation` nutzt eine Message-ID pro RHMI-Request; RHMI-Schritt-Timeout in `AmMenuClient`.
- **CI:** `:feature-rhmi:testDebugUnitTest`; Fix doppelter Debug-Compose nach Merge #11.
- **Doku:** [RHMI-PLAN-032.md](RHMI-PLAN-032.md), [RHMI-EVIDENCE.md](RHMI-EVIDENCE.md), [DEVELOPER-MENU-RHMI.md](DEVELOPER-MENU-RHMI.md).
- **Feld 21.12.2026:** [Tagesauswertung Menü](../lab-results/lab-results-20261221-f20-basic-menu-tagesauswertung.md); `am-only`-Regression mit `resultKind`; `basic-minimal`/`checkResource` am F20 noch offen.

## 0.2.2

- **Tab „Menü“ (Stufe 2, Experiment):** Karte erklärt, warum AAIdrive-DESCRIPTION-Bytes nicht für
  `lab.idrive.basic` nutzbar sind; optionaler Schalter **RHMI-Minimal beim Anmelden mitstarten**
  (`rhmi_create` + DESCRIPTION aus Asset, nach erfolgreichem Bootstrap `rhmi_triggerEvent`/`setData`
  beim Tipp). Am F20 ohne Whitelist weiterhin `setResource failed.` erwartet.
- **Feldbefund:** [lab-results-20261221-f20-basic-0.2.1-hu-menu.md](../lab-results/lab-results-20261221-f20-basic-0.2.1-hu-menu.md)
  (Stufe 1 AM + Ladekreis).
- **Protokoll:** `RhmiMeta` / BASIC-Metadaten für `rhmi_create`; Diagnose-Tags `rhmi/bootstrap`, `rhmi/ready`, `rhmi/failed`.
- **Doku:** Tab Menü — wann DESCRIPTION-Sync ohne APK den Zyklus erleichtert vs. SAS-Whitelist (geplanter SFTP-Dropdown, Debug).

## 0.2.1

- **Tab „Menü“ (Stufe 1):** Button **Menüeintrag anmelden** registriert einen AM-Eintrag
  „iDrive Basic“ (`lab.idrive.basic`, Kategorie Multimedia).
  Tipps in iDrive (`am_onAppEvent`) werden gezählt; Karten **HU-Fehler** und **Protokoll AM/RHMI**
  (Kopieren). Kein RHMI-Upload.
- **Baukasten:** Neues Modul `:feature-rhmi` (`AmMenuClient`, `HuMenuState`);
  `IdriveConnection.session` für weitere Session-Nutzer; `AmAppSpec` in `:protocol`
  (Lab-Frames unverändert).
- **Protokoll:** `exceptionText` auch für `_result_am_*` und `ServiceException`, zusätzlich
  „invalid“ / „already connected“ erkannt.
- **Diagnose:** Tags `am/create`, `am/handle`, `am/registered`, `am/app_event`, `am/failed`, `am/error`.

## 0.2.0

- **Meilenstein Lab-Debug (Dez. 2026):** Fahrt / Fahrzeug / Experte / Debug-Einstellungen;
  SFTP **Diagnose senden** und Theme-Update ohne Hostschlüssel (Passwort, Heim-Lab-WLAN).
  Bündelt die Lieferung seit **0.1.34** (Experte **alle**, Clipboard, SFTP-Fixes).

## 0.1.40

- **Fix (Debug-SFTP):** Kein Hostschlüssel-Pinning mehr (nur Passwort + vertrautes
  Heim-WLAN); entfernt „HostKey has been changed“ durch JSch-Algorithmus-Mismatch.

## 0.1.39

- **Fix (Debug-Einstellungen):** Speichern ohne editierbaren Hostschlüssel am Lab-Host;
  **Lab-Zugangsdaten zurücksetzen**; veralteter `host_key`
  in den Einstellungen wird beim Lesen für `192.168.178.187` still korrigiert.

## 0.1.38

- **Fix (Debug-SFTP):** Host-Key-Pinning per `HostKeyRepository` (weniger JSch-`known_hosts`-Fragilität);
  für `192.168.178.187` wird der Lab-Ed25519-Schlüssel beim Lesen aus dem Store korrigiert.

## 0.1.37

- **Fix (Debug-SFTP):** Längeres Timeout (60 s), klarere Fehlertextkette (u. a. WLAN-Hinweis).

## 0.1.36

- **Fix (Debug-SFTP):** **Diagnose senden** / **Update laden** lesen Server-Ziele wieder
  aus `ServerStore`; Trim von Hostschlüssel/Feldern; JSch-Fehlertext in der UI.

## 0.1.35

- **Experte:** **Kopieren** — Einzelwert, Bereich (**alle**) oder Intervall-Serie als Text
  (`ExpertClipboardText`).
- **Doku:** [DEVELOPER-BASIC](DEVELOPER-BASIC.md) — Abschnitt Tab „Experte“.

## 0.1.34

- **Experte:** Register **alle** (oberster Eintrag) — nur **Einzel**, liest alle
  Register eines Bereichs und zeigt die Werte untereinander.

## 0.1.33

- **Einstellungen (Debug):** Ein Passwortfeld (verschlüsselt speicherbar, nicht
  vorbefüllt); **Update laden** und **Diagnose senden** untereinander.
- **Experte:** Einzel vs. Intervall (ms), Beobachtungs-Chart mit Auto-Skala; Einstellungen als letzter Tab.

## 0.1.32

- **Experte:** Einstellungen → Checkbox „Experte“ → Tab mit CDS-Katalog-Dropdowns und **Lesen**
  (Ad-hoc `getPropertyAsync`, Katalog wie DEVELOPER-CDS-PROPERTY-REFERENCE).

## 0.1.31

- **Fix:** SAS-Login blockierte nach Reconnects, wenn niemand `sasAuthEvents` sammelt
  (`emit` auf vollem SharedFlow → Login-Timeout). Events sind jetzt non-blocking (`tryEmit`).

## 0.1.30

- **Runtime:** `SasAuthEvent` / `sasAuthEvents` auf `IdriveConnection` (über `MyBmwTunnelSas` +
  `SasAuthEventsProvider`); `SasAuthListener` optional am Tunnel-SAS.
- **Doku:** RUNTIME-API und `idrive-auth-sas` README.

## 0.1.29

- **Baukasten:** Modul `:idrive-auth-sas` (`lab.idrive.security`); `ConnectionOptions` an `IdriveConnection`.
- **feature-cds:** `CdsDashboard` / `CdsDashboardReducer` als kombinierte API.
- **Doku:** [BAUKASTEN.md](BAUKASTEN.md), [MODULES-IST.md](MODULES-IST.md), Modul-READMEs; `scripts/check-basic-release.sh`.
- **Referenz-App:** `:app-demo` (`lab.idrive.demo` **0.0.1**) — Status + 2 CDS-Werte.

## 0.1.28

- **Baukasten:** Neues Modul `:feature-cds` mit `CarTelemetry`/`VehicleState`-Reducern; Basic-App dünner.
- **Produkt:** Sitz-Icons nur bei Belegung (vorläufig F20: Code `0` leer, `4` belegt); Gurt `1` = angelegt.
- **Doku/Betrieb:** BACKLOG, RELEASE-CHECKLIST, Feldmessplan-Vorlage, RUNTIME-API; CI-Tests für Runtime/CDS.

## 0.1.27

- Drawable-Quellen unter `docs/basic/assets/`, Doku auf 0.1.27, Sitz-PNGs auf Fahrzeug-Tab (PR #10).

## 0.1.26

- TunnelLoop Accessory-first, Foreground während CONNECTING, `no_port`-Semantik.

## 0.1.25 / 0.1.24

- PNG-Zifferblätter, `vehicle_hero` Bitmap Fahrzeug-Tab.