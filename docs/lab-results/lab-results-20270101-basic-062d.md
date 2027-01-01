# Lab — iDrive Basic 0.6.2d (115)

**Datum:** 2027-01-01  
**Basis:** `584a5b2` + `pedalanzeige-0.6.2d.patch` (Pedal-Hold, CDS-Lebendigkeit, Aufnahme-Chrome)

| | |
|--|--|
| **APK-SHA-256** | `cbd83f4a69b20185a047500ddf9d70ce1366b212562851e1173c9ffdc05810eb` |
| **Dist** | `~/idrive-lab/dist/iDriveBasic-debug.apk` |

## Patch S1–S5

Getrennte Bremse/Kupplung-Hold (nicht durch Bewegungsbilder verlängert), Latch für Kurz-Antippen, `onImageDispatched` vor HU-Antwort, `conflate` ohne `distinctUntilChanged`, `resendNeeded` nach Timeout/NotSent.

## Tests

| Suite | Ergebnis |
|-------|----------|
| `FahrerprofilLiveSendOrchestratorTest` | **18/18** (+4 Regressionen) |
| `RhmiLiveId5PayloadTest` | **4/4** (inkl. `publish` S1/S4) |
| `FahrerprofilHuOverlayTest` | **2/2** (Telefon-Aufnahme, 447-Timeout) |
| `check-basic-release.sh` / `privacy-scan.sh` | **OK** |

## Aufnahme (Schritt 2)

`recordingActive` in `startDriverTrip`/`stopDriverTrip`; 470/471 über Live-Payload; 447-Feedback per 250-ms-Tick auch ohne CDS; Toolbar **645** disabled; 466 „Ansicht (folgt)“.

## Feld listIndex (#79, #81)

Vollständige Folgen (Inbox 2027-01-01, `scripts/lib/field_run_timeline.py`): **#79** 278→`0,1`; 329→`1…6+`; 334→`1,2,0,0,2…`; **#81** 277/278/329→`0…5+`; 334→`0,1,2`. Toolbar→Seite (Event 1/11): #79 201→16, 204→12, 207→18; #81 198→11, 201→16, 204→12, 207→18.

## 161554 vs Basic E22

| Modell | AAIdrive 161554 (Forensik) | Basic E22 (Lab) |
|--------|---------------------------|-----------------|
| **530** | 4 Spalten: IMAGEID 150 oder leer, leer, leer, Text; Breite `57,0,10,*` + Property 1/2 auf 70 | 0.6.2d: 3 Spalten beim Start (superseded durch **0.6.2e**) |
| **570** | 3 Spalten: **PNG 48×48**, leerer Text, Text; kein Spaltenbreite auf 94 | 0.6.2d: Bild-IDs + Breite `57,0,*` beim Start (superseded durch **0.6.2e**) |

## Lab T2–T8 / Sim

**offen** (kein iDriveSim in dieser Session).

## CI

[Android run 53209453560](https://github.com/MPunktBPunkt/iDriveLab/actions/runs/53209453560) — **success** · Commit `35d43fb`