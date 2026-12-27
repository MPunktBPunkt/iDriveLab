# RHMI-Grafik & Screen Mirroring — Entwicklerleitfaden (eigenständige App)

Stand: **25. Dezember 2026**. Ziel: eigene Inhalte auf einem freigegebenen Layout der BMW-Head Unit (NBT Evo, F20-Lab). Lab-Referenz-Sessions vom 16.12. enden beim Ressourcen-Upload. Basic zeigt am F20 Cover und Toolbar auf der akzeptierten ID5-Shell ([HU-Fotos 25.12.](basic/screenshots/README.md), [Landkarte](basic/ID5-DESCRIPTION-MAP.md)).

**Scope:** öffentlich dokumentiertes Protokoll (Etch/BMWRemoting), Feldbeweise, Referenzimplementierungen (AAIdrive, IDriveConnectKit). **Kein** offizieller BMW-API-Vertrag; HU-Verhalten kann je nach I-Step / Marke abweichen.

**Siehe auch:** [archive/AAIDRIVE-DEEP-ANALYSIS.md](archive/AAIDRIVE-DEEP-ANALYSIS.md), [LAB-TRANSPORT-TUNNEL.md](LAB-TRANSPORT-TUNNEL.md), [archive/F20-SAS-APP-P7B.md](archive/F20-SAS-APP-P7B.md), [DEVELOPER-RHMI.md](DEVELOPER-RHMI.md), Forensik [DEEP_FORENSIC_RHMI_SCREENMIRROR_20261117.md](https://github.com/MPunktBPunkt/bt-analyzer/blob/main/docs/analysis/DEEP_FORENSIC_RHMI_SCREENMIRROR_20261117.md), Audit [A-2026-188](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/bmw-rhmi-imagedata-wire-2026-12).

---

## 1. Kurzantwort: „Ganzer Bildschirm“ und „beliebige Grafik“

| Frage | Antwort |
| --- | --- |
| Wird der Handy-Bildschirm 1:1 gespiegelt? | **Nur über Apps/Add-ons**, die RHMI-**Image-Widgets** mit JPEG/PNG-Bytes füttern — kein HDMI-Rohkanal. |
| Kann ich beliebige Grafiken senden? | **Ja**, als `RHMIResourceType.IMAGEDATA` (typisch **JPEG**) an ein **`RaImageModel`** via `rhmi_setData`, oder als Einträge in **IMAGEDB** / Listenzeilen. |
| Ist das Video (30–60 fps)? | **Nein** als garantierter Videostream — praktisch **periodische `setData`-Updates** (AAIdrive Karte: ~Qualität 12–65 je nach BT/USB und Interaktion). Feld: **~200 KiB**-Bursts beobachtet. |
| Was braucht die HU zuerst? | **SAS-Login**, **`rhmi_create`**, Upload **`DESCRIPTION`** (XML), optional **IMAGEDB/TEXTDB**, **`rhmi_initialize`**, Event-Handler, sichtbarer **State** + **Focus**. |

---

## 2. Begriffe

| Begriff | Bedeutung |
| --- | --- |
| **myBMW / Connected** | Offizielle App; hält BT zum Fahrzeug und proxyt **BMWRemoting** auf `127.0.0.1:4004–4008` (TCP). |
| **Etch** | RPC-Framing über den Tunnel (oder über BCL/RFCOMM in Forschungs-Setups). Methoden wie `rhmi_setData` sind **SDBM-gehashte** Etch-Nachrichten. |
| **BCL** | Bluetooth Control Layer — kapselt Etch-Payloads in RFCOMM-Frames (`src`/`dest` Ports, z. B. 17 → HU). |
| **SAS** | Security Access: `sas_certificate` → 16-Byte-Challenge → Signatur → `sas_login`. Ohne SAS: keine zuverlässige Remoting-Session. |
| **RHMI** | Remote HMI: XML-definierte **States**, **Components**, **Models**; Laufzeit-Updates per `rhmi_setData` / `rhmi_setProperty`. |
| **Car-App** | Logische Drittanbieter-UI mit eigener `RHMIMetaData.id` (String), eigener **DESCRIPTION**-Resource und PKCS#7-**APP-Zertifikat**. |
| **AM** (App Manager) | `am_registerApp` — Icon/Eintrag in der Medien-/App-Liste der HU (optional für „sichtbare“ Drittapp). |

---

## 3. Drei Wege „Screen Mirroring“ im Ökosystem

### 3.1 AAIdrive **Karten-VirtualDisplay** (gmap/mapbox)

**Referenz:** `AAIdrive` → `MapAppService`, `VirtualDisplayScreenCapture`, `FrameUpdater`, `FullImageView`.

Ablauf:

1. `VirtualDisplay` rendert Google Maps (oder Mapbox) in einen `ImageReader`.
2. `FrameUpdater` liest Frames, **komprimiert JPEG** (`Bitmap.compress`, Qualität dynamisch).
3. Bytes werden an `RaImageModel.value` gehängt → Kit ruft intern `rhmi_setData(modelId, RHMIResourceData(IMAGEDATA, bytes))` auf.

**Lab-Messung:** `LabScreenMirrorLog.frameSent(width, height, byteSize, dest)` schreibt `screen-mirror-journal.jsonl` (nur **gmap/mapbox**-Build, nicht **nomap**).

### 3.2 **BimmerGestalt Screen-Mirror-Add-on**

**App-ID (Feld/Lab):** `io.bimmergestalt.idriveconnectaddons.screenmirror`  
**Separates Produkt**, nicht im AAIdrive-Repo. Registriert sich per `am_registerApp`; Wire zeigt **große `rhmi_setData`-Bursts** (JPEG an Image-Model), oft nach `rhmi_onActionEvent` / Fokus auf Vollbild-State.

Feldbeweis: [DEEP_FORENSIC_RHMI_SCREENMIRROR_20261117.md](https://github.com/MPunktBPunkt/bt-analyzer/blob/main/docs/analysis/DEEP_FORENSIC_RHMI_SCREENMIRROR_20261117.md) §4 (~216 KiB, Auflösung ~324×666).

### 3.3 **Statische / generierte Grafik** (beliebig)

Gleicher Mechanismus wie 3.1/3.2, aber Datenquelle = **Canvas**, **geladene PNG**, **QR-Code**, **Diagramm** statt VirtualDisplay:

- `RaImageModel.value = jpegBytes`, oder
- Album-Cover-Pattern: `RHMIResourceData(IMAGEDATA, …)` in **Listen** (`RaListModel` + `RHMIDataTable`).

Musik-UI in AAIdrive nutzt dieselbe `RaImageModel`-Kette für Cover (Qualität ~60, max. 180×180 in `EnqueuedView`).

---

## 4. Architektur (End-to-End)

```mermaid
flowchart TB
  subgraph phone [Android Telefon]
    APP[Eigene App / CarAppService]
    VD[Optional VirtualDisplay]
    SEC[SecurityAccess / myBMW SignChallenge]
    ETCH[Etch Client BMWRemoting]
    APP --> VD
    VD --> APP
    APP --> SEC
    APP --> ETCH
  end
  subgraph proxy [myBMW]
    TCP["127.0.0.1:4004-4008"]
  end
  subgraph link [Bluetooth]
    BCL[BCL / RFCOMM]
  end
  subgraph hu [Head Unit]
    RHMI[RHMI Renderer]
  end
  ETCH --> TCP
  TCP --> BCL
  BCL --> RHMI
```

**Produktionspfad am echten F20:** App → **TCP localhost** (myBMW) → HU.  
**Lab/Sim:** direktes **RFCOMM** mit BCL-Wrapper (iDriveLab `StreamMode.TCP_ETCH` bzw. BCL) — gleiche Etch-Methoden, anderer Transport.

---

## 5. Transport: Verbindung herstellen

### 5.1 myBMW-Tunnel (empfohlen am Fahrzeug)

1. myBMW mit Fahrzeug gekoppelt und eingeloggt.
2. Broadcast **`ACTION_CAR_ACCESSORY_ATTACHED`** (oder Polling): Host `127.0.0.1`, Port aus **4004–4008** (erster offener Port gewinnt — siehe AAIdrive `CarProber.kt`).
3. **TCP connect**; darüber **Apache Etch**-Session zu `BMWRemoting`.

AAIdrive `MapApp` öffnet explizit:

```kotlin
LabEtch.open(host, port, listener)  // → BMWRemotingServer
```

Dokumentation iDriveLab: [LAB-TRANSPORT-TUNNEL.md](LAB-TRANSPORT-TUNNEL.md), [DEVELOPER-SAS-MYBMW.md](DEVELOPER-SAS-MYBMW.md).

### 5.2 RFCOMM (Forschung / iDriveSim)

- Kanal **6**, Fallback **10**; vorher myBMW beenden, wenn SPP-Konflikt.
- Nach BCL-Handshake: Etch wie oben.

### 5.3 Verbindungs-Intent (Car-App-Services)

`CarAppService` in AAIdrive wird vom `MainService` mit Connection-Intent gebunden; `IDriveConnectionReceiver` füllt `IDriveConnectionStatus` (host, port, brand). Eine eigenständige App muss dieselben Status-Felder setzen oder selbst Tunnel-Parameter kennen.

---

## 6. SAS — Voraussetzung für jede Remoting-App

Ausführlich (Challenge, myBMW-Signatur, F20-Wire): [DEVELOPER-SAS-MYBMW.md](DEVELOPER-SAS-MYBMW.md).

Etch-IDL (`IDriveConnectKit/idriveconnectkit-etch/BMWRemoting.etch`):

```text
byte[] sas_certificate (byte[] data) throws …;
void     sas_login     (byte[] data) throws …;
```

### 6.1 Typische Sequenz (Kit-Stil)

1. **APP-PKCS#7** laden (öffentliche Zertifikate, **kein** privater Schlüssel in der Datei).
2. Optional **Kit-Merge** mit BMW-**Connection**-Leaf aus `getCertificates` / `loadAppCert` (siehe `CertMangling.mergeBMWCert`).
3. `challenge = connection.sas_certificate(appP7b)`
4. `signature = SecurityAccess.signChallenge(challenge)` — Schlüssel bleibt in **myBMW/Connected**.
5. `connection.sas_login(signature)`

AAIdrive `MapApp` (vereinfacht):

```kotlin
val appCert = carAppAssets.getAppCertificate(brand).readBytes()
val challenge = carConnection.sas_certificate(appCert)
val login = securityAccess.signChallenge(challenge = challenge)
carConnection.sas_login(login)
```

### 6.2 Material für F20 (iDriveLab-Stand)

- APP-Seite: **`smartthings.p7b`** aus AAIdrive-Assets (6177 B) — [F20-SAS-APP-P7B.md](F20-SAS-APP-P7B.md).
- **Eigene** `applicationId` braucht **eigenes** von der HU akzeptiertes Bündel oder OEM-Pfad — SAS-Identität ist **pro App**, nicht von AAIdrive „mitgeliehen“.

---

## 7. RHMI-Bootstrap (Pflichtreihenfolge)

Quelle: `BMWRemoting.etch`, AAIdrive `MusicApp` / `MapApp`, Kit `RHMIApplicationEtch`.

| Schritt | Methode | Zweck |
| --- | --- | --- |
| 1 | `rhmi_getCapabilities("", 255)` | Display-Größe, `hmi.type`, `vehicle.type` — **vor** Layout (oder aus CarProber-Cache). |
| 2 | `rhmi_create(token, RHMIMetaData)` | Handle für diese Car-App. `metaData`: `id`, `name`, `vendor`, `VersionInfo`. |
| 3 | `rhmi_setResourceCached` (Client-Logik) | Für jede freigegebene Ressource `rhmi_checkResource`, nur bei `false` hochladen und Annahme abwarten. |
| 4 | `rhmi_initialize(handle)` | HU parsed XML, allokiert UI-Slots. |
| 5 | `rhmi_addActionEventHandler` / `rhmi_addHmiEventHandler` | IJog-Wheel, Fokus, Buttons. |
| 6 | `rhmi_setState` | Aktive „Seite“ zeigen. |
| 7 | Laufzeit | `rhmi_setData`, `rhmi_setProperty`, `rhmi_triggerEvent`. |

**Ohne Schritt 3–4** existieren die **modelId**-Nummern aus dem XML nicht auf der HU — `setData` endet in `ServiceException` oder „param handle is invalid“ (auch bei barem Tunnel-Ping ohne SAS/RHMI-Session).

### 7.1 `rhmi_setData` (Grafik-kritisch)

```text
void rhmi_setData (int handle, int modelId, object value)
```

Werttypen (praxisnah):

| Modell-Typ | `value` (Etch/Java) |
| --- | --- |
| `RaImageModel` | `RHMIResourceData(IMAGEDATA, byte[])` — **JPEG oder PNG** raw bytes |
| `RaImageModel` (Referenz) | `RHMIResourceIdentifier(IMAGEID, id)` — Verweis auf IMAGEDB |
| `imageIdModel` (ID5-Toolbar 465–475) | **`IMAGEID`**. JPEG/`IMAGEDATA` auf diesen IDs leerte die F20-Toolbar (25.12., DEBUG) |
| `RaDataModel` | `String` |
| `RaIntModel` / `RaBoolModel` | `Int` / `Boolean` |
| `RaListModel` | `RHMIDataTable` mit Zellen, u. a. `RHMIResourceData(IMAGEDATA, …)`. ID5-Playlist **458** hat 10 Spalten |

Kit-Implementierung (`IDriveConnectKit/.../RHMIModelLive.kt`):

```kotlin
// RaImageModel setter → setModel → rhmi_setData
val data = BMWRemoting.RHMIResourceData(BMWRemoting.RHMIResourceType.IMAGEDATA, value)
app.setModel(id, data)
```

AAIdrive Hintergrund-Transport (`RHMIApplicationEtchBackground`):

```kotlin
remoteServer._async._begin_rhmi_setData(rhmiHandle, modelId, value)
```

Antwort kann **`ServiceException`** sein (HU lehnt Modell/Wert ab) — im Lab als Etch-Exception-Typ `de.bmw.idrive.BMWRemoting.ServiceException` (Hash `0x5A6F115C`) sichtbar.

---

## 8. UI-DESCRIPTION (XML) — was eine „eigene App“ definieren muss

Die DESCRIPTION ist **kein** optionaler Kosmetik-Upload: sie definiert:

- **`raImageModel`** — Ziel für Bitmap-Bytes (model **id** = erstes Argument von `rhmi_setData`).
- **`imageIdModel`** — Toolbar-/Status-Icons per IMAGEID, nicht per JPEG.
- **`raDataModel`**, **`raListModel`**, … — Text, Listen, Kombinationen.
- ID5-Sichtshell: `audioHmiState` **24** ([Landkarte](basic/ID5-DESCRIPTION-MAP.md)).
- **`hmiState`** — Seiten mit **Komponenten** (`image`, `list`, `button`, …).
- **Events** — `focusEvent`, `actionEvent` — für Rotary / Touch auf der HU.

Kit lädt XML via `RHMIApplication.loadFromXML(bytes)` und erzeugt `RHMIModelLive.*`-Proxies.

**Zwei verschiedene Entwicklungswege:** Im Simulator darf eine eigene XML das Layout
definieren. Am Fahrzeug nur ein für die eigene App autorisiertes Paket unverändert
verwenden. Schon Umformatieren ändert die Bytes. Die dokumentierte Freigabeliste
ist eine mögliche Ursache des Upload-Fehlers, kein durch die Fehlermeldung bestätigter
Befund. Siehe [Ablauf und Feldbelege](DEVELOPER-RHMI.md).

**Minimalstrategie für den ersten sichtbaren Frame:**

1. Paket vor dem Senden lesen. Einen State mit sichtbarer `image`-Komponente,
   zugehörigem `raImageModel` und passendem `focusEvent` bestimmen. Die ID des
   Bildmodells ist weder die Komponenten-ID noch die State-ID.
2. Nach erfolgreichem Bootstrap auf den App-Start reagieren. Den Ziel-State über
   das konfigurierte Fokusereignis ansprechen und die Sichtbarkeit prüfen.
3. Ein kontrastreiches Testbild einmalig als `RHMIResourceData(IMAGEDATA, jpeg)`
   über `rhmi_setData(handle, imageModelId, value)` senden. Einen Titel separat
   als String an ein gebundenes `RaDataModel` schreiben. Für beide Antworten prüfen.
4. Gibt es zusätzlich eine `list`, die linke Spalte mit „Übersicht“ und „Motor“
   an das zugehörige Listenmodell binden. Auswahl über die zugeordnete Aktion
   verarbeiten und bestätigen. Fehlt die Liste, zunächst beim Einzelbild bleiben.
   Position und Größe hängen vom verfügbaren Layout ab.
5. Erst danach Text oder Grafik aus `sensors.temperatureExterior` bzw. `engine.RPMSpeed`
   aktualisieren. Gleichbleibende Frames nicht erneut senden; bei Fokusverlust
   pausieren. Bei ungültigen Daten keine erfundene Null darstellen.

---

## 9. Live-Bild: VirtualDisplay-Pipeline (Referenz)

Dateien: `VirtualDisplayScreenCapture.kt`, `FrameUpdater.kt`, `FullImageView.kt`. Ausführliches iDrive-Basic-Konzept (Phasen, ID5-Grenzen): [basic/ID5-MIRROR-LAB-PROFILE-CONCEPT.md](basic/ID5-MIRROR-LAB-PROFILE-CONCEPT.md).

### 9.1 Konfiguration

```kotlin
interface ScreenCaptureConfig {
    val maxWidth: Int
    val maxHeight: Int
    val compressFormat: Bitmap.CompressFormat  // JPEG
    val compressQuality: Int
}
```

`RHMIDimensions.create(rhmi_getCapabilities-map)` liefert **visibleWidth/visibleHeight** (Margins für BMW-Toolbars abgezogen — siehe `RHMIDimensions.kt`: Keys `hmi.display-width`, `hmi.display-height`, `hmi.type`, …).

AAIdrive **dynamische Qualität** (`DynamicScreenCaptureConfig`):

| Transport | Idle | Nach User-Interaktion (~5 s) |
| --- | --- | --- |
| Bluetooth | JPEG **40** | **12** |
| USB | **65** | **40** |

Statischer Default in Tests: `StaticScreenCaptureConfig(1000, 400, quality = 65)`.

### 9.2 Frame-Schleife

1. `ImageReader.acquireLatestImage()` → `Bitmap`.
2. `compressBitmap` → `ByteArray`.
3. Ziel-`RaImageModel` setzen (löst `rhmi_setData` aus).
4. `postDelayed` ~0 ms bei Backlog, sonst ~1000 ms — **kein** festes 60 Hz.

### 9.3 Fenster / Fokus

`FullImageView`: Bei **Focus** werden WIDTH/HEIGHT der Image-Komponente gesetzt, `frameUpdater.showWindow(w, h, imageModel)` startet Lieferung; bei Focus-Verlust `hideWindow`.

Ohne **Focus-Event** (`rhmi_triggerEvent`) sieht der Fahrer oft **keinen** Vollbild-Frame — nur Daten auf dem Modell reicht nicht.

---

## 10. Beliebige Grafik ohne VirtualDisplay

### 10.1 Einzelbild (einfachster Pfad)

```text
JPEG encoden (Auflösung ≤ visibleWidth × visibleHeight)
→ rhmi_setData(handle, imageModelId, RHMIResourceData(IMAGEDATA, jpeg))
```

PNG funktioniert in vielen Pfaden ebenfalls (`RHMIResourceType.IMAGEDATA`).

### 10.2 Icon in der App-Liste (AM)

`am_create` → `am_addAppEventHandler` → `am_registerApp` mit Map (**Int-Keys**): Name, **48×48 Icon** als Byte-Array, Kategorie, Gewicht, Übersetzungs-IDs 101–123, …

Siehe AAIdrive `AMAppList.kt`, iDriveLab-Parität [AAIDRIVE-PARITY-BACKLOG.md](AAIDRIVE-PARITY-BACKLOG.md).

### 10.3 IMAGEDB (Assets)

`rhmi_setResourceCached(handle, IMAGEDB, zipBytes)` — Icons in XML als `imageId` referenzieren statt roher Bytes pro Frame (spart Bandbreite für statische UI).

ID5-Spotify-Referenzpaket (32 PNGs, statische vs. runtime-leere `imageIdModel`, State 23/24): normatives Inventar
[technology-audit `IMAGEDB-ICON-INVENTORY.md`](https://github.com/MPunktBPunkt/technology-audit/blob/main/technologies/bmw-rhmi/IMAGEDB-ICON-INVENTORY.md);
lokale Rekonstruktion: `tools/rhmi-imagedb-inventory.py` gegen `app-basic/src/main/assets/rhmi/id5/`.

---

## 11. Bildgrößen & Bandbreite (Planung)

| Beobachtung | Quelle |
| --- | --- |
| ~**216 KiB** pro Frame-Burst | F20-Forensik Screen-Mirror-Add-on |
| ~**324×666** Pixel (ein Feld-Frame) | selbe Quelle |
| Cover ~180×180, Q=60 | AAIdrive `EnqueuedView` |
| Vollbild = `visibleWidth` × `visibleHeight` | `MapAppMode` / `RHMIDimensions` |

**Faustregel:** JPEG-Qualität auf BT **≤ 40** halten; Auflösung an `visibleWidth/Height` koppeln; **nicht** jedes Mal volle 1440×540 auf BT senden, wenn die HU downscaled.

---

## 12. Fehlerbilder (Debug)

| Symptom | Typische Ursache |
| --- | --- |
| `am_onAppEvent` kommt, Spinner bleibt | AM und RHMI getrennt prüfen. Ohne erfolgreichen Bootstrap existiert kein anzeigbarer State. Kein Action-Ack für einen AM-Start. |
| `setResource failed.` vor `initialize` | Paketfreigabe, Typ, unveränderte Bytes und Zuordnung prüfen. Keine Bildqualität oder Frame-Rate anpassen: Der Bildpfad wurde noch nicht erreicht. |
| `checkResource` liefert `false` | Cache-Miss, kein Upload-Fehler. Nur den betreffenden autorisierten Bestandteil senden. Bei Timeout oder Exception abbrechen. |
| `param handle is invalid` auf `rhmi_getCapabilities` | Tunnel offen, aber **kein** gültiges RHMI/SAS (Ping vor Login) — [F20-Feldbericht](lab-results/lab-results-20261214-f20-vehicle-aaidrive-idrivelab.md). |
| `_result_rhmi_setData` → `ServiceException` | Falsches **modelId**, falscher **Typ**, ImageID=0, State nicht fokussiert, DESCRIPTION passt nicht zur HU. |
| Kein Bild trotz `setData` | **Focus/State** nicht gesetzt; falsche WIDTH/HEIGHT; Modell nicht an sichtbare **Image**-Komponente gebunden. |
| Kein Journal `screen_mirror` | Falsche APK (**nomap** ohne MapAppService) oder keine Frames gesendet. |

Decoder-Hinweis: Etch **Tiny-Int**-Bereich muss korrekt sein, sonst erscheinen `rhmi_setData`-Payloads nur als Länge (Forensik §5).

---

## 13. Checkliste: eigenständige Mindest-App

### Phase A — Infrastruktur

- [ ] Android-App mit `applicationId` festlegen.
- [ ] myBMW installiert; **SecurityAccess** / Connected-API für `signChallenge` (oder dokumentierter OEM-Bridge-Pfad wie iDriveLab `OemSecurityBridge`).
- [ ] PKCS#7 **APP**-Material + Merge-Strategie (F20: [F20-SAS-AAIDRIVE-WIRE-PLAN.md](F20-SAS-AAIDRIVE-WIRE-PLAN.md)).
- [ ] TCP zu `127.0.0.1:400x` oder RFCOMM-Lab-Stack.

### Phase B — Etch-Client

- [ ] Etch-Bindings aus `BMWRemoting.etch` (Kit-Gradle-Module oder generiert).
- [ ] `sas_certificate` → `sas_login`.
- [ ] `rhmi_getCapabilities` → `RHMIDimensions` / eigene Layout-Matrix.

### Phase C — RHMI-App

- [ ] Autorisiertes Paket samt Modellzuordnung; Cache-Ergebnis oder Upload-Erfolg für jeden Bestandteil.
- [ ] `rhmi_create` mit **eindeutiger** `metaData.id`.
- [ ] `rhmi_initialize` + Handler registrieren.
- [ ] State wählen, Focus-Event implementieren.

### Phase D — Grafik

- [ ] **modelId** des `raImageModel` aus XML.
- [ ] JPEG-Encoder (Größe/Qualität).
- [ ] Loop oder on-demand: `rhmi_setData` mit `IMAGEDATA`.
- [ ] Optional: `VirtualDisplay` für fremde Activity-Inhalt.

### Phase E — Sichtbarkeit (optional)

- [ ] `am_*` für Eintrag in HU-App-Liste.
- [ ] CDS HMI-Kontext (AAIdrive setzt Kontext für Navigation — für reine Grafik oft weniger kritisch).

---

## 14. Implementierungsstrategien

### 14.1 IDriveConnectKit (empfohlen, Kotlin)

Repos: [IDriveConnectKit](https://github.com/BimmerGestalt/IDriveConnectKit), [IDriveConnectKitAndroid](https://github.com/BimmerGestalt/IDriveConnectKitAndroid).

- Fertige **RHMI-XML-Deserialisierung**, `RHMIModelLive`, `RHMIApplicationEtch`, **CertMangling**.
- AAIdrive ist das Referenz-Produkt auf diesem Stack.

### 14.2 Rohes Etch (Forschung, iDriveLab-Stil)

Repo: **iDriveLab** (`protocol`, `capture`).

- Manuelles Framing/Etch-Hashes (`EtchSdbm.bmwRemoting("rhmi_setData")`).
- Gut für **Mitlauschen**, Session-JSONL, A/B — weniger gut als erster UI-Stack ohne Kit.

### 14.3 Screen-Mirror-Add-on

Kommerziell/Community-Add-on mit App-ID `io.bimmergestalt.idriveconnectaddons.screenmirror` — Verhalten nur über **Wire** und **AM** dokumentiert, Quelle nicht in AAIdrive.

---

## 15. Verifikation im Lab

| Methode | Was prüfen |
| --- | --- |
| AAIdrive **labdbg** + `gmapNonalyticsFullDebug` | `screen-mirror-journal.jsonl` → `frame_sent` mit `width`, `height`, `bytes`. |
| `remoting-journal.jsonl` | Ausgehende `rhmi_setData`-Zusammenfassungen (`LabRemotingLog`). |
| iDriveLab Session-Inbox | `events.jsonl`, `LAB_DIAG tunnel_etch_ping`, SAS-Schritte. |
| bt-analyzer / `etch_codec.py` | Volldekodierung von `rhmi_setData`-Bodies (Model-ID, IMAGEDATA-Länge). |
| iDriveSim | RFCOMM + B3-Spine; **kein** Ersatz für HU-JPEG-Akzeptanz am F20. |

Feldtest Screen-Mirror: [lab-results-20261214-f20-vehicle-aaidrive-idrivelab.md](lab-results-20261214-f20-vehicle-aaidrive-idrivelab.md) (nomap = **kein** Mirror-Journal; gmap nötig).

---

## 16. Repo-Index (kopierte Pfade)

| Thema | Pfad |
| --- | --- |
| Etch-IDL | `IDriveConnectKit/idriveconnectkit-etch/BMWRemoting.etch` |
| `RaImageModel` | `IDriveConnectKit/core/.../RHMIModelLive.kt` |
| Display-Maße | `IDriveConnectKit/core/.../RHMIDimensions.kt` |
| Map + SAS + RHMI | `AAIdrive/.../carapp/maps/MapApp.kt` |
| VirtualDisplay | `AAIdrive/.../maps/VirtualDisplayScreenCapture.kt` |
| Frame-Pump | `AAIdrive/.../maps/FrameUpdater.kt` |
| Vollbild-Fokus | `AAIdrive/.../FullImageView.kt` |
| Async setData | `AAIdrive/.../RHMIApplicationEtchBackground.kt` |
| Tunnel-Scan | `AAIdrive/.../CarProber.kt` |
| SAS-Merge | `IDriveConnectKitAndroid/.../CertMangling.kt` |
| Lab-Journal Mirror | `AAIdrive/.../lab/LabScreenMirrorLog.kt` |

---

## 17. Rechtliches & Betrieb

- **PKCS#7** und Connected-Assets sind **lizenzierte / extrahierte** Materialien — nicht blind ins eigene Git legen.
- **Google Maps**-Key für gmap-Builds getrennt von RHMI-Protokoll.
- Dauerhaftes Spiegeln im Fahrzeug: **Ablenkung**, App-Store-Richtlinien, BMW-Nutzungsbedingungen — technische Doku ersetzt keine Produkt-Freigabe.

---

## 18. Zusammenfassung

**Screen Mirroring** im BMW-Ökosystem = **RHMI-Remote-UI** mit **`rhmi_setData`** und **`IMAGEDATA`**-Payloads, nicht ein separater Video-Codec. Eine **eigenständige App** braucht dieselbe Kette wie AAIdrive Maps: **myBMW-Tunnel**, **SAS**, **`rhmi_create` + DESCRIPTION**, **initialize**, **State/Focus**, dann **JPEG-Bytes an `RaImageModel`**. Beliebige Grafik ist dieselbe API — nur die **Byte-Quelle** wechselt (Canvas, Datei, VirtualDisplay). Für produktionsnahe Entwicklung ist **IDriveConnectKit** der kürzeste Weg; für Protokollforschung und HU-Akzeptanztests **iDriveLab** + Inbox/Forensik.