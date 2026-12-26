# Konzept: RHMI Screen Mirror / Live-Bild auf ID5 (Lab-Profil)

**Stand:** 26.12.2026 · **Status:** Konzept (kein ausgeliefertes Profil)  
**Normativ Grafik/Wire:** [../DEVELOPER-RHMI-GRAPHICS.md](../DEVELOPER-RHMI-GRAPHICS.md)  
**Paralleles Static-Lab:** [`id5-basic-lab`](ID5-BASIC-LAB-PROFILE.md) (Cover **456/455**, kein Frame-Loop)

## Ziel

Auf der **akzeptierten ID5-Spotify-Shell** (oder einem abgeleiteten RHMI-Leaf) **Live-JPEG** an die HU liefern — derselbe Mechanismus wie AAIdrive **Karten-Vollbild** und wie das Community-Add-on *Screen Mirror*, nicht SAS als Bildträger und nicht AM-Icons statt Frames.

| Was | Mechanismus |
|-----|----------------|
| Login / Tunnel | SAS (`sas_certificate`, `sas_login`) |
| App sichtbar machen | AM (`am_registerApp`, …) |
| Pixel anzeigen | **`rhmi_setData` → `RHMIResourceType.IMAGEDATA`** auf ein gebundenes **`raImageModel`** (oder Listenzeile mit `IMAGEDATA`) |
| Vollbild sichtbar halten | State **fokussiert** + Image-**WIDTH/HEIGHT** + ggf. **`rhmi_triggerEvent`** (Focus) |

**Abgrenzung zu `id5-basic-lab`:** Dort einmaliges Cover (max. Kante 512 px, JPEG Q=88) auf **456** — kein periodischer Loop, kein VirtualDisplay, kein Fokus-Wechsel auf einen Vollbild-State.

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

- **Profil-Vorschlag:** Erweiterung unter [`id5-basic-lab`](ID5-BASIC-LAB-PROFILE.md) oder Alias `id5-mirror-lab-a`.
- Mechanismus: **kein** VirtualDisplay; periodisch (z. B. 1 s wie `FrameUpdater`-Idle) Galerie/Canvas → JPEG → **`rhmi_setData` auf 456** während State **24** fokussiert.
- Evidenz: Wire `valueKind=bytes`, Größenverteilung; HU: Cover wechselt.
- Risiko: HU behandelt Cover als statisches Widget — Akzeptanz und Max-Refresh unklar; Bandbreite moderat (≤512 px wie `Id5LabImage`).

### Phase B — Größerer sichtbarer Slot in **bestehender** ID5-DESCRIPTION

- Kandidaten laut [ID5-DESCRIPTION-MAP](ID5-DESCRIPTION-MAP.md): State **12** (Bilder + Liste); Komponenten **441/442/453** neben **456**; ggf. Focus-Wechsel von **24** auf einen dieser States (erst Sim, dann F20).
- AAIdrive-Muster übernehmen: vor Frames **`WIDTH`/`HEIGHT`**/`POSITION` der Image-Komponente setzen (vgl. `FullImageView.initWidgets` negative Offsets für Padding).
- Optional Listen-Thumbnails: `RaListModel`-Zeile mit `IMAGEDATA` wie `FrameUpdater` Zeile 83–85.
- **Nicht** Toolbar-**465–475** (`imageIdModel` / IMAGEID-only — Feld-MALFORMED).

### Phase C — Eigene DESCRIPTION (mapview-Parität)

- Wie AAIdrive `MapApp`: `rhmi_create` + **eigene** `ui_description.xml` + `rhmi_initialize`, State-Typ **`PlainState` mit Image+List** für `FullImageView.fits`.
- SAS/Digest/Wire-P7B: getrennte App-ID (z. B. Lab-Leaf), Risiko **E6/E18** Upload-Reject auf F20 — [Arbeitsgrenze ID5-DESCRIPTION-MAP](ID5-DESCRIPTION-MAP.md#arbeitsgrenze).
- VirtualDisplay optional (Phase C2): Android **`VirtualDisplayScreenCapture`** 1:1 aus AAIdrive portieren oder `MediaProjection`; Qualitätskurve USB/BT aus `DynamicScreenCaptureConfig`.

## Implementierungs-Checkliste (wenn Phase A startet)

- [ ] `rhmi_getCapabilities` → `visibleWidth`/`visibleHeight` cachen (für B/C).
- [ ] Frame-Scheduler: Backlog sofort, sonst ~1 s; bei Menü-Pause stoppen (Focus verloren).
- [ ] `RhmiApplication`/`setData`: async wie `RHMIApplicationEtchBackground` oder iDriveLab-Äquivalent; gleiche Frames nicht erneut senden.
- [ ] Journal: optional `screen_mirror`/`frame_sent` in Basic-Debug (Parität `LabScreenMirrorLog`).
- [ ] Sim: `POST /api/lab/inject-frame` / Golden-Replay ([iDriveSim-Plan](https://github.com/MPunktBPunkt/iDriveSim/blob/main/docs/SIMULATION-IMPROVEMENT-PLAN.md) P1.4).
- [ ] Evidence-ID neu (z. B. **E31**) in [RHMI-EVIDENCE](RHMI-EVIDENCE.md).

## Offene Fragen (F20)

1. Max. Refresh auf **456** ohne State-Wechsel?
2. Welcher State liefert die größte **raImageModel**-Fläche ohne Custom-DESCRIPTION?
3. Braucht „echtes“ Mirror zwingend **FocusEvent** wie `FullImageView`, oder reicht dauerhaft State 24?
4. Parität Journal: nur **gmap**-AAIdrive erzeugt `screen-mirror-journal.jsonl` — für Basic reicht strukturiertes `rhmi_setData`-Logging in `ConnectionDiag`.

## Skripte / Tests

```bash
# Sim — Lab-Profil (statisch, keine Mirror-Phase)
BASIC_RHMI_PROFILE=id5-basic-lab ./scripts/lab-basic-idrivesim-rhmi-menu.sh

# 7T — Menü + Id5LabConsole (sobald adb-lab-connect grün)
./scripts/lab-basic-7t-id5-lab-ui.sh
```

Nach Umsetzung Phase A: dediziertes Skript `lab-basic-7t-id5-mirror.sh` analog vorschlagen.

## Siehe auch

- [DEVELOPER-RHMI-GRAPHICS.md §9–11](../DEVELOPER-RHMI-GRAPHICS.md)
- Memory / Uploads: nomap ohne Mirror-Journal — [technology-audit C-RHMI-IMG-006](https://github.com/MPunktBPunkt/technology-audit)