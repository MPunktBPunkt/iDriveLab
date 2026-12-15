# F20 — Fahrzeugdaten auslesen (CDS / Capabilities)

Stand: **15. Dezember 2026** · App **0.4.0+** (Kurven unter Tab **Daten**)

Nach **AUTHENTICATED** am myBMW-Tunnel kann iDriveLab Fahrzeug- und HU-Daten über **CDS** (Car Data Service) und **RHMI Capabilities** lesen.

## Was geht heute?

| Mechanismus | Inhalt | Zyklisch? |
|-------------|--------|-----------|
| **`rhmi_getCapabilities`** | ~**176** Merkmale (F20-Typ, Display, RHMI-Features) → `capabilities.json` in der Session | Einmal pro Anfrage (Auto-Daten nach SAS optional) |
| **CDS `cds_getPropertyAsync` + Subscribe** | Konkrete JSON-Werte (`vehicle.language`, `driving.speedActual`, …) | **Ja** — HU sendet `cds_onPropertyChangedEvent` im Intervall (`cdsSubscribeIntervalMs` in `probe.json`, Standard **1000 ms**) |
| **Menü / AM** | Medienlisten-Eintrag „iDriveLab“ | Kein Live-Tacho |

**Nicht alles auf einmal:** Pro `probe.json` maximal **48** CDS-Property-Namen (F20-Laborliste: 32 Kernfelder). Der Katalog `docs/examples/probe-f20-lab-catalog.json` listet hunderte Namen — nur Teilmengen mit korrektem **`ident`** liefern zuverlässig Werte.

## Korrekte CDS-`ident`-Werte

Die HU erwartet pro Property einen numerischen **`ident`** (AAIdrive / Kit). Ohne passenden `ident` kommt oft `ident 0` oder leere Antworten.

- Bekannte Defaults in der App: `vehicle.language` **83**, `vehicle.country` **82**, `driving.speedActual` **42**, `sensors.temperatureExterior` **78**.
- **`probe-f20-lab.json`** (Server: `~/idrive-lab/dist/`) kann `registerIdents` erweitern — Werte aus Feldsessions oder AAIdrive-Journal ableiten.
- **VIN** ist bewusst ausgeschlossen.

## Operator-Ablauf (F20)

1. myBMW-Tunnel, **Auto-Anmelden** + **Auto-Daten (CDS)** an (**0.3.48**, Verbindung-Tab).
2. Optional: **F20-Labor-Probe holen** (lädt aktuelle `probe-f20-lab.json` vom Server).
3. Nach **AUTHENTICATED**: Auto-Daten startet Capabilities + CDS-Subscribe; Werte im Tab **Kontext** / Register-Tabelle.
4. Session **Senden** → `cds.jsonl` + `events.jsonl` auf dem Research-Host.

Manuell: Tab **Kontext** → **Register abfragen** (erneut subscribe) oder **Capabilities**.

## Grenzen

- Kein vollständiger „alle Sensoren“-Dump ohne erweiterte `registerIdents`-Recherche.
- **Rhmi_getCapabilities** nach SAS liefert am F20 oft eine große Map; vor SAS ist *param handle invalid* normal.
- Zyklisches Lesen = **HU-Push** im Subscribe-Intervall, kein Polling durch die App.

## Verweise

- [lab-results/lab-results-20261215-f20-authenticated-audit.md](lab-results/lab-results-20261215-f20-authenticated-audit.md) — **Gesamt-Audit** (SAS, Tunnel, CDS, RHMI)
- [lab-results/lab-results-20261215-f20-idrivelab-046-authenticated.md](lab-results/lab-results-20261215-f20-idrivelab-046-authenticated.md)
- Sessions `151750` / `151938` (CDS-Live nach SAS, 15.12. Nachmittag)
- [archive/F20-FIRST-DRIVE.md](archive/F20-FIRST-DRIVE.md)