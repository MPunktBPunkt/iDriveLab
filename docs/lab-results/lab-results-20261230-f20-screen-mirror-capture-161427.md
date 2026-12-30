# F20 Screen Mirroring — Research Capture `CAP-20261230-161427` (30.12.2026, Abend)

**Stand:** 30.12.2026 · **labdbg:** `252342d` (`nomapNonalyticsFull`) · **Kommentar Operator:** *screen Mirroring neue Aufnahme*

**Rohdaten:** [`screen-mirror-captures/CAP-20261230-161427/`](../examples/f20-field-20261230-aaidrive-hu-captures/screen-mirror-captures/CAP-20261230-161427/)  
**Maschinenindex:** [`analysis-screen-mirror.json`](../examples/f20-field-20261230-aaidrive-hu-captures/analysis-screen-mirror.json) · Forensik: [`forensic-mirror-capture-161427.json`](../examples/f20-field-20261230-aaidrive-hu-captures/forensic-mirror-capture-161427.json)  
**Vergleich Vormittag:** [`lab-results-20261230-f20-aaidrive-screen-mirror-hu.md`](lab-results-20261230-f20-aaidrive-screen-mirror-hu.md) (`CAP-20261230-143542`)

---

## 1. Kurzfazit

| Klasse | Befund |
|--------|--------|
| **F20-MEASURED** | Gleicher **Permission-/Not-Ready-State** wie 143542: Handle **26**, Modelle **512/513**, CDS **50062** (*Screen Mirroring*), **563** → `imageId` **122** |
| **F20-MEASURED (negativ im Fenster)** | **`frameStats.frames = 0`** · kein `BINARY_PAYLOAD` · kein großes IMAGEDATA · **kein Modell 531** |
| **UNKNOWN** | Ob MediaProjection während der ~38 s jemals erteilt wurde — **nicht** im Wire sichtbar |
| **Nicht behauptet** | „Mirror funktioniert nicht“ (Human-Observed an anderem Tag kann HU sichtbar zeigen ohne Frame-Logger) |

Diese Aufnahme bestätigt mit **neuerer Logger-Build (`252342d`)**, dass der Mirror-**Steuer-/Status-Plane** auch bei gezielter Abend-Capture **ohne Frame-Transport** geloggt wird, solange der Add-on-State *not ready* / *grant permission* bleibt.

---

## 2. Bundle-Metadaten

| Feld | Wert |
|------|------|
| UTC | **16:14:27 → 16:15:05** (~38 s) |
| Events | **54** · **RHMI_DATA** 4 |
| `bundleSha256` | `9484d1651bac28aa80354c9a0373702e0a00a2a78a785ed8f203e3facf44dc1d` |
| `integrity.json` | **`CAPTURE_COMPLETE`** (keine Sidecar-Artefakte nötig) |
| `mirrorPolicy` | `ALL` |

---

## 3. CDS (Beobachtung)

`hmi.graphicalContext` — deduplizierte **menuTitle**:

- **Screen Mirroring** (8×) — `visibleContext` **50062**
- **Media/Radio** (10×) — `visibleContext` **20**

Übergang **20 → 50062** korreliert mit Öffnen des Mirror-Menüs; CDS bleibt **Beobachtungsschicht**, kein Beweis für Frame-Inhalt.

---

## 4. Mirror-RHMI Handle 26 (einmalige `setData`-Burst)

| UTC | modelId | Inhalt | Quelle |
|-----|---------|--------|--------|
| 16:14:37 | **511** | `int` **0** | `rhmi_sync` |
| 16:14:37 | **513** | `Screen mirroring not ready` | `rhmi_sync` |
| 16:14:38 | **512** | `Grant mirroring permission` | `rhmi_sync` |
| 16:14:38 | **563** | `resourceId` / **imageId 122** | `rhmi_sync` |

Danach nur noch **`rhmi_triggerEvent`** (kein weiteres Mirror-`setData`). Parallele **`am_sync`**-Discovery — **kein** `am_registerApp` für Screen-Mirror-Add-on im Fenster.

---

## 5. Abgleich `CAP-20261230-143542` (Vormittag, `01e11e7`)

| Aspekt | 143542 | **161427** |
|--------|--------|------------|
| Handle-26-Texte 512/513 | ja | ja (identische Strings) |
| CDS 50062 | ja | ja |
| Großes Mirror-JPEG / 531 | nein | nein |
| Logger-Build | `01e11e7` | **`252342d`** + `integrity` / `frame-stats` |
| Hintergrund Musik-Shell | ja (Handle 24 aktiv) | nein (nur 4× `setData` auf 26) |

**Schluss:** Der Abend-Lauf isoliert den Mirror-UI-State **ohne** laufende Spotify-`setData`-Flut; inhaltlich bleibt der Wire-Befund „Permission/not ready, keine Frames“.

---

## 6. Begleit-Capture Spotify `CAP-20261230-161554` (gleicher Build)

Direkt danach (~3 min Spotify): **`BINARY_PAYLOAD` × 194** (48×48 / 65×51 / 320×320 PNG+JPEG auf Musik-Modellen, v. a. **515/456/458**) — beweist **`252342d`-Byte-Logger auf Handle 24**, **nicht** Mirror-Frames (max **16700** B, **kein** Handle-26-Binary).

Siehe [`captures/CAP-20261230-161554/`](../examples/f20-field-20261230-aaidrive-hu-captures/captures/CAP-20261230-161554/).  
Hinweis: `integrity.json` meldet **`CAPTURE_ARTIFACT_REFERENCE_BUG`** (Pfadpräfix `CAP-…/` in `artifactPath` vs. Dateisystem) — Sidecar-**.bin**-Dateien liegen dennoch unter `resources/rhmi/` im Bundle.

---

## 7. Nächster Feld-Gate (unverändert)

1. Capture **START** vor HU-Navigation.  
2. Phone: MediaProjection **erteilen**, sichtbar **wechselnder** Display-Inhalt.  
3. Erfolg im Wire: wiederholte **BINARY_PAYLOAD** / **IMAGEDATA** mit **mehreren distinct `sha256`** auf Mirror-Image-Modell (historisch **531** in Source-Doc — **F20 noch offen**), nicht nur 512/513 einmalig.  
4. `frame-stats.json` mit **`uniqueFrames` > 1** und Abmessungen jenseits 65×51 / 320×320 Musik-Cover.

---

## Evidenz-Leitsatz

**Human-Observed** (HUD sichtbar) ≠ **Wire-Measured** (Frame-Transport). Diese Capture ist **Wire-Measured** für **Status-UI** und **Wire-Measured (absent)** für **Frames im Fenster** — kein Widerspruch zu früheren HUD-Sichtungen.