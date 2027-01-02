# iDrive Basic 0.6.2k (122) — Auftrag 6c Navi-Absturz

**Basis:** `3f8c60e` (0.6.2j) · **Release-Commit:** `ec52c1c` · **Build:** `0.6.2k` / **122**

**7T-Desk (ausführlich):** [lab-results-20270102-basic-062k-7t-desk.md](lab-results-20270102-basic-062k-7t-desk.md)

## Fix (Patch `navi-absturz`)

| ID | Inhalt |
|----|--------|
| X1 | Doppeltes `verticalScroll` in `NaviTabBody` entfernt (Crash beim Tab-Öffnen) |
| X2 | `navi_geo_confirm_body`: `%2$.5f`, `%3$.5f` (Dialog ohne `IllegalFormatConversionException`) |
| X3 | `NaviMapView`: Lifecycle `onResume`/`onPause`/`onStop` |
| X4 | Touch: `requestDisallowInterceptTouchEvent` — Karte scrollt nicht die Seite weg |
| X5 | `SimulatedPositionSource`: Bewegung passend zu 50 km/h (GPS-Test-Abweichung &lt; 1 cm statt 257 m) |

## Repo-Tests (in `ec52c1c`)

- `StringsXmlPlaceholderTest` — DE/EN Platzhalter + Geo-Dialog
- `BasicScreenTabsRobolectricTest` — Navi voller Zustand + Connection/Fahrerprofil/Fahrzeug/Experte
- `NaviGpsTestAnalyzerTest`, `NaviGpsTestSessionTest`
- Crash-Nachweis 0.6.2j: [lab-results-20270102-basic-062k-crash-repro.md](lab-results-20270102-basic-062k-crash-repro.md)

## 7T-Abnahme (Zusammenfassung)

| Kriterium | Status |
|-----------|--------|
| X1 Navi-Tab | **PASS** |
| X5 GPS-Test | **PASS** (p95 ~1,5 mm) |
| Karte hell/dunkel | **PASS** |
| Menü RHMI (Spotify + PiDrive) | **PASS** (`rhmi_initialize` OK, READY) |
| Drawer-Tabs | **PASS** (Operator) |
| Route + Ziel-UI mit AUTH | **BLOCKED** (Fahrt-Sperre, erwartbar) |
| CI nach Dokument-Push | siehe GitHub Actions |

Dist: `~/idrive-lab/dist/iDriveBasic-debug.apk` — SHA-256 `7e8407349742a8a12423620b23080bee067af95b7933b5cb53114ca5585e4992`.

---
*Auftrag 6c abgeschlossen (Code in `ec52c1c`); Auftrag 7 nicht gestartet.*