# Soll-Modulgraph (Baukasten)

Ausgangslage Gradle heute: JVM-Module plus `:idrive-auth-sas`, `:idrive-runtime`,
`:feature-cds`, `:app-basic`, `:app` (mit SDK). **Ist-Details:** [MODULES-IST.md](MODULES-IST.md).
`:feature-cds`, `:idrive-auth-sas` und `:feature-rhmi` (AM Menü Stufe 1) sind angelegt; `:feature-research` offen.

Zielbild (Namen diskutierbar — hier ein konsistenter Vorschlag):

```mermaid
flowchart TB
  subgraph jvm[JVM — tests ohne SDK]
    protocol[:protocol]
    domain[:domain]
    session[:session]
    capture[:capture]
  end

  subgraph android[Android libraries]
    runtime[:idrive-runtime]
    auth[:idrive-auth-sas]
    cds[:feature-cds]
    rhmi[:feature-rhmi]
    research[:feature-research]
    uikit[:ui-idrive-kit optional]
  end

  subgraph apps[Applications]
    basic[:app-basic]
    lab[:app-lab]
  end

  protocol --> capture
  domain --> session
  domain --> capture
  session --> capture

  capture --> runtime
  protocol --> runtime
  domain --> runtime
  auth --> runtime
  runtime --> cds
  runtime --> rhmi
  runtime --> research
  uikit --> basic
  uikit --> lab
  cds --> basic
  rhmi --> basic
  cds --> lab
  rhmi --> lab
  research --> lab
  runtime --> basic
  runtime --> lab
  auth --> basic
  auth --> lab
```

## Modul-Steckbriefe

### `:idrive-runtime` (neu, Android Library)

- `ResearchLink`, `RfcommLink`, `TcpTunnelLink`
- `LinkManager` / `ConnectionCoordinator` (extrahiert aus ViewModel)
- Bindung an `CapturePipeline` + optional `RecordingSession`
- Kein Compose, kein SFTP

### `:idrive-auth-sas` (neu, Android Library)

- `OemSecurityBridge`, cert wire policy (F20 vs Sim)
- `SasAuthPhase` / `SasAuthEvent` / `SasAuthListener` (implementiert; Flow über `MyBmwTunnelSas.authEvents`)
- Kann von runtime nach CONNECTED aufgerufen werden

### `:feature-cds` (neu)

- Probe lesen, Subscribe-Schleife, Sparkline-Daten-Flow
- Keine Tab-UI — nur `CdsSessionController`

### `:feature-rhmi` (neu)

- AM-Register, RHMI bootstrap (0.4.2-Staging), Asset-XML
- Callbacks für HU-Fehler (`exceptionText`)

### `:feature-research` (neu)

- SFTP, `LabCommandActivity`, Status-JSON, cert-debug UI hooks
- Nur `:app-lab` dependency

### `:app-basic`

- Minimal-UI: Transport, Connect, Auth, ein Demo-Screen (z. B. Speed aus CDS)
- Kein Session-Upload, kein cert sweep

### `:app-lab`

- Heutige iDriveLab-Funktion; `ConsoleViewModel` schrumpft zu Facade über runtime + features

## Gradle / Publishing

| Artefakt | Konsument |
|----------|-----------|
| JVM-Module | CI, Desktop-Tools, iDriveSim-Tests |
| `idrive-runtime` + `auth` | basic, lab, evtl. separate Experiment-APKs |
| `feature-*` | nur Apps, die das Feature brauchen |

Lokales `publishToMavenLocal` ist optional; für ein privates Mono-Repo reichen `project(...)`-Dependencies.

## Paket-Namespace

Heute: `lab.idrive.console.*` (Forschung). Für Basic/langfristig:

- Core: `lab.idrive.core.*` oder `lab.idrive.runtime.*`
- Features: `lab.idrive.feature.cds.*`
- Lab-only bleibt `lab.idrive.console.*` oder `lab.idrive.lab.*`

**Migration:** schrittweise; öffentliche API zuerst stabilisieren, dann Packages verschieben (nicht Big-Bang).

## Was unverändert bleiben kann

`:protocol` / `:capture` / `:session` / `:domain` — bereits sauber JVM-only. Kein Zwang, sie in „Basic“ umzubenennen; sie sind der **Protokoll-Baukasten**, unabhängig von der App-Marke.