# Fahrerprofil (iDrive Basic 0.5.0+)

**Profil-ID (Menü):** `id5-fahrerprofil-basic-rhmi`  
**Drawer-Tab:** **Fahrerprofil** (`BasicSection.FAHRERPROFIL`)  
**Stand:** 31.12.2026 (App **0.5.1**)  
**End-to-End-Review:** [driver-profile-end-to-end-review-20261231.md](../lab-results/driver-profile-end-to-end-review-20261231.md)

## 1. Ziel

Produktives CDS-Fahrerprofil: Live-Daten, Fahrtaufzeichnung, Verbrauch/Motor, Technik/Diagnose — ohne Forschungs-Sandbox. Architektur: **CDS → `VehicleDataProvider` → Trip/Statistik → UI/RHMI**.

## 2. Architektur

```text
F20 CDS (subscribe)
      ↓
VehicleDataProvider (+ PropertyObservation)
      ├── VehicleDataSnapshot (normalisiert)
      ├── TripRecorder (event-basiert, max 1 Sample/s)
      └── TripStore (lokal JSON, nur Fahrerprofil-Fahrten)
              ↓
      Compose-Tabs + optional RHMI LiveModels (basic-vehicle DESCRIPTION)
```

Implementierung: `:feature-cds` (`vehicle/*`), `:app-basic` (`driver/*`).

## 3. CDS-Abonnement

27 Properties (Union Fahrerprofil-Gruppen): bestehende Fahrt/Fahrzeug-Gruppen plus `CdsGroup.DRIVER_EXTENDED`:

- `driving.speedDisplayed`, `driving.averageSpeed`, `driving.mode`, `driving.acceleratorPedal`, `engine.temperature`

## 4. Evidence

Jeder Key in **TECHNIK** mit `VehiclePropertyObservation.evidence` (Default aus Katalog). Keine Hochstufung zu MEASURED ohne F20-Rohzeile.

Siehe **F20-Evidenz-Matrix** unten und [`fahrerprofil-implementation-20261231.md`](../lab-results/fahrerprofil-implementation-20261231.md).

## 5. UI-Tabs (Telefon)

| Tab | Inhalt |
|-----|--------|
| LIVE | Kennzahlen + Tabelle, „—“ bei fehlenden Werten |
| FAHRT | START/STOP, Statistik INFERENCE |
| VERBRAUCH | Momentan/Ø + Strecken-Chart (Compose Canvas auf dem **Telefon** nur; **kein** RHMI-Bild) |
| MOTOR | Drehzahl, Gänge, Temperaturen, Drehmoment, Gaspedal |
| HISTORIE | Letzte Fahrten (lokal) |
| TECHNIK | Key, Evidence, Update-Metriken |

**Fahrstil:** bewusst zurückgestellt (P2).

## 6. Fahrt

Manuell **FAHRT START/STOP** (keine Auto-Erkennung in 0.5.0 — dokumentierte Entscheidung). Persistenz: `files/driver-profile/trips.json`, nur auf dem Gerät.

## 7. RHMI

Profil `id5-fahrerprofil-basic-rhmi`: gleiche **RHMI_MINIMAL**-DESCRIPTION wie `basic-vehicle`, `RhmiLiveModels` mit Action **101**, Textmodelle 41–45. **FACT:** Wire `setData`; **UNKNOWN:** sichtbare HU-Aktualisierung ohne Feldtest. Am F20 mit **Smartthings-SAS** (Default dieses Profils) ist Menü-`setResource failed` **erwartet** — produktive Live-Daten im **Drawer-Tab**; HU-Shell: **PiDrive/E22** mit Spotify-SAS ([DEVELOPER-MENU-RHMI.md](DEVELOPER-MENU-RHMI.md)).

## 8. Bekannte Grenzen

- Kein dedizierter F20-Feldtest für alle Keys in 0.5.0 (P0-Experiment).
- `driving.mode`-Labels nicht HU-verifiziert → Anzeige als **Code n**.
- Verbrauchs-Chart nur während aktiver Aufzeichnung mit ≥2 Punkten.
- Tab **Fahrt** auf dem Telefon, nicht während der Fahrt am HU-Menü bedienen.

## 9. F20-Evidenz-Matrix (Kurz)

| Datenpunkt | CDS-Key | Parser | F20 in älteren Basic-Feldern | UI 0.5.0 |
|------------|---------|--------|------------------------------|----------|
| Geschwindigkeit | `driving.speedActual` | ja | MEASURED (0.1.x Feld) | ja |
| Tank / Reichweite | `sensors.fuel` | ja | MEASURED (12/2026 Screenshots) | ja |
| Verbrauch Ø | `driving.averageConsumption` | ja | MEASURED | ja |
| Drehzahl | `engine.RPMSpeed` | ja | MEASURED | ja |
| Gang | `driving.gear` | ja (Code) | MEASURED | ja |
| Öl/Motor temp | `engine.temperature` | ja (0.5.0) | SOURCE-DOC + Sim-Beispiel | ja wenn EVENT |
| Fahrmodus | `driving.mode` | Code only | SOURCE-DOC | Code |
| speedDisplayed / averageSpeed / accelerator | DRIVER_EXTENDED | ja (0.5.0) | NOT CAPTURED in Basic-Feld | ja wenn EVENT |

## 10. Nächste Experimente (P0)

1. Geführter F20-Standtest + kurze Fahrt mit Fahrerprofil-TECHNIK-Export (Update-Intervalle).
2. RHMI-Profil `id5-fahrerprofil-basic-rhmi` am HU mit Operator-Chips dokumentieren.
3. `capability-map` nur nach Roh-capture-Evidenz erweitern.