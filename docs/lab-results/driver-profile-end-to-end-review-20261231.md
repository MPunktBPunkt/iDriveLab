# Fahrerprofil — technischer End-to-End-Review (iDrive Basic)

**Stand:** 31.12.2026  
**App:** `lab.idrive.basic` **0.5.1** (`versionCode` 101)  
**Scope:** Nur iDrive Basic — **nicht** `lab.idrive.console`, AAIdrive labdbg, Screen-Mirror, 7T-Sim als Beweis für Basic-Fahrerprofil.

**Zentrale Frage:** Welche Datenpfade bringen einen Wert vom BMW F20 bis zur Anzeige im Fahrerprofil?

**Ebenen (getrennt bewerten):** Fahrzeugquelle → Basic-Verarbeitung → RHMI-Darstellung → Transport (Etch/BCL/Tunnel).

---

## 1. Executive Summary

Das Fahrerprofil (**0.5.0+**, Crash-Fix **0.5.1**) ist ein **produktiver CDS-gestützter** Fahrzeug-/Fahrdaten-Tab auf dem **Telefon** plus ein **optionales** Menü-RHMI-Profil `id5-fahrerprofil-basic-rhmi`.

| Ebene | Befund | Klassifikation |
|--------|--------|----------------|
| Live-Fahrzeugwerte | Ausschließlich über **CDS** (`IdriveConnection` → `CdsClient.subscribe`) | **FACT** (Code) |
| Telefon-UI | `VehicleDataProvider` → `VehicleDataSnapshot` → Compose `DriverProfileBody` | **FACT** |
| Fahrt / Historie / Diagramm | **Lokal** (`TripRecorder`, JSON, Canvas) — **kein** RHMI-Bild/Chart | **FACT** |
| Menü-HU (optional) | `RhmiLiveModels` → `rhmi_setData` Textmodelle **41–45**, Action **101** | **FACT** (Wire); HU-Sicht **UNKNOWN** |
| AM / AV / MediaSession / Android-Sensoren | **Keine** Fahrerprofil-Datenquelle | **FACT** (Code-Grep) |
| F20 E2E Basic Fahrerprofil | In **30.12. AAIdrive-Captures nicht enthalten** | **NOT CAPTURED** |

**Kurzantwort Öltemperatur 92 °C (Beispiel):**  
F20 Motor/Öl-Sensor → (HU-intern, nicht in Basic-Code) → CDS `engine.temperature` JSON → Etch `cds_onPropertyChangedEvent` → `CarService` / `VehicleDataProvider.onEvent` → `BasicCdsValues.engineTemperature` → `VehicleDataSnapshot.oilTempC` → Compose „Öltemperatur“ (**Telefon**). Menü-RHMI zeigt Öl **nicht** (nur Modelle 41–45: Speed, RPM, Gang, Tank, Reichweite). Transport zum HU: **gleicher myBMW/Etch-Tunnel** wie gesamte Basic-Verbindung — **INFERENCE** aus Runtime; kein separater BCL-Aufruf in `app-basic`.

---

## 2. Architektur (Komponenten)

```text
BMW F20 (vehicle state)
        │
        ▼
CDS (HU property service)                    ← Datenquelle Live-Werte
        │ cds_getPropertyAsync + cds_addPropertyChangedEventHandler
        ▼
EtchSession / myBMW tunnel                     ← Transport (shared Basic link)
        │
        ▼
IdriveConnection.cdsEvents
        │
        ├─► CdsDashboardReducer → CarTelemetry (Fahrt-Tab, Telemetrie-StateFlow)
        │
        └─► VehicleDataProvider.onEvent
                 │
                 ├── VehicleDataSnapshot (driverSnapshotFlow)
                 ├── TripRecorder.onSnapshot (max 1 Sample/s)
                 └── VehiclePropertyObservation (TECHNIK-Tab)
                          │
                          ▼
                 DriverProfileBody (Compose, 6 Tabs)
                          │
                 DriverProfileTripStore → files/driver-profile/trips.json

Optional (Menü-Tab, Profil id5-fahrerprofil-basic-rhmi):
        AmMenuClient (AM register + RHMI bootstrap)
        └── RhmiLiveModels.publish → rhmi_setData (models 41–45)
```

**Module:** `:feature-cds` (`vehicle/*`), `:app-basic` (`driver/*`, `CarService`), `:idrive-runtime` (`CdsClient`, `IdriveConnection`), `:feature-rhmi` (`RhmiLiveModels`, `AmMenuClient`).

---

## 3. Datenquellen (USED / NOT USED)

| Pfad | Fahrerprofil | Rolle |
|------|--------------|-------|
| **CDS** | **USED** | Einzige Live-Quelle für Fahrzeugwerte im Profil |
| **RHMI** | **USED** | Nur Darstellung/Interaktion Menü-Profil (Text); kein Fahrzeug-Readback |
| **AM** (`am_registerApp`, …) | **USED** | Menü-Session-Setup für RHMI-Profil — **kein** Fahrzeugdaten-Kanal |
| **AV** | **NOT USED** | — |
| **MediaSession** | **NOT USED** | — |
| **Android Location / SensorManager** | **NOT USED** | GPS nur via CDS `navigation.GPSPosition` (Connection-Tab-Abonnement, nicht Fahrerprofil-UI) |
| **Persistenz** | **USED** | `driver-profile/trips.json` (Historie) |
| **CounterRate / lokale Ableitung** | **USED** | Momentanverbrauch aus `engine.consumption` |
| **Compose Canvas** | **USED** | Verbrauchsdiagramm nur auf dem Telefon |
| **Etch** | **USED** (Runtime) | CDS + RHMI Frames |
| **BCL direkt in app-basic** | **NOT USED** | Kein App-Code; Encoding `LinkEncoding.TCP_ETCH` in Runtime |
| **Debug RPC / FieldJournal** | **SOURCE ONLY** | DEBUG Builds, nicht Produktpfad |

---

## 4. CDS-Abonnement (FACT)

- **Menge:** **27** Property-Namen = Union aller `BasicSection.cds` Gruppen (`BasicSection.cdsProperties`).
- **Fahrerprofil-relevante Gruppen:** `DRIVE`, `MILEAGE`, `FUEL`, `CLIMATE`, `DRIVER_EXTENDED` (Connection-Tab addiert `POSITION`).
- **Mechanismus** (`CdsClient.subscribe`):
  1. `cds_create` Handle
  2. Pro Property: `cds_addPropertyChangedEventHandler` (wenn Katalog-Intervall) **und** `cds_getPropertyAsync` (Initialread)
  3. Events: `cds_onPropertyChangedEvent` → `CdsEvent`
- **Pacing:** `CdsPolicy.F20` — u. a. Parking `fastProperties` 300 ms; sonst Katalog `CdsSubscribeCadence` (typ. 1000 ms slow).
- **Qualität:** Events mit `Quality != VALUE` aktualisieren **nicht** `CarTelemetry`/Snapshot-Felder (Observation-Zähler läuft weiter).

**DRIVER_EXTENDED Keys (0.5.0):**

| CDS-Key |
|---------|
| `driving.speedDisplayed` |
| `driving.averageSpeed` |
| `driving.mode` |
| `driving.acceleratorPedal` |
| `engine.temperature` |

Vollständige Liste: `domain/.../CdsGroup.kt`.

---

## 5. Fahrerprofil-Datenmatrix

Legende: **D** = Direct (CDS), **V** = Derived (App), **A** = Aggregated/Historical, **U** = Unknown HU semantics  
**F20-Basic:** ältere Basic-Feldläufe 12/2026 (nicht 0.5.0 dediziert) · **Capture-30.12.:** AAIdrive only → **NOT CAPTURED** für Basic 0.5.x

| Wert (UI) | Art | Quelle | CDS-Key / API | Basic-Komponente | RHMI Menü | F20-Evidenz (Basic) | Status |
|-----------|-----|--------|---------------|------------------|-----------|---------------------|--------|
| Geschwindigkeit (LIVE) | D | CDS | `driving.speedActual` | `CarTelemetry` → `drive.speedKmh` | Model **41** (`fahrerprofilRows`) | MEASURED (0.1.x Feld) | FACT+MEASURED (alt) |
| Angez. Geschw. (subscribed, nicht LIVE-Zeile) | D | CDS | `driving.speedDisplayed` | `VehicleDataSnapshot.speedDisplayedKmh` | Fallback in 41 wenn `speedActual` fehlt | NOT CAPTURED 0.5.0 | FACT |
| Drehzahl | D | CDS | `engine.RPMSpeed` | `drive.rpm` | Model **42** | MEASURED (alt) | FACT+MEASURED (alt) |
| Gang | D | CDS | `driving.gear` | `drive.gearCode` → Format | Model **43** | MEASURED (alt) | FACT+MEASURED (alt) |
| Tank | D | CDS | `sensors.fuel` | `drive.tankLiters` | Model **44** | MEASURED (Screenshots 12/2026) | FACT+MEASURED (alt) |
| Reichweite | D | CDS | `sensors.fuel` | `drive.rangeKm` | Model **45** | MEASURED (alt) | FACT+MEASURED (alt) |
| Verbrauch Ø (live) | D | CDS | `driving.averageConsumption` | `drive.consumption1L100` | **nicht** im RHMI-Profil | MEASURED (alt) | FACT+MEASURED (alt) |
| Verbrauch Momentan | V | CDS+Rate | `engine.consumption` → `CounterRate` → `/1000` | `instantConsumptionL100` | — | INFERENCE (ml/100 km Hypothese) | FACT+INFERENCE |
| Öltemperatur | D | CDS | `engine.temperature` (oil) | `oilTempC` | — (nur Telefon) | SOURCE-DOC; Sim-Subscribe in AAIdrive-Capture **≠ Basic** | FACT |
| Motortemperatur | D | CDS | `engine.temperature` (engine) | `engineTempC` | — | wie Öl | FACT |
| Außentemperatur | D | CDS | `sensors.temperatureExterior` | `VehicleState.exteriorC` → `MainActivity` | — | Feld tank/climate Kontext | FACT |
| Fahrmodus | D | CDS | `driving.mode` | `drivingModeCode` → „Code n“ | — | SOURCE-DOC | FACT |
| Ø-Geschw. (Fahrzeug) | D | CDS | `driving.averageSpeed` | `averageSpeedKmh` | — | NOT CAPTURED 0.5.0 | FACT |
| Gaspedal | D | CDS | `driving.acceleratorPedal` | `acceleratorPedalPercent` | — | NOT CAPTURED 0.5.0 | FACT |
| Drehmoment | D | CDS | `engine.torque` | `drive.torqueNm` | — | SOURCE-DOC | FACT |
| Beschleunigung | D | CDS | `driving.acceleration` | `accelLongitudinalMps2` (Trip-Sample) | — | SOURCE-DOC | FACT |
| Kilometerstand | D | CDS | `driving.odometer` | `drive.odometerKm` | — | MEASURED (alt) | FACT+MEASURED (alt) |
| Fahrtstrecke (Tab FAHRT) | V/A | Odometer oder Speed-Integral | `driving.odometer` in Samples | `TripStatistics.tripDistanceKm` | — | App-berechnet | FACT |
| Fahrtdauer | V | Wall-clock | `startedMs`/`endedMs` | `TripStatistics.durationMs` | — | Manuell START/STOP | FACT |
| Trip Ø-Verbrauch | A | Samples | CDS in `TripSample.consumptionL100` | Mittel der Samples **≠** CDS-Trip-Ø | — | INFERENCE | FACT |
| Trip max. Speed | A | Samples | `driving.speedActual` | `max` über Samples | — | — | FACT |
| Historie-Liste | H | Lokal | `trips.json` | `DriverProfileTripStore` | — | — | FACT |
| Verbrauchs-Chart | V/A | Trip-Samples + Speed-Integral | siehe `ConsumptionSeries` | Compose `Canvas` | **nicht** übertragen | — | FACT |
| TECHNIK Metadaten | — | CDS events | alle subscribed | `VehiclePropertyObservation` | — | — | FACT |

**Hinweis:** Tab **Fahrt** auf der **Fahrt**-Sektion nutzt separat `BasicTripMeter` (nur `speedActual`) — **nicht** `TripRecorder`; das ist der Verbindungs-Tab-Streckenzähler.

---

## 6. End-to-End-Beispiel: Öltemperatur 92 °C

```text
[F20 vehicle]                    UNKNOWN (Sensorpfad nicht in Basic-Code)
       │
       ▼
CDS property engine.temperature  FACT (KnownRegisters + subscribe list)
       │
       ▼
cds_getPropertyAsync (initial)     FACT (CdsClient)
cds_addPropertyChangedEventHandler FACT (if cadence catalog)
       │
       ▼
cds_onPropertyChangedEvent       MEASURED (AAIdrive/Sim captures zeigen Wire;
       │                            ≠ Beweis dass Basic 0.5.1 dasselbe sendet — strukturell gleiche Runtime)
       ▼
VehicleDataProvider.onEvent        FACT
       │ quality == VALUE
       ▼
applyProperty → oilTempC           FACT (JSON fields engine/oil, °C assumed)
       │
       ▼
driverSnapshotFlow                 FACT (CarService collector)
       │
       ▼
DriverProfileBody LIVE/MOTOR       FACT („{n} °C“, hardcoded Einheit)
       │
       ▼
[RHMI / HU Fahrerprofil screen]    NOT USED für Öl (kein Model)
```

---

## 7. RHMI-Fluss (Menü-Profil)

| Element | Wert | Evidenz |
|---------|------|---------|
| Profil-ID | `id5-fahrerprofil-basic-rhmi` | FACT |
| DESCRIPTION | `rhmi_basic_vehicle_description.xml` (wie `basic-vehicle`) | FACT |
| Refresh-Action | **101** (`VEHICLE_REFRESH_ACTION`) | FACT |
| Live-Textmodelle | **41–45** Label+Wert-Strings | FACT |
| Update-Politik | `distinctUntilChanged` → `conflate` → nach Burst **500 ms** `delay` | FACT |
| State18 / 570 / 531 / LISTINDEX | **Nicht** im Fahrerprofil-Pfad | FACT |
| HU sichtbare Aktualisierung | — | **UNKNOWN** |

**Datenfluss vs. Transport:** CDS liefert Werte; `fahrerprofilRows` formatiert Strings; `RhmiLiveModels` sendet `rhmi_setData` über `EtchSession` — **FACT**. Ob Frame auf F20-HU pixelgleich erscheint: **NOT CAPTURED** für dieses Profil.

---

## 8. CDS-Event-Flow (Implementierung)

```text
cds_onPropertyChangedEvent
    → CdsClient channelFlow
    → IdriveConnection.cdsEvents
    → CarService scope (Main dispatcher)
         ├─ vehicleDataProvider.onEvent (snapshot merge retainMissing)
         ├─ driverTripRecorder.onSnapshot (throttle 1/s)
         └─ telemetryDisplay / vehicleDisplay (parallel legacy UI)
```

| Thema | Verhalten |
|-------|-----------|
| Threading | Coroutines auf `MainScope` in `CarService` |
| Dedup | `retainMissing` — null incoming behält altes Feld |
| Reconnect | Bei `ConnectionState.AUTHENTICATED`: `vehicleDataProvider.reset()` + leerer `VehicleDataSnapshot` |
| Offline | Kein Reset des Snapshots bei Disconnect — **letzte Werte bleiben** auf Fahrerprofil-Tab sichtbar (`live=false` Hinweis) |
| Einheiten | Display hardcoded **km/h, °C, l/100 km, km, l** — **kein** CDS `vehicle.units` |

---

## 9. Trip Recording

| Aspekt | Implementierung |
|--------|-----------------|
| Start/Stop | Manuell UI; `CarService.startDriverTrip` / `stopDriverTrip` |
| Samples | Bei jedem CDS-Event, max **1/s**, max **4000** Samples |
| Felder pro Sample | Odometer, Speed, RPM, Gang, consumption (Ø oder instant), Temps, Pedal, torque, mode, accel |
| Distanz | `endOdometer - startOdometer` wenn monoton; sonst Speed-Integration |
| Dauer | `endedMs - startedMs` (Wall clock, kein Zündungs-CDS) |
| Persistenz | Stop → `DriverProfileTripStore.appendTrip` (max 32 Trips) |
| Fehler | `runCatching` beim Load; fehlende Datei → leere Historie |

---

## 10. Grafik (Verbrauch)

| Schritt | Ort |
|---------|-----|
| Rohdaten | CDS in `TripSample.consumptionL100` |
| X-Achse | Integrierte Strecke aus Speed (`ConsumptionSeries`) |
| Y-Achse | l/100 km |
| Rendering | **Compose Canvas** 160 dp, Path stroke |
| RHMI | **Kein** IMAGEDATA / Bitmap / Model-Chart |
| Update | Bei Trip-Sample-Anzahl-Änderung (`remember`) |
| Throttling | Indirekt durch 1 Sample/s |

---

## 11. Transport (Basic-Schicht)

| Stufe | In Basic sichtbar |
|-------|-------------------|
| Application API | `CdsClient`, `AmMenuClient`, `EtchSession.send` |
| Etch / TCP_ETCH | **FACT** (`LinkEncoding.TCP_ETCH`, 2 MiB resource limit in Lab-Doku) |
| BCL / RFCOMM | Nicht direkt in `app-basic`; Tunnel über myBMW |
| HU | Endpunkt der Etch-Session |

Referenz (nicht Basic-Beweis): `docs/lab-results/f20-end-to-end-protocol-flow-20261230.md`, Technology-Audit `f20-rhmi-deep-audit-20261230`.

---

## 12. F20 Evidence & Capture-Lücke

**Primärcaptures 30.12.2026:** `docs/examples/f20-field-20261230-aaidrive-hu-captures/`  
- `applicationId`: **`me.hufman.androidautoidrive.labdbg`** — **kein** `lab.idrive.basic`.  
- Enthält CDS/RHMI/AM für AAIdrive-Musik/Screen-Mirror — **Referenz** für F20-Wire-Formate.

| Aussage | Code | F20 Capture (30.12.) | Ältere Basic-Feld |
|---------|------|----------------------|-------------------|
| Speed aus CDS | ja | NOT CAPTURED (Basic) | MEASURED |
| Öl aus `engine.temperature` | ja | **Kein** Match in F20-captures/005 (nur AAIdrive-App) | — |
| Basic `rhmi_setData` Fahrerprofil | ja | NOT CAPTURED | — |
| CDS subscribe 27 Keys bei Basic | ja | NOT CAPTURED | INFERENCE (gleiche Runtime wie frühere Basic-Felder) |

**Was labdbg erfasst:** Etch-RPC (CDS/AM/RHMI), HU-Callbacks.  
**Was fehlt für Basic E2E:** Package-Filter Basic, interne `VehicleDataSnapshot`, TripRecorder-Samples, `ConnectionDiagLog` Korrelation, RHMI-Profil `id5-fahrerprofil-basic-rhmi` am F20.

---

## 13. UNKNOWN / Offene Fragen

- HU-Semantik: `driving.mode`, `speedDisplayed` vs `speedActual`, `engine.consumption` Einheit.  
- RHMI Fahrerprofil: sichtbare Textaktualisierung am F20.  
- Update-Intervalle der 5 neuen DRIVER_EXTENDED Keys im Feld.  
- Negative Odometer-Sprünge / Reconnect-Trip-Kontinuität (nicht explizit behandelt).  
- Forschungsstand unverändert: State18/570 F20-Effekt **UNKNOWN**, Model531 Mirror **UNKNOWN**, etc.

---

## 14. Widersprüche / Risiken

1. **LIVE-Tab** zeigt `driving.speedActual`, obwohl `speedDisplayed` subscribiert wird — zweiter Kanal nur in Snapshot/RHMI-Fallback.  
2. **Trip Ø-Verbrauch** = Mittel der Samples, nicht notwendigerweise CDS `averageConsumption` über die Fahrt.  
3. **Momentanverbrauch** = Ableitung Counter — parallel CDS-Ø; Verwechslungsgefahr in UI (beide beschriftet).  
4. **Reconnect:** Snapshot reset nur bei erneuter `AUTHENTICATED`, nicht bei Zwischen-Disconnect — „stale live“ möglich mit `live=false`.  
5. **Dokumentation 27 Keys** vs. **Fahrerprofil-Union** ohne POSITION — Connection-Tab bringt GPS-Subscribe mit (global), Fahrerprofil-UI nutzt GPS nicht.  
6. **Capability-map** enthält kein Fahrerprofil-Feature — korrekt, keine neuen MEASURED-Capabilities aus 0.5.0.

---

## 15. Performance

| Kanal | Frequenz |
|-------|----------|
| CDS events | Bis HU-Intervall (300 ms–1000 ms typ.; parking 300 ms) |
| `driverSnapshotFlow` | **Pro CDS-Event** (kein conflate auf Snapshot) |
| RHMI `setData` | Nur geänderte Model-IDs; conflate + 500 ms delay zwischen Snapshots |
| Trip samples | ≤ 1 Hz |
| Chart | Recompose bei Sample-Count |

**Bewertung:** Telefon-UI könnte bei Burst-Events oft recomposen; RHMI ist gedrosselt. **P1:** Feld-Metriken aus TECHNIK-Tab.

---

## 16. Security

Fahrerprofil ändert **nicht** SAS/PKCS#7/P7B/OEM-Zertifikatspfade. Menü-Registrierung nutzt bestehende `AmMenuClient`-/Profil-Pipeline. **FACT:** Keine neuen Security-Artefakte in Fahrerprofil-Diff.

---

## 17. Evidence Matrix (Kurz)

| Aussage | Code | F20 Capture | Audit | Status |
|---------|------|-------------|-------|--------|
| Live-Werte aus CDS | ✓ | Basic N/C | AAIdrive CDS wire REF | **FACT** |
| Öl aus `engine.temperature` | ✓ | N/C Basic | Kit/Sim REF | **FACT** |
| Verbrauch Ø aus CDS | ✓ | alt Basic MEASURED | — | **FACT+MEASURED (alt)** |
| Momentanverbrauch berechnet | ✓ | — | — | **FACT+INFERENCE** |
| Trip lokal berechnet | ✓ | — | — | **FACT** |
| Diagramm lokal | ✓ | — | — | **FACT** |
| Diagramm via RHMI | — | — | — | **REJECTED** |
| RHMI Model 41–45 | ✓ | N/C | basic-vehicle analog | **FACT** |
| AM für Fahrerdaten | — | — | — | **NOT USED (data)** |
| AV / MediaSession | — | — | — | **NOT USED** |

---

## 18. Diagramme

### 18.1 Sequence (belegte Schritte)

```mermaid
sequenceDiagram
    participant F20 as BMW F20
    participant CDS as CDS HU service
    participant Etch as Etch tunnel
    participant VDP as VehicleDataProvider
    participant TR as TripRecorder
    participant UI as DriverProfile Compose
    participant RHMI as RHMI API

    Note over F20,CDS: F20→CDS UNKNOWN in Basic code
  F20->>CDS: vehicle state change
    CDS->>Etch: cds_onPropertyChangedEvent
    Etch->>VDP: CdsEvent FACT
    VDP->>UI: VehicleDataSnapshot FACT
    VDP->>TR: onSnapshot FACT
    opt Menü profil active
        UI->>RHMI: fahrerprofilRows → setData 41-45 FACT
        RHMI->>Etch: rhmi frame FACT
        Etch-->>F20: HU render UNKNOWN
    end
```

### 18.2 Datenquellen

```mermaid
graph TD
    F20[BMW F20]
    F20 --> CDS[CDS]
    CDS --> speed[driving.speedActual]
    CDS --> rpm[engine.RPMSpeed]
    CDS --> fuel[sensors.fuel]
    CDS --> cons[driving.averageConsumption]
    CDS --> engCons[engine.consumption]
    CDS --> temp[engine.temperature]
    CDS --> odo[driving.odometer]
    CDS --> ext[sensors.temperatureExterior]
    CDS --> ext2[DRIVER_EXTENDED keys]

    subgraph Basic lab.idrive.basic
        VDP[VehicleDataProvider]
        SNAP[VehicleDataSnapshot]
        TR[TripRecorder]
        STORE[trips.json]
        CHART[ConsumptionSeries Canvas]
        RHMI[RhmiLiveModels 41-45]
    end

    CDS --> Etch[Etch session]
    Etch --> VDP
    VDP --> SNAP
    SNAP --> UI[DriverProfileBody]
    SNAP --> TR
    TR --> STORE
    TR --> CHART
    SNAP --> RHMI
```

### 18.3 Fahrerprofil-Innenarchitektur

```mermaid
flowchart TB
    CDS[CDS events] --> VDP[VehicleDataProvider]
    VDP --> SNAP[VehicleDataSnapshot]
    SNAP --> LIVE[LIVE tab]
    SNAP --> MOTOR[MOTOR tab]
    SNAP --> TRIP_UI[FAHRT tab stats]
    SNAP --> TR[TripRecorder]
    TR --> HIST[HISTORY tab]
    TR --> CONS[VERBRAUCH tab chart]
    VDP --> TECH[TECHNIK observations]
    SNAP --> RHMI_OPT[optional RHMI setData]
```

---

## 19. „Was ist mehr als CDS + RHMI?“

| Mechanismus | Status |
|-------------|--------|
| Lokale Trip-Logik + JSON | **USED** |
| CounterRate / Instant-Verbrauch | **USED** |
| Speed-Integration Fallback | **USED** |
| Compose chart | **USED** |
| AM (Menü bootstrap) | **USED** (transport/session, nicht Daten) |
| Etch | **USED** |
| BasicTripMeter (Fahrt-Tab, nicht Fahrerprofil-Trip) | **USED** (paralleler Pfad) |
| Android System APIs | **NOT USED** für Profil |

---

## 20. Empfehlungen

| P | Maßnahme |
|---|----------|
| **P0** | F20-Fahrt mit **lab.idrive.basic 0.5.1**, Fahrerprofil TECHNIK-Export + optional `ConnectionDiagLog` |
| **P0** | Menü-Profil `id5-fahrerprofil-basic-rhmi` HU-Screenshot + Wire-Korrelation |
| **P0** | `engine.temperature` / `engine.consumption` Roh-JSON + Einheiten verifizieren |
| **P1** | `driverSnapshotFlow` conflate/throttle vs. RHMI-Policy harmonisieren |
| **P1** | Trip-Ø-Verbrauch vs CDS-Ø definieren (UI-Label oder Berechnung) |
| **P2** | Fahrstil-Tab, Langzeitstatistik, `vehicle.units` falls CDS liefert |

---

## 21. Abschlussklassifikation

| Tag | Beispiele |
|-----|-----------|
| **MEASURED** | Ältere Basic-Feldwerte Speed/Tank/Range/RPM (12/2026) — **nicht** 0.5.0-Session |
| **FACT** | CDS-only Live pipeline, 27 subscriptions, TripStore, Canvas chart, RHMI 41–45 |
| **SOURCE-DOCUMENTATION** | DRIVER_EXTENDED Katalog, Audit-CDS-Keys |
| **INFERENCE** | ml/100 km Counter, Etch=F20 tunnel path |
| **UNKNOWN** | HU RHMI Fahrerprofil, mode labels, Öl live am F20 mit Basic 0.5.1 |
| **NOT CAPTURED** | Basic E2E in 30.12. AAIdrive captures |
| **REJECTED** | RHMI chart transport; AM als Fahrzeugdatenquelle |

---

## 22. Dokument-Referenzen

- Implementierung: [fahrerprofil-implementation-20261231.md](fahrerprofil-implementation-20261231.md)  
- Handbuch: [../basic/FAHRERPROFIL.md](../basic/FAHRERPROFIL.md)  
- RHMI State Machine: [../basic/RHMI-OBSERVED-STATE-MACHINE.md](../basic/RHMI-OBSERVED-STATE-MACHINE.md)  
- E2E Referenz (AAIdrive): [f20-end-to-end-protocol-flow-20261230.md](f20-end-to-end-protocol-flow-20261230.md)  
- Audit (extern): `technology-audit` / `f20-rhmi-deep-audit-20261230.md`

**Capability-map:** keine Änderung in diesem Review (keine neuen F20-MEASURED-Capabilities aus Basic-Fahrerprofil 0.5.x).