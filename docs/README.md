# iDriveLab — Dokumentation

Überblick über die Repo-Doku. **Aktuelle Developer-Guides und Produktbeschreibung** liegen direkt hier; Feldbefunde und ältere Pläne sind ausgelagert.

## Beschreibung & UI

| Dokument | Inhalt |
|----------|--------|
| [IDLRIVELAB-0.4.0-UI.md](IDLRIVELAB-0.4.0-UI.md) | Lab-UI 0.4.x (Tabs, Kurven, HU-Menü) |
| [F20-CDS-DATA.md](F20-CDS-DATA.md) | CDS-Live nach SAS, Probe, Auto-Daten |

## Developer-Guides

| Dokument | Inhalt |
|----------|--------|
| [ARCHITECTURE.md](ARCHITECTURE.md) | Module, Pipeline, Sessions |
| [PROTOCOL.md](PROTOCOL.md) | BCL/Etch, Erkennung vs. Beleg |
| [SESSION-FORMAT.md](SESSION-FORMAT.md) | Inbox-Dateien |
| [SSH-RESEARCH-BRIDGE.md](SSH-RESEARCH-BRIDGE.md) | SFTP, Dist, Update holen |
| [CDS.md](CDS.md) | CDS-Lesen im Lab |
| [RHMI.md](RHMI.md) | Menü-Zeilen, RHMI-Grenzen in 0.1.x |
| [SAS-MYBMW-AUTHENTICATION-DEVELOPER-GUIDE.md](SAS-MYBMW-AUTHENTICATION-DEVELOPER-GUIDE.md) | SAS-Kette |
| [RHMI-GRAPHICS-AND-SCREEN-MIRROR-DEVELOPER-GUIDE.md](RHMI-GRAPHICS-AND-SCREEN-MIRROR-DEVELOPER-GUIDE.md) | RHMI-Grafik, setData, DESCRIPTION |
| [EXPERIMENTS.md](EXPERIMENTS.md) | Experimente (geplant) |

## Labor-Betrieb (ADB, Tunnel, Agent)

| Dokument | Inhalt |
|----------|--------|
| [LAB-ADB-IDRIVELAB.md](LAB-ADB-IDRIVELAB.md) | WLAN-ADB, Update, intents |
| [LAB-AGENT-IDRIVELAB.md](LAB-AGENT-IDRIVELAB.md) | Lab Agent auf dem Handy |
| [MYBMW-TUNNEL-VS-RFCOMM.md](MYBMW-TUNNEL-VS-RFCOMM.md) | Transportwahl F20 vs. Sim |

## Log-Auswertungen (`lab-results/`)

Chronologische **Feldbefunde**, Session-Diffs und Lab-Notizen — nicht als normative API-Doku lesen.

- [lab-results/](lab-results/) — alle `lab-results-*.md` und ausgewählte Diffs

Post-SAS-Gesamtbild (Audit): [lab-results/lab-results-20261215-f20-authenticated-audit.md](lab-results/lab-results-20261215-f20-authenticated-audit.md).  
Erster SAS-Erfolg (Referenz): [lab-results/lab-results-20261215-f20-idrivelab-046-authenticated.md](lab-results/lab-results-20261215-f20-idrivelab-046-authenticated.md).

## Archiv (`archive/`)

Ältere **F20-SAS-Berichte**, Backlogs, Standberichte und Paritäts-Notizen — historisch, können veraltete Versionszeilen enthalten.

- [archive/](archive/) — z. B. `F20-SAS-TECHNICAL-REPORT.md`, `AAIDRIVE-PARITY-BACKLOG.md`, `F20-FIRST-DRIVE.md`

## Beispiele (`examples/`)

Probes, SAS-Referenzen, Session-Extracts für Tests und Forensik.