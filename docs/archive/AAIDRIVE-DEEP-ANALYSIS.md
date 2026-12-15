# AAIdrive — Tiefenanalyse (Connected / myBMW / Etch)

Stand: **12. Dezember 2026**. Quellen auf dem Lab-Host: `~/projects/AAIdrive`, `~/projects/IDriveConnectKitAndroid`, `~/projects/IDriveConnectKit` (Etch-IDL). Bezug iDriveLab **0.3.33+**.

**Ziel:** Verstehen, warum AAIdrive am F20 „grün“ werden kann und was iDriveLab für dieselben **Fähigkeiten** (CDS, Medienliste, RHMI-Menüs) nachbauen muss — unabhängig vom Transport.

Siehe auch: [AAIDRIVE-PARITY-BACKLOG.md](AAIDRIVE-PARITY-BACKLOG.md), [CONNECTED-LOCALHOST-TUNNEL.md](https://github.com/MPunktBPunkt/iDriveSim/blob/feature/bluetooth-capture/docs/CONNECTED-LOCALHOST-TUNNEL.md), [F20-SAS-OBSERVED.md](F20-SAS-OBSERVED.md).

---

## 1. Kurzantwort: „Gleicher RFCOMM“ ≠ gleiche Zertifizierung

**AAIdrive öffnet keinen eigenen RFCOMM-Socket zur Head Unit.** Die **MyBMW-/Connected-App** hält Bluetooth, BCL (u. a. OPEN **4004**, Watchdog **5001**) und einen **localhost-TCP-Proxy** (`127.0.0.1`, Ports **4004–4008**). AAIdrive ist **TCP-Etch-Client** auf diesem Proxy.

| Was geteilt wird | Was *nicht* geteilt wird |
|------------------|-------------------------|
| Physische BT-Sitzung OEM ↔ HU | PKCS#7-Identität pro Car-App |
| BCL-Multiplexer zur HU (logisch Dest **4004**) | `sas_login`-Session von AAIdrive für iDriveLab |
| myBMW `signChallenge` / `getCertificates` auf dem Telefon | HU-Trust für `lab.idrive.console` nur weil AAIdrive grün ist |

Die HU entscheidet pro **`sas_certificate`**, ob das vorgelegte Bündel zur **Remote-App-Identität** passt. Grünes AAIdrive überträgt sich nicht auf iDriveLab.

```mermaid
flowchart LR
  HU[Head Unit]
  OEM[myBMW RFCOMM+BCL]
  PX["TCP 127.0.0.1:400x"]
  AA[AAIdrive SAS + RHMI]
  IL[iDriveLab SAS + Labor]

  HU <--> OEM
  OEM <--> PX
  PX <--> AA
  PX <--> IL
```

---

## 2. Verbindungs-Pipeline (Pfad B — Car-App)

1. **MyBMW** verbindet USB und/oder BT (A2DP triggert oft Apps-Link).
2. Broadcast: `com.bmwgroup.connected.accessory.ACTION_CAR_ACCESSORY_ATTACHED` mit `EXTRA_HOST`, `EXTRA_PORT`, `EXTRA_BRAND`.
3. **`CarProber`** (`AAIdrive/CarProber.kt`): Socket-Scan **4004–4008**, dann SAS + `rhmi_getCapabilities` zur Markenerkennung.
4. **`IDriveConnection.getEtchConnection`**: `tcp://host:port?Packetizer.maxPktSize=8388608&TcpTransport.noDelay=true` — rohes Etch, kein BCL in der App.
5. Keepalive: `ver_getVersion()` alle 5 s nach erfolgreichem Probe.

Referenz-Ports: iDriveSim [CONNECTED-LOCALHOST-TUNNEL.md](https://github.com/MPunktBPunkt/iDriveSim/blob/feature/bluetooth-capture/docs/CONNECTED-LOCALHOST-TUNNEL.md); AAIdrive `MusicAppMode` / Desk **4007** (BT-Proxy).

---

## 3. SAS / Zertifikate (Gate B2)

### 3.1 CarProber (Erstanmeldung)

Für jede Marke (`bmw`, `mini`, optional `j29`):

1. **APP-P7B** aus Assets: `CarAppAssetResources("smartthings").getAppCertificateRaw(brand)` (Fallback `cdsbaseapp`).
2. **OEM-Connection-Leaf:** `SecurityAccess.fetchBMWCerts(brandHint)` → `loadAppCert` mit `appName = "SecurityService"`.
3. **`CertMangling.mergeBMWCert`:** APP ohne `a4a_root-ca`; BMW-Leafs mit CN **„connection“**.
4. Etch: `sas_certificate(merged)` → Challenge → `signChallenge()` (Default-`appName` oft leer) → `sas_login`.
5. `rhmi_getCapabilities("", 255)` → `vehicle.type`, `hmi.type`.

### 3.2 Pro Car-Modul (Music, Maps, …)

Jedes Modul erstellt **eigene** `getEtchConnection` und wiederholt SAS mit `carAppAssets.getAppCertificate(brand)` — bereits beim Lesen aus Assets **gemerged** (`CarAppAssetResources.getAppCertificate`).

### 3.3 iDriveLab-Delta

| Thema | AAIdrive | iDriveLab |
|-------|----------|-----------|
| Paket | `me.hufman.androidautoidrive` | `lab.idrive.console` |
| APP-P7B | `assets/carapplications/smartthings/...` | `sas-app.p7b` / OEM `getCertificates` |
| Wire-Priorität Feld | Immer Kit-Merge für Probe | F20-Default oft **ein** `oem_getCertificates` |
| Tunnel | Gleicher SAS-Ablauf auf TCP | Ab 0.3.33: **CarProber-Priorität** bei myBMW-Tunnel (Kit-Merge zuerst) |

**Feld-Erfolg** erfordert HU-akzeptiertes Material (B3-Golden, freigegebenes Merge, OEM-Parität) — nicht nur Tunnel.

---

## 4. Capabilities

- Nach SAS: große String-Map (**~176** Keys am Field-Stub, **~5306 B** wire).
- Steuert Feature-Gates (RHMI-Version, Länder, ID5/ID6, CDS-Features).
- AAIdrive: `CarInformationDiscovery`, `CarCapabilitiesModel`, Music/Map-Branches.

iDriveLab: Decoder + `capabilities.json` in Session; UI-Katalog noch dünn. Etch-Ping beim Tunnel nutzt dieselbe Methode **ohne** vorheriges SAS (nur Link-Test).

---

## 5. CDS — Werte auslesen

Etch-IDL (`BMWRemoting.etch`):

- `cds_create()` → Handle
- `cds_addPropertyChangedEventHandler(handle, ident, propertyName, intervalLimit)`
- `cds_getPropertyAsync(handle, ident, propertyName)` — **`ident` Pflicht**
- Callback: `cds_onPropertyChangedEvent` (JSON-String)

AAIdrive: `CDSConnectionEtch`, `CDSProperty`-Katalog, Subscriptions mit Intervall, JSON-Parsing (`CDSEventHandler`).

iDriveLab heute: `cds_create` + `cds_getPropertyAsync` **nur mit propertyName** (HU liefert `ident` in Events); vier Probe-Namen; **keine** Subscriptions.

---

## 6. Medienliste (App Manager)

IDL:

- `am_create(string deviceId, byte[] bluetoothAddress)`
- `am_addAppEventHandler(int handle, string ident)`
- `am_registerApp(int handle, string appId, Map values)` — **Int-Map** (Name, Icon 48×48, Kategorie, Gewicht, Übersetzungs-Slots 101–123, …)

AAIdrive `AMAppList`:

- `deviceId = "0"`, Bluetooth-Adresse **8 Byte** `\0\0\0\0\0\2\0\0`
- `ident` z. B. `me.hufman.androidautoidrive.music`
- Pro Media-App: `androidautoidrive.$packageName`

iDriveLab (vor Parität): `am_create` ohne Args; kein `am_addAppEventHandler`; vereinfachtes `am_registerApp` + `rhmi_setData` auf Musik-Modelle **444–447** (Handle **23** B3-Spine) — Laborhinweis für Sim/[PHONE-MENU](https://github.com/MPunktBPunkt/iDriveSim/blob/feature/bluetooth-capture/docs/PHONE-MENU.md), **kein** vollwertiger Medienlisten-Eintrag mit Icon.

---

## 7. Eigene Menüs (RHMI)

Ausführlicher Leitfaden inkl. Live-Grafik / Screen Mirroring: [RHMI-GRAPHICS-AND-SCREEN-MIRROR-DEVELOPER-GUIDE.md](RHMI-GRAPHICS-AND-SCREEN-MIRROR-DEVELOPER-GUIDE.md).

AAIdrive `MusicApp.createRhmiApp()` (vereinfacht):

1. `rhmi_create` + `RHMIMetaData`
2. `rhmi_setResourceCached` — **DESCRIPTION** (`ui_description.xml`), **TEXTDB**, **IMAGEDB** (ZIP pro Marke)
3. `rhmi_initialize`
4. `rhmi_addActionEventHandler` / `rhmi_addHmiEventHandler`
5. `loadFromXML` — Laufzeit-State-Machine (`RHMIApplicationEtch` / Background)
6. Dauerhaft: `rhmi_setData`, Focus, CDS **HMI context**

Assets-Pfad: `carapplications/$name/rhmi/$brand/…` (`CarAppAssetResources`).

**Ohne DESCRIPTION-Upload** erscheint in der HU kein AAIdrive-äquivalentes UI — nur Daten in fremden Modellen reicht für Feld-Menüs nicht.

iDriveSim **PiDrive** (`PIDRIVE-MENU.md`) testet Menü-**Ideen** über WebSocket — **anderer Nachweis** als Etch-RHMI am F20.

---

## 8. Repo-Querverweise

| Thema | Pfad (AAIdrive / Kit) |
|-------|------------------------|
| Tunnel-Probe | `AAIdrive/.../CarProber.kt` |
| Etch-TCP | `IDriveConnectKit/.../IDriveConnection.kt` |
| Merge | `IDriveConnectKitAndroid/.../CertMangling.kt` |
| Security | `IDriveConnectKitAndroid/.../SecurityAccess.kt` |
| Musik/RHMI | `AAIdrive/.../carapp/music/MusicApp.kt` |
| AM-Liste | `AAIdrive/.../carapp/AMAppList.kt` |
| CDS | `AAIdrive/.../cds/CDSConnection.kt` |
| Etch-IDL | `IDriveConnectKit/idriveconnectkit-etch/BMWRemoting.etch` |

Externe Assets: `AAIdrive/external/README.md` (Connected/MyBMW APKs → `carapplications/*.p7b`).

---

## 8b. SAS mit myBMW (eigenständige App)

Challenge/Login, PKCS#7-Merge, Tunnel: [SAS-MYBMW-AUTHENTICATION-DEVELOPER-GUIDE.md](SAS-MYBMW-AUTHENTICATION-DEVELOPER-GUIDE.md).

## 9. Folgerung für iDriveLab

1. **Transport** (RFCOMM vs. myBMW-Tunnel) ist orthogonal zu **SAS-Identität**.
2. **Parität** = gleiche Etch-Sequenzen + gleiche Zertifikatskonstruktion + RHMI-Assets — siehe Backlog.
3. Gegen **iDriveSim** weiter RFCOMM direkt; Tunnel-Feldtests nur mit echtem MyBMW Accessory.