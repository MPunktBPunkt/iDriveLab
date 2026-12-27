# Bluetooth, myBMW und AAIdrive — wie die Verbindung wirklich aufgebaut wird

Stand: **27. Dezember 2026**. Quellen: **AAIdrive** und **IDriveConnectKit/Android** auf dem Lab-Host (`~/projects/AAIdrive`, `~/projects/IDriveConnectKitAndroid`), **iDriveLab** `app/`, Feld-Sessions Dezember 2026.

**Kurzantwort fürs Auto:** **myBMW/Connected** hält die **physische** Verbindung zum Fahrzeug (Bluetooth Classic, optional USB) und den **BCL-Multiplexer** zur Head Unit. Drittanbieter-Apps (**AAIdrive**, **iDriveLab**, **iDrive Basic**) sind **TCP-Clients auf `127.0.0.1:400x`** und sprechen darüber **rohes Etch** — sie öffnen **keinen** eigenen RFCOMM-Socket zur HU. Für euch bedeutet das: **Transport = myBMW-Tunnel**, gleiche SAS-/CDS-/RHMI-Kette wie in den Feldläufen — **nicht** „Bluetooth weglassen“, sondern **Bluetooth an myBMW delegieren**.

**Audio (Musik):** Etch in Car-Apps transportiert **keine** Musik-PCM/SBC-Frames (Desk-Audit **A-2026-192** @ [`47f1956`](https://github.com/MPunktBPunkt/technology-audit/tree/47f1956/audits/aaidrive-audio-transport-forensics-2026-12)). Wiedergabe läuft über **Android → A2DP**; Connected/`av_*` = **Steuerung + BMW-AV-Kontext** (siehe **A-2026-193**, [DEVELOPER-AUDIO-CONNECTED-A2DP.md](DEVELOPER-AUDIO-CONNECTED-A2DP.md), [Gesamtbericht 27.12.](lab-results/lab-results-20261227-aaidrive-audio-audit-gesamtbericht.md)).

Siehe auch: [LAB-TRANSPORT-TUNNEL.md](LAB-TRANSPORT-TUNNEL.md), [DEVELOPER-SAS-MYBMW.md](DEVELOPER-SAS-MYBMW.md), [FIELD-F20-DATA.md](FIELD-F20-DATA.md), [archive/AAIDRIVE-DEEP-ANALYSIS.md](archive/AAIDRIVE-DEEP-ANALYSIS.md).

---

## 1. Schichtenmodell

```mermaid
flowchart TB
  HU[Head Unit F20 NBT]
  OEM[myBMW / Connected App]
  BCL[BCL Session RFCOMM oder USB]
  TCP["Loopback TCP 127.0.0.1:4004–4008"]
  APP1[AAIdrive Etch + SAS]
  APP2[iDriveLab Etch + SAS]

  HU <-->|SPP / BCL Framing| BCL
  OEM --> BCL
  OEM --> TCP
  TCP <-->|kein BCL in der App| APP1
  TCP <-->|kein BCL in der App| APP2
```

| Schicht | Wer | Was |
|--------|-----|-----|
| **Kopplung** | Android + Nutzer | BT-Pairing Telefon ↔ Fahrzeug; optional USB (MTP/Accessory). |
| **Musik / Trigger** | Android BT-Profile | **A2DP** („Bluetooth-Musik“) — Connected-Doku: Apps-Link startet oft, wenn A2DP verbunden wird. |
| **OEM-Tunnel** | myBMW | **BCL** zur HU (Status, Watchdog, Dest **4004** u. a.); **localhost-Proxy** für Car-Apps. |
| **Car-App** | AAIdrive / iDriveLab | `Socket` → **Etch-RPC** (`sas_*`, `rhmi_*`, `cds_*`); **eigene SAS-Session** pro Paket/Modul. |

**Wichtig:** Grün bei AAIdrive bedeutet nur, dass **dessen** PKCS#7 und `sas_login` für `me.hufman.androidautoidrive` akzeptiert wurden. **iDriveLab** (`lab.idrive.console`) braucht **eigene** Wire-Bündel und OEM-`signChallenge` — unabhängig vom Tunnel.

---

## 2. Was myBMW konkret macht (ohne Reverse-Engineering des APK-Binaries)

Aus dem **öffentlichen Verhalten** (Broadcasts, Ports, AAIdrive/Kit) und [Connected Connection tips](https://github.com/BimmerGestalt/AAIdrive/blob/main/docs/connection.md):

1. **Security Service** binden — andere Apps nutzen `SecurityModule` / `signChallenge` (siehe [DEVELOPER-SAS-MYBMW.md](DEVELOPER-SAS-MYBMW.md)).
2. **Fahrzeug verbinden** über **USB** (zuverlässiger) oder **Bluetooth** (bequemer; A2DP-Toggle im Auto kann Apps-Link auslösen).
3. **BCL-Session** zur HU aufbauen (SPP-Kanal / USB-Accessory — von außen als Zustandsmaschine sichtbar).
4. **TCP-Listener** auf dem Telefon öffnen und Drittanbieter informieren.

### 2.1 Broadcasts (Kit-Vertrag)

`IDriveConnectionReceiver` / iDriveLab `CarAccessoryListener` hören u. a.:

| Intent | Bedeutung |
|--------|-----------|
| `com.bmwgroup.connected.accessory.ACTION_CAR_ACCESSORY_ATTACHED` | Proxy bereit: `EXTRA_BRAND`, `EXTRA_HOST`, `EXTRA_PORT`, `EXTRA_INSTANCE_ID` |
| `com.bmwgroup.connected.accessory.ACTION_CAR_ACCESSORY_DETACHED` | Tunnel weg → Apps zurück auf „Warten“ |
| `com.bmwgroup.connected.accessory.ACTION_CAR_ACCESSORY_INFO` | BCL-Diagnose: `EXTRA_STATE`, Bytes, Watchdog-RTT, `EXTRA_INSTANCE_ID` |
| `com.bmwgroup.connected.accessory.ACTION_CAR_ACCESSORY_TRANSPORT_SWITCH` | Physikalischer Transport: `EXTRA_TRANSPORT` = `BT`, `USB`, `ETH` |
| `io.bimmergestalt.carconnection.service` | Addon-Pfad mit gleichen EXTRAs (AAIdrive `MainService`) |

Typisch: **`EXTRA_HOST` = `127.0.0.1`**, Port siehe unten.

### 2.2 Localhost-Ports (Transport-Erkennung)

AAIdrive `MusicAppMode.TRANSPORT_PORTS` (aus Connected-Verhalten abgeleitet):

| Port | Zuordnung (AAIdrive) |
|------|----------------------|
| **4004** | USB-Apps-Tunnel |
| **4005–4006** | (weitere Instanzen / Scans — `CarProber` probiert **4004–4008**) |
| **4007** | **Bluetooth**-Apps-Tunnel |
| **4008** | Ethernet (selten am Telefon) |

Feldnachweis iDriveLab: häufig **`127.0.0.1:4007`** bei `linkProfile=vehicle-bmw` (BT im Auto), z. B. Sessions **16./17.12.2026**.

**Scan-Logik:** `CarProber` und iDriveLab `MyBmwTunnelPorts.PROBE_ORDER` — kurzer TCP-Connect-Test, dann SAS + `rhmi_getCapabilities` zur Markenerkennung.

### 2.3 Etch im Tunnel

Kit `IDriveConnection.getEtchConnection`:

```text
tcp://<host>:<port>?Packetizer.maxPktSize=8388608&TcpTransport.noDelay=true
```

Kein BCL-Header in den App-Bytes — der Proxy entkapselt Etch Richtung HU.

---

## 3. AAIdrive — keine direkte HU-Bluetooth-App-Verbindung

### 3.1 Laufzeitpfad

1. **`MainService`** startet **`CarProber`** (Hintergrund-Thread).
2. Parallel: **`IDriveConnectionReceiver`** reagiert auf **ATTACHED** (schneller als reiner Scan).
3. **`CarProber`** alle ~2 s (wenn noch nicht verbunden):
   - optional konfigurierte **`Connection_Probe_IPs`** (siehe Einstellungen);
   - immer **`127.0.0.1`**, Ports **4004–4008**.
4. Offener Port → **SAS-Kette** (Kit-Merge APP + OEM) → `rhmi_getCapabilities` → `IDriveConnectionStatus.setConnection`.
5. Keepalive: `ver_getVersion()` alle 5 s.
6. Pro Car-Modul (Music, Maps, …): **eigene** `getEtchConnection` + **erneutes SAS** mit modulspezifischem APP-Zertifikat aus Assets.

Referenz: `~/projects/AAIdrive/app/.../CarProber.kt`, `IDriveConnectKit/.../IDriveConnection.kt`.

### 3.2 AAIdrive-Einstellungen (Telefon-UI)

Die **Verbindungs-Checkliste** (Tab Navigation → Verbindung / Setup) kommt aus **`ConnectionStatusModel`** + **`CarConnectionDebugging`** — sie prüft **Voraussetzungen**, steuert aber **nicht** den RFCOMM zur HU:

| Anzeige | Was gemessen wird |
|---------|-------------------|
| Bluetooth verbunden | `BtStatus` — ACL zum Fahrzeug |
| Bluetooth-Musik (A2DP) | Profil verbunden — Hinweis wenn Apps-Link fehlt |
| USB / Dateiübertragung / Zubehör | `UsbStatus` — USB-Modus fürs Auto |
| BCL bereit / verbindend / verbunden | Broadcasts **`ACTION_CAR_ACCESSORY_INFO`** + **`IDriveConnectionStatus.isConnected`** |
| „Verbunden mit F20…“ | BCL + Capabilities (`vehicle.type` / `hmi.type`) |
| Fehlende Connected-App | Kein gebundener **Security Service** (myBMW nicht installiert/aktiv) |

**Hilfetexte (DE)** u. a. `txt_setup_enable_usbmtp`, `txt_setup_enable_bcl_mode` („Apps-Option im Fahrzeug“), `txt_setup_enable_bmwmine` (MyBMW angemeldet), `txt_setup_enable_bclspp_bt` (Bluetooth-Musik umschalten).

**Experten-Einstellung (Musik → Erweitert):**

- **`Connection_Probe_IPs`** (`lbl_connection_probe_ips`: „Versuche mit dem Auto über einen TCP Tunnel zu verbinden“) — kommagetrennte Liste `host` oder `host:port`; ohne Port wird auf dem Host **4004–4008** gescannt. Standard **leer** (nur localhost-Scan). Persistent als `Connection_Probe_IPs` in `AppSettings`.

**BCL-Tunnel Performance:** Auswertung der `ACTION_CAR_ACCESSORY_INFO`-Extras (Bytes, Watchdog-RTT, State). Nützlich wenn **SESSION_INIT** hängen bleibt → oft **Apps** im Fahrzeugmenü nicht freigegeben (`isBCLStuck` bei State `SESSION_INIT_BYTES_SEND`).

### 3.3 Was AAIdrive unter „Bluetooth“ meint

- **Physik:** BT/A2DP/USB-Status für den Nutzer.
- **Datenpfad zur HU:** fast immer **TCP auf localhost**, Port **4007** bei BT-Tunnel.
- **JPEG-Qualität Karte:** `MapAppMode` wählt bei BT andere Kompressionsparameter als USB — rein App-seitig, gleicher Etch-Socket.

AAIdrive-Doku: `~/projects/AAIdrive/docs/connection.md` (USB-Modus, Dont-kill-my-app für Connected).

---

## 4. iDriveLab — gleicher Tunnel, anderer Forschungsmodus

### 4.1 Produktpfad am F20 (empfohlen)

| Einstellung (Tab **Lab**) | Wirkung |
|---------------------------|---------|
| Transport **myBMW-Tunnel** | `TcpTunnelLink` — rohes Etch, Event **`TCP_TUNNEL_OPEN`** |
| **Auto verbinden** | `CarAccessoryListener` + Portscan wie CarProber |
| **Auto-Anmelden** / **Auto-Daten** | SAS + CDS nach Connect ([FIELD-F20-DATA.md](FIELD-F20-DATA.md)) |

Code: `CarAccessoryListener.kt`, `TcpTunnelLink.kt`, `ConsoleViewModel.connectMyBmwTunnel*`, `MyBmwTunnelPorts`.

**Unverändert gegenüber früheren erfolgreichen Fahrten:** Etch-Sequenz `sas_certificate` → Challenge → **myBMW** `signChallenge` → `sas_login`; CDS/RHMI danach auf **demselben Socket**.

**Was wegfällt gegenüber RFCOMM:** `BclPhoneBootstrap`, BCL-Knock, Kanal 6/10 — myBMW hat das bereits erledigt.

### 4.2 RFCOMM direkt (Labor / iDriveSim)

Nur wenn **kein** myBMW den Kanal blockiert:

- Transport **RFCOMM direkt**, Kanäle **[6, 10]**, `LinkEncoding.BCL_RFCOMM`.
- **Vor Sim:** myBMW **force-stop**, sonst oft kein Kanal 6.
- Am **echten F20** mit laufendem myBMW: paralleler RFCOMM-Direct von iDriveLab ist **nicht** unterstützt und konkurriert um SPP.

### 4.3 LinkProfile

Nach Connect: **`vehicle-bmw`** vs **`idrivesim`** (MAC **00:1A:7D:DA:71:02** oder Desk-Sim-Heuristik). SAS-Wire-Queue und Probe-Overlay hängen am Profil — nicht am Transport (Tunnel vs RFCOMM).

---

## 5. Antwort: „Bleiben wir einfach über TCP angebunden — ändert sich für uns nichts?“

| Thema | Antwort |
|-------|---------|
| **Wer macht Bluetooth?** | **myBMW** (plus System-BT-Stack). iDriveLab/AAIdrive nutzen das **nicht** direkt zur HU, wenn der Tunnel aktiv ist. |
| **Euer App-Transport** | **Ja — TCP localhost**, gleiche Etch-API wie in der Doku. |
| **SAS / PKCS#7** | **Nein — nicht „automatisch“ von AAIdrive.** Jedes Paket authentifiziert sich selbst; myBMW signiert nur, exportiert keinen Privatkey. |
| **HU-Menü / RHMI** | Unabhängig vom Transport — weiterhin **DESCRIPTION**-Upload, Whitelist, Feld-Issues siehe RHMI-Docs. |
| **Voraussetzungen im Auto** | myBMW **installiert, angemeldet**, Fahrzeug **gekoppelt**, **Apps-/Connected-Option** am HU aktiv, ggf. A2DP; Connected nicht vom OS beendet ([dontkillmyapp.com](https://dontkillmyapp.com/)). |
| **Parallelbetrieb** | **myBMW + iDriveLab-Tunnel** = normal. **myBMW + iDriveLab-RFCOMM** = vermeiden. **AAIdrive + iDriveLab** parallel möglich (jeweils eigener SAS auf demselben Proxy — unterschiedliche `applicationId`). |

**Praktisch für die nächste Fahrt:** Tab **Lab** → **myBMW-Tunnel**, Auto-Flags an, myBMW im Vordergrund/Whitelist; warten bis Car Accessory bzw. Port **4007** (BT) offen ist, dann **AUTHENTICATED** wie zuletzt — **kein** Wechsel auf RFCOMM nötig, sofern ihr nicht bewusst BCL am Telefon mitschneiden wollt.

---

## 6. Fehlerbilder (AAIdrive-UI ↔ Ursache)

| Symptom | Typische Ursache |
|---------|------------------|
| „Connected-App nicht gefunden“ | myBMW/MINI-App fehlt oder Security Service nicht gebunden |
| BCL „wartet“ trotz BT | Apps am HU nicht freigegeben / USB nur Laden / A2DP aus |
| `SESSION_INIT_BYTES_SEND` lange aktiv | HU **Apps** deaktiviert (AAIdrive `isBCLStuck`) |
| CarProber findet Port, SAS scheitert | Falsches PKCS#7 für **eure** `applicationId` — Tunnel ok, Material falsch |
| iDriveLab Tunnel, 30 s ohne RX | Proxy zu — myBMW getrennt; falscher Port; Quiet-Watchdog ([LAB-TRANSPORT-TUNNEL.md](LAB-TRANSPORT-TUNNEL.md)) |
| AAIdrive grün, iDriveLab nicht | Erwartbar — unterschiedliche Wire-Identität |

---

## 7. Code-Referenzen (Lab-Host)

| Thema | Pfad |
|-------|------|
| AAIdrive Portscan + SAS-Probe | `AAIdrive/.../CarProber.kt` |
| AAIdrive Verbindungs-UI | `AAIdrive/.../ConnectionStatusModel.kt`, `connections/CarConnectionDebugging.kt`, `BclStatusListener.kt` |
| Probe-IP-Einstellung | `AAIdrive/.../AppSettings.kt` (`CONNECTION_PROBE_IPS`), `MusicAdvancedSettingsFragment` |
| Kit Broadcasts / Etch-TCP | `IDriveConnectKitAndroid/.../IDriveConnectionReceiver.kt`, `IDriveConnectKit/.../IDriveConnection.kt` |
| iDriveLab Tunnel | `idrivelab/.../tunnel/CarAccessoryListener.kt`, `TcpTunnelLink.kt`, `link/MyBmwTunnelPorts.kt` |
| iDriveLab RFCOMM (Sim) | `idrivelab/.../bluetooth/RfcommLink.kt`, `BclPhoneBootstrap.kt` |

---

## 8. Offene Forschung (nicht Blocker fürs Auto)

- Exakte BCL-Bytefolge **innerhalb** myBMW (closed source) — für iDriveLab-Feldtest irrelevant, wenn Tunnel genutzt wird.
- Ob **USB** im Auto stabiler ist als **BT** für den **4004**-Proxy — AAIdrive empfiehlt USB; Feldteam nutzte meist BT + **4007**.
- Concurrent-Session-Limits des Proxys bei mehreren Drittapps gleichzeitig — empirisch AAIdrive + iDriveLab getrennt testen.