# Gesamtbericht F20 / AAIdrive / iDrive Basic / iDriveSim (31.12.2026)

**Stand:** 31.12.2026 (Abend, Europe/Berlin)  
**Zweck:** Ein Einstieg für die aktuellen Querschnittsthemen — **dynamischer HU-Inhalt**, **AAIdrive-Referenzbilder**, **Basic 0.5.x**, **Screen Mirror**, **Sim-Parität**.  
**Epistemik:** Tabellen trennen **HUMAN-OBSERVED** (HU-Foto/Operator), **WIRE-MEASURED** (Capture/Inbox), **DESK** (Code/Fixtures), **UNKNOWN**.

---

## 1. Kernaussagen

| Thema | Status | Kurz |
|--------|--------|------|
| **AAIdrive Referenz HU (31.12.)** | **HUMAN-OBSERVED** | Sieben Fotos: Spotify/Audible NP, Aktionen, Apps, Browse **Durchsuchen**, BT-Playlist — Cover, Titel, **Fortschritt** (z. B. `2:11`/`4:50`), wählbare Listen. |
| **AAIdrive Wire (30.12.)** | **WIRE-MEASURED** | Captures mit Browse-Listen, Cover **456**, Toolbar; Mirror **531** in Fenstern **teilweise absent**. |
| **Basic dynamische Listen (E22/PiDrive)** | **0.5.6 DESK**, Feld **offen** | Browse **554/556**, Popup **532**, `LIST_SELECT` **280/316**; Ziel: Zeilenwahl → Shell **447/445/446**. |
| **Basic Fortschritt am Shell** | **GAP** | F20/AAIdrive nutzt **440/451/452/462**; Basic publishert Fortschritt **nicht** (Golden Run #36). |
| **Fahrerprofil-Menü** | **0.5.5 F20 bestätigt** | CDS-Live auf **447/445/446**; HU-Fotos Drehzahl/Tank/Geschwindigkeit; **0.5.1** am F20 weiter `HU_EXCEPTION`. |
| **Mirror-Lab / Vollbild** | **READY**, Cover **UNKNOWN** | **0.5.5**: `mirrorHu` READY, Handle **23**; kein beobachtetes Cover **456** ohne manuelles Senden. |
| **Add-on Screen Mirror** | **Desk FACT**, Transport **UNKNOWN** | A-2026-199: Kette Add-on ↔ MediaProjection ↔ **531**; **MIRROR-PIPELINE-VERIFY** am F20 offen. |
| **iDriveSim** | **S1–S6 DESK** | State **MISSING**, PiDrive-Listen, `setProperty`, CDS Fahrerprofil, NP-Zyklus, Mirror **531** Preview. |
| **7T + Sim Abnahme 0.5.6** | **BLOCKED / DESK** | Skript `lab-basic-idrivesim-diagnose-hu-compare.sh`: HU-Golden vs Bindings ohne aktives Phone; Live-Lauf wartet auf ADB. |

---

## 2. AAIdrive HU-Fotos (übergeben 31.12.2026)

**Index:** [screenshots/README.md](../basic/screenshots/README.md#f20--31122026--aaidrive)  
**Hinweis:** Fotos sind **kein Wire-Capture** und kein Beleg für iDrive Basic.

| HU-Zeit | Datei | Dynamischer Inhalt (sichtbar) |
|---------|--------|--------------------------------|
| 12:23 | `f20-field-20261231-hu-1223-aaidrive-audible-now-playing.jpg` | Audible-Kopfzeile, **Cover**, Kapitel/Titel, **Position/Dauer** `2:46`/`10:36` |
| 12:23 | `f20-field-20261231-hu-1223-aaidrive-audible-aktionen.jpg` | **Aktionen**-Liste, Fokuszeile Skip Backward, Spul-/Lesezeichen-Zeilen |
| 12:24 | `f20-field-20261231-hu-1224-aaidrive-spotify-now-playing.jpg` | Spotify-Shell, **Cover**, Artist/Track, **2:11**/**4:50** |
| 12:24 | `f20-field-20261231-hu-1224-aaidrive-spotify-aktionen.jpg` | Spotify-Aktionen (Gefällt mir, Wiederholen, 60s zurück, …) |
| 12:25 | `f20-field-20261231-hu-1225-aaidrive-apps.jpg` | **Apps**-Liste, Spotify markiert |
| 12:25 | `f20-field-20261231-hu-1225-aaidrive-durchsuchen.jpg` | **Durchsuchen**, Zeilen Spotify/Suche/Filter/**Guten Tag**/**Deine Bibliothek** |
| 12:28 | `f20-field-20261231-hu-1228-aaidrive-bluetooth-playlist.jpg` | BT-Quelle, Album/Track, **Playlist** mit Fokus **Blue Orchid** |

**Ableitung für Basic (DESK):**

- **Browse-Zeilen** kommen bei AAIdrive aus **MediaBrowser/Spotify `browse()`**, nicht aus einem festen String (Titel **Durchsuchen** = Modell **466** / State-Text — siehe [30.12. Capture](lab-results-20261230-f20-aaidrive-hu-captures.md)).
- **Fortschritt** und **Cover** am Now-Playing sind auf den Fotos **sichtbar**; für Basic ist Cover über **455/456** adressierbar, Fortschritt **noch nicht** implementiert.
- **Listenwahl** (Playlist, Browse, Aktionen) erfordert `selectAction` + **`listIndex`** und oft **vorherigen** `hmiState`-Wechsel — Vergleich mit Basic-Pipeline: [aaidrive-vs-basic-id5-browse-20261231.md](aaidrive-vs-basic-id5-browse-20261231.md).

---

## 3. Dynamischer Inhalt — AAIdrive vs iDrive Basic

**Detailbericht:** [aaidrive-vs-basic-id5-browse-20261231.md](aaidrive-vs-basic-id5-browse-20261231.md)  
**Changelog 0.5.6:** [CHANGELOG.md](../basic/CHANGELOG.md)

| Baustein | AAIdrive (Referenz) | Basic **0.5.5** (Feld) | Basic **0.5.6** (Dist-Ziel) |
|----------|---------------------|-------------------------|------------------------------|
| Browse-Titel „Durchsuchen“ | `MUSIC_BROWSE_TITLE` → State-Text | Tooltips **466**; Titel **550** bei Navigation | + Zeilen **554**, Hilfsliste **556** |
| Browse-Zeilen | 4-Spalten, Icons, `requestDataCallback` | `Id5ListWire` auf **554** (begrenzt) | Demo-Labels AAIdrive-nah, **316→556** |
| Toolbar → Browse-State | `setData(raIntModel)` vor ACK | `sendCombinedActionTarget` **168/172/176/180** | wie 0.5.4+ |
| Quellen-Popup | App/MediaBrowser | nur Diagnose **popup 13** | PiDrive: **532** (**280→532**) |
| Nach Zeilenwahl | Controller-Stack | Lücken: **532/533** SELECT, **556**, Scroll-`listIndex` | `applyId5ListSelection` → **447/445/446** |
| Fortschrittsbalken | sichtbar (Fotos + Wire) | nicht gesendet | **offen** (Sim **S5** kann simulieren wenn `duration` bekannt) |

**Offen bis F20 mit 0.5.6:** ob E22/PiDrive die HU dieselbe Browse-/Popup-Erfahrung wie AAIdrive liefern (**HUMAN-OBSERVED** fehlt).

---

## 4. Wire-Evidenz AAIdrive (30.12.) — Ergänzung zu den Fotos

| Dokument | Inhalt |
|----------|--------|
| [lab-results-20261230-f20-aaidrive-hu-captures.md](lab-results-20261230-f20-aaidrive-hu-captures.md) | Handle **24**, Modelle **515**, Browse, **456** Cover |
| [lab-results-20261230-f20-spotify-capture-161554.md](lab-results-20261230-f20-spotify-capture-161554.md) | Cover **456** JPEG 320×320 (**BINARY_PAYLOAD**) |
| [lab-results-20261230-aaidrive-screen-mirror-logging-audit.md](lab-results-20261230-aaidrive-screen-mirror-logging-audit.md) | Logger-Pfade `setData` / **IMAGEDATA**; Mirror **531** oft nicht im Journal |
| [f20-end-to-end-protocol-flow-20261230.md](f20-end-to-end-protocol-flow-20261230.md) | Querschnitt INIT → SAS → RHMI |

**Rohdaten:** [examples/f20-field-20261230-aaidrive-hu-captures/](../examples/f20-field-20261230-aaidrive-hu-captures/README.md) (verlinkt die **31.12.**-Fotos separat).

---

## 5. iDrive Basic Fahrerprofil & Mirror (F20, 31.12.)

**Feldtagsbericht:** [lab-results-20261231-f20-basic-055-fahrerprofil-mirror-field.md](lab-results-20261231-f20-basic-055-fahrerprofil-mirror-field.md)

- **Fahrerprofil** `id5-fahrerprofil-basic-rhmi` mit **0.5.5**: **READY**, CDS-getriebene Texte am HU (**12:51/12:52** Fotos Basic, nicht AAIdrive).
- **Mirror-Lab** `id5-mirror-lab`: Wire **READY**, Vollbild-Cover am HU **nicht** beobachtet ohne explizites Phone-Senden.
- **Verbrauch Ø** in Zeile **446**: auf Foto **nicht** sichtbar → **UNKNOWN**.

**Implementierung / Review:** [fahrerprofil-implementation-20261231.md](fahrerprofil-implementation-20261231.md), [driver-profile-end-to-end-review-20261231.md](driver-profile-end-to-end-review-20261231.md), [FAHRERPROFIL.md](../basic/FAHRERPROFIL.md).

---

## 6. Screen Mirror (vier Ebenen)

| Ebene | Stand |
|-------|--------|
| **AAIdrive Maps** (`gmap`/`mapbox`) | Quellcode-Referenz VirtualDisplay → **IMAGEDATA**; **nomap** oft ohne Mirror-Journal |
| **Add-on** `screen_mirror` | Desk **A-2026-199** abgeschlossen — [lab-results-20261231-idriveconnectaddons-screenmirror-desk-review.md](lab-results-20261231-idriveconnectaddons-screenmirror-desk-review.md) |
| **Basic** `id5-mirror-lab` | Plan [ID5-VOLLBILD-PLAN.md](../basic/ID5-VOLLBILD-PLAN.md), Konzept [ID5-MIRROR-LAB-PROFILE-CONCEPT.md](../basic/ID5-MIRROR-LAB-PROFILE-CONCEPT.md) |
| **F20 Transport** | **P0 MIRROR-PIPELINE-VERIFY** (technology-audit) — keine Schließung nur mit **531**-Bursts |

Normativ: [RHMI-SCREEN-MIRROR-F20.md](../basic/RHMI-SCREEN-MIRROR-F20.md).

---

## 7. iDriveSim-Parität (S1–S6)

**iDriveLab-Auszug:** [idrivesim-parity-slices-20261231.md](idrivesim-parity-slices-20261231.md)  
**Upstream:** iDriveSim `main` (S5/S6 inkl. Now-Playing-Zyklus, Mirror Handle **26** / Modell **531**).

| Slice | Basic-Relevanz |
|-------|----------------|
| **S1** | Shell-`setData` nur in State **24** (nicht **11/16/18**) — deckt AAIdrive/Basic-State-Gate ab |
| **S2** | PiDrive-Listen **570** aus F20-Wire |
| **S3** | `setProperty` / Spaltenbreite → Layout-Preview |
| **S4** | CDS Fahrerprofil Keys |
| **S5** | NP-Ansichtswechsel + optional Fortschritt (**451/452/462**) |
| **S6** | Mirror-**531** Empfang/Preview (kein Ersatz für F20-Feldverify) |

**Lab-Skripte (Basic 0.5.6):**

```bash
# RHMI Smoke (7T + reverse 4004–4008)
BASIC_RHMI_PROFILE=id5-basic-lab ./scripts/lab-basic-idrivesim-rhmi-menu.sh

# Diagnose + F20-Golden-Diff + Sim-State (Inbox unter ~/idrive-lab/inbox/basic-verify/)
./scripts/lab-basic-idrivesim-diagnose-hu-compare.sh
```

Desk-Parität Bindings vs Golden Run #36 (**445/447/455/456** accepted): `scripts/lib/compare-basic-hu-sim.py` — letzter Lauf ohne Phone: `diagnose-hu-compare-20261231T181045Z` (nur Desk-JSON).

---

## 8. Offene Punkte (priorisiert)

1. **F20 Basic 0.5.6** — Browse/Popup/Listenwahl **HUMAN-OBSERVED** (Gegenprobe zu AAIdrive-Fotos §2).
2. **Fortschritt Basic** — Modelle **440/451/452/462** vs AAIdrive/Spotify-Fotos; Sim **S5** nur Hilfssimulation.
3. **MIRROR-PIPELINE-VERIFY** — Add-on oder Basic Mirror mit durchgängiger Kette bis HU sichtbar A→B→C.
4. **7T ADB** — USB-Passthrough/Unprivileged CT: `USBDEVFS_CLAIMINTERFACE`; WLAN erfordert **`adb pair`** (TLS, Port z. B. **39405** per mDNS).
5. **Mirror-Lab Cover 456** am F20 ohne manuelles Senden — optional Auto-Preload (Desk, nicht in **0.5.5**-APK).

---

## 9. Dokumenten-Index (diese Welle)

| Publikation |
|-------------|
| **Dieser Gesamtbericht** |
| [aaidrive-vs-basic-id5-browse-20261231.md](aaidrive-vs-basic-id5-browse-20261231.md) |
| [lab-results-20261231-f20-basic-055-fahrerprofil-mirror-field.md](lab-results-20261231-f20-basic-055-fahrerprofil-mirror-field.md) |
| [lab-results-20261231-idriveconnectaddons-screenmirror-desk-review.md](lab-results-20261231-idriveconnectaddons-screenmirror-desk-review.md) |
| [idrivesim-parity-slices-20261231.md](idrivesim-parity-slices-20261231.md) |
| [screenshots/README.md](../basic/screenshots/README.md) · [examples/f20-field-20261230-aaidrive-hu-captures/](../examples/f20-field-20261230-aaidrive-hu-captures/README.md) |
| technology-audit **A-2026-199** · **MIRROR-PIPELINE-VERIFY** |