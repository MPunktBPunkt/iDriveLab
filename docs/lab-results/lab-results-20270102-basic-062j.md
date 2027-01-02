# iDrive Basic 0.6.2j (121) — Auftrag 6b Navi-Fixes

**Basis:** `57880ec` · **Build:** `0.6.2j` / **121** · **Dist:** `~/idrive-lab/dist/iDriveBasic-debug.apk` (64 936 316 Bytes, SHA-256 `de0479d741613d32722b18e93b03429b52ba05e612f955fce5084bb05033d319`).

## Änderungen (Review 6 → 6b)

| Punkt | Inhalt |
|--------|--------|
| W1–W3 | Patch `navi-gps-geo` (GPS-Test-Dedup, `NaviGeoUri`, Kartenpfeil `ICON_ROTATION_ALIGNMENT_MAP`, Export-Interval-Dedup) |
| W4 | Karte folgt dem Fahrzeug; manuelles Verschieben stoppt Follow; „Zentrieren“ aktiviert Follow wieder; Bearing-Up dreht die Kamera |
| W5 | Stale-Anzeige (grau) per 1‑s-Ticker in `BasicViewModel` |
| W6 | Long-Press-Listener einmal pro `MapView`, nicht pro Style-Wechsel |
| W7 | GPS-Test und Spur aus `PositionSource`; Simulation liefert Telemetrie mit Tempo/Richtung, 1 Hz |
| W8 | Entfernt: `RhmiNavigateToCarSend`, `RhmiAddressWire`, zugehörige Tests, `NAVI_TAB`-Provenance |
| + | `geo:`-Ziele bei Fahrt vormerken, nach Stopp Bestätigungsdialog; GPS-Test-Kennzahlen in der Navi-UI |

## Tests

**Gradle:** `./gradlew :app-basic:testDebugUnitTest` (u. a. `NaviGeoUriTest`, `NaviGpsTestSessionTest`), `:app-basic:assembleDebug`, `:app-basic:publishBasicDist` — lokal grün.

**7T (192.168.178.43:5555):** Beim Installationslauf **`mDreamingLockscreen=true`** (gesperrt). Martin soll vor UI-Tests entsperren.

| Test | Ergebnis |
|------|----------|
| `geo:54.12,11.25?q=LabTest` via `am start … VIEW` | **Kein Absturz** in logcat (kein `FATAL` / `UnsupportedOperationException`) |
| `geo:0,0?q=Musterort` | **Kein Absturz**; Toast/UX auf gesperrtem Display **nicht verifiziert** |
| Simulation 2 min, Nord/Fahrtrichtung, Screenshots | **Nicht ausgeführt** (Lockscreen) |
| GPS-Test mit Simulation | **Nicht ausgeführt** (Lockscreen) |
| Route berechnen | **Nicht ausgeführt** (Lockscreen) |

## CI

Push auf `main`; Actions-Lauf nach Push prüfen (siehe Commit-Zeitpunkt).

---

*Auftrag 6b abgeschlossen; Auftrag 7 folgt nach Autotermin.*