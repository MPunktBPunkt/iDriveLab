# Konzept: RHMI Screen Mirror / Live-Bild auf ID5 (Lab-Profil)

**Stand:** 31.12.2026 · **Status:** Konzept — Umsetzung angebunden an [ID5-VOLLBILD-PLAN.md](ID5-VOLLBILD-PLAN.md) (Tab **Vollbild** owned Register)  
**Forensic Review:** [lab-results-20261226-aaidrive-screen-mirror-forensic-review.md](../lab-results/lab-results-20261226-aaidrive-screen-mirror-forensic-review.md) · Tab-Spec [ID5-VOLLBILD-TAB-SPEC.md](ID5-VOLLBILD-TAB-SPEC.md)  
**Normativ Grafik/Wire:** [../DEVELOPER-RHMI-GRAPHICS.md](../DEVELOPER-RHMI-GRAPHICS.md)  
**Vorgesehenes Profil:** `id5-mirror-lab` — eigenes Menüprofil, getrennt von bestehenden Profilen.

| Profil | Rolle | Mirror |
|--------|--------|--------|
| `id5-spotify-basic-rhmi` | E22 Feld (#34, #38, #39 ACK) | nein |
| `id5-basic-lab` | Static-Lab: Cover **456/455**, Playlist, Monitor | nein |
| `id5-mirror-lab` | Live-JPEG / Slideshow / später größerer Slot | ja, erst nach Umsetzung |

`id5-basic-lab` und `id5-spotify-basic-rhmi` bleiben unverändert: Cover, Playlist, E22-Feldläufe und Action-Monitor laufen weiter unter den bestehenden Profil-IDs.

## Ziel

Auf der **akzeptierten ID5-Spotify-Shell** (oder einem abgeleiteten RHMI-Leaf) **Live-JPEG** an die HU liefern — derselbe Mechanismus wie AAIdrive **Karten-Vollbild** und wie das Community-Add-on *Screen Mirror*, nicht SAS als Bildträger und nicht AM-Icons statt Frames.

| Was | Mechanismus |
|-----|----------------|
| Login / Tunnel | SAS (`sas_certificate`, `sas_login`) |
| App sichtbar machen | AM (`am_registerApp`, …) |
| Pixel anzeigen | **`rhmi_setData` → `RHMIResourceType.IMAGEDATA`** auf ein gebundenes **`raImageModel`** (oder Listenzeile mit `IMAGEDATA`) |
| Vollbild sichtbar halten | State **fokussiert** + Image-**WIDTH/HEIGHT** + ggf. **`rhmi_triggerEvent`** (Focus) |

**Rolle von `id5-basic-lab`:** einmaliges Cover (max. Kante 512 px, JPEG Q=88) auf **456**. Periodischer Loop, VirtualDisplay und Fokuswechsel auf einen Bild-State gehören in **`id5-mirror-lab`**.

## Referenz: BimmerGestalt Add-on (Desk 31.12.2026)

- **Repo:** [IDriveConnectAddons](https://github.com/BimmerGestalt/IDriveConnectAddons) — Modul `screen_mirror/`, Lab-Klon `/home/martin/projects/IDriveConnectAddons` @ **`270032d`**
- **TA:** [A-2026-199](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/idriveconnectaddons-screenmirror-desk-2026-12) (Desk **abgeschlossen**) · [lab-results-20261231-idriveconnectaddons-screenmirror-desk-review.md](../lab-results/lab-results-20261231-idriveconnectaddons-screenmirror-desk-review.md)

### Architektur-Opportunity (P1 — nicht jetzt umsetzen)

Das Add-on belegt am Quellcode eine **funktionierende** Referenz: `rhmi_getCapabilities` → Bildgröße, `RaImageModel`, `IMAGEDATA`, JPEG, Frame-Loop, MediaProjection-Lifecycle. Das ist für späteres Fullscreen/Kamera/Navi/Remote-Bild in **iDrive Basic** relevant.

**Normative Abgrenzung:** Wir übernehmen **nicht** automatisch die komplette Screen-Mirror-Implementierung. Add-on SOURCE zeigt nur, dass die Architektur existiert.

> **Basic fullscreen image transport = UNKNOWN**

bis ein **eigener** Basic-F20-Test mit autorisiertem RHMI-Profil (`lab.idrive.basic`) dieselbe IMAGEDATA-Kette bestätigt. Feld-Gate für Add-on-Wire: TA **MIRROR-PIPELINE-VERIFY** (unabhängig von Basic).

## Referenz: AAIdrive-Quellen (Screen Mirroring)

Pfad auf dem Research-Host: `~/projects/AAIdrive`. Die Pipeline ist **nur in Map-Flavors** verdrahtet (`gmap`, `mapbox`); **`nomap`** baut `MapAppService` / VirtualDisplay nicht — deshalb fehlt in **nomap labdbg** oft `screen-mirror-journal.jsonl`, obwohl `rhmi_bg`/`rhmi_setData` für Musik weiterläuft.

### Architektur (End-to-End)

```mermaid
flowchart LR
  VD[VirtualDisplay 250 dpi] --> IR[ImageReader RGBA_8888]
  IR --> VDSC[VirtualDisplayScreenCapture]
  VDSC --> FU[FrameUpdater Handler-Thread]
  FU --> JPEG[JPEG compress]
  JPEG --> M[RaImageModel.value / RaListModel+IMAGEDATA]
  M --> ETCH[_begin_rhmi_setData async]
  ETCH --> HU[iDrive HU]
  FI[FullImageView FocusCallback] --> FU
```

| Schicht | Datei | Rolle |
|---------|--------|--------|
| Service-Start | `app/src/gmap/.../MapAppService.kt` (mapbox analog) | `MapAppMode.build(RHMIDimensions.create(capabilities), …, USB/BT)` → `VirtualDisplayScreenCapture.build` → `createVirtualDisplay(..., dpi=250)` |
| Capture | `carapp/maps/VirtualDisplayScreenCapture.kt` | `ImageReader` in **`maxWidth×maxHeight`** (= `visibleWidth×visibleHeight`); Crop auf Zielformat (`findInnerRect`); **`Bitmap.compress(JPEG, quality)`** |
| Loop | `carapp/maps/FrameUpdater.kt` | `OnImageAvailable` → `getFrame` → `sendImage`; bei leerem Buffer **`postDelayed(1000)`**; bei Backlog sofort weiter |
| Zielmodell | `FrameUpdater.sendImage` | Primär **`RHMIModel.RaImageModel`**: `destination.value = imageData` (ConnectKit → Etch `rhmi_setData`). Alternativ **`RaListModel`**: eine Zeile mit `RHMIResourceData(IMAGEDATA, bytes)` |
| Vollbild-Fokus | `carapp/FullImageView.kt` | State mit **Image + List** (`fits()`); bei **Focus**: WIDTH/HEIGHT an sichtbare `RHMIDimensions`, `frameUpdater.showWindow(w,h,imageModel)`, **`FocusEvent.triggerEvent`**; bei Blur `hideWindow` → Frames pausieren (Ziel `null`) |
| Menü-Vorschau | `carapp/maps/views/MenuView.kt` | Kleinformat **`showWindow(350, 90, mapModel)`** — gleiche Pipeline, anderes Zielmodell und Auflösung |
| Wire async | `carapp/RHMIApplicationEtchBackground.kt` | `_async._begin_rhmi_setData` pro Frame; Journal `source=rhmi_bg`; Fehler als `_result_rhmi_setData` Exception |
| Lab-Messung | `lab/LabScreenMirrorLog.kt` → `LabRemotingLog.logScreenMirror` | Journal-Typ **`screen_mirror`**: `frame_sent` mit `bitmapW`, `bitmapH`, `compressedBytes`, `destination` (z. B. `RaImageModel:515` — **modelId kommt aus Map-DESCRIPTION**, nicht aus ID5-Basic) |

### Auflösung und JPEG-Qualität

- **`RHMIDimensions.create(rhmi_getCapabilities)`** liefert `visibleWidth` / `visibleHeight` (Abzug BMW-Ränder; Widescreen optional über `SidebarRHMIDimensions` + Setting `MAP_WIDESCREEN` wenn `rhmiWidth >= 1000`).
- **`MapAppMode`** implementiert `ScreenCaptureConfig` über **`DynamicScreenCaptureConfig`**:

| Transport | Idle (keine Map-Interaktion &lt; 5 s) | Nach Interaktion |
|-----------|----------------------------------------|------------------|
| Bluetooth | JPEG **40** | **12** |
| USB | **65** | **40** |

- Statischer Test-Default: `StaticScreenCaptureConfig(..., quality = 65)` — Kommentar in Quelle: unter 65 wird Kleintext schwer lesbar.
- **iDrive Basic Lab** (Vergleich): Cover skaliert max. **512 px**, JPEG **88** — bewusst höhere Qualität für kleines Album-Widget, nicht für Vollbild-Bandbreite.

### VirtualDisplay-Details

- `ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, **2**)` — doppelte Pufferung.
- Flag **`VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY`**; Name default `IDriveVirtualDisplay`.
- Google Maps / Mapbox rendert in die `Surface`; AAIdrive pausiert die Map bei `hideWindow` über `FrameModeListener` → `interaction.pauseMap()`.

### Einzelbilder ohne VirtualDisplay (gleiche Wire-API)

AAIdrive nutzt dieselbe **`IMAGEDATA`**-Payload an anderen Stellen — sinnvoll als Stufenplan für iDrive Basic:

| Use case | Referenz | Typische Größe / Q |
|----------|----------|---------------------|
| Album-Cover groß/klein | `music/views/PlaybackView.kt` | `graphicsHelpers.compress`, z. B. 180×180 Q=60 |
| Warteschlange | `music/views/EnqueuedView.kt` | 180×180 Q=60 |
| Browse-Thumbnails | `music/views/BrowsePageView.kt` | 90×90 Q=30 |
| Benachrichtigung Detail | `notifications/views/DetailsView.kt` | variabel, Q=65 |
| AM-Icon | `carapp/AMAppList.kt` | 48×48 |

`GraphicsHelpers.compress` → JPEG wenn `quality < 100`, sonst PNG.

### Community Screen-Mirror-Add-on (kein AAIdrive-Repo)

- App-ID **`io.bimmergestalt.idriveconnectaddons.screenmirror`** (Wire/AM, nicht Kotlin in AAIdrive).
- Feldbeweis ~**324×666**, ~**216 KiB**/Burst: [DEEP_FORENSIC_RHMI_SCREENMIRROR_20261117](https://github.com/MPunktBPunkt/bt-analyzer/blob/main/docs/analysis/DEEP_FORENSIC_RHMI_SCREENMIRROR_20261117.md).
- Hypothese für iDriveLab: eigene DESCRIPTION mit großem `image`-Component + Focus-State wie `FullImageView`, kontinuierliche `setData`-Serie — **nicht** Spotify-ID5-Leaf 1:1.

## Phasen für iDrive Basic / iDriveLab

### Phase A — Slideshow auf Shell-Cover (**456** / optional **455**)

- **Profil:** nur **`id5-mirror-lab`**. Dieselben ID5-Bytes und Spotify-SAS wie die Lab-Profile, eigener Katalogeintrag, eigene UI, Provenance `ID5_MIRROR`.
- Mechanismus: **kein** VirtualDisplay; periodisch (z. B. 1 s wie `FrameUpdater`-Idle) Galerie/Canvas → JPEG → **`rhmi_setData` auf 456** während State **24** fokussiert.
- Evidenz: Wire `valueKind=bytes`, Größenverteilung; HU: Cover wechselt.
- Risiko: HU behandelt Cover als statisches Widget — Akzeptanz und Max-Refresh unklar; Bandbreite moderat (≤512 px wie `Id5LabImage`).

### Phase B — Größerer sichtbarer Slot in **bestehender** ID5-DESCRIPTION

Nur unter **`id5-mirror-lab`**. Fokuswechsel und `setProperty` laufen in diesem Profil.

Bildmodelle laut DESCRIPTION (IDs der `raImageModel`, Komponenten-IDs stehen in der XML daneben). Größe: Property **9** = WIDTH, Property **10** = HEIGHT (IDriveConnectKit `RHMIProperty`).

| State | Typ | `raImageModel` | XML WIDTH×HEIGHT | Hinweis |
|-------|-----|----------------|------------------|---------|
| **24** | `audioHmiState` | **456** Cover, **455** Album, **454** Artist, **457** Logo | HU-Widget | Phase A |
| **12** | `hmiState` | **528**, **529** | **528**: 180×180; **529**: 3×190 | Bilder + Liste **530** |
| **10** | `toolbarHmiState` | **441**, **442**, **453** | **441**: 320×320; **453**: 200×200; **442**: 200×50 | Fokus am F20 ungemessen; sichtbare Shell bleibt State 24 |
| **23** | `toolbarHmiState` | **615** | 240×110 | zweite Toolbar; Fokus am F20 ungemessen |

**SOURCE-CODE-FACT — Modell 443 ungeeignet:** In `ui_description.xml` steht `<imageIdModel id="443"/>` (nur feste IMAGEDB-`imageId`, kein JPEG/IMAGEDATA). Property 9×10 in der XML bezieht sich auf Layout der Komponente, **nicht** auf `rhmi_setData`-Bytes. Feld 25.12.: JPEG auf `imageIdModel` **465–475** → Toolbar leer, RX `MALFORMED` — dieselbe Modellklasse wie **443**.

| Modell | State | Komponente (`<image id=…>`) | WIDTH×HEIGHT | Wire |
|--------|-------|------------------------------|--------------|------|
| **456** | 24 | (Shell `coverImageModel`) | HU-Widget | FS-1 |
| **441** | 10 | **27** | 320×320 | FS-3 |
| **453** | 10 | **38** | 200×200 | FS-3 |
| **528** | 12 | **71** | 180×180 | FS-3 |
| **615** | 23 | **137** | 240×110 | FS-3 |

- **441/442/453** liegen in State **10**. Cover **456** liegt in State **24**. State **12** nutzt **528/529**.
- Die größte `raImageModel`-Fläche in der bestehenden DESCRIPTION ist **441** (320×320) in State 10. **528** ist 180×180. **529** ist ein 3 px breiter Streifen.
- Ob Basic State 12, 10 oder 23 am F20 fokussieren kann: zuerst Sim, dann F20.
- AAIdrive-Muster übernehmen: vor Frames **`WIDTH`/`HEIGHT`**/`POSITION` der Image-Komponente setzen (vgl. `FullImageView.initWidgets` negative Offsets für Padding). `rhmi_setProperty` ist im Protokoll bekannt, in Basic noch nicht verdrahtet.
- Optional Listen-Thumbnails: `RaListModel`-Zeile mit `IMAGEDATA` wie `FrameUpdater` Zeile 83–85. State 12 Liste ist Modell **530**.
- JPEG/`IMAGEDATA` gehört auf `raImageModel`. Toolbar-Icons **465–475**, State-10-Icons **476–478 / 485–487 / 496–510** und State-23-Icons **616–621** sind `imageIdModel` (IMAGEID). Feld 25.12.: JPEG auf 465–475 → Toolbar leer, RX `MALFORMED`.

### Phase C — Eigene DESCRIPTION (mapview-Parität)

- Wie AAIdrive `MapApp`: `rhmi_create` + **eigene** `ui_description.xml` + `rhmi_initialize`, State-Typ **`PlainState` mit Image+List** für `FullImageView.fits`.
- SAS/Digest/Wire-P7B: getrennte App-ID (z. B. Lab-Leaf), Risiko **E6/E18** Upload-Reject auf F20 — [Arbeitsgrenze ID5-DESCRIPTION-MAP](ID5-DESCRIPTION-MAP.md#arbeitsgrenze).
- VirtualDisplay optional (Phase C2): Android **`VirtualDisplayScreenCapture`** 1:1 aus AAIdrive portieren oder `MediaProjection`; Qualitätskurve USB/BT aus `DynamicScreenCaptureConfig`.

## Implementierungs-Checkliste (wenn Phase A startet)

- [ ] Katalog: neuer Eintrag **`id5-mirror-lab`**, getrennt von `id5-spotify-basic-rhmi` und `id5-basic-lab`.
- [ ] `rhmi_getCapabilities` → `visibleWidth`/`visibleHeight` cachen (für B/C).
- [ ] Frame-Scheduler: Backlog sofort, sonst ~1 s; bei Menü-Pause stoppen (Focus verloren).
- [ ] `RhmiApplication`/`setData`: async wie `RHMIApplicationEtchBackground` oder iDriveLab-Äquivalent; gleiche Frames nicht erneut senden.
- [ ] Journal: optional `screen_mirror`/`frame_sent` in Basic-Debug (Parität `LabScreenMirrorLog`).
- [ ] Sim: `POST /api/lab/inject-frame` / Golden-Replay ([iDriveSim-Plan](https://github.com/MPunktBPunkt/iDriveSim/blob/main/docs/SIMULATION-IMPROVEMENT-PLAN.md) P1.4).
- [ ] Evidence-ID neu (z. B. **E31**) in [RHMI-EVIDENCE](RHMI-EVIDENCE.md).

## Offene Fragen (F20)

1. Max. Refresh auf **456** ohne State-Wechsel?
2. Welcher State liefert die größte **raImageModel**-Fläche ohne Custom-DESCRIPTION? Desk: **441** in State 10 (320×320), **453** 200×200, **528** in State 12 (180×180), **615** in State 23 (240×110), Cover **456** in State 24.
3. Braucht „echtes“ Mirror zwingend **FocusEvent** wie `FullImageView`, oder reicht dauerhaft State 24?
4. Parität Journal: nur **gmap**-AAIdrive erzeugt `screen-mirror-journal.jsonl` — für Basic reicht strukturiertes `rhmi_setData`-Logging in `ConnectionDiag`.

## Skripte / Tests

```bash
# Sim — bestehendes Static-Lab, keine Mirror-Phase
BASIC_RHMI_PROFILE=id5-basic-lab ./scripts/lab-basic-idrivesim-rhmi-menu.sh

# 7T — Menü + Id5LabConsole (sobald adb-lab-connect grün)
./scripts/lab-basic-7t-id5-lab-ui.sh
```

Nach Umsetzung: eigenes Skript `lab-basic-7t-id5-mirror.sh` mit `BASIC_RHMI_PROFILE=id5-mirror-lab`. Die bestehenden Lab- und E22-Skripte bleiben unverändert.

## Siehe auch

- [DEVELOPER-RHMI-GRAPHICS.md §9–11](../DEVELOPER-RHMI-GRAPHICS.md)
- Memory / Uploads: nomap ohne Mirror-Journal — [technology-audit C-RHMI-IMG-006](https://github.com/MPunktBPunkt/technology-audit)