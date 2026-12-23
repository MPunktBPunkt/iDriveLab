# F20 Tiefenanalyse 23.12.2026 — Felddaten + Basic 0.2.6.7 im Auto

**Stand Repo:** `main` nach **0.2.6.7** (Multimedia-Shell) und Doku #23.  
**Daten in dieser Auswertung:** versioniertes Paket [`docs/examples/f20-field-20261222-23/`](../examples/f20-field-20261222-23/README.md) (Basic-Läufe #1–#14, AAIdrive-Summaries + Timelines bis Upload `113523`).  
**Nicht auf dieser Maschine:** Live-Inbox `~/idrive-lab/inbox/` inkl. Nachmittags-Uploads `162615`–`164530`. Deren Kennzahlen stammen aus der [Sessions-Auswertung](lab-results-20261223-f20-aaidrive-sessions-auswertung.md).  
**Kein** Basic-Senden-Export mit `version: 0.2.6.7` liegt im Repo.

Verwandt: [Paket-Auswertung](lab-results-20261223-f20-inbox-datapackage-auswertung.md), [kombinierte Tagesauswertung](lab-results-20261223-f20-combined-tagesauswertung.md), [AAIdrive Musik](lab-results-20261223-f20-aaidrive-music-deep-analysis.md), [Multimedia-Shell](../basic/DEVELOPER-MENU-RHMI.md#multimedia-shell-0267).

---

## Kurzfassung

| Frage | Befund |
|-------|--------|
| Warum sieht 0.2.6.7 im Auto gleich aus? | Die Shell startet erst nach RHMI-`READY`. Alle bisherigen Basic-RHMI-Läufe am F20 enden bei `checkResource` **MISS** → `setResource failed.` vor `initialize`. AM-Profile sind unverändert. |
| Reicht APK holen + normal starten? | **Nein.** Normalstart (`launch=NORMAL`) sperrt `multimedia-reference` (keine Ressourcen). Sichtbar bleiben Fahrt/Fahrzeug und AM-Eintrag wie zuvor. |
| Was wäre ein Unterschied, falls die HU `READY` gäbe? | Demo-Titel/Cover und Ack auf 272/334/… — **keine** Spotify-Wiedergabe. |
| Zusätzliche Code-Lücke 0.2.6.7 | Telefon-ZIP für `multimedia-reference` setzt **keine** `shellBindings`. Selbst nach `READY` würde `CarService` die Shell nicht erzeugen. Simulator-Cache-Pfad setzt Bindings. |
| AAIdrive 23.12. | Musik-RHMI `initialize` ja (Handle 23/24); Aktionen 336/272/334/315/298 bestätigt; **`rhmi_setData` am 23.12. im Journal: 0** (Logging, nicht Beweis fehlender Cover). |

---

## 1. iDrive Basic — 14 Senden-Läufe (Paket)

Alle 14: AM **REGISTERED**, `droppedEvents=0`. Kein Lauf mit `multimedia-reference`. Kein `initialize`/`ready`.

### 1.1 RHMI-Kette (eigene DESCRIPTION)

Sechs Layout-Läufe (#1, #2, #7–#10), alle **0.2.6.4**, `launch=NORMAL`:

| Schritt | Ergebnis | Laufzeit RX |
|---------|----------|-------------|
| `rhmi_create` | OK | — |
| `rhmi_checkResource` DESCRIPTION | `result=false` (MISS) | **24–72 ms** |
| `rhmi_setResource` DESCRIPTION | `setResource failed.` | **70–122 ms** |

TEXTDB/IMAGEDB wurden in diesen Läufen nicht angefragt — Abbruch nach der ersten Ressource. Operator: Eintrag sichtbar, Ladekreis, **keine** geöffnete Ansicht.

`multimedia-reference` erscheint nur in Status-Snapshots 22.12. (`selectedProfileId`), ohne Senden-Export und ohne `descriptionBytes`.

### 1.2 AM-Kontrollen

| Profil | Läufe | HU |
|--------|-------|-----|
| `am-only` | #3, #12 | Eintrag, kein Icon, Spinner |
| `am-custom-icon` | #4, #11, #13 | Eintrag **und** Icon |
| `am-alternative-category` | #5, #6, #14 | **kein** Eintrag |

#12–#14: **0.2.6.5**, `launch=F20`, `launchSource=PHONE`. Nur AM. `endReason` fehlt (Fix **0.2.6.6** `EXPORT_SNAPSHOT`). `interaction.focusSent/ackSent=false` — erwartbar ohne RHMI-Bedienung.

### 1.3 Was 0.2.6.7 am F20 ändern könnte

Nur wenn **alle** Bedingungen gelten:

1. Debug-APK **0.2.6.7**, Tab Menü → **F20-Feldtest starten**, Banner + `AUTHENTICATED`.
2. Profil `multimedia-reference`, ZIP mit `DESCRIPTION`/`TEXTDB`/`IMAGEDB` laut Inventar, Nutzung bestätigt.
3. HU akzeptiert die drei Ressourcen unter `lab.idrive.basic.rhmi` → `initialize` → `READY`.
4. Shell-Objekt existiert (`shellBindings != null`) und Modell-IDs sind auflösbar.

Punkt 3 ist **unbewiesen** (kein erfolgreicher Basic-`setResource` der ID5-Bytes). Punkt 4 scheitert heute am Telefon-Import: `FieldPackageValidation.reference()` setzt `shellBindings` nicht. `multimediaReferenceProfile()` lädt Bindings nur aus dem Debug-Cache `rhmi-reference/` (Skriptstart), und bei `MenuLaunch.NORMAL` bleibt das Profil ein Platzhalter ohne Dateien.

`multimedia-shell-bindings.json` hat leeres `models: {}` und nur Namensmuster. Die ID5-XML liegt nicht im Repo; ohne Treffer der `name`-Attribute bleiben Titel/Artist/Cover-`modelId` **null** — dann gäbe es Acks, aber kein sichtbares Demo-Cover.

---

## 2. AAIdrive — Paket-Timelines (nachgerechnet)

### 2.1 22.12. (Logging von `setData` vorhanden)

Zwei Uploads, Timeline je 70× `rhmi_setData`. Häufigste `modelId`: **515** (9×, DataTable), dann **475–477**, **485–486**, **168**, **176**. Werte in der Timeline: `resourceId:…` und Tabellen, **keine** JPEG-Länge. Aktion **336** je 1×, Handle **25**. `rhmi_initialize` Handle 25.

### 2.2 23.12. Vormittag/Mittag (Paket)

| Upload | `eventsOnDay` | `rhmi_setData` | `spotify_connect_failed` | Timeline-Aktionen (Auszug) |
|--------|---------------|----------------|--------------------------|----------------------------|
| `074407` | 763 | 0 | 63 | Handle **24**: 272×11, 334×8, 336×1, 315×2, 298×1 |
| `074758` | 701 | 0 | 0 | Handle **24**: 334×25, 315×4, 272×3 |
| `074906` | 107 | 0 | 0 | 336, 272 |
| `075019` | 772 | 0 | 0 | Timeline leer (nur CDS) |
| `113523` | 2839 | 0 | 5 | Handle **23**: 35 Aktionen; gemischt 22/24/26 (Kalender/Notifications) |

`074407`/`113523`: `rhmi_checkResource` je **13**, `rhmi_setResourceCached` **3**, `rhmi_initialize`, `av_connectionGranted` **1**. AM: Google, Alexa; in `074407` zusätzlich Audible/VLC.

Such-Aktion **298** kommt vor (Vormittag und `113523` fünfmal) — HU-Suche kann Events liefern; Spotify-Web-API bleibt OAuth-blockiert.

### 2.3 Nachmittag (nur Sessions-Bericht, Journale nicht im Repo)

Neun Uploads am Tag. Ab **16:24:40Z** Feld-APK **`18a19de`** (`sas-wire/manifest.json`). Root-`manifest.json` weiter **14.12. / f929252** — irreführend. **13×** `checkResource` 16:24:56–16:25:10Z, Musik DESCRIPTION **92085 B**. `rhmi_setData` weiter **0** am Kalendertag. `ba8be35` (strukturiertes setData-Log) laut Bericht abends im Dist, nicht der Nachmittagsstand.

---

## 3. Abgleich Basic vs. AAIdrive (gleiche ID5-Bytes)

| | AAIdrive `me.hufman.androidautoidrive.music` | Basic `lab.idrive.basic.rhmi` |
|--|--|--|
| DESCRIPTION 92085 / TEXTDB 393 / IMAGEDB 162483 | Cache/Whitelist, `initialize` | Basic: bisher **kein** Feldlauf mit diesen drei Dateien |
| Eigene Basic-XML | — | 6× MISS + `setResource failed.` |
| Aktion 336 | ack success | Basic hat 336 nie von der HU gesehen |
| Cover/`setData` | 22.12. im Journal; 23.12. Lücke | Shell sendet erst nach `READY` |

Die Shell in 0.2.6.7 kopiert **nicht** die AAIdrive-Identität. Gleiche Bytes unter Basic-`appId` sind weiter ein Whitelist-Experiment.

---

## 4. Auto-Test 0.2.6.7 (OnePlus, ohne Rechner)

Nur **geparkt**. AAIdrive und Lab-Auto-Menü aus. myBMW an.

1. In Basic unter Einstellungen **0.2.6.7** prüfen (nicht nur „App geholt“).
2. **Menü → F20-Feldtest starten.** Warten auf F20-Banner und `AUTHENTICATED`. Normalstart reicht nicht.
3. Kontrolle **`am-custom-icon`**: anmelden, Stillstand bestätigen, unter Media/Radio Eintrag + cyanfarbenes Icon + Tipp. Das sieht aus wie 0.2.6.5/6 — **erwartet**.
4. **Nächster Versuch – neu verbinden**, erneut authentifizieren.
5. Optional **`multimedia-reference`**: ZIP mit genau drei Einträgen `DESCRIPTION`, `TEXTDB`, `IMAGEDB` (Größen/SHA laut `multimedia-reference.json`) importieren, Nutzung bestätigen, anmelden.
6. Protokoll lesen: `checkResource` / `setResource` / ggf. `ready`. Bei `setResource failed.` **aufhören** — kein zweiter gleicher Versuch, keine Fahrt.
7. Nur bei **`READY`**: Eintrag öffnen. Dann wären Demo-Metadaten denkbar; in **0.2.6.7 Telefon-ZIP** fehlen die Bindings (siehe §1.3), sichtbarer Unterschied also weiter unwahrscheinlich.
8. Assistent ausfüllen, **Senden**, **Feldtest beenden**. Export nach `inbox/basic-menu/` schicken.

**Was sich ohne `READY` nicht ändern darf:** Fahrt-Tab, AM-Icon-Kontrolle, Ladekreis nach Tipp, Ablehnung eigener Layouts.

**Abnahme 0.2.6.5/7 bleibt:** `basic-vehicle` + ZIP + Aktion **101** — in den 14 Läufen nie ausgeführt.

---

## 5. Nächste technische Schritte (Repo)

1. Telefon-ZIP: `shellBindings` aus DESCRIPTION + `multimedia-shell-bindings.json` setzen (wie Cache-Pfad).
2. ID5-`name`-Attribute gegen die Muster prüfen; fehlende IDs explizit in `models` eintragen.
3. Ein F20-Lauf `multimedia-reference` mit vollständigem Drei-Dateien-ZIP, Export 0.2.6.7.
4. AAIdrive: eine Fahrt mit **`ba8be35`**, ein Upload nach Fahrtende.
5. Inbox erneut exportieren: `python3 scripts/export-f20-field-inbox-to-repo.py`.

---

## Verweise

- [F20-Feldtest](../basic/DEVELOPER-MENU-RHMI.md#f20-feldtest)
- [Multimedia-Shell](../basic/DEVELOPER-MENU-RHMI.md#multimedia-shell-0267)
- [Feldvorlage](lab-results-TEMPLATE-basic-f20-hu-menu.md)
