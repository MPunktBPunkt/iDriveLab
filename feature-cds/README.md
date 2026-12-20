# :feature-cds

Android library — **CDS-Reducer ohne UI**. Abhängig von `:idrive-runtime` (`CdsEvent`) und `:domain` (Decoder).

## Öffentliche Typen

| Typ | Zweck |
|-----|--------|
| `CarTelemetry` | Fahrt-Tab (Drehzahl, Tank, Gang-Rohcode, Verbrauchszähler, …) |
| `VehicleState` | Fahrzeug-Tab (Türen, PDC, Sitze, Temperatur) |
| `CdsDashboard` | Kombination aus beiden |
| `CdsDashboardReducer` | Ein `CdsEvent` → neuer `CdsDashboard` |

Extensions: `CarTelemetry.withCdsEvent`, `VehicleState.withCdsEvent`.

## Verwendung

Siehe [docs/basic/BAUKASTEN.md](../docs/basic/BAUKASTEN.md) und [RUNTIME-API.md](../docs/basic/RUNTIME-API.md).

## Tests

```bash
./gradlew :feature-cds:test
```