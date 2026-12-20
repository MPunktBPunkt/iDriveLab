# :idrive-auth-sas

Android library — **SAS / OEM-Zertifikate** für myBMW (`signChallenge`, P7B-Material, Kit-Merge).

Paket **`lab.idrive.security`** (historisch mit iDriveLab geteilt). Kein Tunnel, kein Compose.

## Kern-API

| Typ | Zweck |
|-----|--------|
| `OemSecurityBridge` | OEM Security Module, Zertifikatsvorbereitung, Challenge-Signatur |
| `SasAuthEvent` / `SasAuthPhase` / `SasAuthListener` | Fortschritt für UI oder Logging (keine Secrets) |
| `CertStrategy` / `WireQueuePlanner` | Lab-Reihenfolgen und Wire-Policies (auch iDriveLab) |
| `PemCertMerge`, `CertBundleInventory` | PKCS#7 / PEM-Hilfen |

Tunnel-SAS für Basic: `MyBmwTunnelSas` bleibt in **`:idrive-runtime`**, ruft diese Bridge auf.

## Abhängigkeit

```kotlin
implementation(project(":idrive-auth-sas"))
```

Transitiv über `:idrive-runtime` für die meisten Apps.

## Tests

```bash
./gradlew :idrive-auth-sas:test
```