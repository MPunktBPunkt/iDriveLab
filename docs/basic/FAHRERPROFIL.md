# Fahrerprofil (iDrive Basic 0.5.0+)

**Profil-ID (Menü):** `id5-fahrerprofil-basic-rhmi`  
**Drawer-Tab:** **Fahrerprofil** (`BasicSection.FAHRERPROFIL`)  
**Stand:** 31.12.2026 (Feld **0.5.5**; Menü-Fix ab **0.5.4**)  
**End-to-End-Review:** [driver-profile-end-to-end-review-20261231.md](../lab-results/driver-profile-end-to-end-review-20261231.md) · **F20-Feld 31.12.:** [lab-results-20261231-f20-basic-055-fahrerprofil-mirror-field.md](../lab-results/lab-results-20261231-f20-basic-055-fahrerprofil-mirror-field.md)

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

| Ort | Verhalten |
|-----|-----------|
| **Drawer «Fahrerprofil»** | Volle Compose-UI (LIVE/FAHRT/…), CDS wie immer |
| **Menü `id5-fahrerprofil-basic-rhmi` (Debug ≥0.5.4)** | **Spotify-SAS** + ID5-Referenzbundle (`BASIC_LAB`), **keine** PiDrive-Demo-Listen (`shellBindings=false`); `RhmiLiveModels` schreibt CDS-formatiert auf Shell **447/445/446** (Path A, State 24) — Preload bei **RHMI READY** |
| **Release / Tests ohne Context** | Weiter **RHMI_MINIMAL** (41–45) + Smartthings-SAS — am F20 **kein** ID5-Upload |

Nach SAS-Wechsel (z. B. von PiDrive) Tunnel-Reconnect abwarten (**Connected**), dann registrieren. Menü-HU zeigt kompakte Kennzahlen in der ID5-Now-Playing-Zeilen, nicht die volle Telefon-UI.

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

## 10. HU-Fotos 31.12.2026

**HUMAN-OBSERVED.** Die HU-Uhr zeigt 12:51 und 12:52. Die Fotos belegen sichtbaren Text auf dem F20-Display. Sie sind kein CDS-Wire-Capture und nennen keine App-Version.

| HU | Datei | Sichtbar |
|----|--------|----------|
| 12:51 | [Drehzahl/Tank](screenshots/f20-field-20261231-hu-1251-fahrerprofil-drehzahl-tank.jpg) | `Drehzahl: 834 rpm · Gang: 0` und `Tank: 50 l · Reichweite: 782 km` |
| 12:52 | [Geschwindigkeit](screenshots/f20-field-20261231-hu-1252-fahrerprofil-geschwindigkeit.jpg) | `Geschwindigkeit: 0 km/h` |

![12:51 Drehzahl und Tank](screenshots/f20-field-20261231-hu-1251-fahrerprofil-drehzahl-tank.jpg)

![12:52 Geschwindigkeit](screenshots/f20-field-20261231-hu-1252-fahrerprofil-geschwindigkeit.jpg)

### 10.1 Zwei Anzeigemodi (Spotify-Shell, nicht zwei Zeilen insgesamt)

**F20-OPERATOR (31.12.):** Die beiden Fotos sind **kein** statisches Zwei-Zeilen-Layout. Die HU nutzt dieselbe **`audioHmiState` 24**-Now-Playing-Oberfläche wie Spotify:

| Modus | Spotify (Referenz) | Fahrerprofil Menü | RHMI-Zuordnung (Basic) |
|--------|-------------------|-------------------|-------------------------|
| **Ruhe / Timeout** | Nach einigen Sekunden wieder **aktueller Songtitel** | Wieder **Geschwindigkeit** (eine prominente Zeile) | vor allem **447** (`trackTextModel`) |
| **Drehschalter gedreht** | Kontext **zurück · aktuell · nächster**; bei **echtem Spotify** drei **wählbare** Playlist-Zeilen | Wechsel zu **Drehzahl** und **Tank** (zwei Textzeilen sichtbar) | **445** / **446** im Fokus |
| **Unten** | Wiedergabe-Fortschritt | Fortschrittsbalken **angedeutet** sichtbar | OEM-Chrome State **24** (ohne echte Wiedergabe-Daten) |

Ohne Drehen kehrt die HU nach kurzer Zeit in den **Ruhemodus** zurück (bei uns: Geschwindigkeit statt Songtitel). Das erklärt **12:52** (eine Zeile) vs. **12:51** (zwei Zeilen) als **Moduswechsel**.

**„Wählbar“ vs. Basic (Stand 0.5.6):** Im Lab senden **E22** und **PiDrive** jetzt wählbare Demo-Listen bzw. ein **Quellen-Popup** (FM, DAB, Scanner, Web, …) und setzen bei Zeilenwahl **447/445/446** neu — **Fahrerprofil** weiter ohne Shell-Listen. Ob die HU die Auswahl sichtbar macht, ist auf dem letzten F20-Stand (**0.5.5**) noch **UNKNOWN** (vgl. [28.12. Listen](lab-results/lab-results-20261228-f20-basic-state24-menu-lab-field.md), [Browse-Delta](lab-results/aaidrive-vs-basic-id5-browse-20261231.md)).

**Code-Unterschied Fahrerprofil:** `shellBindings=false` — kein `RhmiMultimediaShell`, kein Demo-**458** vom Publisher; nur Live-**447/445/446**. E22/PiDrive senden Shell-Snapshots (Wire z. B. Lauf **#70**: `setData` auf **458**), was **ohne sichtbare HU-Wahl** trotzdem scheitern kann.

Die Formatter-Zeilen entsprechen `fahrerprofilId5Rows`. Auf 12:51 fehlt sichtbar `Verbrauch Ø` am Ende der Tank-Zeile (**446**); **UNKNOWN** ob Kürzung in diesem Modus oder fehlender Wert.

## 11. Nächste Experimente (P0)

1. Geführter F20-Standtest + kurze Fahrt mit Fahrerprofil-TECHNIK-Export (Update-Intervalle).
2. RHMI-Profil `id5-fahrerprofil-basic-rhmi` am HU mit Operator-Chips dokumentieren.
3. `capability-map` nur nach Roh-capture-Evidenz erweitern.