# iDrive Basic — Runtime- & CDS-Vertrag (Ist)

Öffentliche Einstiegspunkte für Verbindung und CDS-Events. UI bleibt in `:app-basic`;
Reducer für Anzeige-Daten in `:feature-cds`.

## `:idrive-runtime`

### `IdriveConnection(context, cdsProperties, cdsPolicy = CdsPolicy.F20, options = ConnectionOptions())`

| Element | Semantik |
|---------|----------|
| `state: StateFlow<ConnectionState>` | `WAITING_MYBMW` → `CONNECTING` → `WAITING_CAR` / `CONNECTED` → `AUTHENTICATED` / `ERROR` |
| `cdsEvents: SharedFlow<CdsEvent>` | Nur Properties aus `cdsProperties`; kein Replay nach Reconnect |
| `run()` | Ein Lauf; Abbruch durch Coroutine-Cancel |
| `MyBmwLogin` | App muss `Application` implementieren; sonst kein Schreiben auf dem Tunnel |

### `ConnectionOptions`

| Feld | Default | Bedeutung |
|------|---------|-----------|
| `retryMs` | 3000 | Pause in `WAITING_CAR` / nach Fehler |
| `connectTimeoutMs` | 2500 | TCP-Pro Port bei Tunnel-Scan |
| `loginTimeoutMs` | 15000 | SAS-Budget pro Versuch |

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
| `CdsDashboard` + `CdsDashboardReducer` | Beide Tabs in einem Schritt (`reduce(state, event)`) |

Neue App: siehe [BAUKASTEN.md](BAUKASTEN.md). Modul-README: [`feature-cds/README.md`](../../feature-cds/README.md).

## `:idrive-auth-sas`

| Typ | Rolle |
|-----|--------|
| `OemSecurityBridge` | OEM `signChallenge`, P7B-Material, Diagnose |
| `CertStrategy`, `WireQueuePlanner` | vor allem iDriveLab; von Bridge genutzt |

`MyBmwTunnelSas` (`:idrive-runtime`) delegiert an die Bridge. Modul-README: [`idrive-auth-sas/README.md`](../../idrive-auth-sas/README.md).

## `:domain`

- `CdsGroup` / Katalog — welche Namen erlaubt sind
- `VehicleOccupancy` — **vorläufige** Sitz/Gurt-Semantik für Hero-Grafik (bis Feldmessplan)

## Geplant (nicht implementiert)

- SAS-Events als Flow (`SasAuthListener`)
- Property-Unsubscribe
- Lab-Transport über dieselbe `IdriveConnection`

Siehe [BACKLOG](BACKLOG.md) und [ROADMAP](ROADMAP.md).