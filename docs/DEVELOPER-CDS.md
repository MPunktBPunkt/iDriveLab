# CDS (Car Data Service)

Stand: **0.4.10+** (Referenzmatrix **17.12.2026**). Feldbefund F20 nach SAS: [technology-audit A-2026-189](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/f20-idfrivelab-post-sas-cds-2026-12), [FIELD-F20-DATA.md](FIELD-F20-DATA.md), Tagesberichte [16.12.](lab-results/lab-results-20261216-f20-idrivelab-044-hu-menu-cds.md) · [17.12. CDS-Einmallese](lab-results/lab-results-20261217-f20-idrivelab-0410-cds-rhmi-tab.md).

## Was die App tut

- Sendet `cds_create`, wartet auf Handle aus `_result_cds_create`.
- **Labor (iDriveLab):** nur **`cds_getPropertyAsync`** pro Property — **kein** `cds_addPropertyChangedEventHandler` (kein Dauer-Push). Nach SAS und `cds_create` fragt die App Register **nacheinander** ab: pro Name auf `cds_onPropertyChangedEvent` warten, dann Pause (`cdsStaggerMs`, Standard **150 ms**), Timeout (`cdsPropertyWaitMs`, Standard **2500 ms**). So entlastet ihr den HU-Bus; Live-CDS für Produkte gehört in **iDrive Basic** / AAIdrive-Parity-Apps.
- Jeder Abruf nutzt Property-Name und numerisches **`ident`** (Probe `registerIdents` oder Kit-Katalog).
- HU antwortet mit `cds_onPropertyChangedEvent`; Parser schreibt **`cds.jsonl`** und aktualisiert Tab **Daten**. `{"error":401}` usw. → UI-Outcome **INVALID** (`CdsPropertyClassification`).
- Optionale Probe-Felder `cdsSubscribeIntervalMs` / `cdsSubscribeFastIntervalMs` bleiben für kompatible Dateien und andere Apps; iDriveLab ignoriert sie beim Einmal-Lesen.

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

**F20 Feld (Dez 2026):**

| Session | App | Subscribe | RESPONSE (distinct) | Anmerkung |
|---------|-----|-----------|---------------------|-----------|
| `20261215-153319` | 0.3.48 | 31 | 4 | 25× **PLACEHOLDER** (fehlende/falsche `ident`) |
| `20261216-075256` | 0.4.4 | 4 | 4 | Sim-Probe nur Kernfelder |
| **`20261216-080626`** | **0.4.5** | **264** | **179** | Kit-Katalog-Overlay + korrekte Idents; **0** PLACEHOLDER in `cds.jsonl` |
| **`20261217-074424`** | **0.4.10** | **264** (einmalig) | **167** | sequentiell `cds_getPropertyAsync`; in Git-Referenz für [Property-Matrix](DEVELOPER-CDS-PROPERTY-REFERENCE.md); neu **`vehicle.fasStatus`** |
| **`20261217-162651`** | **0.4.10** | wie oben (Wiederholung) | **167** | gleiches Profil wie `074424`; nicht separat im Repo (Inbox) |

Nach Merge der Referenz-Sessions (letzte RESPONSE gewinnt): **181** Properties mit Feldnachweis, **83** OPEN (regenerieren: `python3 scripts/sync-cds-catalog-from-kit.py`).

Kernfelder bleiben stabil: `vehicle.language`, `vehicle.country`, `driving.speedActual`, `sensors.temperatureExterior`. Mit vollem Katalog kommen u. a. **climate.***, **navigation.***, **engine.***, **driving.*** (37 Namen) dazu — siehe Status `status-20261216-080920Z.json` (`registerSummary`).

**0.4.5:** Liegt Sim-Probe auf dem Phone (`iDriveSim Dez 2026`), aber `linkProfile=vehicle-bmw`, nutzt Auto-Daten gebündeltes **`probe-f20-lab.json`** im Speicher (`LAB_DIAG cds_probe_f20_lab_overlay`) — lokale `probe.json` wird nicht überschrieben.

## Property-Liste

- **Register lesen** / **Auto-Daten** nutzen Namen aus `probe.json` (Labor: `docs/examples/probe-f20-lab.json`, Server: `~/idrive-lab/dist/probe-f20-lab.json`).
- F20-Labor-Probe (`cdsUseFullCatalog: true`): **264** Properties aus `cds-property-catalog.json` (Kit / AAIdrive-Idents). Einmal-Lesen sequenziell mit `cdsStaggerMs` / `cdsPropertyWaitMs` (ca. **1–2 min** für den vollen Katalog).
- Matrix mit Keys, Idents und Beispiel/OPEN: [DEVELOPER-CDS-PROPERTY-REFERENCE.md](DEVELOPER-CDS-PROPERTY-REFERENCE.md) (generiert via `scripts/sync-cds-catalog-from-kit.py`).
- Defaults in der App: language **83**, country **82**, speed **42**, exterior temp **78**. **VIN** ist bewusst ausgeschlossen.

## Manuelle UI

Tab **Daten**: Register erneut abonnieren, Sparklines für numerische JSON-Werte, Pins. Tab **Lab**: Schalter **Auto-Daten (CDS)** nach Verbindung.

## Später

GET ohne Subscribe, UNSUBSCRIBE, Discovery-Gruppen mit Quellenangabe — jeweils eigene Sessions zum Vergleichen. Experiment-Framework: [archive/EXPERIMENTS-PLANNED.md](archive/EXPERIMENTS-PLANNED.md).