# Spezifikation — iDrive Basic Tab „Vollbild“ (nach Forensic Review)

**Stand:** 29.12.2026 · **Vorbedingung:** Abschlussbericht [lab-results-20261226-aaidrive-screen-mirror-forensic-review.md](../lab-results/lab-results-20261226-aaidrive-screen-mirror-forensic-review.md).  
**Status:** Transport-Stufen unten; **Session/Menüeintrag:** [ID5-VOLLBILD-PLAN.md](ID5-VOLLBILD-PLAN.md). **UI:** [ID5-VOLLBILD-UI-SPEC.md](ID5-VOLLBILD-UI-SPEC.md). Desk: [RHMI-PROTOCOL-REFERENCES.md](RHMI-PROTOCOL-REFERENCES.md) (A-2026-194).

Der Tab „Vollbild“ ist **nicht** identisch mit dem ID5-Cover-Widget (**456**). AAIdrive/Add-on-Vollfläche nutzt eine **eigene PlainState+Image**-DESCRIPTION (Smartthings **State 19**, Modell **531**). iDrive Basic bleibt vorerst auf der **akzeptierten Spotify-ID5-Shell**.

---

## Zielbild

Späterer Menü-Tab **Vollbild** in der Debug-APK: kontrolliert JPEGs an die HU senden, messbar und stufenweise bis optional Android-Screen-Capture.

---

## Stage V0 — statisches Bild (Widget)

| Feld | Wert |
|------|------|
| Profil | `id5-basic-lab` (oder später `id5-mirror-lab`) |
| Mechanismus | `Id5LabTestPattern` → `RhmiDebugOp.SetDataImage` → **`raImageModel` 456** |
| RHMI | Keine neuen Resources; State **24** (bereits bei Shell-Open fokussiert) |
| Permissions | keine zusätzlichen |
| Messkriterium | `imageJournal.setDataOk`, optional `huVisible` |
| Risiko | Nur Cover-Fläche, nicht AAIdrive-Vollbild |
| Feldprotokoll | [T1](../lab-results/lab-results-20261226-t1-id5-basic-lab-ready-protocol.md) + Image Lab **0.2.22** |

---

## Stage V1 — dynamische Bildfolge

| Feld | Wert |
|------|------|
| Mechanismus | Slideshow / nummerierte Frames (`Id5LabImageJournal`) |
| Intervall-Rampe | 2 s → 1 s → 500 ms → 250 ms (Feld); Journal pro Frame |
| RHMI | weiter **456** (optional **455**) |
| Properties | **Kein** `setProperty` in V1 — bewusst |
| Messkriterium | Frame-Verlust, `sendDurationMs`, HU-Ruckeln |
| Risiko | HU-Rate-Limit / BT-Bandbreite **UNKNOWN** |

---

## Stage V2 — echtes Screen Mirroring

| Feld | Wert |
|------|------|
| Mechanismus | `MediaProjection` → `VirtualDisplay` → `ImageReader` → JPEG → `setData` |
| Referenz-Code | Add-on `ScreenMirrorProvider.kt`; AAIdrive `VirtualDisplayScreenCapture` + `FrameUpdater` |
| RHMI-Option A | Eigene DESCRIPTION (Smartthings-/Map-Pattern, State 19 / Modell 531) + eigene SAS-App-ID — **hohes Upload-Risiko** |
| RHMI-Option B | ID5-Shell + `rhmi_setProperty` auf größeres `raImageModel` (**441** in State 10) — **Feld unbewiesen** |
| Permissions | `MediaProjection`, Foreground-Service |
| Messkriterium | Parität `LabScreenMirrorLog`-Felder (`width`, `height`, `compressedBytes`, `destination`) |
| Risiko | Flavor, Performance, DESCRIPTION-Reject |

**C-RHMI-IMG-006** (F20 gmap Journal) bleibt parallelisiert zu V2, nicht Voraussetzung für V0/V1.

---

## Abgrenzung (Tab vs. Risiko-Features)

Der Tab sendet nur **`SetDataImage` auf 456** — kein `setProperty`, kein VirtualDisplay, keine neue DESCRIPTION.

Bis M1 **FIELD** auf F20 weiterhin:

- keine SAS/DESCRIPTION-Änderung
- kein E22-Toolbar-ACK parallel
- V2 (`MediaProjection`) erst nach M1.1/M1.2

---

## Siehe auch

- [ID5-MIRROR-LAB-PROFILE-CONCEPT.md](ID5-MIRROR-LAB-PROFILE-CONCEPT.md)
- [DEVELOPER-RHMI-GRAPHICS.md](../DEVELOPER-RHMI-GRAPHICS.md)
- Audit [A-2026-188](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/bmw-rhmi-imagedata-wire-2026-12)