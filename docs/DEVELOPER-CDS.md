# CDS (Car Data Service)

Stand: **0.4.2**. Feldbefund F20 nach SAS: [technology-audit A-2026-189](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/f20-idfrivelab-post-sas-cds-2026-12), [FIELD-F20-DATA.md](FIELD-F20-DATA.md).

## Was die App tut

- Sendet `cds_create`, wartet auf Handle aus `_result_cds_create`.
- **Subscribe:** `cds_getPropertyAsync` mit Property-Name und numerischem **`ident`** (aus Probe `registerIdents` oder App-Defaults).
- HU antwortet mit `cds_onPropertyChangedEvent`; Parser schreibt Zeilen in **`cds.jsonl`** und aktualisiert die UI (Tab **Daten**).
- Intervall: `cdsSubscribeIntervalMs` in `probe.json` (Standard **1000 ms**).

Kein Schreiben von Fahrzeugwerten aus der App, bevor ein Mitschnitt die Form gezeigt hat.

## Beobachtungsmodell

Jede Zeile bzw. UI-Zeile kann `ident`, `propertyName`, `outcome`, `evidence`, `timestamp` tragen.

`outcome` (keine Pass/Fail-Skala):

| Outcome | Bedeutung |
| --- | --- |
| `RESPONSE` | Wert in der Antwort |
| `PLACEHOLDER` | Slot aktiv, noch kein Wert (häufig bei unbekanntem `ident`) |
| `NO_RESPONSE` | Timeout / keine passende Zeile |
| `REJECTED` / `INVALID` | HU lehnt ab |
| `UNKNOWN` | Nicht klassifiziert |

Am F20 (Session `153319`, Dez 2026): viele **PLACEHOLDER**, vier Kern-Properties mit **RESPONSE** (`vehicle.language`, `vehicle.country`, `driving.speedActual`, `sensors.temperatureExterior`).

## Property-Liste

- **Register lesen** / **Auto-Daten** nutzen Namen aus `probe.json` (Labor: `docs/examples/probe-f20-lab.json`, Server: `~/idrive-lab/dist/probe-f20-lab.json`).
- F20-Labor-Probe (`cdsUseFullCatalog: true`): **264** Properties aus `cds-property-catalog.json` (IDriveConnectKit `CDSProperty.kt`, gleiche Idents wie AAIdrive). Subscribe in Blöcken à **48** Etch-Paare.
- Matrix mit Keys, Idents und Beispiel/OPEN: [DEVELOPER-CDS-PROPERTY-REFERENCE.md](DEVELOPER-CDS-PROPERTY-REFERENCE.md) (generiert via `scripts/sync-cds-catalog-from-kit.py`).
- Defaults in der App: language **83**, country **82**, speed **42**, exterior temp **78**. **VIN** ist bewusst ausgeschlossen.

## Manuelle UI

Tab **Daten**: Register erneut abonnieren, Sparklines für numerische JSON-Werte, Pins. Tab **Lab**: Schalter **Auto-Daten (CDS)** nach Verbindung.

## Später

GET ohne Subscribe, UNSUBSCRIBE, Discovery-Gruppen mit Quellenangabe — jeweils eigene Sessions zum Vergleichen. Experiment-Framework: [archive/EXPERIMENTS-PLANNED.md](archive/EXPERIMENTS-PLANNED.md).