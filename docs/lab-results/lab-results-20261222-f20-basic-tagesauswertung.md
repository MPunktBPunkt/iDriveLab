# F20 Tagesauswertung — iDrive Basic 0.2.6.4, 7T/iDriveSim, AAIdrive labdbg (22.12.2026)

**Gerät F20-Session:** OnePlus **CPH2581** (SDK 36), Tunnel myBMW **`127.0.0.1:4007`**, OEM `de.bmw.connected.mobile20.row`, SAS Kit-Merge **`b512116d5a65f0fc`** (wire **6774 B**).  
**Regel:** nur ein Fahrzeugclient; iDrive Basic und AAIdrive nicht gleichzeitig als aktiver Etch-Client auf dem Tunnel.

**Inbox (Research-Host):** `~/idrive-lab/inbox/`

| Pfad | Inhalt |
|------|--------|
| `basic-menu/run-179795*.json` | **11** Tab-**Senden**-Exports (`idrive.basic.field-runs.v1`), Läufe **#1–#11** |
| `basic-status/status-20261222-*.json` | **8** Diagnose-Snapshots (morgens **0.2.4**, nachmittags **0.2.6.4**) |
| `basic-verify/` | 7T-Abnahme **0.2.5** gegen iDriveSim (E10–E12), siehe verlinkte Berichte |
| `aaidrive-lab-20261222-150420/` | AAIdrive **labdbg** Lab-Diagnose #1 (~16:04 lokal) |
| `aaidrive-lab-20261222-150748/` | AAIdrive **labdbg** Lab-Diagnose #2 mit **Screen-Mirroring**-Versuch (~16:07) |

Es gibt **keine** iDriveLab-`session-*`-Bäume vom 22.12. auf dem Host — Wire-Vergleich für Basic läuft über **FieldJournal**/**Senden**, nicht über Console-Capture.

---

## Kurzfassung

| Spur | Ergebnis |
|------|----------|
| **Basic 0.2.6.4** F20, **8 Feldprofile** (über Menü-Tab, `launch=NORMAL`) | **AM** durchgängig **REGISTERED**; **RHMI** eigene DESCRIPTION weiter **`checkResource` MISS → `setResource failed.`**; **kein** `rhmi_initialize` |
| **Basic** `am-only` / **custom-icon** | Eintrag + Tipp → **`am_onAppEvent`**; **Spinner**, **kein** RHMI-Folgebild |
| **Basic** `am-alternative-category` (`VehicleInformation`) | **Kein** sichtbarer HU-Eintrag (2× Wiederholung, Operator: „kein Eintrag“) |
| **7T + iDriveSim 0.2.5** | Abnahme E10–E12 **SIM** — unverändert gültig ([Accept-025](lab-results-20261222-basic-7t-idrivesim-accept-025.md)) |
| **AAIdrive labdbg** | SAS + **176** Caps **F20**; **Musik-RHMI** mit **whitelisted** Resources (**92 085 B** DESCRIPTION, SHA **`8e1d0b21…`**); **kein** `am_registerApp` für Musik/Spotify; **kein** `av_*` im Journal; HU-Tipp **Aktion 336** → leerer **Apps**-Kontext (`GFXIDENTIFIER_INVALID`) |
| **AAIdrive Screen Mirroring** (#2) | **Kein** `screen-mirror-journal.jsonl`; längere Session mit periodischen **`rhmi_bg` → `rhmi_setData` Modell 515** (Karten-/Hintergrund-Pfad wie 14.12.), **nicht** JPEG-Frame-Log |

---

## 1. iDrive Basic — elf Feldläufe (#1–#11)

Alle Exporte: App **`0.2.6.4`** (`versionCode` **52**), `launch: NORMAL` (myBMW-Produktpfad, **kein** expliziter `MenuLaunch.F20`-Marker). Das Skript `scripts/compare-basic-field-runs.py` filtert `NORMAL` — für diese Session gilt die **manuelle** Auswertung unten.

### Übersicht

| # | Profil | Kategorie | RHMI | Wire-Kette (Kern) | Operator (`observations`) |
|---|--------|-----------|------|-------------------|---------------------------|
| 1 | `basic-vehicle` | Multimedia | FAILED | AM OK → `rhmi_checkResource` **MISS** → `setResource` **HU_EXCEPTION** | ENTRY, Spinner, kein VIEW |
| 2 | `basic-minimal` | Multimedia | FAILED | wie #1, DESC **`7a68e6b5…`** | wie #1 |
| 3 | `am-only` | Multimedia | OFF | nur AM-Kette | ENTRY, Spinner, kein ICON |
| 4 | `am-custom-icon` | Multimedia | OFF | nur AM | ENTRY, **ICON**, Spinner |
| 5 | `am-alternative-category` | **VehicleInformation** | OFF | AM OK | **kein** ENTRY (`comment`: wiederholen) |
| 6 | `am-alternative-category` | VehicleInformation | OFF | AM OK | **kein** ENTRY |
| 7 | `basic-minimal` | Multimedia | FAILED | Wiederholung #2 | wie #2 |
| 8 | `basic-static` | Multimedia | FAILED | DESC **`2bed937f…`** | wie #1 |
| 9 | `basic-focus-only` | Multimedia | FAILED | DESC **`7a68e6b5…`** | wie #1 |
| 10 | `basic-vehicle` | Multimedia | FAILED | Wiederholung #1 | wie #1 |
| 11 | `am-custom-icon` | Multimedia | OFF | AM + Tipp | wie #4 |

### Gemeinsame RHMI-Messung (Profile mit DESCRIPTION)

Pfad ist gegenüber **0.2.4** unverändert ([22.12. checkResource](lab-results-20261222-f20-basic-0.2.4-checkresource.md)):

```text
am_create → am_registerApp (lab.idrive.basic)
  → rhmi_create (Handle z. B. 21)
  → rhmi_checkResource(DESCRIPTION) → MISS (BOOL false)
  → rhmi_setResource(DESCRIPTION) → setResource failed.
  → (kein rhmi_initialize)
```

Nach HU-Tipp bei AM-Profilen: **`am_onAppEvent`** in der Timeline (`typeHash` **`0x40157b49`**, `bodyLength` **96**) — **kein** `rhmi_triggerEvent` (RHMI aus).

### Diagnose-Snapshot nachmittags

`basic-status/status-20261222-150235Z.json`: **`AUTHENTICATED`**, zuletzt Profil **`am-custom-icon`**, `menuHu.pressCount: 1`, `rhmiPhase: OFF`, `vehicleRelease: ungeklärt`.

Morgen-Snapshots **`072155Z`–`073715Z`**: noch App **`0.2.4`** — gehören zur **checkResource**-Session, nicht zur **0.2.6.4**-Profil-Matrix.

---

## 2. 7T / iDriveSim (Vormittag, bereits dokumentiert)

| Bericht | Inhalt |
|---------|--------|
| [Accept 0.2.5 E10–E12](lab-results-20261222-basic-7t-idrivesim-accept-025.md) | Menütipp → `rhmi_triggerEvent` / `rhmi_setData` **am Sim** |
| [RHMI ready 22.12.](lab-results-20261222-basic-7t-idrivesim-rhmi-menu.md) | `basic-minimal` → `rhmi/ready` |
| [Tunnel 22.12.](lab-results-20261222-basic-7t-idrivesim-tunnel.md) | Lab-Profil / Reload-Thema |

**Abgrenzung:** Sim-Grün **≠** F20-Freigabe; die Nachmittags-F20-Läufe bestätigen die **AM**-Seite, blockieren aber **eigene RHMI** weiter.

---

## 3. AAIdrive labdbg — zwei Uploads am 22.12.

| | `aaidrive-lab-20261222-150420` | `aaidrive-lab-20261222-150748` |
|--|-------------------------------|-------------------------------|
| **Host-Upload** | ~16:04 | ~16:07 |
| **Journal** | **2418** Zeilen (kumulativ ab 14.12.) | **2616** Zeilen (+198) |
| **Dec-22-Fenster** | `15:02:48` – `15:04:17` UTC (~1,5 min nach Musik-Start) | `15:02:48` – `15:07:47` UTC (~5 min) |
| **SAS** | `sas_certificate` **6774 B**, `sas_login` **512 B** | gleich |
| **Caps** | **176**, `vehicle.type=F20`, **800×480** | gleich |

Package: `me.hufman.androidautoidrive.labdbg`, `untagged-3-f929252-dirty-labdbg`.

### 3.1 Musik / RHMI (22.12., 15:02:54Z)

Phone → HU (Auszug):

```text
rhmi_create (me.hufman.androidautoidrive.music)
rhmi_setResourceCached DESCRIPTION 92085 B  sha256 8e1d0b21f6d7d554
rhmi_setResourceCached TEXTDB       393 B    sha256 075b21ee7693ccf2
rhmi_setResourceCached IMAGEDB      162483 B sha256 bb927bab7d37519c
rhmi_initialize (handle 25)
am_addAppEventHandler(ident = me.hufman.androidautoidrive.music)
```

**AM `am_registerApp` am 22.12. nur für Assistenten** (Google, Amazon Alexa) — **keine** Registrierung eines Musikpakets (`com.spotify.*`, `androidautoidrive.music.*` o. Ä.).

Im **gesamten** Journal: **kein** RPC `av_*`, **kein** String „Spotify“ in Artefakten.

### 3.2 Operator-Symptom: „nur Spotify-Icon, kein Menü“

HU-Tipp (**`rhmi_onActionEvent`**, Aktion **`336`**, 15:02:57Z) korreliert mit CDS **`hmi.graphicalContext`**:

- `menuTitle`: **„Apps“**
- `visibleContext`: **50034**
- `widgetType`: **`GFXIDENTIFIER_INVALID`**
- `enabled`: **„0“**

Gleichzeitig sendet die App **`rhmi_setData`** (u. a. Modell **338**, **515** über `rhmi_bg`). Die HU zeigt damit einen **leeren/ungültigen App-Shell** — passend zu „Icon ohne nutzbares Menü“, **ohne** dass im Wire eine dynamische Medienlisten-Anmeldung sichtbar wäre.

**Interpretation (Messung + Operator, keine F20-Freigabe für Basic):**

1. Das **Spotify-Icon** stammt sehr wahrscheinlich aus dem **statischen** AAIdrive-**IMAGEDB/DESCRIPTION**-Paket (freigegebene Referenzgröße), nicht aus einer zur Laufzeit per AM nachgemeldeten Spotify-Instanz.
2. Die **labdbg**-Spur dokumentiert **keine** Telefon-seitige **Musikdienst-Abfrage/Freigabe** (weder AM-Register für Player noch AV-RPC).
3. Produktions-AAIdrive kann zusätzliche Pfade haben, die dieses Journal **nicht** mitschreibt — hier gilt nur das **hochgeladene** labdbg-Protokoll.

### 3.3 Screen Mirroring (Upload #2)

Operator: zweiter Lauf **mit Screen Mirroring**.

**Artefakte:**

- Manifest nennt `screen-mirror-journal.jsonl`, Datei **fehlt** im Upload (wie [14.12. F20-AAIdrive](lab-results-20261214-f20-vehicle-aaidrive-idrivelab.md): **nomap**-Lab-Build).
- **Diff** Dec-22-Anteil **150748 vs 150420:** **+144** Journalzeilen, davon v. a. weitere **`cds_onPropertyChangedEvent`** und **+15** `rhmi_setData` auf Modell **515** (`rhmi_bg`, ~alle 10–15 s bis **15:07:47Z**).

Das ist derselbe **RHMI-Datenstrom**-Pfad wie bei früheren Karten-Interaktionen (Modell **515** = `RHMIDataTable`), **kein** nachweisbarer JPEG-/VirtualDisplay-Spiegel in den Lab-Artefakten.

```mermaid
sequenceDiagram
    participant HU as F20 HU
    participant myBMW as myBMW :4007
    participant AA as AAIdrive labdbg

    Note over AA,HU: 22.12. 15:02:48Z — gemeinsamer Start beider Uploads
    AA->>myBMW: SAS + rhmi_getCapabilities (176)
    AA->>HU: Musik-RHMI setResourceCached (92k DESC) + initialize
    AA->>HU: AM nur Assistenten registerApp
    HU->>AA: rhmi_onActionEvent (336)
    Note over HU: graphicalContext Apps / INVALID
    AA->>HU: rhmi_setData (music + rhmi_bg 515)

    Note over AA: Upload #1 endet ~15:04:17Z
    Note over AA: Upload #2 — weiter 515-Ticks bis ~15:07:47Z (Mirroring-Session)
```

---

## 4. Schlussfolgerungen

### iDrive Basic (Produkt/Lab)

1. **0.2.6.4** bestätigt die **8 Profil-Matrix am F20** auf der **AM**-Schicht; **RHMI-Eigenbau** bleibt ohne autorisiertes Paket identisch zu **0.2.4**.
2. **Kategorie `VehicleInformation`** für `am-alternative-category` ist am F20 **nicht** als Multimedia-Eintrag sichtbar — Kategorie-Wahl ist ein eigenes Experiment (nicht „Multimedia“-Listing).
3. **FieldJournal/Senden** ist für diese Session die **maßgebliche** Wire-Quelle; `compare-basic-field-runs.py` braucht für reine `NORMAL`-Läufe eine Erweiterung oder manuelle Auswertung.

### AAIdrive (Referenz, nicht Basic-Freigabe)

1. **Autorisierte Musik-RHMI** lädt am F20 weiter (**92 085 B** DESCRIPTION) — Referenz für [DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION.md](../DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION.md).
2. **labdbg** erklärt das Spotify-Icon-/Leermenü-Symptom über **fehlende dynamische AM-Musik-Register** + **INVALID** HU-Kontext nach Aktion **336**, nicht über Basic-RHMI.
3. **Screen Mirroring** in #2 = längere **515**-Updates; **kein** Frame-Journal → nächster Schritt wäre Lab-APK mit echtem Mirror-Logger oder Voll-APK, falls gewünscht.

---

## 5. Verweise

- Vortag Menü-Roadmap: [21.12. Tagesauswertung](lab-results-20261221-f20-basic-menu-tagesauswertung.md)  
- Evidenztabelle: [RHMI-EVIDENCE.md](../basic/RHMI-EVIDENCE.md)  
- AAIdrive-Historie: [14.12. F20](lab-results-20261214-f20-vehicle-aaidrive-idrivelab.md)

**Analyseroutinen (Host):** `scripts/compare-basic-field-runs.py` auf `basic-menu/run-*.json`; AAIdrive: `remoting-journal.jsonl` Filter `ts` Prefix `2026-12-22`.

**Nacharbeit Abend 22.12.:** [labdbg Musik-Diagnose & Dist](lab-results-20261222-aaidrive-labdbg-music-diagnostics.md) (Code-Fix `probeApps`, `music_discovery`, Dist/APK, 7T-Smoke).