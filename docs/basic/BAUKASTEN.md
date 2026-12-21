# iDrive Basic 0.2.1 — Baukasten: neue App auf den Modulen

Ziel: eine **zweite Application** im selben Gradle-Projekt, die myBMW-Tunnel, SAS und
ausgewählte CDS-Werte nutzt — **ohne** iDriveLab-UI, SFTP-Host oder RHMI.

Normative API-Details: [RUNTIME-API.md](RUNTIME-API.md). Modul-Inventar: [MODULES-IST.md](MODULES-IST.md).

## 1. Gradle (mit Android SDK)

`settings.gradle.kts` bindet bei erkanntem SDK bereits ein:

| Modul | Rolle |
|-------|--------|
| `:protocol` … `:capture` | JVM — Etch/BCL, Sessions (transitiv) |
| `:idrive-auth-sas` | OEM `OemSecurityBridge`, Zertifikatsstrategien |
| `:idrive-runtime` | Tunnel, SAS-Aufruf über `MyBmwLogin`, CDS-Subscribe |
| `:feature-cds` | Reducer (`CarTelemetry`, `VehicleState`, `CdsDashboard`) |
| `:app-basic` | Vollständige Referenz-App |
| `:app-demo` | **Minimale** Referenz (`lab.idrive.demo`) — Status + Speed + RPM |

**Schnellstart:** Quellen in [`app-demo/`](../../app-demo/) kopieren oder mitlesen; README dort.

Neue App z. B. `:app-demo` klonen:

```kotlin
// app-demo/build.gradle.kts
dependencies {
    implementation(project(":idrive-runtime"))
    implementation(project(":feature-cds"))
    implementation(project(":capture")) // nur wenn Sessions/Rohbytes
}
```

## 2. Application + SAS

```kotlin
class DemoApplication : Application(), MyBmwLogin {
    private val sas = MyBmwTunnelSas(this)
    override suspend fun authenticate(tunnel: Socket): Boolean = sas.authenticate(tunnel)
}
```

`AndroidManifest.xml`: `android:name=".DemoApplication"`, Paketsichtbarkeit myBMW wie in `app-basic`.

Assets: `sas-app.p7b` (Build kopiert aus `~/idrive-lab/dist/` — siehe `app-basic` `copyBundledSasAppAsset`).

## 3. Verbindung starten

```kotlin
val properties = setOf("engine.RPMSpeed", "driving.speedActual") // Untermenge des Katalogs
val connection = IdriveConnection(
    context = appContext,
    cdsProperties = properties,
    options = ConnectionOptions(), // retry, connect/login timeouts
)
scope.launch { connection.run() }
```

`connection.state` und `connection.cdsEvents` beobachten.

## 4. CDS in die UI

**Variante A — ein Reducer:**

```kotlin
val reducer = CdsDashboardReducer()
var dash by mutableStateOf(CdsDashboard())
connection.cdsEvents.collect { event ->
    dash = reducer.reduce(dash, event)
}
```

**Variante B — nur Fahrt:**

```kotlin
telemetry = telemetry.withCdsEvent(event, consumptionRate, nowMs)
```

Property-Namen müssen in `CdsPropertyCatalog` stehen (`domain` / `CdsGroup`).

## 5. Was bewusst nicht mitkommt

- RHMI / Labor-Menü → später `:feature-rhmi`, nur Lab
- SFTP / Status-Inbox → `:feature-research` / iDriveLab
- Voller CDS-Katalog (~264 Namen) → iDriveLab-Probe

## 6. Qualitätssicherung

```bash
python3 scripts/test_basic_contract.py
./scripts/check-basic-release.sh
```

Feldund sim: [RELEASE-CHECKLIST](RELEASE-CHECKLIST.md).

## 7. Nächste Extraktionsschritte

Siehe [BACKLOG](BACKLOG.md): Lab-`ConsoleViewModel` an `:idrive-runtime`, `:feature-rhmi`, Play-freier SAS-Client.