# IDriveConnectAddons `screen_mirror` — Desk-Code-Review (31.12.2026)

**TA:** [A-2026-199](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/idriveconnectaddons-screenmirror-desk-2026-12)  
**Upstream:** [BimmerGestalt/IDriveConnectAddons](https://github.com/BimmerGestalt/IDriveConnectAddons) @ **`270032d`** — Lab-Klon `/home/martin/projects/IDriveConnectAddons`  
**APK (Lab):** `~/idrive-lab/dist/apks/screen_mirror-release.apk`  
**Vorgänger:** [lab-results-20261226-aaidrive-screen-mirror-forensic-review.md](lab-results-20261226-aaidrive-screen-mirror-forensic-review.md), [RHMI-SCREEN-MIRROR-F20.md](../basic/RHMI-SCREEN-MIRROR-F20.md)

## Lohnt sich ein Audit?

**Ja — als schmaler Desk-Audit (A-2026-199).** A-2026-188/197/198 decken **Wire-Klassen** und F20-Captures ab, aber nicht die **verbindliche Quellkette** Add-on ↔ AAIdrive-Host ↔ MediaProjection. A-2026-199 pinnt Commit, 12 Claims, [OPPORTUNITIES](https://github.com/MPunktBPunkt/technology-audit/blob/main/audits/idriveconnectaddons-screenmirror-desk-2026-12/OPPORTUNITIES.md) — ohne SAS erneut zu öffnen.

---

## Architektur (zwei APKs)

```mermaid
sequenceDiagram
    participant HU as BMW HU
    participant AA as AAIdrive
    participant ADD as screen_mirror add-on
    participant AND as Android MediaProjection

    AA->>ADD: bind carconnection.service (HOST/PORT)
    ADD->>HU: sas_login, am_registerApp, rhmi_create (Handle 26)
    HU->>ADD: CDS menuTitle Screen Mirroring (50062)
    ADD->>HU: setData 512/513 permission UI
    Note over ADD,AND: RequestActivity — nicht auf Etch
    AND->>ADD: Projection granted
    ADD->>ADD: VirtualDisplay → JPEG
    ADD->>HU: rhmi_setData IMAGEDATA (Model 531)
```

| Komponente | Verantwortung |
|------------|----------------|
| **AAIdrive** `AddonsService` | Discovery `io.bimmergestalt.carconnection.service`, Tunnel-Extras |
| **Add-on** `CarApp` | Eigenes SAS/RHMI/AM, Spiegel-Encoder |
| **Smartthings DESCRIPTION** | Eingebettete RHMI-Layouts (Modelle 512/513/531) |

---

## Chronologie (Quelle + Log)

| Schritt | Code | Typische Logs |
|---------|------|----------------|
| 1 Fahrzeug verbunden | `CarAppService.startThread()` | logcat `CarThread is ready` |
| 2 AM-Menü | `CarApp.createAmApp()` | Wire: `am_registerApp` (nicht in jedem Capture-Fenster) |
| 3 HU „Screen Mirroring“ | OEM CDS | `CAP-161427` seq 15–20: `menuTitle","Screen Mirroring","visibleContext":50062` |
| 4 RHMI Status | `ImageState.initWidgets()` | seq 21–29: handle **26**, **513** not ready, **512** grant, **563** icon |
| 5 Telefon-Dialog | `RequestActivity` | **Kein** `capture.jsonl`-Event |
| 6 Live-Bild | `ScreenMirrorProvider.fetchImage` → `imageModel.value` | Erwartet: große `bytes` auf **531** — **fehlte** in 161427/143542 |

Belegstatus-Fenster: [lab-results-20261230-f20-screen-mirror-capture-161427.md](lab-results-20261230-f20-screen-mirror-capture-161427.md).

---

## Code-Review (Schwerpunkte)

### Bootstrap (`CarApp.kt`)

- Eigene Etch-Verbindung über `IDriveConnection.getEtchConnection` (nicht AAIdrive-`MusicApp`).
- `rhmi_setResourceCached(DESCRIPTION, IMAGEDB)` aus `CarAppAssetResources("smartthings")`.
- `am_onAppEvent` triggert Fokus-Event und `onEntry()` → Benachrichtigung/FGS.

### Capture (`ScreenMirrorProvider.kt`)

- `VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR | PUBLIC | PRESENTATION`.
- Poll-Loop 1 s default; unter Fahrt (`driving.speedActual` > 0) `minFrameTime = 1000` ms.
- JPEG-Qualität 60 (30 bei Tunnel-Port 4007).

### HU-UI (`ImageState.kt`)

- `focusCallback`: Fokus auf Mirror-State startet `screenMirrorProvider.start()`.
- Erstes JPEG ruft `showImage()` — Permission-Liste aus, Vollbild-Image ein (erklärt verschwindende linke RHMI-Liste im Mirror-State).

### Risiken / Grenzen (Desk)

- **Kein Unit-Test** der RHMI-Pipeline; Instrumented Tests sind Platzhalter.
- **Smartthings APK** nötig zum Bauen — Assets nicht im Git-Tree ohne `external/`.
- **Projection-Lifetime** an FGS gekoppelt — Prozess-Kill bricht Mirror ab.

---

## Audit-Abschluss (A-2026-199)

**Status:** Desk-Audit **abgeschlossen** — schmale Kette Source ↔ Wire ↔ AAIdrive-Host, ohne SAS-/Tunnel-Audits zu duplizieren.

**Drei Konsequenzen:**

1. **Screen Mirroring** ist als eigene App-Kette getrennt: AAIdrive Discovery/Host/Tunnel · Add-on eigenes SAS→AM→RHMI→MediaProjection · Android-Berechtigung · VirtualDisplay→JPEG→**IMAGEDATA** · F20 Handle **26** / Kontext **50062**.
2. Modell **531** ist ein starker **SOURCE-CODE**-Kandidat, **kein F20-Fakt** — nächster Nachweis bleibt die durchgängige Pipeline (siehe unten).
3. Gegenüber A-2026-188 schließt der Audit die Lücke zwischen **Handle-26-Control-Shell** und **Bildpipeline**.

| Ebene | Status |
|-------|--------|
| Add-on: MediaProjection, VirtualDisplay, JPEG, ImageModel/531 | **FACT** / SOURCE-CODE |
| AAIdrive: Host/Tunnel | **FACT** / SOURCE-CODE |
| F20: **50062**, Handle **26** | **MEASURED** |
| F20: Modell **531**, JPEG-IMAGEDATA, HU zeigt Telefonbild | **UNKNOWN** |
| Popup als RHMI/Etch-Event | **REJECTED** |

Vollständige Matrix: TA [README A-2026-199](https://github.com/MPunktBPunkt/technology-audit/blob/main/audits/idriveconnectaddons-screenmirror-desk-2026-12/README.md).

## Möglichkeiten für iDriveLab

TA [OPPORTUNITIES.md](https://github.com/MPunktBPunkt/technology-audit/blob/main/audits/idriveconnectaddons-screenmirror-desk-2026-12/OPPORTUNITIES.md):

- **P0 — MIRROR-PIPELINE-VERIFY** (Feldkette F20→Phone→531→Capture→sichtbares A→B→C, nicht nur „531-Bursts“)
- **P1 — Basic:** Architektur-Opportunity **dokumentieren**, **nicht** Add-on portieren; **Basic fullscreen image transport = UNKNOWN** bis eigener Basic-F20-Test
- **P2:** Sim dual handle 24+26

---

## Nächster Feldschritt (P0)

Siehe TA **MIRROR-PIPELINE-VERIFY**: `CAPTURE_START` vor HU · MediaProjection granted · A→B→C am Telefon · `BINARY_PAYLOAD` **modelId 531** auf Handle **26** · HUMAN-OBSERVED HU-Wechsel korreliert.