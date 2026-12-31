# F20 · iDrive Basic **0.5.4 / 0.5.5** — Fahrerprofil-Menü, Mirror-Lab, HU-Fotos (31.12.2026)

**Datum:** 31.12.2026 (Vormittag + Nachmittag, Europe/Berlin)  
**Fahrzeug:** BMW F20 (Connected)  
**Telefon:** OnePlus 12 (`CPH2581`, SDK 37)  
**APK (Feld):** **0.5.1** (`versionCode` 101) bis **~12:46**, danach **0.5.5** (`versionCode` 105) · `lab.idrive.basic`  
**Launch:** `F20`  
**Verbindung:** myBMW / Tunnel **AUTHENTICATED** (Status-Snapshots Inbox)  
**Debug-Kanal:** optional / Research-Host (`192.168.178.205:18765`); Auswertung primär **Inbox** nach **Senden**

**Normativ / Querschnitt:** [FAHRERPROFIL.md](../basic/FAHRERPROFIL.md) · [driver-profile-end-to-end-review-20261231.md](driver-profile-end-to-end-review-20261231.md) · [ID5-DESCRIPTION-MAP](../basic/ID5-DESCRIPTION-MAP.md) · [lab-results-20261228-f20-basic-state24-menu-lab-field.md](lab-results-20261228-f20-basic-state24-menu-lab-field.md) (Path A · State **24** · Modelle **447/445/446**)  
**Dokumentation Fotos:** [PR #35](https://github.com/MPunktBPunkt/iDriveLab/pull/35) (**MERGED** `ea13181`, 31.12.2026)

---

## 1. Kernaussage

| Thema | Wire (Inbox) | HU (Operator / Foto) | Klassifikation |
|--------|----------------|----------------------|----------------|
| **Fahrerprofil-Menü** `id5-fahrerprofil-basic-rhmi` auf **0.5.1** | `DESCRIPTION` **1169** B (RHMI_MINIMAL) → `rhmi_setResource` **HU_EXCEPTION** (Lauf **#59–#60**, **#64–#65**) | kein ID5-Shell-Text / Registrierung scheitert | **WIRE-MEASURED** FAIL |
| **Gleiches Profil** nach **0.5.4/0.5.5** Fix (Spotify-SAS + ID5-Bundle **92085** B, `BASIC_LAB`, State **24**) | `rhmiPhase` **READY**, Handle **22**, `rhmi_setData` auf **447/445/446** (Lauf **#68**, **#71**); Status **12:58** `snapshot_sent` models **447,445,446** | Operator: **sichtbare Kennzahlen**; Fotos **12:51/12:52** (s. §6) | **WIRE-MEASURED** + **HUMAN-OBSERVED** |
| **CDS Live** während Menü **#71** | Viele `rhmi_setData` **SENT**; Wire-Korrelation u. a. **445** (Drehzahl/Gang) hochfrequent | **834 rpm · Gang 0**; **50 l · 782 km**; **0 km/h** | **WIRE-MEASURED** + **HUMAN-OBSERVED** |
| **PiDrive** `id5-pidrive-basic-rhmi` (Referenz / Parallel) | **#61** FAIL (`setResource`); **#62–#63**, **#70** **READY** (92085 B) | nicht Gegenstand der HU-Fotos | **WIRE-MEASURED** |
| **E22** `id5-spotify-basic-rhmi` | **#62** **READY** nach manuellem Tunnel-Reconnect (~10:36) | Referenz-Shell | **WIRE-MEASURED** |
| **Mirror-Lab** `id5-mirror-lab` (**0.5.5**) | `mirrorHu` **READY**, Handle **23**, `rhmi_triggerEvent`; **kein** `setData` **456** / Cover in Status **12:49–12:50** | ID5-Chrome (Toolbar links), **kein** Vollbild-Cover ohne manuelles **Senden** (Telefon-Tab) | **WIRE-MEASURED** READY; Cover **HUMAN-OBSERVED** fehlend |
| **Verbrauch Ø** in HU-Zeile Tank/Reichweite | Formatter hängt Ø an Modell **446** (Code **0.5.4+**) | Auf Foto **12:51** **nicht** sichtbar | **UNKNOWN** (Truncation vs. fehlender CDS-Wert vs. älterer Build) |
| **PR #35** (HU-Fotos + `FAHRERPROFIL.md` §10) | — | konservative Texttranskription, kein CDS-Rohcapture | **HUMAN-OBSERVED** (archiviert in Git) |

**Fazit:** Der Feldtag schließt die Lücke aus dem [End-to-End-Review](driver-profile-end-to-end-review-20261231.md) („RHMI-Sichtbarkeit F20 **UNKNOWN**“) für das **Menü-Profil** mit **0.5.5**: ID5-Path-A-Textzeilen am HU sind **beobachtet** und **korrelieren** mit CDS-gestützten `setData`-Updates. **0.5.1** ohne ID5-Bundle bleibt am F20 **nicht registrierbar** (`HU_EXCEPTION`). **Mirror-Vollbild** ist mit **0.5.5** (**READY** + SAS-Reconnect) **noch nicht** produktgleich (Cover **456**).

---

## 2. App-Stand und Commits (Desk)

| Version | Commit (main) | Inhalt relevant für Feld |
|---------|----------------|---------------------------|
| **0.5.4** | `9202fdf` | Menü **Fahrerprofil:** Spotify-SAS, ID5-Referenzbundle, `cdsLiveOnId5Shell`, LiveModels **447/445/446** |
| **0.5.5** | `7d0066b` | **Mirror:** `reconnect()` nach SAS-Wechsel in `registerHuMirror()`; Diagnose-Feld **`mirrorHu`** |
| **Docs** | `ea13181` ([#35](https://github.com/MPunktBPunkt/iDriveLab/pull/35)) | HU-Fotos 31.12., `FAHRERPROFIL.md` §10, Screenshot-Index |

**Nicht im Feld-APK (Desk, uncommitted):** optionaler Auto-Cover-Preload für Mirror (`publishMirrorLabCover` → Modell **456**) — **nicht** Bestandteil von **0.5.5**.

---

## 3. Tagesablauf (kurz)

### 3.1 Vormittag · **0.5.1** (`vc` 101)

1. Tunnel **AUTHENTICATED**; CDS-Subscribe (**27** Keys Fahrerprofil-Klasse).
2. Menü-Registrierung **Fahrerprofil** wiederholt: kleines **DESCRIPTION** (**1169** B) → **`setResource failed` / `HU_EXCEPTION`** (**#59**, **#60**, **#64**, **#65**).
3. **PiDrive #61:** gleiche Exception-Klasse (großes Bundle auf Platte, aber Registrierung scheitert ohne stabilen SAS/Reconnect-Kontext).
4. Manueller **Tunnel-Reconnect** (~10:35 Ortszeit, Operator): **E22 #62** und **PiDrive #63** → **READY** (Handle **21**, **92085** B).
5. Status **11:34–11:48:** `menuHu` wechselt zwischen **OFF**, **FAILED**, **READY** (E22); Fahrerprofil bleibt auf **1169** B / FAIL in **11:48**.

### 3.2 Nachmittag · **0.5.5** (`vc` 105)

1. **~12:46** Update / Neuinstallation (**Status `114614Z`**): Fahrerprofil-Profil zeigt bereits **92085** B im Diagnose-Block (Bundle bereit, Menü noch **OFF**).
2. **12:49–12:50:** **Mirror-Lab** registriert (**`mirrorHu` READY**, Handle **23**); Menü-Fahrerprofil zu dem Zeitpunkt **OFF** (kein paralleler Menü-READY-Konflikt im Snapshot).
3. **12:51–12:52:** Operator-HU-Fotos (§6) — zeitlich konsistent mit Status-Event-Kette **11:51Z** (READY, `live_preload`, `snapshot_sent` **447,445,446**).
4. **12:58:** Status **`115825Z`**: **`menuHu` READY** Handle **22**, Fahrerprofil-Profil, CDS-Events dicht (**69** CDS-Tags im Ringpuffer).
5. Menü-Exporte **#68** (kurz, READY) und **#71** (längere Fahrt / viele `setData`); zwei Dateien mit Laufnummer **71** (Duplikat-Exporte).

---

## 4. Diagnose-Snapshots (`basic-status`)

Basis: `~/idrive-lab/inbox/basic-status/` — **nicht** in Git.

| Datei (UTC-Suffix) | Lokal (Berlin) | App | `connection.phase` | `menuHu` | `mirrorHu` |
|--------------------|----------------|-----|--------------------|----------|------------|
| `103410Z` | 11:34 | 0.5.1 | AUTHENTICATED | Fahrerprofil, RHMI **OFF**, **1169** B | — |
| `104119Z` | 11:41 | 0.5.1 | AUTHENTICATED | **E22** **READY** H **21**, **92085** B | — |
| `104800Z` | 11:48 | 0.5.1 | AUTHENTICATED | Fahrerprofil **FAILED**, `setResource` **HU_EXCEPTION** | — |
| `104835Z` | 11:48 | 0.5.1 | AUTHENTICATED | Fahrerprofil **OFF**, **1169** B | — |
| `114614Z` | 12:46 | 0.5.5 | AUTHENTICATED | Fahrerprofil **OFF**, **92085** B | — |
| `114915Z` | 12:49 | 0.5.5 | AUTHENTICATED | Fahrerprofil **OFF**, **92085** B | **READY** H **23** |
| `115020Z` | 12:50 | 0.5.5 | AUTHENTICATED | Fahrerprofil **OFF** | **READY** H **23** |
| `115825Z` | 12:58 | 0.5.5 | AUTHENTICATED | Fahrerprofil **READY** H **22** | — |

**Interpretation:** Die acht Snapshots decken den **SAS/Bundle-Wechsel** (1169 → 92085), den **Reconnect-Effekt** (E22 READY), den **Mirror-READY**-Abschnitt und den abschließenden **Menü-READY**-Zustand ab. Sie ersetzen keinen vollständigen Wire-Trace, sind aber für die **Tageschronologie** normativ (App-internes `idrive-basic-connection-status`).

---

## 5. Menü-Exporte (`basic-menu`)

| Lauf | App | Profil | `rhmiPhase` | DESCRIPTION | Anmerkung |
|------|-----|--------|-------------|-------------|-----------|
| **59**, **60**, **64**, **65** | 0.5.1 | `id5-fahrerprofil-basic-rhmi` | **FAILED** | 1169 | 6 Steps, kein `setData`; `HU_EXCEPTION` |
| **61** | 0.5.1 | `id5-pidrive-basic-rhmi` | **FAILED** | 92085 | `setResource failed` |
| **62** | 0.5.1 | `id5-spotify-basic-rhmi` | **READY** | 92085 | nach Reconnect |
| **63** | 0.5.1 | `id5-pidrive-basic-rhmi` | **READY** | 92085 | großer Export |
| **68** | 0.5.5 | `id5-fahrerprofil-basic-rhmi` | **READY** | 92085 | `BASIC_LAB`, H **22**, **31×** `rhmi_setData` |
| **70** | 0.5.5 | `id5-pidrive-basic-rhmi` | **READY** | 92085 | Paralleltest |
| **71** | 0.5.5 | `id5-fahrerprofil-basic-rhmi` | **READY** | 92085 | **80×** `rhmi_setData`; Wire-Log u. a. **445** dominant (RPM/Gang-Updates) |

**Dateinamen (Research-Host):**

- `run-1798713228008-59-…` … `run-1798714070773-65-…` (Vormittag)
- `run-1798717683041-68-…` (**0.5.5** Kurzlauf)
- `run-1798717863020-70-…` (PiDrive)
- `run-1798717931264-71-…` (Fahrerprofil, ~201 KiB)
- `run-1798718293467-71-…` (zweiter Export **#71**, ~1,7 MiB)

**Registrierungskette (READY, exemplarisch #71):** `am_*` OK → `rhmi_create` → `checkResource` **CACHED** (DESCRIPTION/TEXTDB/IMAGEDB) → `setResource` / Init → `rhmiPhase` **READY** → Preload/`triggerEvent` **6→24** → `rhmi_setData` Live-Zeilen.

---

## 6. HU-Fotos · Fahrerprofil (12:51 / 12:52)

**Klassifikation:** **HUMAN-OBSERVED.** Kein CDS-Rohcapture, keine App-Version auf dem Display. HU-Uhr **12:51** / **12:52** (Statuszeile **ANTENNE**). ID5-Sidebar (Toolbar links) + roter Zurück-Chevron — konsistent mit **audioHmiState 24**-Shell, nicht mit RHMI_MINIMAL State **1**.

| HU | Datei | Transkribierter Text (nur Sichtbares) |
|----|--------|----------------------------------------|
| 12:51 | [Drehzahl/Tank](../basic/screenshots/f20-field-20261231-hu-1251-fahrerprofil-drehzahl-tank.jpg) | `Drehzahl: 834 rpm · Gang: 0`; `Tank: 50 l · Reichweite: 782 km` |
| 12:52 | [Geschwindigkeit](../basic/screenshots/f20-field-20261231-hu-1252-fahrerprofil-geschwindigkeit.jpg) | `Geschwindigkeit: 0 km/h` |

![12:51 Drehzahl und Tank](../basic/screenshots/f20-field-20261231-hu-1251-fahrerprofil-drehzahl-tank.jpg)

![12:52 Geschwindigkeit](../basic/screenshots/f20-field-20261231-hu-1252-fahrerprofil-geschwindigkeit.jpg)

### 6.0 Anzeigemodi (Drehschalter vs. Timeout) — F20-OPERATOR

Die HU-Fotos **12:51** und **12:52** sind **verschiedene Modi** derselben Spotify-ID5-Shell (State **24**), kein fixes Zwei-Zeilen-Limit:

- **Ruhe / nach einigen Sekunden:** wie Spotifys **Songtitelzeile** — bei Fahrerprofil sichtbar **`Geschwindigkeit: …`** (Foto 12:52); unten **Fortschrittsbalken** angedeutet (OEM-Chrome ohne echte Wiedergabe).
- **Drehschalter gedreht:** wie Spotifys **Playlist-Kontext** (zurück / aktuell / nächster) — bei Fahrerprofil Wechsel zu **`Drehzahl …`** und **`Tank …`** (Foto 12:51). **Echter Spotify:** Zeilen wählbar. **Basic (31.12., Operator):** auch **PiDrive** und **E22** derzeit **keine** nutzbaren wählbaren Inhalte; Fahrerprofil zusätzlich ohne Shell-Publisher (`shellBindings=false`), nur Live-**447/445/446** (Wire **#70** PiDrive hat dennoch **458**-TX ohne HU-Wahl).

### 6.1 Zuordnung zu RHMI-Modellen (Code **0.5.4+**, Path A)

Formatter `fahrerprofilId5Rows` (Modul `app-basic`, `FahrerprofilRhmi.kt`):

| Modell | ID5-Rolle | HU-Zeile (Foto) |
|--------|-----------|-----------------|
| **447** | TRACK (Now Playing) | **Geschwindigkeit: 0 km/h** (12:52) |
| **445** | ARTIST | **Drehzahl: 834 rpm · Gang: 0** (12:51) |
| **446** | ALBUM | **Tank: 50 l · Reichweite: 782 km** (+ optional **Verbrauch Ø**, s. unten) |

**Gang: 0:** Anzeige des **Roh-Gangcodes** (Park/Neutral-Klasse am Stand); entspricht CDS `gear_code` **0** im Status **`115825Z`** (**11:51:10Z**). Kein Beleg für einen Formatter-Fehler allein aus dem Foto.

### 6.2 Fehlendes Segment „Verbrauch Ø“

Der aktuelle Formatter ergänzt Modell **446** um  
`… · Verbrauch Ø: <Wert>`.  
Auf dem **12:51**-Foto endet die zweite Zeile nach **782 km** ohne sichtbares Ø-Segment.

| Hypothese | Bewertung |
|-----------|-----------|
| HU schneidet lange **ALBUM**-Zeile ab | **PLAUSIBLE** (einzeilige Shell-Layouts) |
| CDS `driving.averageConsumption` fehlte / „—“ weggelassen | **UNKNOWN** (kein Roh-CDS in diesem Foto) |
| Älterer APK-Stand ohne Ø in **446** | **UNLIKELY** ab **12:46**/**0.5.5**-Kontext, aber nicht ausgeschlossen ohne versionierten Screenshot |

Konservative Festhaltung wie in [FAHRERPROFIL.md §10](../basic/FAHRERPROFIL.md#10-hu-fotos-31122026).

### 6.3 Korrelation Wire ↔ Foto

- Status **`115825Z`**: unmittelbar nach Menü-READY `snapshot_sent` mit **447,445,446** (**11:51:17Z** ≈ HU **12:51**).
- Lauf **#71**: hohe Update-Rate auf **445** (Drehzahl/Gang) passt zu **834 rpm** bei laufendem Motor am Stand.
- **0 km/h** (12:52) passt zu Stillstand und Modell **447** im **Ruhemodus** (analog Songtitelzeile).
- Foto **12:51** eher **Drehschalter-Modus** (sichtbare **445/446**); Zeitabstand **12:51→12:52** passt zu Rückkehr in den Ruhemodus.

---

## 7. Mirror-Lab · Vollbild (**0.5.5**)

| Aspekt | Befund |
|--------|--------|
| Registrierung | **`mirrorHu` READY**, Handle **23**, gleiches ID5-**DESCRIPTION**-Digest wie Menü (**92085** B, SHA wie E22/PiDrive-Klasse) |
| SAS | Spotify-App-Zertifikat (`sas-app-spotify.p7b`-Klasse); **0.5.5** erzwingt **Reconnect** vor Mirror-Register |
| Wire nach READY | `rhmi_triggerEvent` (State **24**); in Diagnose **12:49–12:50** **keine** dokumentierten `rhmi_setData` **IMAGEDATA** auf Cover **456** |
| Operator | Shell-Chrome sichtbar, **kein** Vollbild-JPEG ohne manuelles **Senden** im Mirror-Tab — **nicht** AAIdrive-Screen-Mirror-Parität |

**Epistemik:** **READY** und SAS-Fix **WIRE-MEASURED**; **Nutzerwert Vollbild** am HU **offen** bis Cover-Pipeline (**456**) beim Register oder bei `RhmiReady` automatisch läuft (Desk-Kandidat **0.5.6**, s. §2).

---

## 8. Regression gegenüber früheren Annahmen

| Dokument / Stand | Vor Feld | Nach Feld 31.12. |
|------------------|----------|------------------|
| [fahrerprofil-implementation-20261231.md](fahrerprofil-implementation-20261231.md) („Kein neuer Fahrzeuglauf“) | HU RHMI **offen** | **Menü-Text am HU MEASURED** (Fotos + #71) |
| [driver-profile-end-to-end-review-20261231.md](driver-profile-end-to-end-review-20261231.md) | Menü nur Modelle **41–45** / HU **UNKNOWN** | **ID5 447/445/446** am F20 **HUMAN-OBSERVED** mit **0.5.5** |
| Path A State **24** (28.12.) | Audio-Shell-Mechanik | **Reuse** für Fahrerprofil-Strings **bestätigt** |

Telefon-**Compose**-Fahrerprofil (Drawer) war durchgehend unabhängig; dieser Bericht fokussiert **Menü + Mirror + Diagnose**.

---

## 9. Offene Punkte / nächste Experimente

1. **P0:** Gezielter Standtest mit TECHNIK-Export — Update-Intervalle der **DRIVER_EXTENDED**-Keys.
2. **P0:** HU-Foto oder Screenshot mit **voller** ALBUM-Zeile (**446**) inkl. **Verbrauch Ø** (oder explizit „—“), um Truncation zu trennen.
3. **P1:** Mirror **456** — Feldtest mit Build, der Cover bei READY automatisch sendet (nach Commit/Release).
4. **P1:** `driving.mode`-Label — weiter **nicht** HU-verifiziert ([FAHRERPROFIL.md](../basic/FAHRERPROFIL.md) §8).
5. **Prozess:** Duplikat-Export **#71** — für Auswertung bevorzugt `run-1798718293467-71-…` (vollständiger Zeitstrahl), Kurzexport für READY-Kette.

---

## 10. CI / Review

- **[PR #35](https://github.com/MPunktBPunkt/iDriveLab/pull/35):** nur Docs + Screenshots; **MERGED**; Workflow **`test`** **SUCCESS** (Stand Merge).
- Reviewer gemäß Repo-Vorgabe nicht automatisch angefragt (ein Collaborator **`MPunktBPunkt`**; Martin nicht als Collaborator hinterlegt).

---

## 11. Evidenz-Index

| Klasse | Artefakt |
|--------|----------|
| **HUMAN-OBSERVED** | HU-JPG in `docs/basic/screenshots/f20-field-20261231-hu-125*.jpg` |
| **WIRE-MEASURED** | `~/idrive-lab/inbox/basic-menu/run-179871{59..71}*.json` |
| **WIRE-MEASURED** (aggregiert) | `~/idrive-lab/inbox/basic-status/status-20261231-*.json` (8 Dateien) |
| **CODE-FACT** | `FahrerprofilRhmi.kt` · `9202fdf` / `7d0066b` |

**Nicht erfasst:** paralleler zweiter TCP-Client auf **18765** während Operator-Fahrt (kein Live-Desk-RPC-Mitschnitt in Git); AAIdrive-Vergleichmirror.

---

*Bericht erstellt 31.12.2026 (Desk-Auswertung Inbox + Repo-Docs PR #35).*