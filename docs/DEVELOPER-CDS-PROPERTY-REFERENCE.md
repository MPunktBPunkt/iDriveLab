# CDS — Property-Referenz (AAIdrive vs. iDriveLab)

Stand: **Dezember 2026**. Beschreibt **welche Fahrzeugwerte** über CDS abrufbar sind (Namen), **wie** iDriveLab sie liest, und **was am F20 bereits mit Wert belegt** ist — nicht eine vollständige Semantik aller JSON-Felder.

## Mechanismus (kurz)

Siehe [DEVELOPER-CDS.md](DEVELOPER-CDS.md): `cds_create` → `cds_getPropertyAsync(handle, ident, propertyName)` → `cds_onPropertyChangedEvent`. Ohne passenden **`ident`** liefert die HU oft **PLACEHOLDER** statt JSON-Wert.

AAIdrive nutzt dieselbe CDS-Kette (nach SAS); die Screenshots unten zeigen die **propertyName**-Keys in Rohform.

## Quellen für Property-Namen

| Quelle | Ort | Umfang |
|--------|-----|--------|
| **AAIdrive „Fahrzeuginformationen“** (Screenshots) | [iDriveSim `Pictures/aaidrive-*.jpg`](https://github.com/MPunktBPunkt/iDriveSim/tree/main/Pictures) | Was AAIdrive am F20 **anzeigen** kann (Referenz-UI, nicht unser Code) |
| **F20-Labor-Probe (ladbar)** | `examples/probe-f20-lab.json` → Server `~/idrive-lab/dist/` | **32** `registers`, nur **4** `registerIdents` gesetzt |
| **Namens-Katalog (nicht direkt ladbar)** | `examples/probe-f20-lab-catalog.json` | **~264** `registers` aus Kit/AAIdrive-Recherche — **kein** Feldnachweis pro Zeile |
| **Feldsessions iDriveLab** | `~/idrive-lab/inbox/session-20261215-153319/` u. a. | `cds.jsonl` — Outcomes **RESPONSE** / **PLACEHOLDER** |

Es gibt **kein** separates Dokument mit allen Keys **plus** dokumentiertem `ident` **plus** JSON-Schema — das ist die Lücke, die diese Datei beginnt zu schließen.

## AAIdrive-Screenshots (Auswahl)

Liegen im **iDriveSim**-Repo unter `Pictures/`:

| Bild | Inhalt |
|------|--------|
| `aaidrive-fahrzeuginformationen-uebersicht.jpg` | UI: Speed, Gang, Modus, KM-Stand, Tank, Batterie, Fenster, GPS (aufbereitet) |
| `aaidrive-fahrzeugdatenbericht-effizienz.jpg` | Verbrauch/Durchschnitt, Fahrmodus, Rohkeys inkl. `engine.*`, `driving.*`, `sensors.*` |
| `aaidrive-fahrzeugdatenbericht-engine.jpg` | Erweiterter Rohbericht: `climate.*`, `controls.*`, Fenster, Licht, Klima |
| `aaidrive-fahrzeugdatenbericht-hmi-kontext.jpg` | HMI-/Kontext-Properties (eigene Klasse) |
| `aaidrive-hu-detaillierte-fahrzeuginformationen.jpg` | HU-seitige Detailansicht |
| `aaidrive-fahrzeug-meta-f20.jpg` | Meta F20 / iDrive-Version |
| `aaidrive-fahrzeug-faehigkeiten-*.jpg` | IVA/Capability-Screens (nicht CDS-Werte) |

## Properties auf den Screenshots vs. iDriveLab

### In `probe-f20-lab.json` (32 Kernfelder) — **abonnierbar** mit iDriveLab

Viele Namen aus den Screenshots sind in der Labor-Probe. **Ident** fehlt für die meisten → F20 liefert oft **PLACEHOLDER**.

| propertyName (CDS) | AAIdrive-Screenshot | In Probe-32 | `ident` in Probe | F20 iDriveLab (15.12.) |
|--------------------|---------------------|-------------|------------------|-------------------------|
| `driving.speedActual` | Ja (Geschwindigkeit) | Ja | **42** | **RESPONSE** |
| `sensors.temperatureExterior` | Ja (Außen) | Ja | **78** | **RESPONSE** |
| `sensors.temperatureInterior` | Ja (Innen) | Ja | — | PLACEHOLDER (ohne ident) |
| `sensors.fuel` | Ja (Tank) | Ja | — | typ. PLACEHOLDER |
| `sensors.battery` | Ja | Ja | — | typ. PLACEHOLDER |
| `engine.RPMSpeed` | Ja | Ja | — | typ. PLACEHOLDER |
| `engine.info` | Ja | Ja | — | typ. PLACEHOLDER |
| `engine.temperature` | Ja | Ja | — | typ. PLACEHOLDER |
| `driving.gear` | Ja | Ja | — | typ. PLACEHOLDER |
| `driving.mode` | Ja (Comfort/Sport) | Ja | — | typ. PLACEHOLDER |
| `driving.odometer` | Ja | Ja | — | typ. PLACEHOLDER |
| `driving.parkingBrake` | Ja | Ja | — | typ. PLACEHOLDER |
| `navigation.GPSPosition` | Ja (Lat/Lon) | Ja | — | typ. PLACEHOLDER |
| `vehicle.language` / `vehicle.country` | — | Ja | **83** / **82** | **RESPONSE** |
| `climate.ACCompressor` | Ja (engine.jpg) | Nein (nur Katalog) | — | nicht in Probe-32 |
| `climate.ACMode` | Ja | Katalog | — | nicht getestet |
| `controls.windowDriverFront` | Ja (engine.jpg) | Katalog | — | nicht getestet |
| `controls.lights` / `controls.headlights` | Ja | Katalog | — | nicht getestet |
| `engine.consumption` | Ja | Katalog | — | nicht getestet |
| `driving.drivingStyle` | Ja | Katalog | — | nicht getestet |
| `driving.averageConsumption` | Ja (Effizienz-UI) | Katalog | — | nicht getestet |
| `driving.averageSpeed` | Ja | Katalog | — | nicht getestet |

**Fazit:** Wir **wissen, wie** das Lesen funktioniert (CDS + ident). Wir haben **nicht** alle AAIdrive-Screenshot-Werte am F20 mit iDriveLab als **RESPONSE** nachgewiesen — nur **vier** Kern-Idents; der Rest der Probe-32 lief in Session `153319` überwiegend **PLACEHOLDER** (A-2026-189).

### Nur im Katalog (~264 Namen)

Alle `climate.*`, `controls.*`, viele `driving.*` / `engine.*` aus `aaidrive-fahrzeugdatenbericht-engine.jpg` stehen in `probe-f20-lab-catalog.json`, können aber **ohne ident-Recherche** nicht zuverlässig in `probe-f20-lab.json` übernommen werden (max. 48 Namen pro Lauf).

## `ident` beschaffen

1. AAIdrive-/Kit-Journal oder `cds.jsonl` nach erstem **RESPONSE** mit `ident` > 0 durchsuchen.
2. In `probe-f20-lab.json` unter `registerIdents` eintragen, **Ablauf holen** auf dem Handy.
3. Feldfahrt: Session **Senden** → Zeilen in `cds.jsonl` zählen (RESPONSE vs PLACEHOLDER).

VIN-bezogene Properties bewusst ausgeschlossen ([FIELD-F20-DATA.md](FIELD-F20-DATA.md)).

## JSON-Werte

Die HU liefert oft **JSON-Objekte** als String (z. B. `sensors.fuel` → `{"range":187,"reserve":0,"tanklevel":11}`). iDriveLab zeigt Roh-JSON in der UI / Sparklines für numerische Felder. **Keine** zentrale Repo-Tabelle aller Unterfelder und Enums — dafür AAIdrive-Quelltext / Kit als Referenz (nicht kopiert in dieses Repo).

## Nächste Dokumentations-Schritte

- [ ] Matrix **ident** pro Property aus AAIdrive-Feldlauf oder Journal (einmalig, in `probe-f20-lab.json` pflegen).
- [ ] technology-audit-Claims pro Property-Gruppe (engine/climate/controls), wenn Inbox-Sessions da sind.
- [ ] Optional: Symlink oder `docs/assets/`-Kopie der `aaidrive-*.jpg` nur wenn Bilder ins iDriveLab-Repo sollen (heute: iDriveSim `Pictures/`).

## Verweise

- Operator: [FIELD-F20-DATA.md](FIELD-F20-DATA.md)
- Audit: [lab-results/lab-results-20261215-f20-authenticated-audit.md](lab-results/lab-results-20261215-f20-authenticated-audit.md)
- AAIdrive CDS-Details: [archive/AAIDRIVE-DEEP-ANALYSIS.md](archive/AAIDRIVE-DEEP-ANALYSIS.md) § CDS