# Lab — iDrive Basic 0.6.2c (114)

**Datum:** 2027-01-02 (Rechner)  
**Repo:** iDriveLab `main` nach Auftrag 2  
**Ziel:** Fahrerprofil-Sendelogik, Toolbar ohne Shell-Navigation, Verbrauch Ø2, E22-Listen-Sichtbarkeit.

## Schritt 1 (Export #79–#81)

| Frage | Ergebnis |
|-------|----------|
| **listIndex** 277/278/329/334/234 | #81: alle fünf; #79: ohne 277; #80: keiner (kein Listen-Traffic) |
| **Toolbar → Seiten** | #80: 198→11, 201→16, 204→12, 207→18 (bestätigt Regression P10) |
| **336** | nein (alle drei) |
| **283/284** | — |
| **Event 146** | nein |
| **456-Latenz #80** | med 205 ms, p95 284 ms, max inflight 12 |
| **329 false** | #79: 7, #81: 10 |

Details: [Feldbericht 0.6.2b](lab-results-20270101-f20-basic-0.6.2b-field.md) (korrigiert: **451** Spielzeit, **637** Kombi-Text).

## P1–P16 · Tests

| ID | Maßnahme | Test / Beleg |
|----|----------|----------------|
| P1 | Orchestrator: letzter **gesendeter** Stand, 250 ms / 600 ms Pedal | `FahrerprofilLiveSendOrchestratorTest` |
| P2 | `sendLiveSetData` wartet auf `_result_rhmi_setData` (2 s) | `AmMenuClient.sendLiveSetData` |
| P3/P4 | Bewegung 500 ms / Pedal-Hold 600 ms | Orchestrator |
| P5 | Invert in `BasicPrefs`, HU-Payload | `CarService` + `fahrerprofilId5LivePayload` |
| P6 | Getrennte `DriverGForceRenderer` (HU vs. Vorschau) | `DriverGForcePanel` / `CarService` |
| P7 | `state24Focused` aus `rhmi_onHmiEvent` | `AmMenuClient.updateFahrerprofilState24Focus` |
| P8 | Texte nach Bild, gedrosselt | Orchestrator `throttledTexts` |
| P9 | 636/637 nicht mehr für Pedale | `FahrerprofilRhmi` + Orchestrator-Filter |
| P10 | `FAHRERPROFIL_PRESS` nur 336; `DriverHuController` ACK | `HuActionMapTest`, `DriverHuController` |
| P11 | `ScrollableTabRow` | `DriverProfileBody` |
| P12 | `values-en` Driver-Strings | `check-basic-release` (SDK-JVM) |
| P13 | `privacy-scan.sh` → `docs/**`, `exiftool` Pflicht | Skript |
| P14 | T2–T8 7T | **offen** (kein JDK/ADB in dieser Session) |
| P15 | `consumption2L100` überall Fahrt-Ø | `FahrerprofilRhmiTest`, Trip-Modelle |
| P16 | E22: Property VISIBLE 60/82/84; 3 Demo-Zeilen 530/570 | `ensureE22ListVisibility`, `RhmiId5MenuLab` |

## Lab T1–T9

| Test | Status |
|------|--------|
| T1–T9 | nicht ausgeführt (Host: kein `javac`, 7T nicht angebunden) |

## Offen (Auftrag 3+)

- Voller `DriverHuController`: Symbole/Texte 464–475, Property disable 644/646, Motor-Kachel-JPEG, Nullpunkt/Spitze, 447-Rückmeldung.
- `DRIVER_PEDAL`-Feldcounter und `imageBytes` im Menü-Export.
- 161554-Spaltenvergleich 530/570 (Aufzeichnung nicht im Repo).
- Feld F1–F10 (Martin).