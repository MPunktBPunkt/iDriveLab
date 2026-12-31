# iDrive Basic — Einstieg

Ziel: eine **schlanke Basis-App** und ein **modulares Baukastensystem**, auf dem iDriveLab-Forschung und spätere Produktideen aufsetzen — ohne jedes Mal die 3000+ Zeilen `ConsoleViewModel` zu duplizieren.

**Quellstand (Dez. 2026):** Lab-APK **0.3.1** — [Release-Notiz 26.12.](../lab-results/lab-results-20261226-basic-031-release.md)
(Vollbild M1, **Update holen**, Debugkanal Lab-RPC, [Cursor-Remote-Lab](CURSOR-REMOTE-RHMI-LAB.md)).
Zuvor: [Profil `id5-basic-lab` (Desk)](../lab-results/lab-results-20261225-f20-id5-basic-lab-profile-0216.md),
[Tagesauswertung 25.12.](../lab-results/lab-results-20261225-f20-basic-0215-dec25-tagesauswertung.md),
[ID5-DESCRIPTION-Landkarte](ID5-DESCRIPTION-MAP.md),
[F20-Feldtest](DEVELOPER-MENU-RHMI.md#f20-feldtest),
[Multimedia-Referenz-Shell (Debug)](DEVELOPER-MENU-RHMI.md#multimedia-shell-0267),
[Entwicklerhandbuch](DEVELOPER-BASIC.md) (normativ),
Menü-[Deep Logging](DEVELOPER-MENU-RHMI.md#deep-logging-0264) für F20/iDriveSim-Feldtests,
[Baukasten — neue App](BAUKASTEN.md), [Module Ist](MODULES-IST.md), [Changelog](CHANGELOG.md),
[Backlog](BACKLOG.md), [Release-Checkliste](RELEASE-CHECKLIST.md).
myBMW-Tunnel (Accessory-first), Etch-SAS (`MyBmwTunnelSas`), **22** CDS-Properties in
acht Gruppen, Drawer **Fahrt** / **Fahrzeug** / optional **Experte** / **Menü** / **Einstellungen**, Debug-SFTP.
Minimales Muster: **[`:app-demo`](../../app-demo/)** (`lab.idrive.demo`)
(Theme + Diagnose-Upload). Gradle-Modul **`:idrive-runtime`** teilt Tunnel, Etch-Reader und
OEM-SAS mit dem Lab-Client.

| Medien | Ort |
|--------|-----|
| Drawable-Quellen (PNG) | [`assets/`](assets/README.md) |
| Mockups & Feld-Screenshots | [`screenshots/`](screenshots/) |

UI-Referenz: [mockup-drive-ui.jpg](screenshots/mockup-drive-ui.jpg).
F20-Live (18.12.2026, **0.1.16** Build): [Tank/Reichweite](screenshots/f20-field-20261218-app-tank.jpg),
[Instrumente](screenshots/f20-field-20261218-app-gauges.jpg),
[Kombi](screenshots/f20-field-20261218-cluster.jpg).
F20-HU (31.12.2026, AAIdrive): [Apps](screenshots/f20-field-20261231-hu-1225-aaidrive-apps.jpg),
[Durchsuchen](screenshots/f20-field-20261231-hu-1225-aaidrive-durchsuchen.jpg),
[Spotify](screenshots/f20-field-20261231-hu-1224-aaidrive-spotify-now-playing.jpg),
[Audible](screenshots/f20-field-20261231-hu-1223-aaidrive-audible-now-playing.jpg).
F20-HU (31.12.2026, Fahrerprofil): [Drehzahl/Tank](screenshots/f20-field-20261231-hu-1251-fahrerprofil-drehzahl-tank.jpg),
[Geschwindigkeit](screenshots/f20-field-20261231-hu-1252-fahrerprofil-geschwindigkeit.jpg).
F20-HU (29.12.2026, **0.4.2**): [PiDrive Lab · DEMO](screenshots/f20-field-20261229-hu-1556-pidrive-lab-demo.jpg),
[FM Sender 1](screenshots/f20-field-20261229-hu-1556-fm-sender-1-cover.jpg),
[Aktionen](screenshots/f20-field-20261229-hu-1652-aktionen.jpg)
([Feldbericht 0.4.2](../lab-results/lab-results-20261229-f20-basic-042-e22-pidrive-debug-field.md),
[Abend 0.4.3 PiDrive](../lab-results/lab-results-20261229-f20-basic-043-pidrive-evening-field.md)).
F20-HU (31.12.2026, **0.5.5** Fahrerprofil): [Drehzahl/Tank](screenshots/f20-field-20261231-hu-1251-fahrerprofil-drehzahl-tank.jpg),
[Geschwindigkeit](screenshots/f20-field-20261231-hu-1252-fahrerprofil-geschwindigkeit.jpg)
([Feldbericht 0.5.5](../lab-results/lab-results-20261231-f20-basic-055-fahrerprofil-mirror-field.md), [FAHRERPROFIL.md](FAHRERPROFIL.md) §10).
F20-HU (25.12.2026, **0.2.15**): [Lab Static Shell](screenshots/f20-field-20261225-hu-1438-lab-static-shell.jpg),
[hello world + Cover](screenshots/f20-field-20261225-hu-1443-hello-world-cover.jpg),
[Lab Shell](screenshots/f20-field-20261225-hu-1449-lab-shell-cover.jpg),
[Playlist-Icons](screenshots/f20-field-20261225-hu-1453-playlist-icons.jpg),
[Suchfokus](screenshots/f20-field-20261225-hu-1453-search-focus.jpg).
Älter: [screenshot-20261217-drive-tab.jpg](screenshots/screenshot-20261217-drive-tab.jpg).

**F20:** AUTHENTICATED + Tunnel **4007** (17.12. **0.1.10**, 18.12. **0.1.16** mit Live-CDS):
[lab-results-20261217-f20-idrive-basic-authenticated.md](../lab-results/lab-results-20261217-f20-idrive-basic-authenticated.md),
Dual-Fahrt mit Lab:
[lab-results-20261218-f20-basic-idrivelab-dual-upload.md](../lab-results/lab-results-20261218-f20-basic-idrivelab-dual-upload.md).
**Sim:** [lab-results-20261217-basic-7t-idrivesim-tunnel.md](../lab-results/lab-results-20261217-basic-7t-idrivesim-tunnel.md).

Planungsdokumente unten = Zielbild und Extraktionspfad (teilweise älter als der
ausgelieferte MVP). Dist / Release **0.2.16**: [CHANGELOG](CHANGELOG.md), Lab-App-Stand [docs/README.md](../README.md).

## Lesereihenfolge

| Dokument | Inhalt |
|----------|--------|
| [VISION.md](VISION.md) | Was „Basic“ ist und was nicht, Zielbild für Bausteine |
| [CONNECTION-REUSE.md](CONNECTION-REUSE.md) | Ist der Verbindungsanteil heute wiederverwendbar? |
| [MODULE-GRAPH.md](MODULE-GRAPH.md) | Soll-Module, Grenzen, Abhängigkeiten |
| [ROADMAP.md](ROADMAP.md) | Phasen von Jetzt → extrahierter Core → Basic-App → Plugins |
| [BAUKASTEN.md](BAUKASTEN.md) | Neue App: Gradle, SAS, CDS, ohne Lab |
| [MODULES-IST.md](MODULES-IST.md) | Welches Modul enthält was (heute) |
| [RUNTIME-API.md](RUNTIME-API.md) | `IdriveConnection`, `:feature-cds`, `:idrive-auth-sas` |
| [BACKLOG.md](BACKLOG.md) | Priorisierte Produkt- und Baukasten-Maßnahmen |
| [ID5-DESCRIPTION-MAP.md](ID5-DESCRIPTION-MAP.md) | States, Shell-Modelle, Toolbar-Action-IDs der akzeptierten DESCRIPTION |
| [RHMI-PROTOCOL-REFERENCES.md](RHMI-PROTOCOL-REFERENCES.md) | BMWConnectedAnalysis (**A-2026-196** Inventory + A-2026-194/195); ACK, LISTINDEX, Properties |
| [PIDRIVE-CAPABILITY-LAB.md](PIDRIVE-CAPABILITY-LAB.md) | PiDrive 0.4.x: Technik, Execution Layer, Missionen, Evidenz |
| [PIDRIVE-REGISTRATION-FLOW.md](PIDRIVE-REGISTRATION-FLOW.md) | Registrierung, ACK/Ladekreis, AAIdrive-Abgleich, Demo-Inhalte |
| [FAHRERPROFIL.md](FAHRERPROFIL.md) | CDS-Fahrerprofil (Live, Fahrt, Verbrauch, Technik), Evidence |
| [RHMI-LIST-MECHANICS.md](RHMI-LIST-MECHANICS.md) | Listen DATA/PROPERTY/ACTION; **570 @ hmiState 18**; view-spezifische Spalten (**A-2026-198**) |
| [RHMI-SCREEN-MIRROR-F20.md](RHMI-SCREEN-MIRROR-F20.md) | F20 Mirror vier Ebenen; Handle 26; Frame-Transport **UNKNOWN** |
| [AAIDRIVE-RESEARCH-CAPTURE.md](AAIDRIVE-RESEARCH-CAPTURE.md) | labdbg `BINARY_PAYLOAD`, Logger-Grenzen, Capture-Bundles |
| [RHMI-OBSERVED-STATE-MACHINE.md](RHMI-OBSERVED-STATE-MACHINE.md) | Requested vs observed state; ACK_SENT ≠ HU accept |
| [RHMI-EVIDENCE.md](RHMI-EVIDENCE.md) | Evidenz-IDs E1–E29 |
| [E22-ACTION-RESEARCH.md](E22-ACTION-RESEARCH.md) | Nächste Feldläufe #38/#39 |
| [ID5-BASIC-LAB-PROFILE.md](ID5-BASIC-LAB-PROFILE.md) | Profil `id5-basic-lab` (Demo/Monitor, getrennt von E22) |
| [ID5-MIRROR-LAB-PROFILE-CONCEPT.md](ID5-MIRROR-LAB-PROFILE-CONCEPT.md) | Konzept Profil `id5-mirror-lab`: Live-JPEG, Phasen A–C, getrennt von E22 und `id5-basic-lab` |
| [ID5-VOLLBILD-TAB-SPEC.md](ID5-VOLLBILD-TAB-SPEC.md) | Stufen V0–V2 Transport (nach AAIdrive-Forensic Review) |
| [ID5-VOLLBILD-PLAN.md](ID5-VOLLBILD-PLAN.md) | **Neuplanung 29.12.** — eigener Menüeintrag, `id5-mirror-lab`, Phasen FS-0–FS-4 |
| [ID5-VOLLBILD-UI-SPEC.md](ID5-VOLLBILD-UI-SPEC.md) | Tab „Vollbild“ Bedienung und Zustände (Debug-APK) |
| [Screen-Mirror Forensic Review](../lab-results/lab-results-20261226-aaidrive-screen-mirror-forensic-review.md) | AAIdrive/Add-on vs. F20 vs. A-2026-188 — keine Tab-Implementierung |

Normative Technik der bestehenden App: [../DEVELOPER-ARCHITECTURE.md](../DEVELOPER-ARCHITECTURE.md), SAS [../DEVELOPER-SAS-MYBMW.md](../DEVELOPER-SAS-MYBMW.md), Transport [../LAB-TRANSPORT-TUNNEL.md](../LAB-TRANSPORT-TUNNEL.md).

Für neue Features zuerst den [Erweiterungsvertrag](DEVELOPER-BASIC.md#erweiterungen)
lesen. Der Lab-Client bleibt eine eigene Anwendung.