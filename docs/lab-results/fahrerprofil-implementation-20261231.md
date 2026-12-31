# Fahrerprofil — Implementierungsbericht 31.12.2026

## Implementiert

- **0.5.0 (100):** Drawer-Tab **Fahrerprofil**, `VehicleDataProvider`, `TripRecorder`, lokale Historie, Compose-Tabs LIVE/FAHRT/VERBRAUCH/MOTOR/HISTORIE/TECHNIK.
- **Menü-Profil:** `id5-fahrerprofil-basic-rhmi` (RHMI_MINIMAL + LiveModels).
- **Tests:** `VehicleDataProviderTest`, `TripRecorderTest`, `BasicCdsValuesExtendedTest`, angepasste `BasicRhmiCatalogTest` / `BasicSectionCdsTest` (27 CDS-Keys).

## F20 gemessen (in dieser Session)

Kein CDS-Rohcapture in dieser Session. Bestehende Basic-Feldevidenz (12/2026) für Kernwerte (Speed, Tank, Range, Verbrauch, Gauges) bleibt gültig; siehe `FAHRERPROFIL.md` Matrix.

**HUMAN-OBSERVED, 31.12.2026:** zwei HU-Fotos. 12:51 zeigt `Drehzahl: 834 rpm · Gang: 0` und `Tank: 50 l · Reichweite: 782 km`. 12:52 zeigt `Geschwindigkeit: 0 km/h`. Dateien: [`f20-field-20261231-hu-1251-fahrerprofil-drehzahl-tank.jpg`](../basic/screenshots/f20-field-20261231-hu-1251-fahrerprofil-drehzahl-tank.jpg), [`f20-field-20261231-hu-1252-fahrerprofil-geschwindigkeit.jpg`](../basic/screenshots/f20-field-20261231-hu-1252-fahrerprofil-geschwindigkeit.jpg). Die Fotos belegen die sichtbare HU-Zeile, nicht den CDS-Rohwert und nicht die App-Version.

## Source-Dokumentation

`engine.temperature`, `driving.mode`, `driving.speedDisplayed`, `driving.averageSpeed`, `driving.acceleratorPedal` — Katalog/Kit; Parser in 0.5.0, F20-Updatefrequenz **UNKNOWN** bis Messfahrt.

## UNKNOWN / offen

- HU-Semantik aller neuen Keys.
- Auto-Fahrterkennung (manuell START/STOP in 0.5.0).
- Fahrstil-Tab (P2).
- RHMI-Sichtbarkeit Fahrerprofil-Profil am F20.

## Tests ausgeführt

```text
./gradlew :domain:test :feature-cds:test :idrive-runtime:test :feature-rhmi:testDebugUnitTest :app-basic:testDebugUnitTest :app-basic:assembleDebug
```

**Ergebnis:** PASS (lokal 31.12.2026).

## Nächste Schritte

| P | Maßnahme |
|---|----------|
| P0 | F20 CDS-Messfahrt + TECHNIK-Tab-Export |
| P0 | RHMI `id5-fahrerprofil-basic-rhmi` Feldbestätigung |
| P1 | Historie-UI erweitern, Temperaturverlauf Motor-Tab |
| P2 | Fahrstil-Kennzahlen (explizite Formeln) |

## Technology-Audit

Keine Audit-Datei in diesem Commit geändert (keine neuen F20-Rohcaptures). Nach P0-Messung: separates Audit-Update mit Rohzeilen.