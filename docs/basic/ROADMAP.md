# Roadmap — von iDriveLab zu Basic & Baukasten

Zeitschätzungen sind **grober Aufwand**, keine Termine. Jede Phase soll mergebar sein; iDriveLab bleibt auf `main` nutzbar.

## Basic RHMI und CDS (Stand 2026-12-22)

Die verbindliche Schrittfolge steht in [RHMI-PLAN-032.md](RHMI-PLAN-032.md). Kurz:

| Version | Ziel | Blockiert durch Fahrzeugfreigabe? |
|---------|------|-----------------------------------|
| 0.2.4 | Protokoll, Profile, F20-`checkResource` | nein, Messung erledigt |
| 0.2.5 | Bedienbare RHMI-Minimalanwendung im Simulator | nein |
| 0.2.6 | Live-CDS im RHMI-Layout | nein |
| 0.2.7 | Navigation | nein |
| 0.2.8 | Simulatorparität, `known-divergent` | nein |
| 0.3.0 | Fahrzeugkalibrierung mit neuer Evidenz | ja, eigener Strang |

W0 und der CDS-Corpus laufen parallel.

## RHMI Forschungsphase 2 (nach F20 #34, Stand 2026-12-25)

**Erreicht (FIELD):** Spotify-SAS + ID5-Bytes unter **`lab.idrive.basic` / `lab.idrive.basic.rhmi`** → `rhmiPhase=READY` → ID5-View ([#34](../lab-results/lab-results-20261224-f20-basic-0212-run34-ready.md)); Musik-AM ist **nicht** Voraussetzung (#33 vs #34). 0.2.15 schreibt die Shell-Modelle 447/445/456/455 ([#36/#37](../lab-results/lab-results-20261225-f20-basic-0215-dec25-tagesauswertung.md)).

| Bereich | Status (Kurz) |
|---------|----------------|
| SAS, APP-Leaf/Digest, ID5-Upload, Resource-Cache, initialize, Handler, `actionId=-1` | FIELD |
| View | FIELD (#34 n=1; #35/#37 View ohne `CONTROLS_WORK`) |
| Bedienung wie #34 | FIELD [#38](../lab-results/lab-results-20261225-f20-basic-0215-run38-e22-toolbar.md) (Toolbar 0.2.15); optional Repro #38a 0.2.12 |
| ACK / `confirmId` | E22 offen (#39) |
| Einzeldruck → `actionId` (Toolbar) | **FIELD** [#38](../lab-results/lab-results-20261225-f20-basic-0215-run38-e22-toolbar.md) |
| Shell-`setData` 447/445/456/455 | FIELD Wire (#36/#37) |
| DEBUG-Inhalt, IMAGEID-Toolbar, Playlist 458 | DEBUG (25.12.) |
| Dynamische Listen nach E22 | nach E22 |
| Live-RHMI-Remote-Debug (SSH/RPC) | 0.2.15; Desk-Kettenlauf härten |
| **`id5-basic-lab`** (Demo/Monitor, getrennt von E22) | **0.2.16 DESK** — [Profil](ID5-BASIC-LAB-PROFILE.md), [Auswertung](../lab-results/lab-results-20261225-f20-id5-basic-lab-profile-0216.md); erster Feldtest offen |
| Eigene RHMI-Layouts, Live-CDS im Layout | später; aktuelles APP-Leaf trägt die ID5-DESCRIPTION |

**Parallelstrang (ab 0.2.16):** E22-Feldläufe (#39 …) nur unter `id5-spotify-basic-rhmi`; neue belegte Capabilities werden im Lab-Profil freigeschaltet, ohne E22-Exports zu vermischen.

**Drei Ebenen (Reihenfolge):**

1. **Phase A — E22:** [#38a/#38b Repro → #39 eine Taste + ein ACK](E22-ACTION-RESEARCH.md); Feldbeweis `launch=NORMAL` von Debug-RPC trennen. #35–#37 sind ausgewertet.
2. **Phase B — Debugkanal:** bidirektional Trace/RPC am laufenden Session-Handle; keine Roh-Etch-Standardoperation.
3. **Phase C — Playlist/Listen:** nach E22; DESCRIPTION-Landkarte [ID5-DESCRIPTION-MAP.md](ID5-DESCRIPTION-MAP.md).

Normativ: [E22-ACTION-RESEARCH.md](E22-ACTION-RESEARCH.md), [DEVELOPER-RHMI-DEBUG-CHANNEL.md](DEVELOPER-RHMI-DEBUG-CHANNEL.md), [ID5-DESCRIPTION-MAP.md](ID5-DESCRIPTION-MAP.md), [lab-results-20261224-rhmi-gesamtbericht.md](../lab-results/lab-results-20261224-rhmi-gesamtbericht.md).

## Phase 0 — Planung (jetzt)

- [x] Ist-Analyse Wiederverwendbarkeit ([CONNECTION-REUSE.md](CONNECTION-REUSE.md))
- [x] Soll-Module ([MODULE-GRAPH.md](MODULE-GRAPH.md))
- [ ] API-Review: welche `ConsoleViewModel`-Methoden gehören in runtime vs lab (Checkliste im Issue/Doc)
- [ ] Entscheidung: ein Repo / zwei Apps (`:app-basic`) vs später separates Repo

## Phase 1 — Runtime extrahieren (Foundation)

**Ziel:** Link öffnen/schließen + Bytes durch Pipeline ohne Compose.

| Task | Ergebnis |
|------|----------|
| Neues Modul `:idrive-runtime` (Android library) | `ResearchLink`, Transports, Threading/FGS-Hooks |
| `LinkCoordinator` mit `StateFlow<LinkSnapshot>` | Tests mit Fake-Link |
| `ConsoleViewModel` delegiert connect/disconnect | Verhalten 0.4.2 unverändert |
| Unit/Instrumented: RFCOMM + Tunnel Smoke | grün in CI |

**Exit:** Zwei Zeilen Pseudocode außerhalb ViewModel können `connect(tunnel)` aufrufen.

**Ausgeliefert (Basic 0.2.1 Lab-Debug, MVP über Phase-3-Ziel):** `:app-basic` mit Fahrt/Fahrzeug/**Menü**/Experte,
22 CDS-Properties, `IdriveConnection` / `TunnelLoop` / `MyBmwTunnelSas` in
`:idrive-runtime`, Reducer in `:feature-cds`, Debug-Diagnose-SFTP, Dist `publishBasicDist`.
Offen: Lab nutzt die Runtime für den Tunnel noch nicht vollständig; RHMI-/Research-Module wie in Phase 4.

**Stand Extraktion (teilweise erledigt, Bezug 0.1.19+):**

- [x] `:idrive-runtime` ohne Compose: `IdriveConnection(context, cdsProperties)` mit
  `state` und `cdsEvents`; `EtchSession` als einziger Tunnel-Reader; `CdsClient` mit `CdsPolicy.F20`
- [x] CDS-Gruppen (`CdsGroup`) in `:domain`; Apps wählen Properties, die Runtime kennt keine Anzeigen
- [x] Fake-Tests: `TunnelLoopTest`, `CdsClientTest`
- [ ] RFCOMM-Transport und `LinkCoordinator`; Lab-`ConsoleViewModel` nutzt die Runtime noch nicht
- [ ] Abbestellen einzelner Properties (kein gemessener HU-Aufruf)

## Phase 2 — Auth-Modul

**Ziel:** SAS als injizierbare Komponente.

| Task | Ergebnis |
|------|----------|
| `:idrive-auth-sas` mit `OemSecurityBridge` | **Modul existiert**; Lab-ViewModel noch nicht auf schlanke SAS-API umgestellt |
| Events: cert sent, challenge, login result | UI nur Subscriber |
| F20-Policies (one-shot, kit merge) konfigurierbar | Lab behält erweiterte sweep-UI in `:feature-research` |

**Exit:** Basic-App kann authentifizieren ohne cert-debug-Screens.

## Phase 3 — `:app-basic` MVP

**Ziel:** zweite Application im Repo.

| Screen | Funktion |
|--------|----------|
| Verbindung | Tunnel/RFCOMM, Statuszeile |
| Nach AUTH | Eine CDS-Property (Speed) oder nur `rhmi_getCapabilities` |
| Optional | Session-Aufzeichnung an/aus |

Kein SFTP, kein Auto-HU-Menü, kein cert inventory.

**Exit:** Feldtest: Basic verbindet + SAS wie Lab; eine Zahl auf dem Screen.

## Phase 4 — Feature-Module

| Modul | Inhalt |
|-------|--------|
| `:feature-cds` | aus Lab-Tab **Daten** extrahiert |
| `:feature-rhmi` | AM + RHMI bootstrap |
| `:feature-research` | Rest Labor (Host, Intents, SAS-Debug) |

iDriveLab = `runtime + auth + cds + rhmi + research + ui-kit`.

**Exit:** Neue Idee „nur RHMI-Galerie“ = `app-rhmi-demo` mit `runtime + auth + rhmi`.

## Phase 5 — Baukasten-Doku & Stabilität

- Öffentliche KDoc für `IdriveConnection` / Feature-Entry-Points
- Versionierung runtime API (semver light)
- Beispiel: **`:app-demo`** im Repo (0.0.1, Speed + RPM)

## Risiken

| Risiko | Mitigation |
|--------|------------|
| ViewModel-Refactor Regression F20 | Jede Phase: Inbox-Session-Vergleich (`events.jsonl` sas_/cds_) |
| Zwei Apps, ein Keystore/Package-Conflict | `applicationId` `lab.idrive.basic` vs `lab.idrive.console` |
| FGS / myBMW-Lifecycle | Runtime-Modul dokumentiert gleiche Constraints wie [LAB-TRANSPORT-TUNNEL.md](../LAB-TRANSPORT-TUNNEL.md) |

## Offene Entscheidungen

1. **Basic** als Store-taugliches Branding oder nur intern `lab.idrive.basic`?
2. Session-Pflicht: Basic always-on recording vs opt-in?
3. RHMI in Basic MVP oder erst Phase 4?

Diese Punkte können in `VISION.md` ergänzt werden, sobald Martin Priorität setzt.