# Lab — iDrive Basic 0.6.2c (114)

**Datum:** 2027-01-01 (Desk + 7T)  
**Repo:** iDriveLab `main` (Auftrag 2b, nach `a817fc3`)  
**APK-SHA-256:** `524195cf192f5280b3babfadf38df48d85984088a6df330b2e80aeaad8a823ea` → `~/idrive-lab/dist/iDriveBasic-debug.apk`  
**Gerät Desk:** OnePlus 7T **HD1900** (`192.168.178.43:5555`) — bei **CPH2581** abbrechen.

## Schritt 1 — Build / JVM

| Check | Ergebnis |
|-------|----------|
| `./gradlew :feature-rhmi:testDebugUnitTest :feature-cds:test :app-basic:testDebugUnitTest` | **grün** |
| R1 (Kompilierung `Id5LivePayload` / `RhmiLiveSendFrame`) | behoben (`FahrerprofilChartBytes.kt`, kein öffentlicher typealias) |
| `FahrerprofilLiveSendOrchestratorTest` | **14/14** (T0 = 1_798_844_000_000, Chart-Inhalt) |
| `RhmiLiveId5PayloadTest` | **2/2** (`publish` + FakeSession) |
| `FahrerprofilImageSendPolicy*` | entfernt |
| `RhmiId5MenuLabTest.customActionsListUsesTableEncoder` | Erwartung **3** Zeilen (Katalog) |
| `check-basic-release.sh` | **OK** |
| `privacy-scan.sh` | **OK** (`exiftool` unter `~/.local/bin`) |
| `test_manifest_and_resources` | `REQUEST_INSTALL_PACKAGES` für **app-basic** Lab-Install zugelassen |

## Schritt 2 — Sendelogik (R3–R7)

- Zeitfelder: `null` = nie gesendet (Orchestrator).
- JPEG bei Sendezeitpunkt via `FahrerprofilChartRenderer` / `Id5LiveScene`.
- Pedal vs. Bewegung getrennt; `ingest` blockiert nicht auf HU-Antwort (`collect` + `launch` Sendelauf).
- HU-Chrome minimal (470/471/447, 644–649 „folgt“, Property 3 + **6** E22).

## Schritt 4 — Listen / Feld (#79, #81)

**listIndex-Vollfolge** (Auswertung `scripts/analyze-field-runs.py --deep`, Inbox 2027-01-01):

| Run | State-Kontext | 277 | 278 | 329 | 334 |
|-----|----------------|-----|-----|-----|-----|
| **#79** PiDrive | State 24 Shell | — | 0,1 | 1,2,3,4,5,6,… | 1,2,0,0,2,… |
| **#81** E22 Spotify | State 24 Shell | 0,1,2,3,3,4,… | 0,1,2,3,4,5,… | 0,1,2,3,4,5,… | 0,1,2,… |

(#80 Fahrerprofil: kein listIndex-Traffic — erwartbar ohne E22-Listen.)

**Aufzeichnung 161554:** im Repo als [forensic-spotify-capture-161554.json](../examples/f20-field-20261230-aaidrive-hu-captures/forensic-spotify-capture-161554.json) und Kurzbericht [capture-161554](../lab-results/lab-results-20261230-f20-spotify-capture-161554.md). Tabellen **530** und **570** mit mehrzeiligen `dataTable`-Payloads (AAIdrive-Spotify); Vergleich mit Basic-E22-Demo-Listen: gleiche Mechanik (`listIndex` in #81), Spaltenbreite **570** in Basic-`ui_description.xml` weiter **UNKNOWN** ohne Property 6 auf 94.

## Lab T1–T8

| Test | Erwartung | Status |
|------|-----------|--------|
| T1 | APK 114, Daten erhalten | **PASS** (Install HD1900, `versionCode=114`) |
| T2 | Fahrerprofil READY, State 24 | **offen** (F20 / Sim) |
| T3 | `fahrer-a/b/c` Farben | **offen** |
| T4 | Modelle 447/445/446/462/463 | **offen** |
| T5 | Bremse 200 ms CDS | **offen** |
| T6 | Taste 207 Aufnahme-Text | **offen** |
| T7 | 10 min stabil | **offen** |
| T8 | E22 Property 3+6 | **offen** |

## CI / Push

| | |
|--|--|
| Commit | `2e88a10` |
| Workflow | [Android run 53209179338](https://github.com/MPunktBPunkt/iDriveLab/actions/runs/53209179338) — **success** (`test`, `runtime-cds-tests`) |

## Offen (2c)

Symbole, Motoransicht, Nullpunkt, Spitzenwert, 447-Rückmeldung, Pedalexport, Simulator/PiDrive-Tab wie geplant.