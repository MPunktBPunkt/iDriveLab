# iDriveLab — technische Dokumentation

Überblick über normative Doku im Repo. **Feldbefunde** stehen unter [`lab-results/`](lab-results/); **historische Pläne und SAS-Berichte** unter [`archive/`](archive/); **JSON-Beispiele** unter [`examples/`](examples/). F20-Referenz-Sessions (CDS/RHMI, teils nur `cds.jsonl`+`metadata.json`): [`examples/reference-sessions/`](examples/reference-sessions/).

Benennung auf Root-Ebene:

| Präfix | Rolle |
|--------|--------|
| **PRODUCT-** | App-Oberfläche, Operator-Sicht |
| **FIELD-** | Ablauf und Grenzen am echten F20 |
| **DEVELOPER-** | Architektur, Protokoll, APIs im Code |
| **LAB-** | Betrieb (ADB, Transport, Lab Agent) |
| **INFRA-** | Research-Host (SFTP, später Job-Bridge) |

Stand App: **0.4.13** (iDriveLab), **0.3.2** (iDrive Basic Debug-Dist), Dezember 2026.

## Produkt & Feld

| Dokument | Inhalt |
|----------|--------|
| [PRODUCT-UI.md](PRODUCT-UI.md) | Tabs Lab / Daten / Aufnahmen / Host, Kurven, Auto-HU-Menü |
| [FIELD-F20-DATA.md](FIELD-F20-DATA.md) | CDS-Live, Probe, Capabilities nach SAS |

Aktuelle Gesamtauswertung (nicht normativ): [lab-results/lab-results-20261215-f20-authenticated-audit.md](lab-results/lab-results-20261215-f20-authenticated-audit.md) · **16.12.** [lab-results-20261216-f20-idrivelab-044-hu-menu-cds.md](lab-results/lab-results-20261216-f20-idrivelab-044-hu-menu-cds.md) · **17.12.** [lab-results/lab-results-20261217-f20-idrivelab-0410-cds-rhmi-tab.md](lab-results/lab-results-20261217-f20-idrivelab-0410-cds-rhmi-tab.md) · **18.12.** Basic **0.1.16** + Lab **0.4.13** (Dual-Upload, CDS **167×**, RHMI weiter `setResource failed`): [lab-results/lab-results-20261218-f20-basic-idrivelab-dual-upload.md](lab-results/lab-results-20261218-f20-basic-idrivelab-dual-upload.md) · technology-audit **A-2026-186**, **A-2026-189** · **27.12.** AAIdrive Audio Dual-Plane (**[A-2026-192](https://github.com/MPunktBPunkt/technology-audit/tree/47f1956/audits/aaidrive-audio-transport-forensics-2026-12)** + **A-2026-193**): [lab-results/lab-results-20261227-aaidrive-audio-audit-gesamtbericht.md](lab-results/lab-results-20261227-aaidrive-audio-audit-gesamtbericht.md).

## Entwicklerleitfäden

| Dokument | Inhalt |
|----------|--------|
| [DEVELOPER-ARCHITECTURE.md](DEVELOPER-ARCHITECTURE.md) | Module, Pipeline, Sessions, Fahrzeugstand |
| [DEVELOPER-PROTOCOL.md](DEVELOPER-PROTOCOL.md) | BCL/Etch, Erkennung vs. Feldbeleg |
| [DEVELOPER-SESSION-FORMAT.md](DEVELOPER-SESSION-FORMAT.md) | Inbox-Dateien, `events.jsonl`, `cds.jsonl` |
| [DEVELOPER-CDS.md](DEVELOPER-CDS.md) | CDS-Aufrufe, Outcomes, Subscribe |
| [DEVELOPER-CDS-PROPERTY-REFERENCE.md](DEVELOPER-CDS-PROPERTY-REFERENCE.md) | Property-Namen (AAIdrive-Screens ↔ Probe ↔ Feldnachweis) |
| [DEVELOPER-RHMI.md](DEVELOPER-RHMI.md) | AM, RHMI-Shell, Lab-Menü auf der HU |
| [basic/RESEARCH-MISSION.md](basic/RESEARCH-MISSION.md) | Capability Discovery: Research State, Missions, Host-Session (Basic = Lab-Konsole) |
| [DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION.md](DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION.md) | RHMI-Whitelist, AAIdrive-`carapplications`, Evidenzstufen |
| [DEVELOPER-RHMI-EXPERIMENTS.md](DEVELOPER-RHMI-EXPERIMENTS.md) | W0–W2, Bündel-Matrix F20/Sim, AAIdrive-Spotify, RHMI-Tab |
| [DEVELOPER-SAS-MYBMW.md](DEVELOPER-SAS-MYBMW.md) | SAS-Kette für eigene Apps (Kit-Merge, Tunnel) |
| [DEVELOPER-BLUETOOTH-MYBMW-AAIDRIVE.md](DEVELOPER-BLUETOOTH-MYBMW-AAIDRIVE.md) | Wer hält BT/BCL, AAIdrive-Einstellungen, Tunnel vs. RFCOMM |
| [DEVELOPER-AUDIO-CONNECTED-A2DP.md](DEVELOPER-AUDIO-CONNECTED-A2DP.md) | **Dual Plane:** Connected/`av_*` vs. A2DP; Audits **A-2026-192** / **193** |
| [DEVELOPER-RHMI-GRAPHICS.md](DEVELOPER-RHMI-GRAPHICS.md) | DESCRIPTION, IMAGEDATA, Screen-Mirror-Muster |
| [DEVELOPER-LAB-EQUIPMENT.md](DEVELOPER-LAB-EQUIPMENT.md) | **Lab-Ausstattung:** Proxmox, Research-Host, 7T, ADB, iDriveSim, Dist/Inbox |

Geplantes Experiment-Framework (noch ohne Runner): [archive/EXPERIMENTS-PLANNED.md](archive/EXPERIMENTS-PLANNED.md).

## Labor-Betrieb

| Dokument | Inhalt |
|----------|--------|
| [DEVELOPER-LAB-EQUIPMENT.md](DEVELOPER-LAB-EQUIPMENT.md) | Hardware/Hosts/Tests (siehe auch Entwicklerleitfäden) |
| [LAB-ADB.md](LAB-ADB.md) | WLAN-ADB, Intents, Auto-Anmelden |
| [LAB-AGENT.md](LAB-AGENT.md) | `lab.mobile.agent`, Backlog BT-Parität |
| [LAB-TRANSPORT-TUNNEL.md](LAB-TRANSPORT-TUNNEL.md) | myBMW-Tunnel vs. RFCOMM, Kanal 6/10 |

## Infrastruktur

| Dokument | Inhalt |
|----------|--------|
| [INFRA-SSH-BRIDGE.md](INFRA-SSH-BRIDGE.md) | SFTP Inbox/Dist, Job-Bridge (geplant) |

## iDrive Basic

`:app-basic` und `:idrive-runtime` sind eigene Android-Module. **Lab-Debug 0.3.2 (78)** — Dist `~/idrive-lab/dist/iDriveBasic-debug.apk` (~20 MiB, SAS+ID5 im APK;
**Einstellungen → Update holen** / **iDrive Basic holen**). [7T/iDriveSim 26.12.](lab-results/lab-results-20261226-basic-7t-idrivesim-032.md) · [Changelog](basic/CHANGELOG.md) · [Cursor Remote RHMI-Lab](basic/CURSOR-REMOTE-RHMI-LAB.md) · [RHMI Lab Executor](basic/RHMI-LAB-EXECUTOR.md) · [LAB Operator 7T](basic/RHMI-LAB-OPERATOR-7T.md) · [gebündelte Assets](basic/BUNDLED-LAB-ASSETS.md) ·
[ID5-DESCRIPTION-Landkarte](basic/ID5-DESCRIPTION-MAP.md) ·
[ID5-Menü-Profile](basic/DEVELOPER-MENU-RHMI.md#id5-spotify-profile-0268) ·
[**RHMI-Gesamtbericht 24.12.**](lab-results/lab-results-20261224-rhmi-gesamtbericht.md) ·
[**#33 READY / E21d A/B**](lab-results/lab-results-20261224-f20-basic-0211-run33-ready.md) ·
[**#34 READY + View / E21e**](lab-results/lab-results-20261224-f20-basic-0212-run34-ready.md) ·
[**#35 E22 Passiv / 0.2.14 Feld**](lab-results/lab-results-20261225-f20-basic-0214-run35-e22-field.md) ·
[**25.12. 0.2.15 Tagesauswertung #35–#37**](lab-results/lab-results-20261225-f20-basic-0215-dec25-tagesauswertung.md) ·
[**25.12. `id5-basic-lab` Profil 0.2.16**](lab-results/lab-results-20261225-f20-id5-basic-lab-profile-0216.md) ·
[**E21 #30–#32**](lab-results/lab-results-20261224-f20-basic-0210-e21.md) ·
[**ID5 #25–#29**](lab-results/lab-results-20261224-f20-basic-028-id5.md) ·
[**23.12. F20-Auswertung**](lab-results/lab-results-20261223-f20-combined-tagesauswertung.md).
HU-Menü (21.12. F20): [Tagesauswertung](lab-results/lab-results-20261221-f20-basic-menu-tagesauswertung.md).  
7T+iDriveSim: [0.2.4 Regression 21.12.](lab-results/lab-results-20261221-basic-7t-idrivesim-0.2.4.md), [22.12. Sim-Lauf](lab-results/lab-results-20261222-basic-7t-idrivesim-tunnel.md), [22.12. RHMI ready](lab-results/lab-results-20261222-basic-7t-idrivesim-rhmi-menu.md), [**0.2.5 Abnahme E10–E12**](lab-results/lab-results-20261222-basic-7t-idrivesim-accept-025.md), [**24.12. 0.2.14 RHMI + SSH-Debug**](lab-results/lab-results-20261224-basic-7t-0214-sim-ssh-debug.md).  
**Simulator-Implementierung (Agent):** iDriveSim [PLAN-BASIC-RHMI-PARITAET-20261225.md](https://github.com/MPunktBPunkt/iDriveSim/blob/main/docs/PLAN-BASIC-RHMI-PARITAET-20261225.md) (24.12. Feld → Sim, 7T-Betrieb, M1–M5); [**31.12. S1–S4 Sim-Parität**](lab-results/idrivesim-parity-slices-20261231.md) (State/MISSING, PiDrive-Listen, setProperty, CDS Fahrerprofil).  
Basic Menü F20: [22.12. checkResource + AM-Regression](lab-results/lab-results-20261222-f20-basic-0.2.4-checkresource.md), [**22.12. Tagesauswertung 0.2.6.4 + AAIdrive**](lab-results/lab-results-20261222-f20-basic-tagesauswertung.md), [**23.12. AAIdrive Musik Tiefenanalyse (4× Lab-Diagnose)**](lab-results/lab-results-20261223-f20-aaidrive-music-deep-analysis.md), [**23.12. AAIdrive Sessions (9× Upload)**](lab-results/lab-results-20261223-f20-aaidrive-sessions-auswertung.md), [**22.–23.12. Felddaten-Paket + Auswertung**](lab-results/lab-results-20261223-f20-inbox-datapackage-auswertung.md), [**Tiefenanalyse 0.2.6.7 / Auto-Test**](lab-results/lab-results-20261223-f20-tiefenanalyse-0267.md) ([Rohdaten](../examples/f20-field-20261222-23/README.md)), [**30.12. AAIdrive HU Research Captures**](lab-results/lab-results-20261230-f20-aaidrive-hu-captures.md) ([Rohdaten](../examples/f20-field-20261230-aaidrive-hu-captures/README.md), [Screen Mirror HU](lab-results/lab-results-20261230-f20-aaidrive-screen-mirror-hu.md), [Cross-Capture-Forensik](lab-results/lab-results-20261230-f20-aaidrive-cross-capture-forensics.md), [Forensik R2](lab-results/lab-results-20261230-f20-aaidrive-capture-forensic-round2.md), [Capture-Forensik R2](lab-results/lab-results-20261230-aaidrive-capture-forensics-round2.md), [Screen-Mirror Logging-Audit](lab-results/lab-results-20261230-aaidrive-screen-mirror-logging-audit.md), [Screen Mirror Capture 161427](lab-results/lab-results-20261230-f20-screen-mirror-capture-161427.md), [Spotify Capture 161554](lab-results/lab-results-20261230-f20-spotify-capture-161554.md), [**End-to-End Protocol Flow**](lab-results/f20-end-to-end-protocol-flow-20261230.md)).
**Gesamtbericht 31.12. (AAIdrive-Fotos, dynamischer Inhalt, Basic 0.5.6, Mirror, Sim):** [**lab-results-20261231-gesamtbericht-f20-aaidrive-basic-sim.md**](lab-results/lab-results-20261231-gesamtbericht-f20-aaidrive-basic-sim.md).  
**01.01.2027 Basic 0.6.1 F20 Menü:** [**PiDrive #74**](lab-results/lab-results-20270101-f20-basic-0.6.1-run74-diagnose.md) · [**Fahrerprofil #75**](lab-results/lab-results-20270101-f20-basic-0.6.1-run75-fahrerprofil-diagnose.md) · [Desk Part A](lab-results/lab-results-20270101-basic-0.6.1-part-a.md).

**01.01.2027 Basic 0.6.2b F20 (113):** [**Multi-Profil + Vollbild-Mirror**](lab-results/lab-results-20270101-f20-basic-0.6.2b-field.md) — Menü #79–#81, Mirror-Status.

**0.6.2a (Desk):** [Plan & Blocker](lab-results/lab-results-20270102-basic-062-plan.md) · [Desk-Abnahme](lab-results/lab-results-20270102-basic-062-desk.md) · Vertrag: `fixtures/f20/f20-rhmi-contract.json` (noch einlegen).  
**Fahrerprofil 0.5.x:** [Implementierung](lab-results/fahrerprofil-implementation-20261231.md) · [**End-to-End-Review 31.12.**](lab-results/driver-profile-end-to-end-review-20261231.md) · [**F20-Feld 31.12. 0.5.5**](lab-results/lab-results-20261231-f20-basic-055-fahrerprofil-mirror-field.md) · [AAIdrive vs Basic Browse](lab-results/aaidrive-vs-basic-id5-browse-20261231.md) · [FAHRERPROFIL.md](basic/FAHRERPROFIL.md) · HU-Fotos [12:51](basic/screenshots/f20-field-20261231-hu-1251-fahrerprofil-drehzahl-tank.jpg) und [12:52](basic/screenshots/f20-field-20261231-hu-1252-fahrerprofil-geschwindigkeit.jpg).  
**AAIdrive HU-Fotos 31.12.:** [Durchsuchen](basic/screenshots/f20-field-20261231-hu-1225-aaidrive-durchsuchen.jpg) · [Index](basic/screenshots/README.md).  
**BimmerGestalt Screen-Mirror-Add-on (Desk 31.12.):** [A-2026-199](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/idriveconnectaddons-screenmirror-desk-2026-12) · [Code-Review](lab-results/lab-results-20261231-idriveconnectaddons-screenmirror-desk-review.md).
**F20 AUTHENTICATED** (17.12.2026): [lab-results-20261217-f20-idrive-basic-authenticated.md](lab-results/lab-results-20261217-f20-idrive-basic-authenticated.md). Store-/OEM-Freigabe bleibt offen.

- [Entwicklerhandbuch](basic/DEVELOPER-BASIC.md) — Build, Status, Update-Kanäle, Tests und Erweiterungen
- [`basic/`](basic/) — Vision, Wiederverwendbarkeit Verbindung, Soll-Module, Roadmap

## Archiv & Beispiele

- [`archive/`](archive/) — z. B. `F20-SAS-TECHNICAL-REPORT.md`, Paritäts-Backlogs (Versionen darin können veralten)
- [`examples/`](examples/) — `probe-f20-lab.json`, SAS-Referenzen, Session-Extracts