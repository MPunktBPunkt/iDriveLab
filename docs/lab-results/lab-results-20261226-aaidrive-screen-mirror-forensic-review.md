# Forensic Review — AAIdrive / IDriveConnectAddons Screen Mirror → iDrive Basic „Vollbild“

**Stand:** 26.12.2026 · **Auftrag:** Analyse + Spezifikation nur — **keine** Tab-Implementierung.  
**Audit:** [A-2026-188](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/bmw-rhmi-imagedata-wire-2026-12) (`bmw-rhmi-imagedata-wire-2026-12`).  
**Vorgänger-Konzept:** [ID5-MIRROR-LAB-PROFILE-CONCEPT.md](../basic/ID5-MIRROR-LAB-PROFILE-CONCEPT.md).

---

## A. Kurzfazit (10 Punkte)

1. **Live-Bild zur HU** läuft in beiden Welten über **`RaImageModel.value` → `RHMIResourceData(IMAGEDATA, jpegBytes)` → `rhmi_setData`** — **STRONG** (Kit + AAIdrive `FrameUpdater.kt` + Add-on `ImageState.kt`). Claim **C-RHMI-IMG-001** bleibt gültig; kein späteres Audit superseded das.
2. **AAIdrive-Karte (gmap/mapbox)** und **Add-on Screen Mirror** nutzen dieselbe RHMI-**DESCRIPTION**-Quelle: **Smartthings Classic**-Extract (`CarAppAssetResources(..., "smartthings")` bzw. Add-on-Gradle `RHMISources`). **Nicht** die ID5-Spotify-Shell von iDrive Basic.
3. **„Vollbild“ in Source** = Image-**Komponente** auf **`visibleWidth × visibleHeight`** mit **`POSITION_X/Y = -paddingLeft/Top`**; Listen/Labels werden per **`setVisible(false)`** oder off-screen List (**`POSITION_X = -50000`** bei Karte) aus dem Weg geräumt — **STRONG** (`FullImageView.kt`, `ImageState.kt`).
4. **Add-on Mirror-State (DESK):** Smartthings-XML **State 19** — Image-Komponente **132** → **`raImageModel` 531**; Permission-**List 133**; zweites Bild **134** → Modell **530**. Laufzeit überschreibt 531-Properties; Default-XML **3×190** ist **nicht** das Vollbild.
5. **F20 Nov-2026 Burst (~216 KiB, ~324×666)** nach `onActionEvent` während YouTube + App-ID **`io.bimmergestalt.idriveconnectaddons.screenmirror`** — **STRONG** ([DEEP_FORENSIC_20261117](https://github.com/MPunktBPunkt/bt-analyzer/blob/main/docs/analysis/DEEP_FORENSIC_RHMI_SCREENMIRROR_20261117.md)). **Kein** belastbarer Feldbeleg für **JPEG SOI `FF D8 FF`** oder **`modelId`** in dieser Aufnahme — **INFERENCE** bis Re-Decode.
6. **Dec-2026 AAIdrive labdbg (nomap)** auf F20: **FACT** kein `screen-mirror-journal.jsonl` / keine `frame_sent` (**C-RHMI-IMG-003**). Spiegelversuch 22.12. zeigt **`rhmi_bg` → `setData` Modell 515** als **`RHMIDataTable`**, **nicht** IMAGEDATA-JPEG — **MEASURED** ([Timeline-Beispiel](../examples/f20-field-20261222-23/aaidrive/aaidrive-lab-20261222-150748-timeline-2026-12-22.json)).
7. **Model 456** (iDrive Basic ID5-Cover) ≠ Mirror-**531** (Smartthings). Cover-**456** beweist höchstens **Widget-IMAGEDATA**, nicht AAIdrive-Vollfläche — **FACT**.
8. **VirtualDisplay + MediaProjection** im Add-on; AAIdrive-Karte nur bei **gmap/mapbox** — **STRONG** (**C-RHMI-IMG-004**). **C-RHMI-IMG-006** (**gmap** `frame_sent` am F20) bleibt **OPEN**.
9. Operator-Eindruck „links kein Menü“ passt zu **Visibility-Umschaltung** (`infoList` aus, `image` an) + negativen Offsets — **STRONG** (Source). Ob die HU zusätzlich die globale Sidebar ausblendet, ist **UNKNOWN** ohne korreliertes HU-Video + Wire-State.
10. **Empfohlener nächster Test (iDrive Basic):** **[T1](lab-results-20261226-t1-id5-basic-lab-ready-protocol.md)** dann **M1** — ein **512×288**-Test-JPEG auf **Modell 456**, `imageJournal` + HU-Sichtbarkeit; **kein** VirtualDisplay. Erst danach `setProperty`/größere Slots oder eigene DESCRIPTION.

---

## B. AAIdrive / Add-on — Call Chains

### B.1 IDriveConnectAddons `screenmirror` (dediziertes Mirror-APK)

| Schritt | Datei | Funktion / Mechanismus |
|--------|--------|------------------------|
| AM + SAS + RHMI-Bootstrap | `screen_mirror/.../CarApp.kt` | `createRhmiApp()`: `rhmi_create` → `setResourceCached(DESCRIPTION,IMAGEDB)` → `initialize` → `rhmi_addActionEventHandler(..., **-1**)` + `addHmiEventHandler` |
| Capabilities → Pixelmaß | `CarApp.kt` | `RHMIDimensions.create(capabilities)` → `screenMirrorProvider.setSize(visibleWidth, visibleHeight)` |
| UI-State | `CarApp.kt` | `ImageState(carApp.states.first { ImageState.fits })` |
| Layout / Vollfläche | `.../ImageState.kt` | `initWidgets()`: WIDTH/HEIGHT=`visible*`, POSITION=`-padding*`; `focusCallback` → `screenMirrorProvider.start()` |
| Frames | `ScreenMirrorProvider.kt` | `MediaProjection` → `VirtualDisplay` → `ImageReader` RGBA → `Bitmap.compress(JPEG, **60**)` → `callback(ByteArray)` |
| RHMI senden | `ImageState.kt` | `imageModel.value = it` (**RaImageModel 531**) |
| Permission-UI | `ImageState.kt` | `showPermissionPrompt()` / `showImage()`: `infoList` sichtbar ↔ `image` sichtbar |
| AM-Icon → Fokus | `CarApp.kt` `CarAppListener` | `am_onAppEvent` → `focusEvent.triggerEvent(stateImage.state.id)` |

**RHMI-Resource:** DESCRIPTION aus **Smartthings Classic APK** (Gradle `extractRHMIResources` → `src/main/assets/carapplications/smartthings/…`). Im AAIdrive-Repo liegt eine Referenzkopie: `app/src/main/assets/carapplications/smartthings/rhmi/ui_description.xml`.

### B.2 AAIdrive Karte (gleiche Wire-API, anderer App-Pfad)

| Schritt | Datei |
|--------|--------|
| Service-Start (nur gmap/mapbox) | `app/src/gmap/.../MapAppService.kt` |
| VirtualDisplay 250 dpi | `VirtualDisplayScreenCapture.createVirtualDisplay` |
| Frame-Loop | `FrameUpdater.kt` → `destination.value = imageData` |
| Vollbild-Fokus | `FullImageView.kt` (`showWindow(visibleWidth, visibleHeight, imageModel)`) |
| Menü-Vorschau klein | `MenuView.kt` → `showWindow(350, 90, mapModel)` |
| RHMI-App | `MapApp.kt` — Meta **`me.hufman.androidautoidrive.mapview`**, Assets **`smartthings`** |
| Lab-Journal | `LabScreenMirrorLog.kt` → `screen-mirror-journal.jsonl` (`frame_sent`, Ziel z. B. `RaImageModel:531`) |

### B.3 Gemeinsame Kit-Schicht

`IDriveConnectKit` `RaImageModel`-Setter → Etch `rhmi_setData` mit `RHMIResourceType.IMAGEDATA` (**EVID-KIT-RHMI-IMAGE**).

---

## C. Vollbild-Mechanismus (was „Fullscreen“ technisch heißt)

| Begriff | Bedeutung | Beleg |
|--------|-----------|--------|
| `hmi.display-width/height` | Capability-Rohwerte (F20-Feld z. B. **800×480**) | AAIdrive lab 14.12. |
| `RHMIDimensions.visibleWidth/Height` | Nutzbare RHMI-Fläche **nach** BMW-Rändern | Kit-API; verwendet in `ImageState` / `MapAppMode` |
| `paddingLeft/Top` | Abzug → negative Image-Position | `ImageState.kt` Z.31–32; `FullImageView.kt` Z.116–117 |
| Image-Properties | `WIDTH`(9), `HEIGHT`(10), `POSITION_X/Y`(20/21), `VISIBLE`(3) | XML Default + Laufzeit-Override |
| Fokus | `state.focusCallback` / `FocusEvent.triggerEvent` | Startet Capture; verliert Fokus → Pause |

**Reihenfolge Add-on (typisch):** `initWidgets` setzt Dimensionen → Permission-List sichtbar → Nutzer/MediaProjection OK → erster JPEG → `showImage()` → fortlaufend `imageModel.value = jpeg`.

**Nicht behaupten:** „800×480 = immer sichtbares Vollbild“ — sichtbare Pixel können kleiner (Letterboxing, Toolbar-Reste). AAIdrive-Doku/HU-Aspekte: schwarze Balken möglich.

---

## D. Linkes Menü — warum es beim Mirror weg sein kann

| Mechanismus | Add-on `ImageState` | AAIdrive `FullImageView` (Karte) |
|-------------|---------------------|----------------------------------|
| Navigation in Mirror-State | **List 133** nur für Permission-Text | Mehrere **Lists**; Menü-List off-screen |
| Während Bild läuft | `infoList.setVisible(**false**)` | Alle Components `setVisible(false)`, dann Image an |
| Bild sichtbar | `image.setVisible(**true**)` | `imageComponent.setVisible(true)` |
| Interaktion ohne sichtbare Liste | — | `inputList` bei **POSITION_X = -50000** (Karte) |

**Schluss:** Das Verschwinden der **linken RHMI-Navigation innerhalb des Mirror-States** ist **STRONG** aus Source erklärbar. Ob die **fahrzeugseitige** globale Menüleiste unabhängig davon ausgeblendet wird → **UNKNOWN** (kein gekoppeltes HU-Video + State-ID in Inbox).

---

## E. RHMI-Resource-Tabelle (Smartthings — Mirror + Karte)

DESK-Analyse der eingebundenen `ui_description.xml` (AAIdrive-Assets):

| Element | Add-on Screen Mirror (`ImageState`) | AAIdrive Map (`FullImageView`) |
|--------|-------------------------------------|--------------------------------|
| **State-ID** | **19** (erstes `ImageState.fits`) | **19** (erstes `FullImageView.fits` nach `MenuView` = State **9**) |
| **Image-Komponente** | **132** (primär) | Aus State 19 (erstes `Image` in State) |
| **RaImageModel** | **531** (Komponente 132) | **531** (typ. `fullImageView.imageModel`) |
| **Zweites Bild** | **134** → Modell **530** | optional zweites Image |
| **List (Permission / UI)** | **133** → `raListModel` **532** | **131** etc. in anderen States |
| **Default XML-Größe Bild 132** | **3×190** (vor Override) | — |
| **Laufzeit-Größe** | `visibleWidth × visibleHeight` | gleich beim Fokus |

**MenuView (Karte):** State **9** (Label + 5 Lists) — sichtbares „linkes“ Menü der Karten-App, **nicht** der Mirror-Fokus-State.

**iDrive Basic ID5 (Spotify-Shell):** State **24**, Cover **456** — **separates** DESCRIPTION-Paket; siehe [ID5-DESCRIPTION-MAP.md](../basic/ID5-DESCRIPTION-MAP.md).

---

## F. Pipeline-Diagramm (belegt)

```mermaid
flowchart TB
  subgraph addon [Add-on Screen Mirror]
    MP[MediaProjection]
    VD[VirtualDisplay 200dpi]
    IR[ImageReader RGBA_8888]
    JPEG1[JPEG Q=60]
    M531[RaImageModel 531]
  end
  subgraph aamap [AAIdrive gmap only]
    GVD[VirtualDisplay 250dpi]
    FU[FrameUpdater]
    JPEG2[JPEG dynamic Q]
    MR[RaImageModel from FullImageView]
  end
  subgraph wire [RHMI wire]
    SD[rhmi_setData IMAGEDATA]
    HU[F20 HU]
  end
  MP --> VD --> IR --> JPEG1 --> M531 --> SD
  GVD --> FU --> JPEG2 --> MR --> SD
  SD --> HU
```

---

## G. F20 — was gemessen wurde

| Quelle | Inhalt | Kategorie |
|--------|--------|-----------|
| bt-analyzer **19188** (17.11.2026) | Burst **~216 KiB**, Auflösung **~324×666**, nach 2× `onActionEvent`, YouTube aktiv | **STRONG** (Mirror-Verdacht) |
| bt-analyzer | `am_registerApp` Größe **1332** für `…screenmirror` | **FIELD FACT** (indirekt) |
| bt-analyzer | **Kein** dekodierter `modelId`/JPEG-Header im Feldbericht | **UNKNOWN** für IMG-002-Details |
| AAIdrive lab **14.12.2026** | Caps **800×480**, **kein** Mirror-Journal | **FACT** |
| AAIdrive lab **22.12.2026** | `setData` **515** = **Tabelle**, nicht JPEG | **MEASURED** |
| iDrive Basic **#36–#42** | `setData` **456/455** Cover-Metadaten, READY | **FIELD** (Widget, nicht Vollbild) |
| Operator | AAIdrive Mirror: kein linkes Menü | **Anecdote** — korreliert mit Source, nicht formal archiviert |

**Review A (216-KiB-Burst):** Roh-PCAP liegt in bt-analyzer-Logs (`~/projects/bt-analyzer/docs/bluetooth_20261117_073003_19188.log`); vollständige JPEG-Rekonstruktion mit `modelId`/`componentId` ist mit vorhandenen Exporten **nicht abgeschlossen**. Burst ≠ automatisch **IMAGEDATA**-Fact.

**Review B (AAIdrive-Sitzung „Bild sichtbar“):** Kein dediziertes Inbox-Paket mit HU-Foto + gleichzeitigem `remoting-journal` für **nur** Add-on-Mirror-State identifiziert. Nächster Schritt wäre gezielter Lauf: Add-on oder gmap + Lab-Upload + Operator-Notiz State-ID.

---

## H. Evidenzmatrix

| Aussage | AAIdrive / Add-on Source | F20 Field | Audit A-2026-188 | Status |
|---------|--------------------------|-----------|------------------|--------|
| JPEG-Bytes → `IMAGEDATA` / `rhmi_setData` | ✓ | Widget 456 (Basic) | C-001 | **STRONG** |
| `RaImageModel` für Mirror | ✓ (531) | modelId nicht belegt | C-001 | **STRONG** / Feld **UNKNOWN** |
| VirtualDisplay-Pipeline | ✓ | — | C-004 | **STRONG** |
| `visibleWidth/Height` + negative Position | ✓ | 800×480 cap | — | **STRONG** / **INFERENCE** sichtbar |
| Vollfläche innerhalb RHMI | ✓ Intent | Burst-Größe | C-002 | **STRONG** / nicht **FACT** |
| linkes Menü im State ausgeblendet | ✓ | Operator | — | **STRONG** / **INFERENCE** global |
| F20 Mirror-Burst 216 KiB | — | ✓ (log) | C-002 | **STRONG** |
| F20 Burst = bewiesenes JPEG | — | ✗ | — | **INFERENCE** |
| F20 Burst `modelId` | — | ✗ | — | **UNKNOWN** |
| gmap `frame_sent` Journal F20 | ✓ Code | ✗ | C-006 **OPEN** | **OPEN** |
| nomap ohne Mirror-Journal | ✓ | ✓ 14.12. | C-003 | **FACT** |
| `rhmi_onHmiEvent kind=map` ≠ Mirror | ✓ | ✓ | C-005 | **FACT** |
| Exakt 800×480 sichtbar | — | — | — | **UNKNOWN** |

**Audit-Abgleich:** Kein Audit nach **14.12.2026** hat **C-RHMI-IMG-001–005** widerrufen. **C-RHMI-IMG-006** unverändert **OPEN**.

---

## I. Übertragbarkeit auf iDrive Basic „Vollbild“-Tab

| Baustein | Übernehmbar? | Anmerkung |
|----------|--------------|-----------|
| `rhmi_setData` + IMAGEDATA | **Ja** | Bereits Basic **0.2.22** Image Lab |
| SAS + READY + `actionId=-1` | **Ja** | E22/BASIC_LAB belegt |
| `RHMIDimensions` aus Capabilities | **Teilweise** | Caps auf F20 bekannt; Basic cached noch nicht überall |
| `setProperty` WIDTH/HEIGHT/POSITION | **Theorie ja, Code nein** | Basic hat noch keinen `rhmi_setProperty`-Pfad am Menü |
| Smartthings-**State 19** / Modell **531** | **Nein** ohne neue DESCRIPTION | Spotify-ID5-Paket enthält das nicht |
| Cover **456** als Mirror-POC | **Ja (Widget)** | **Kein** Vollbild-Ersatz |
| MediaProjection / VirtualDisplay | **Später (V2)** | Permissions + Flavor-unabhängig in Basic möglich, aber nicht V0 |

---

## J. Spezifikation Stufen V0–V2 (Tab „Vollbild“)

Normative Kurzfassung: [ID5-VOLLBILD-TAB-SPEC.md](../basic/ID5-VOLLBILD-TAB-SPEC.md).

---

## K. Offene technische Unknowns

1. F20-Feld: **`modelId` + IMAGEDATA-Typ** beim Nov-2026-216-KiB-Burst.
2. F20-Feld: **gmap** `screen-mirror-journal.jsonl` mit `frame_sent` (**C-RHMI-IMG-006**).
3. Maximale **`raImageModel`**-Fläche in **akzeptierter ID5-DESCRIPTION** ohne `setProperty` (441 vs 456).
4. Ob **456** dynamische Updates in State **24** „vollflächig“ wirken oder nur als Cover-Widget.
5. HU-globaler Sidebar-Kontext vs. reines RHMI-Visibility — ohne Video **UNKNOWN**.

---

## L. Empfohlener nächster Test (einer, eindeutig)

**M1 nach T1** (bereits implementiert): `id5-basic-lab`, `launch=F20`, **READY**, HU auf Wiedergabe-State öffnen, **ein** Test-JPEG **512×288** auf **456**, `huVisible=true`, Evidence mit `imageJournal`.  
**Erfolg =** `setDataOk=true` **und** Operator bestätigt sichtbares Bildwechsel auf der Cover-Fläche.  
**Misserfolg =** Wire OK ohne HU / Wire FAIL — trennt Transport vs. Darstellung.

**Nicht** als M1: Add-on installieren, VirtualDisplay, oder gleichzeitig Toolbar-ACK.

---

## M. Quellen (lokal geprüft)

| Pfad |
|------|
| `/home/martin/projects/AAIdrive/app/src/main/java/.../FullImageView.kt` |
| `/home/martin/projects/AAIdrive/app/src/main/java/.../maps/FrameUpdater.kt`, `VirtualDisplayScreenCapture.kt` |
| `/home/martin/projects/AAIdrive/app/src/gmap/.../MapAppService.kt` |
| `/tmp/IDriveConnectAddons/screen_mirror/...` (shallow clone 26.12.2026) |
| `AAIdrive/.../assets/carapplications/smartthings/rhmi/ui_description.xml` |
| `~/projects/technology-audit/audits/bmw-rhmi-imagedata-wire-2026-12/` |
| `~/projects/bt-analyzer/docs/analysis/DEEP_FORENSIC_RHMI_SCREENMIRROR_20261117.md` |
| `iDriveLab/docs/examples/f20-field-20261222-23/aaidrive/*` |