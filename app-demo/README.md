# :app-demo

Minimale Referenz-App (**`lab.idrive.demo`**) für den Baukasten — nur Verbindungsstatus,
Geschwindigkeit und Drehzahl aus zwei CDS-Properties.

| Modul | Nutzung |
|-------|---------|
| `:idrive-runtime` | `IdriveConnection`, `MyBmwTunnelSas` via `DemoApplication` |
| `:feature-cds` | `CarTelemetry.withCdsEvent` |

Normative Anleitung: [docs/basic/BAUKASTEN.md](../docs/basic/BAUKASTEN.md).

## Build

```bash
export JAVA_HOME=… ANDROID_HOME=…
./gradlew :app-demo:assembleDebug
```

APK: `app-demo/build/outputs/apk/debug/app-demo-debug.apk`

SAS-Material: wie Basic, `preBuild` kopiert `~/idrive-lab/dist/sas-app.p7b` nach Assets (wenn vorhanden).

Nicht über Lab-Dist veröffentlicht — dient als Vorlage im Repo.