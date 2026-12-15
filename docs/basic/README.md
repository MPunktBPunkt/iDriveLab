# iDrive Basic — Planungsmappe

Ziel: eine **schlanke Basis-App** und ein **modulares Baukastensystem**, auf dem iDriveLab-Forschung und spätere Produktideen aufsetzen — ohne jedes Mal die 3000+ Zeilen `ConsoleViewModel` zu duplizieren.

Stand der Überlegungen: **Dezember 2026** (App **0.4.2**). Hier ist **Planung**, keine implementierte `:idrive-basic`-APK.

## Lesereihenfolge

| Dokument | Inhalt |
|----------|--------|
| [VISION.md](VISION.md) | Was „Basic“ ist und was nicht, Zielbild für Bausteine |
| [CONNECTION-REUSE.md](CONNECTION-REUSE.md) | Ist der Verbindungsanteil heute wiederverwendbar? |
| [MODULE-GRAPH.md](MODULE-GRAPH.md) | Soll-Module, Grenzen, Abhängigkeiten |
| [ROADMAP.md](ROADMAP.md) | Phasen von Jetzt → extrahierter Core → Basic-App → Plugins |

Normative Technik der bestehenden App: [../DEVELOPER-ARCHITECTURE.md](../DEVELOPER-ARCHITECTURE.md), SAS [../DEVELOPER-SAS-MYBMW.md](../DEVELOPER-SAS-MYBMW.md), Transport [../LAB-TRANSPORT-TUNNEL.md](../LAB-TRANSPORT-TUNNEL.md).

## Kurzantwort (Executive)

| Frage | Antwort |
|-------|---------|
| Verbindung wiederverwendbar? | **Teilweise:** `:protocol`, `:capture`, `ResearchLink` + Transports sind klar getrennt; **Steuerung und SAS/CDS/RHMI** hängen an `ConsoleViewModel` im `:app`. |
| Schon „Basic-App“-fähig? | **Nein** als eigenes Produkt — fachlich ja (Tunnel + SAS + Etch funktionieren am F20), strukturell **ein** Monolith-ViewModel. |
| Baukasten jetzt starten? | **Ja in der Planung**; Umsetzung beginnt mit **Core-Extraktion** (Link + Auth-State-Machine), nicht mit einer zweiten Voll-UI. |

Nächster sinnvoller Code-Schritt (wenn gewünscht): Phase 1 in [ROADMAP.md](ROADMAP.md) — Modul `:link-core` oder `:idrive-runtime` ohne Compose.