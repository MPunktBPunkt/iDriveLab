# iDrive Basic — Runtime- & CDS-Vertrag (Ist)

Stand App **0.2.1**. Öffentliche Einstiegspunkte für Verbindung und CDS-Events. UI bleibt in `:app-basic`;
Reducer für Anzeige-Daten in `:feature-cds`.

## `:idrive-runtime`

### `IdriveConnection(context, cdsProperties, cdsPolicy = CdsPolicy.F20, options = ConnectionOptions())`

| Element | Semantik |
|---------|----------|
| `state: StateFlow<ConnectionState>` | `WAITING_MYBMW` → `CONNECTING` → `WAITING_CAR` / `CONNECTED` → `AUTHENTICATED` / `ERROR` |
| `cdsEvents: SharedFlow<CdsEvent>` | Nur Properties aus `cdsProperties`; kein Replay nach Reconnect |
| `session: StateFlow<EtchSession?>` | Offene, authentifizierte Etch-Sitzung für weitere Nutzer (z. B. `:feature-rhmi`); `null` außerhalb von AUTHENTICATED. Nutzer teilen den einzigen Reader und schließen die Sitzung nie |
| `sasAuthEvents: SharedFlow<SasAuthEvent>` | SAS-Fortschritt, wenn `Application` auch [SasAuthEventsProvider] nutzt (siehe unten) |
| `run()` | Ein Lauf; Abbruch durch Coroutine-Cancel |
| `MyBmwLogin` | App muss `Application` implementieren; sonst kein Schreiben auf dem Tunnel |

[SasAuthEventsProvider]: ../../idrive-runtime/src/main/kotlin/lab/idrive/runtime/SasAuthEventsProvider.kt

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

## `:feature-rhmi`

| Typ | Rolle |
|-----|--------|
| `AmMenuClient(session, spec)` | `register(): Flow<HuMenuEvent>` — `am_create` → `am_addAppEventHandler` → `am_registerApp`, danach Tipps (`am_onAppEvent` der eigenen `amAppId`) und alle AM/RHMI-Nachrichten bis Linkende |
| `HuMenuState` + `withEvent` | Phase, Schritt, Handle, Tipps, Protokoll (80), HU-Fehler (20) |
| `AmAppSpec` (`:protocol`) | `LAB` (`lab.idrive.console`, im Feld belegt), `BASIC` (`lab.idrive.basic`, offen) |

Kein RHMI-Upload. Modul-README: [`feature-rhmi/README.md`](../../feature-rhmi/README.md).

## `:idrive-auth-sas`

| Typ | Rolle |
|-----|--------|
| `OemSecurityBridge` | OEM `signChallenge`, P7B-Material, Diagnose |
| `SasAuthEvent` / `SasAuthPhase` / `SasAuthListener` | UI-taugliche Login-Schritte (ohne Zertifikatsbytes) |
| `CertStrategy`, `WireQueuePlanner` | vor allem iDriveLab; von Bridge genutzt |

`MyBmwTunnelSas` (`:idrive-runtime`) delegiert an die Bridge und publiziert `authEvents`
(**non-blocking**, auch ohne Collector — darf den Login nicht verzögern).
Typisches Muster: `class App : Application(), MyBmwLogin, SasAuthEventsProvider` mit lazy
`MyBmwTunnelSas`; `IdriveConnection.sasAuthEvents` weiterleiten. Modul-README:
[`idrive-auth-sas/README.md`](../../idrive-auth-sas/README.md).

## `:domain`

- `CdsGroup` / Katalog — welche Namen erlaubt sind
- `VehicleOccupancy` — **vorläufige** Sitz/Gurt-Semantik für Hero-Grafik (bis Feldmessplan)

## Geplant (nicht implementiert)

- Property-Unsubscribe (HU-Aufruf nicht belegt)
- Lab-Transport über dieselbe `IdriveConnection`

Siehe [BACKLOG](BACKLOG.md) und [ROADMAP](ROADMAP.md).