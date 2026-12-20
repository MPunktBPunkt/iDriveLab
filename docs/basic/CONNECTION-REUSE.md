# Verbindungsanteil — Wiederverwendbarkeit

**Kurz (Dez. 2026):** iDrive Basic nutzt **`:idrive-runtime`** + **`:feature-cds`** +
**`:idrive-auth-sas`** (`OemSecurityBridge`). Lab (**0.4.13**) importiert `lab.idrive.security`
transitiv über `:idrive-runtime`, hält aber Transport/SAS-UI im **`ConsoleViewModel`** —
Schichtendiagramm unten = Lab-Monolith (**0.4.2**). Modul-Karte: [MODULES-IST.md](MODULES-IST.md).

## Schichtenmodell

```
┌─────────────────────────────────────────────────────────┐
│  :app  Compose UI, ConsoleViewModel, OemSecurityBridge, │
│        SFTP, Lab-Intents, Auto-HU-Menü, CDS-UI           │  ← schwer wiederverwendbar
├─────────────────────────────────────────────────────────┤
│  ResearchLink ← RfcommLink | TcpTunnelLink               │  ← dünn, gut extrahierbar
│  BluetoothCatalog, Tunnel/CarAccessory-Listener          │  ← Android, kopierbar
├─────────────────────────────────────────────────────────┤
│  :capture  CapturePipeline (Bytes → events.jsonl)        │  ← wiederverwendbar (JVM)
├─────────────────────────────────────────────────────────┤
│  :protocol BCL, Etch, Decoder, MenuCalls, RhmiCalls      │  ← wiederverwendbar (JVM)
├─────────────────────────────────────────────────────────┤
│  :session  RecordingSession, Dateien                     │  ← wiederverwendbar (optional)
├─────────────────────────────────────────────────────────┤
│  :domain   Typen, AuthPhase, CDS outcomes                │  ← wiederverwendbar (JVM)
└─────────────────────────────────────────────────────────┘
```

## Was heute schon wiederverwendbar ist

| Komponente | Ort | Bewertung |
|------------|-----|-----------|
| BCL/Etch-Parser, Etch-RPC-Builder | `:protocol` | **Produktionsreif** für Forschung; JVM-testbar ohne Android |
| `ResearchStreamDecoder`, `StreamMode` | `:protocol` | RFCOMM+BCL vs TCP-Etch sauber getrennt |
| `CapturePipeline` | `:capture` | Kennt kein Bluetooth; nur Bytes + Session — **ideal für Core** |
| `ResearchLink` | `app/.../link/ResearchLink.kt` | Kleines Interface (`capture`, `send`, `close`) — **sollte ins Core-Modul** |
| `RfcommLink` / `TcpTunnelLink` | `app/.../bluetooth`, `tunnel` | Transportimplementierung, wenig UI — extrahierbar |
| Session-Dateiformat | `:session` + [DEVELOPER-SESSION-FORMAT.md](../DEVELOPER-SESSION-FORMAT.md) | Für Basic optional; für Lab Pflicht |

## Was noch am Monolithen hängt

Alles, was ein Basic-Konsument braucht, aber heute **nur** über `ConsoleViewModel` erreichbar ist:

| Fähigkeit | Problem |
|-----------|---------|
| Link-State-Machine | CONNECTED/AUTHENTICATED, Tunnel-Scan, RFCOMM 6→10, FGS — in ViewModel verzahnt |
| SAS-Ablauf | `OemSecurityBridge`, cert wire queue, `maybeFinishSas` — tausend Zeilen + UI-Updates |
| Etch-Schreiben nach Auth | Menü, CDS, RHMI sequenziert mit UI-`notice` und Auto-Flags |
| myBMW-Anbindung | Broadcast, CarProber-Scan, Package-Visibility — neben Bluetooth-UI |
| Fehler-/Reject-Policy | Rate-Limit, doppeltes Anmelden — korrekt für F20, aber nicht als API exportiert |

**Fazit:** Der **Byte-Pfad** (Transport → Pipeline → Protocol) ist wiederverwendbar. Die **Orchestrierung** (wann welcher Etch-Call, mit welchem Lebenszyklus) ist **nicht** als Library API vorhanden.

## Konzeptuelle API-Lücke

Ein Basic-Modul bräuchte etwa:

```kotlin
// Skizze — existiert so noch nicht
interface IdriveConnection {
  val linkState: StateFlow<LinkState>
  val authState: StateFlow<AuthState>
  suspend fun connect(options: ConnectOptions)
  fun disconnect()
  suspend fun authenticate(sas: SasMaterialPolicy = defaultLabPolicy())
  fun send(call: EtchOutbound) // oder ByteArray mit Evidence-Hook
}
```

Heute entspricht das **implizit** `ConsoleViewModel.connect*` / `startAuth` / `sendMenu*`, ohne Interface und ohne Test ohne Android `ViewModel`.

## Abhängigkeiten außerhalb des Repos

| Abhängigkeit | Basic-relevant |
|--------------|----------------|
| myBMW / Connected installiert & am Fahrzeug | ja (F20 SAS) |
| Bluetooth-Berechtigungen, FGS bei RFCOMM | ja |
| `probe.json` / Kit-Zertifikate | ja für CDS/RHMI; Basic kann mit Defaults starten |
| Research-Host SFTP | **nein** für Basic |

## Empfehlung

1. **Nicht** die ganze App kopieren — JVM-Module + `ResearchLink` zuerst formalisieren.
2. SAS und Link-State in **ein** `:idrive-runtime`-Modul (Android library) extrahieren; `ConsoleViewModel` wird dünner Client.
3. iDriveLab behält `:feature-lab` (SFTP, cert sweep UI, Session-Liste) als dickes Modul obendrauf.

Siehe Umsetzungsreihenfolge: [ROADMAP.md](ROADMAP.md).