# iDrive Basic — Einstieg

Ziel: eine **schlanke Basis-App** und ein **modulares Baukastensystem**, auf dem iDriveLab-Forschung und spätere Produktideen aufsetzen — ohne jedes Mal die 3000+ Zeilen `ConsoleViewModel` zu duplizieren.

**Aktueller Stand:** [Entwicklerhandbuch für Basic 0.1.0](DEVELOPER-BASIC.md).
UI-Referenz (Ziel): [1797535851072.jpg](1797535851072.jpg). App-Stand: [Screenshot_2026-12-17-21-30-15-82_a3e7323d69232834b75caca822113d52.jpg](Screenshot_2026-12-17-21-30-15-82_a3e7323d69232834b75caca822113d52.jpg).
Die Module `:app-basic` und `:idrive-runtime` existieren. Ein freigegebener
Anmeldeclient für die eigene App-ID und die Fahrzeugabnahme fehlen noch.
Die folgenden Planungsdokumente beschreiben das Zielbild aus der Zeit von Lab 0.4.2.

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