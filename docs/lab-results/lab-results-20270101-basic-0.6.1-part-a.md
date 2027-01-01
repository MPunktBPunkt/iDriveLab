# iDrive Basic 0.6.1 — Teil A (Desk, vor F1–F7)

Stand: 2027-01-01. Basis `740e0e0` (0.6.0), Ziel `versionCode` 110.

## Review R1–R24 (Kurz)

| ID | Status | Test / Fundstelle |
|----|--------|-------------------|
| R1 | behoben | `HuActionMapTest.t1_wirePressAndMarkFromXml`, `trackedActionIds()` über `wireActionIds` |
| R2 | behoben | `AmMenuClientTest.t2`, Shell `onAction` Mark vs Press |
| R3–R5 | behoben (Desk) | `RhmiMultimediaShell`, `AmMenuClientTest.t3` |
| R6 | behoben | PiDrive-Popup nur bei Druck **198** (`AmMenuClient.ackAction`) |
| R7 | behoben | Shuffle/Repeat nur **210/213** |
| R8 | teilweise | `RhmiMultimediaPublisher` hält `previous`; kein `cancelAndJoin` bei Mark; voller Republish bei fehlendem Job noch möglich |
| R9 | behoben | `HuActionMap.fromDescriptionXml` + Profile (`Id5MenuBundle`) |
| R10 | behoben | `HuActionMapTest.t1` (256/299/… unbekannt) |
| R11 | behoben | `HuActionMapTest` classpath `/id5/ui_description.xml` |
| R12–R14 | behoben | `RhmiShellBindings.load`, debug-Overlay gelöscht, pidrive/main JSON ohne prev/next |
| R15 | behoben | `RhmiObservedStateStore` + `RhmiObservedStateStoreTest` t8_* |
| R16 | behoben | `HuActionXmlParser` + `popupHmiState`, `Id5DescriptionCatalog` 13/19 |
| R17–R18 | behoben | `HuActionMap.ID5_SPOTIFY_PRESS` (336→24, 300→15, 257→24) |
| R19 | behoben | `AmMenuClient` ACK ohne Shell wenn Aktion bekannt |
| R20 | teilweise | doppeltes `trace.transmit` in `sendCombinedActionTarget` entfernt |
| R21 | offen | `rhmiSetProperty` noch String-lastig |
| R22 | offen | ACK-Reihenfolge in `AmMenuClientTest` nicht wieder voll strikt |
| R23 | offen | keine neuen `protocol`-Decoder-Tests (T13) |
| R24 | offen | `totalRows` ≠ `numRows` in Publisher |

## Tests T1–T14

| Test | Gradle | Stand |
|------|--------|--------|
| T1 | `HuActionMapTest` | grün |
| T2 | `AmMenuClientTest.t2` | grün |
| T3 | `AmMenuClientTest.t3` | grün |
| T4–T6 | — | ausstehend |
| T7 | `AmMenuClientTest.t7` | grün |
| T8 | `RhmiObservedStateStoreTest` t8_* | grün |
| T9–T14 | — | ausstehend |

Rote Tests auf `740e0e0` wurden für T2/T3/T7/T8/T1 durch neue Assertions auf `main` abgedeckt (lokal nicht gegen 740e0e0 erneut ausgeführt).

## L0

`scripts/analyze-field-runs.py --example` — Beispiel-JSON unter `docs/examples/field-export-example.json`. Echter Export aus F1–F7 noch erforderlich.

## Feldtest F1–F7

**Nicht ausgeführt** in diesem Lauf. APK: `~/idrive-lab/dist/iDriveBasic-debug.apk` nach `publishBasicDist`.

## Nächste Schritte (0.6.2+)

HuAppHost, PiDrive-Tab mit API, Kombi-Liste, Export A10, `setProperty`/Paging A5–A6, Sim-Profil `f20-field`, dann F1–F7 und technology-audit J.