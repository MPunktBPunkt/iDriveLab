# iDrive Basic 0.6.2k (122) — Auftrag 6c Navi-Absturz

**Basis:** `3f8c60e` · **Build:** `0.6.2k` / **122**

## Fix (Patch `navi-absturz`)

| ID | Inhalt |
|----|--------|
| X1 | Doppeltes `verticalScroll` in `NaviTabBody` entfernt (Crash beim Tab-Öffnen) |
| X2 | `navi_geo_confirm_body`: `%2$.5f`, `%3$.5f` (Dialog ohne `IllegalFormatConversionException`) |
| X3 | `NaviMapView`: Lifecycle `onResume`/`onPause`/`onStop` |
| X4 | Touch: `requestDisallowInterceptTouchEvent` — Karte scrollt nicht die Seite weg |
| X5 | `SimulatedPositionSource`: Bewegung passend zu 50 km/h (GPS-Test-Abweichung &lt; 1 cm statt 257 m) |

## Tests

- **JUnit:** `StringsXmlPlaceholderTest` (DE/EN Platzhalter-Regeln + Geo-Dialog)
- **Robolectric:** `BasicScreenTabsRobolectricTest` — Navi mit vollem Zustand + weitere Tabs (MENU/LAB/FULLSCREEN/SETTINGS nur manuell: AndroidKeyStore unter Robolectric)
- Siehe [lab-results-20270102-basic-062k-crash-repro.md](lab-results-20270102-basic-062k-crash-repro.md)

## 7T (Pflicht-UI)

**`mDreamingLockscreen=true`** — Martin bitte **entsperren**, dann Checkliste aus Auftrag 6c (Tabs, Navi, Simulation, Route, GPS, geo-Intent). Bis dahin **keine UI-Tests als OK**.

Dist: `~/idrive-lab/dist/iDriveBasic-debug.apk` (SHA-256 `7e8407349742a8a12423620b23080bee067af95b7933b5cb53114ca5585e4992`).

---
*Angehalten nach Push/CI.*