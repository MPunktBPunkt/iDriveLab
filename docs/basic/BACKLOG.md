# iDrive Basic — priorisierte Maßnahmen (Stand 2026-12-22)

Abgestimmt auf [ROADMAP](ROADMAP.md), [DEVELOPER-BASIC](DEVELOPER-BASIC.md) und Feld-Risiken.
Status: **erledigt** | **teilweise** | **offen**.

## 1. Produkt & Datenqualität

| Prio | Maßnahme | Status | Anker im Repo |
|------|----------|--------|----------------|
| 1 | Feldmessplan Rohcodes (Türen, Sitze, PDC, Gang) | offen | [Vorlage](../lab-results/lab-results-TEMPLATE-basic-f20-vehicle-codes.md), Messplan in DEVELOPER-BASIC |
| 1 | Sitz/Gurt-Grafik: Belegung vs. leer | **teilweise** | `domain/VehicleOccupancy.kt` (F20: 0 leer, 4 belegt, Gurt 1 = angelegt) |
| 1 | Verbrauch/Gang Klartext nach Feldbeweis | offen | `DriveGauges`, `BasicCdsValues` |
| 2 | Occupant-PNGs verkleinern / vereinfachen | offen | `docs/basic/assets/seat_occupant_*` |
| 1 | Tab „Menü“ Stufe 1: AM-Eintrag `lab.idrive.basic` am F20 messen (sichtbar? `am_onAppEvent`?) | erledigt | 0.2.1 + **Regression 0.2.3** — [Tagesauswertung](../lab-results/lab-results-20261221-f20-basic-menu-tagesauswertung.md) |
| 2 | Tab „Menü“ Stufe 2: RHMI nur mit freigegebenem Paket (`rhmi-authorized/`, SHA-256-Liste im Zertifikat) | teilweise | F20 **MISS→failed** in 56 ms [22.12.](../lab-results/lab-results-20261222-f20-basic-0.2.4-checkresource.md); Ursache bleibt Hypothese, W0 war `UNREADABLE` |
| 1 | 0.2.5: Menütipp → `triggerEvent`/`setData` → sichtbare HU-Änderung im Simulator | erledigt (E10–E12 SIM) | [accept-025](../lab-results/lab-results-20261222-basic-7t-idrivesim-accept-025.md) |
| 1 | W0-Digest-Matrix: `MATCH` / `NO_MATCH` / `UNREADABLE` / `NOT_AVAILABLE` | **Desk FACT** E17/E18; Assets im APK → [BUNDLED-LAB-ASSETS.md](BUNDLED-LAB-ASSETS.md) | `tools/rhmi-digest-matrix.py` |
| 1 | 0.2.6: Fahrzeugdaten und „Aktualisieren“ auf der Sim-HU | teilweise | [7T-Abnahme E13/E14](DEVELOPER-MENU-RHMI.md#abnahme-026--zwei-getrennte-läufe) ausstehend |
| 2 | CDS Capability Corpus für die 22 Basic-Properties | F20-Quellen belegt | [CDS-CORPUS](CDS-CORPUS.md); Update-Intervalle in Basic noch offen |
| 3 | Eigenes AM-Icon statt 1×1-PNG (Format am F20 offen, z. B. 48×48) | offen | `AmAppSpec.iconPng` |

## 2. Stabilität & Testbarkeit

| Prio | Maßnahme | Status | Anker |
|------|----------|--------|--------|
| 2 | JVM/Runtime-Tests in CI | **teilweise** | `.github/workflows/android.yml` → `runtime-cds-tests` |
| 2 | 7T + iDriveSim vor Dist | offen | [RELEASE-CHECKLIST](RELEASE-CHECKLIST.md), `scripts/lab-basic-idrivesim-verify.sh` |
| 2 | F20-Smoke pro relevanter 0.2.x | offen | `basic-status/`, Lab-Resultat nach Vorlage |
| 2 | Mapper-Tests | **teilweise** | `:domain`, `:feature-cds:test`, `VehicleOccupancyTest` |

## 3. Architektur (Baukasten)

| Prio | Maßnahme | Status | Anker |
|------|----------|--------|--------|
| 3 | `:feature-cds` | **teilweise** | `CdsDashboard`, Reducer, README |
| 4 | `:idrive-auth-sas` | **erledigt** | `lab.idrive.security` extrahiert; `MyBmwTunnelSas` in runtime |
| 4 | Runtime-API dokumentieren | **teilweise** | [RUNTIME-API.md](RUNTIME-API.md), `ConnectionOptions`, `sasAuthEvents` |
| 4 | Baukasten-Doku | **teilweise** | [BAUKASTEN.md](BAUKASTEN.md), [MODULES-IST.md](MODULES-IST.md) |
| 4 | Referenz-App `:app-demo` | **erledigt** | [`app-demo/README.md`](../../app-demo/README.md), `lab.idrive.demo` 0.0.1 |
| 3 | `:feature-rhmi` | **teilweise** | `AmMenuClient`, `RhmiMenuProfile`, `HuMenuState`; [DEVELOPER-MENU-RHMI.md](DEVELOPER-MENU-RHMI.md) |
| 5 | Lab → `:idrive-runtime` | offen | `ConsoleViewModel` |
| 5 | Lab-Bug: `_result_am_create` wird nie ausgewertet (`inReplyTo`/`rhmiResult` fehlen), AM nur nach RHMI `ready` | offen | `ConsoleViewModel` `followUp`/`beginAmRegistration`; Vorbild `AmMenuClient` |

## 4. Betrieb

| Prio | Maßnahme | Status |
|------|----------|--------|
| — | `publishBasicDist` + Changelog | [CHANGELOG](CHANGELOG.md) |
| — | DATENSCHUTZ vs. Diagnose-JSON | bei neuen `cds/*`-Tags prüfen |
| — | Play / OEM-Client | Roadmap Phase 2/Release |

## Empfohlene Reihenfolge

1. W0-Tool reparieren und Evidenz E7 nicht als negatives Ergebnis lesen
2. 0.2.5: bedienbare RHMI-Kette im Simulator (E10–E13)
3. CDS-Corpus für die 22 Basic-Properties, parallel
4. 0.2.6: Live-CDS im RHMI-Layout
5. F20 nur mit neuer Information (W0-Befund oder freigegebenes Paket)
6. Feld-Messplan Rohcodes und Mapper in `:domain` bleiben parallel offen