# iDrive Basic 0.6.2a — Desk-Abnahme

**Commit:** *(nach Push)* · **APK:** `0.6.2` / `versionCode` **112**  
**Basis:** Prompt 2027-01-02 · iDriveLab `dffcd8c` → 0.6.2a

## Blocker (Feld / Vertrag)

| Artefakt | Status |
|----------|--------|
| `fixtures/f20/f20-rhmi-contract.json` | fehlt — Vertrags-Schleife (178), Sim S1/S3 |
| `fahrerprofil-grafik-vorschau.png` | fehlt — B7c Pixel-Tests |

## Befunde 0.6.1 → Maßnahme

| Nr. | Status | Test / Beleg |
|-----|--------|----------------|
| N1 | **teil** | `HuActionMapTest.b1_contractActionIdsKnown` — nicht alle 178 ohne Vertrag |
| N2 | **teil** | **336** in Map; Nav `HuActionMap.ID5_SPOTIFY_PRESS` |
| N3 | **teil** | **298**/**234** in Map; ACK-Pfad unverändert für ungetestete Suche |
| N4 | **ja** | `RhmiObservedStateStore` Event **1**; Event **6** ignoriert |
| N5 | **teil** | Fokus-Stapel; Vertrags-Replay fehlt |
| N6 | **ja** | `PIDRIVE_PRESS` **210/213** — `RhmiPidriveLabTest.combinedActionNavigationTargets` |
| N7 | offen | PiDrive **198** Popup (B7d / 0.6.3) |
| N8 | **ja** | **329** nicht in `ID5_SPOTIFY_PRESS` |
| N9 | **teil** | `MenuTrace.NUMERIC_FIELDS` erweitert; Schema/Rohbytes offen |
| N10 | offen | T2 |
| N11 | offen | R21–R24, T4–T6, … |
| N12 | offen | `sendCombinedActionTarget` |

Gradle: `:feature-rhmi:testDebugUnitTest` — 102+ Tests (inkl. `b1_contractActionIdsKnown`).

## Berichte #74 / #75

Korrektur **B7a:** `confirmId` / `listIndex` = Export-Lücke; **234** = `playListAction`; G-Meter **456** human-observed — siehe aktualisierte Diagnose-Markdown.

## Nächster Schritt

1. Vertrag + Vorschau-PNG einchecken (beide Repos, SHA-Skript).  
2. APK **112** im Stand: F8–F10 (Fahrerprofil).  
3. **0.6.2b** (113): B4, B6, B7d Listen-Seiten.