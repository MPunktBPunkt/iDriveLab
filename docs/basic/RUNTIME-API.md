# iDrive Basic — Runtime- & CDS-Vertrag (Ist)

Öffentliche Einstiegspunkte für Verbindung und CDS-Events. UI bleibt in `:app-basic`;
Reducer für Anzeige-Daten in `:feature-cds`.

## `:idrive-runtime`

### `IdriveConnection(context, cdsProperties, cdsPolicy = CdsPolicy.F20)`

| Element | Semantik |
|---------|----------|
| `state: StateFlow<ConnectionState>` | `WAITING_MYBMW` → `CONNECTING` → `WAITING_CAR` / `CONNECTED` → `AUTHENTICATED` / `ERROR` |
| `cdsEvents: SharedFlow<CdsEvent>` | Nur Properties aus `cdsProperties`; kein Replay nach Reconnect |
| `run()` | Ein Lauf; Abbruch durch Coroutine-Cancel |
| `MyBmwLogin` | App muss `Application` implementieren; sonst kein Schreiben auf dem Tunnel |

**Tunnel:** `CarAccessoryListener` zuerst, sonst `127.0.0.1` Ports 4004–4008 (`MyBmwTunnelPorts`).

**Nach AUTHENTICATED:** `CdsClient` subscribed exakt die übergebene Property-Menge; kein
Abbestellen einzelner Namen (HU-Aufruf nicht belegt).

### `CdsEvent`

- `property`, `raw` JSON, `quality` (`VALUE` | Fehler/leer)
- Reducer in `:feature-cds` ignorieren alles außer `VALUE` (Sentinel 255/-1 in Decodern)

## `:feature-cds`

| Typ | Rolle |
|-----|--------|
| `CarTelemetry` + `withCdsEvent` | Fahrt-Tab (Drehzahl, Tank, Gang-Rohcode, Verbrauchszähler, …) |
| `VehicleState` + `withCdsEvent` | Fahrzeug-Tab (Türen, PDC, Sitze, Gurte, Temperatur) |

Neue App: `implementation(project(":feature-cds"))`, Property-Liste wie `BasicSection.cdsProperties`,
dann `combine(connection.cdsEvents, …) { withCdsEvent }`.

## `:domain`

- `CdsGroup` / Katalog — welche Namen erlaubt sind
- `VehicleOccupancy` — **vorläufige** Sitz/Gurt-Semantik für Hero-Grafik (bis Feldmessplan)

## Geplant (nicht implementiert)

- `ConnectOptions` statt impliziter Flags
- `:idrive-auth-sas` mit SAS-Events
- Property-Unsubscribe

Siehe [BACKLOG](BACKLOG.md) und [ROADMAP](ROADMAP.md).