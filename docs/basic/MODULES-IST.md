# Gradle-Module — Ist-Stand (Baukasten)

Stand **Basic 0.2.15** auf `main`. Zielbild: [MODULE-GRAPH.md](MODULE-GRAPH.md).

## Übersicht

```mermaid
flowchart LR
  subgraph jvm[JVM]
    protocol[:protocol]
    domain[:domain]
    session[:session]
    capture[:capture]
  end
  auth[:idrive-auth-sas]
  runtime[:idrive-runtime]
  cds[:feature-cds]
  rhmi[:feature-rhmi]
  basic[:app-basic]
  demo[:app-demo]
  lab[:app]

  domain --> protocol
  capture --> protocol
  session --> domain
  runtime --> auth
  runtime --> capture
  cds --> runtime
  cds --> domain
  rhmi --> runtime
  basic --> cds
  basic --> rhmi
  basic --> runtime
  lab --> runtime
```

## Steckbriefe (was heute drin ist)

### JVM

| Modul | Inhalt |
|-------|--------|
| `:domain` | Typen, `CdsGroup`, `BasicCdsValues`, `VehicleCdsValues`, `VehicleOccupancy`, `BasicFieldReport` / `BasicFieldEvent` (Feldtest-Export v1) |
| `:protocol` | BCL/Etch, `MenuCalls`, RHMI-Builder, `EtchCorrelationReader` (`_messageId` / `_inReplyTo`) |
| `:session` | Session-Dateien |
| `:capture` | Byte-Pipeline zu Events |

### Android

| Modul | Paket(e) | Inhalt |
|-------|----------|--------|
| `:idrive-auth-sas` | `lab.idrive.security` | `OemSecurityBridge`, Zertifikat-Wire, Strategien, PEM/P7B-Hilfen |
| `:idrive-runtime` | `lab.idrive.runtime`, `lab.idrive.console.link` | `IdriveConnection`, `TunnelLoop`, `CdsClient`, `MyBmwTunnelSas`, `EtchSession` (`closeInfo`, `observeDecoded`, `callCorrelated`), `ConnectionDiagLog`, `BasicTripMeter` |
| `:feature-cds` | `lab.idrive.feature.cds` | `CarTelemetry`, `VehicleState`, `CdsDashboard` + Reducer |
| `:feature-rhmi` | `lab.idrive.feature.rhmi` | `AmMenuClient`, `MenuTrace`, `HuMenuState`; `RhmiMultimediaShell` / `RhmiShellBindings` (Debug-Referenz); optional `onTrace` für Feld-Timeline |
| `:app-basic` | `lab.idrive.basic` | Compose-UI, `CarService`, `FieldJournal` / `FieldTrace` (`files/field-runs/`), Dist `publishBasicDist` |
| `:app-demo` | `lab.idrive.demo` | Baukasten-Muster: 2 CDS, Status + Tacho (siehe `app-demo/README.md`) |
| `:app` | `lab.idrive.console` | iDriveLab (`ConsoleViewModel`, RHMI, SFTP, …) |

### Abhängigkeiten (Konsument)

| App / Lib | `implementation` typisch |
|-----------|---------------------------|
| Neue Minimal-App | `:app-demo` als Vorlage oder `:idrive-runtime` + `:feature-cds` |
| Nur SAS/Zertifikat testen | `:idrive-auth-sas` |
| Lab | `:capture` + `:idrive-runtime` (+ heute noch viel in `:app`) |

## Grenzen (noch nicht extrahiert)

| Fähigkeit | Heute |
|-----------|--------|
| RHMI-Upload (DESCRIPTION/Assets) | Basic: `:feature-rhmi` + `:app-basic` (ID5 in der APK). Lab: `:app`. Voller CDS-Katalog bleibt Lab |
| SFTP, Lab-Intents | `:app` debug |
| RFCOMM Transport | `:app` `RfcommLink` |
| `LinkCoordinator` einheitlich Lab+Basic | offen — Lab nutzt eigenes `TcpTunnelLink` in ViewModel |

## Namespace-Regel

- **Protokoll & Decoder:** `lab.idrive.domain` / `lab.idrive.protocol`
- **Verbindung:** `lab.idrive.runtime`
- **OEM-SAS:** `lab.idrive.security` (Modul `:idrive-auth-sas`)
- **CDS-UI-Zustand ohne Compose:** `lab.idrive.feature.cds`
- **Lab-only:** `lab.idrive.console.*`

Neue öffentliche APIs zuerst in Runtime/Feature stabilisieren, dann Lab umhängen (siehe [ROADMAP](ROADMAP.md)).