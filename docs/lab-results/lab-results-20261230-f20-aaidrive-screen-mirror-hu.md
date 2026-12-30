# F20 HU — Screen Mirroring (30.12.2026)

**Stand:** 30.12.2026 · **Kontext:** BimmerGestalt Add-on `io.bimmergestalt.idriveconnectaddons.screenmirror` · **Vorgänger-Review:** [`lab-results-20261226-aaidrive-screen-mirror-forensic-review.md`](lab-results-20261226-aaidrive-screen-mirror-forensic-review.md)  
**Rohdaten:** [`docs/examples/f20-field-20261230-aaidrive-hu-captures/screen-mirror-captures/`](../examples/f20-field-20261230-aaidrive-hu-captures/screen-mirror-captures/) · Maschinenindex: [`analysis-screen-mirror.json`](../examples/f20-field-20261230-aaidrive-hu-captures/analysis-screen-mirror.json)  
**Forensik R2 (Logger-Lücke vs. Fenster):** [lab-results-20261230-f20-aaidrive-capture-forensic-round2.md](lab-results-20261230-f20-aaidrive-capture-forensic-round2.md) · **Logging-Architektur-Audit:** [lab-results-20261230-aaidrive-screen-mirror-logging-audit.md](lab-results-20261230-aaidrive-screen-mirror-logging-audit.md)  
**Abend-Capture (labdbg `252342d`):** [lab-results-20261230-f20-screen-mirror-capture-161427.md](lab-results-20261230-f20-screen-mirror-capture-161427.md) · `CAP-20261230-161427`

---

## 1. Kurzfazit

| Ort | Ergebnis |
|-----|----------|
| **HU** (`CAP-20261230-143542`) | Eintrag **Screen Mirroring** in HU/CDS sichtbar; Add-on-RHMI **Handle 26** sendet Permission-Texte **512/513** — **kein** großes IMAGEDATA-JPEG, **kein** `am_registerApp` für `screenmirror` |
| **Desk Sim** (`CAP-20261230-7T-SCREEN-MIRROR-TEST*`) | Capture **dünn** (4–8 Events) — kein Mirror-Wire |
| **Desk Sim** (`CAP-20261230-7T-MIRROR-V3`) | Spotify-Browse-Wire, **kein** dedizierter Mirror-Addon-Pfad |

**HU-Zustand:** *Grant mirroring permission* / *Screen mirroring not ready* — Permission-/Ready-State, nicht Live-Spiegel.

---

## 2. HU-Aufnahme `CAP-20261230-143542`

| Feld | Wert |
|------|------|
| Kommentar | `screen mirroring` |
| UTC | **14:35:42 → 14:36:18** (~36 s) |
| Events | 598 · **RHMI_DATA** 264 |
| `bundleSha256` | `95280bddb155206bbd77c2cc5dc8cf198938a6c1ec4733bf67e57dff535b5059` |

### 2.1 HU-Navigation (CDS)

`hmi.graphicalContext` — **menuTitle** (dedupliziert):

- **Screen Mirroring** (12×) — `visibleContext` **50062**
- Media/Radio (10×)
- ConnectedDrive (4×)
- Bluetooth: OnePlus 12 (4×)

**Beispiel** 14:35:47Z: Fokus-Widget `LT_Button_A4A_7Col`, `menuTitle":"Screen Mirroring"`, `appType":"4"`.

Parallel lief im Hintergrund weiterhin **Spotify-Now-Playing** auf Handle **24** (modelId 445–458): *Heartless Madness* in der Toolbar — die Capture startete mitten in laufender Musik-Shell.

### 2.2 Mirror-spezifischer RHMI (Handle 26)

| UTC | modelId | String / Inhalt | Quelle |
|-----|---------|-----------------|--------|
| 14:35:47 | **513** | `Screen mirroring not ready` | `rhmi_sync` / ETCH-49, **ok** |
| 14:35:47 | **512** | `Grant mirroring permission` | `rhmi_sync` / ETCH-57, **ok** |

**Handles:** 24 (Musik, 259× `rhmi_setData` in Analyse) vs. **26** (5× Mirror-UI).

**IMAGEDATA:** `imagedata_count = 0` in der Auswertung — **keine** JPEG-Bursts >20 KiB, **kein** Modell **531**-Vollbild wie im Forensic-Review für historische F20-Spiegel.

### 2.3 AM / Addon

- **`am_registerApp`:** keine Treffer für `screenmirror` im gesamten Bundle.
- Schlussfolgerung: HU zeigt ConnectedDrive/Mirror-Eintrag und Add-on-Permission-Strings; **MediaProjection/JPEG-Pipeline** wurde in diesem Fenster **nicht** freigegeben oder nicht gestartet.

---

## 3. Desk-Sim-Vergleich (gleicher Tag)

| Capture | Kommentar | Events | Mirror-Wire |
|---------|-----------|--------|-------------|
| `CAP-20261230-7T-SCREEN-MIRROR-TEST` | `screen_mirror_addon_test` | 8 | Nein |
| `CAP-20261230-7T-SCREEN-MIRROR-TEST2` | `screen_mirror_test2` | 4 | Nein |
| `CAP-20261230-7T-MIRROR-V3` | `spotify_mirror_sim_v3` | 390 | Nein (Spotify RHMI); Desk-Blocker historisch: `iDriveConnectionStatus.isConnected=false` |

Siehe Tagesauswertung Desk: `~/idrive-lab/tmp/BERICHT-IDRIVESIM-AAIDRIVE-CAPTURES-20261230.md` (Host).

---

## 4. Architektur-Einordnung (unverändert gültig)

Aus [Forensic Review §B.1](lab-results-20261226-aaidrive-screen-mirror-forensic-review.md):

- Live-Bilder: **RaImageModel → IMAGEDATA → rhmi_setData**
- Add-on: **Smartthings** DESCRIPTION, Permission-List vs. Image **531**
- nomap-labdbg: Frames in **Research Capture** (`RHMI_DATA`), nicht `screen-mirror-journal`

**HU-Messung 30.12.** bestätigt den **Permission-State** (512/513) und **fehlende** große IMAGEDATA-Frames in genau dem Capture-Fenster.

---

## 5. Operator-Checkliste (nächster HU-Versuch)

1. AAIdrive **voll verbunden** (BCL grün), Add-on in **Addons** aktiv.
2. **CAPTURE_START** *vor* Öffnen von ConnectedDrive → Screen Mirroring.
3. Am Phone: **MediaProjection** / „Bildschirm übertragen“ bestätigen, Display **an**.
4. Erfolg im Wire: wiederholte **IMAGEDATA** mit **byteLength** im 10²–10³ KiB-Bereich auf Image-Modell (historisch **531**), nicht nur 512/513.
5. **CAPTURE_STOP_SEND** → `bundleSha256` notieren.

---

## 6. Artefakte im Repo

```
docs/examples/f20-field-20261230-aaidrive-hu-captures/screen-mirror-captures/
  CAP-20261230-143542/          # HU Feld (Vormittag, 01e11e7)
  CAP-20261230-161427/          # HU Feld (Abend, 252342d) — siehe Auswertung 161427
  CAP-20261230-7T-SCREEN-MIRROR-TEST/
  CAP-20261230-7T-SCREEN-MIRROR-TEST2/
  CAP-20261230-7T-MIRROR-V3/
```

Volljournal je Bundle: `capture.jsonl` (+ `cds/`, `resources/rhmi/` wo vorhanden).