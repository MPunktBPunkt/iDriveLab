# iDrive Basic — Einstieg

Ziel: eine **schlanke Basis-App** und ein **modulares Baukastensystem**, auf dem iDriveLab-Forschung und spätere Produktideen aufsetzen — ohne jedes Mal die 3000+ Zeilen `ConsoleViewModel` zu duplizieren.

**Aktueller Stand (Dez. 2026):** [Entwicklerhandbuch **0.1.17**](DEVELOPER-BASIC.md) —
myBMW-Tunnel, Etch-SAS (`MyBmwTunnelSas`), fünf CDS-Livewerte, Burger-UI mit
Rundinstrumenten (260 km/h / 6000 U/min), Debug-SFTP (Theme + Diagnose-Upload).
UI-Referenz: [mockup-drive-ui.jpg](mockup-drive-ui.jpg). F20-Live (18.12.2026, **0.1.16**): [Tank/Reichweite](f20-field-20261218-app-tank.jpg), [Instrumente](f20-field-20261218-app-gauges.jpg); Kombi [f20-field-20261218-cluster.jpg](f20-field-20261218-cluster.jpg). Älter: [screenshot-20261217-drive-tab.jpg](screenshot-20261217-drive-tab.jpg). Zifferblätter (Quelle): [gauge_rpm_dial.png](gauge_rpm_dial.png), [gauge_speed_dial.png](gauge_speed_dial.png); Fahrzeug (Top-Down): [vehicle_hero_source.png](vehicle_hero_source.png); Fahrt-Tab (Front): [drive_car_front_source.png](drive_car_front_source.png).
**F20:** AUTHENTICATED + Tunnel **4007** (17.12. **0.1.10**, 18.12. **0.1.16** mit Live-CDS): [lab-results-20261217-f20-idrive-basic-authenticated.md](../lab-results/lab-results-20261217-f20-idrive-basic-authenticated.md), Dual-Fahrt mit Lab: [lab-results-20261218-f20-basic-idrivelab-dual-upload.md](../lab-results/lab-results-20261218-f20-basic-idrivelab-dual-upload.md).  
**Sim:** [lab-results-20261217-basic-7t-idrivesim-tunnel.md](../lab-results/lab-results-20261217-basic-7t-idrivesim-tunnel.md).
Planungsdokumente unten = Zielbild (teils älter als Lab **0.4.13**).

## Lesereihenfolge

| Dokument | Inhalt |
|----------|--------|
| [VISION.md](VISION.md) | Was „Basic“ ist und was nicht, Zielbild für Bausteine |
| [CONNECTION-REUSE.md](CONNECTION-REUSE.md) | Ist der Verbindungsanteil heute wiederverwendbar? |
| [MODULE-GRAPH.md](MODULE-GRAPH.md) | Soll-Module, Grenzen, Abhängigkeiten |
| [ROADMAP.md](ROADMAP.md) | Phasen von Jetzt → extrahierter Core → Basic-App → Plugins |

Normative Technik der bestehenden App: [../DEVELOPER-ARCHITECTURE.md](../DEVELOPER-ARCHITECTURE.md), SAS [../DEVELOPER-SAS-MYBMW.md](../DEVELOPER-SAS-MYBMW.md), Transport [../LAB-TRANSPORT-TUNNEL.md](../LAB-TRANSPORT-TUNNEL.md).

Für neue Features zuerst den [Erweiterungsvertrag](DEVELOPER-BASIC.md#erweiterungen)
lesen. Der Lab-Client bleibt eine eigene Anwendung.