# F20 · iDrive Basic Fahrerprofil — gespeicherte Fahrt (2027-01-01)

**Ziel:** `trips.json` aus dem Telefon (`files/driver-profile/trips.json`, Profil **FAHRT STOP**) als Referenz im Repo.

**Holen (Lab-Host, VPN/LAN):**

1. **APK ≥ 0.6.1 (111)** auf dem Telefon (Debug **Update holen** von `~/idrive-lab/dist/iDriveBasic-debug.apk`, oder `adb install -r` gleiche Signatur).
2. Debug-Kanal offen (VPN **18765**), oder funktionierendes **WLAN-ADB** (Drahtlose Debugging — Port wechselt).
3. Aus dem Repo:

```bash
./scripts/pull-basic-driver-trips.sh docs/examples/f20-field-20270101-basic-driver-trips/trips.json
```

Priorität: ADB `run-as lab.idrive.basic cat …`, Fallback: RHMI **`lab_driver_trips_dump`**.

**Status:** `trips.json` fehlt in Git, bis Schritt 1–3 mit erreichbarem Telefon durchgelaufen sind (Stand Agent-Lauf: ADB **offline**, Telefon noch APK **110** ohne Dump-RPC).

## Verbrauch (Was bedeutet „Ø“?)

| Anzeige | Quelle | Bedeutung |
|---------|--------|-----------|
| **Historie** (nach STOP) | `TripStatistics.averageConsumptionL100` | Mittel der **positiven** Verbrauchswerte in den **Proben dieser gespeicherten Fahrerprofil-Fahrt** (START→STOP). |
| **VERBRAUCH → „Jetzt“** | `instantConsumptionL100` | Momentanverbrauch (CDS). |
| **VERBRAUCH → „Ø Fahrt“** (während Aufzeichnung) | `drive.consumption1L100` / CDS **`driving.averageConsumption`** | **Fahrzeug-Durchschnitt** vom Boardcomputer, **nicht** neu aus den Proben berechnet — oft Bezug zum BC-Trip/Tank (HU-Semantik). |

Pro Probe speichert der `TripRecorder` `consumption1L100 ?: instantConsumptionL100`. Der Historie-Ø ist daher ein Mittel über die **aufgezeichnete Fahrt**, kann aber stark mit dem BCM-Durchschnitt korrelieren, wenn `averageConsumption` während der Fahrt kaum springt.

Siehe [driver-profile-end-to-end-review-20261231.md](../../lab-results/driver-profile-end-to-end-review-20261231.md) (Trip-Ø vs. CDS).