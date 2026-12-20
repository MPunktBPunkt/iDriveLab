# F20 Feldmessplan — iDrive Basic Rohcodes (Vorlage)

**Build:** `lab.idrive.basic` **0.1.x** (versionName)  
**Gerät:** (Modell, VIN optional redigiert)  
**Datum / Zeitzone:**  
**Tunnel-Port:**  
**Diagnose:** `idrive-lab/inbox/basic-status/status-*.json`

## Ablauf

Am stehenden Fahrzeug, Basic **AUTHENTICATED**, Schritte der Reihe nach. Nach jedem Block
**Diagnose senden**. Auswertung über `cds/vehicle_code`, `cds/gear_code`,
`cds/consumption_sample` in der JSON.

### 1. Türen & Kofferraum

| Schritt | Uhrzeit (lokal) | Erwartung UI (heute) | Beobachtung |
|---------|-----------------|----------------------|-------------|
| Alle zu (Ruhe) | | kein Amber | |
| Fahrertür öffnen | | Code N, Amber | driver-Code: |
| Fahrertür zu | | | |
| … Beifahrer, hinten L/R | | | |
| Kofferraum öffnen/zu | | | trunk-Code: |

**Ruhecode Türen/Kofferraum (bisher F20):** `0`

### 2. Sitze & Gurte

| Schritt | seatOccupied* (roh) | seatbelt-Keys (roh) | Hero-Icon |
|---------|---------------------|---------------------|-----------|
| Alle frei | | | leer |
| Fahrer belegt | | | |
| Fahrer Gurt an | | driverFront: | |
| Beifahrer … | | | |
| Hinten L/R … | | | |
| Mitte hinten nur Gurt | | centerRear: | |

**Bisher gemessen:** Belegung `4`, leer `0`; Gurt `1` = angelegt, `0` = nicht.

### 3. PDC

| Schritt | PDCStatus | kleinster Rohwert Front/Heck | Notiz |
|---------|-----------|------------------------------|-------|
| PDC ein | | | |
| Hindernis ~50 cm Mitte vorne | | | |
| … 100 cm | | | |
| Hinten analog | | | |

**Segment `254`:** ohne Hindernis gemeldet (frei).

### 4. Gang & Verbrauch (optional, Fahrt)

| Beobachtung | `driving.gear` | Kombi / Anzeige | `engine.consumption` Δ/s |
|-------------|----------------|-----------------|---------------------------|
| Park / Neutral | | | |
| Rückwärts | **2** (F20) | | |
| Vorwärts | **0** (F20, nicht differenziert) | | |

## Ergebnis / Follow-up

- [ ] Lab-Resultat final benennen: `lab-results-YYYYMMDD-basic-f20-vehicle-codes.md`
- [ ] Mapper in `domain/VehicleCdsValues.kt` / `VehicleOccupancy.kt` anpassen
- [ ] UI-Klartexte in `strings.xml` / `DriveGauges` / `VehicleBody`