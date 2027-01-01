# F20 — iDrive Basic 0.6.2b · Feld-Multi-Profil (Menü + Vollbild-Mirror)

**Datum:** 2027-01-01 (lokal ~20:06–20:14 Europe/Berlin)  
**APK:** `0.6.2b` / `versionCode` **113** (`lab.idrive.basic`)  
**Dist-SHA-256:** `a2546857ca3bb40c95bcc79684c3a5d34ab9afd743632a2a910c491a4b36831f` → `~/idrive-lab/dist/iDriveBasic-debug.apk`  
**Gerät:** OnePlus CPH2581 (Android SDK 37)  
**Fahrzeug:** F20-Feld (Bluetooth-Tunnel, SAS Spotify-Profil)  
**iDriveLab-Stand (Repo):** `4ae68cc` · **iDriveSim:** `8adc7ad`

**Quellen (Research-Host-Inbox, nicht im Repo):**

| Artefakt | Pfad |
|----------|------|
| Menü-Export PiDrive **#79** | `~/idrive-lab/inbox/basic-menu/run-1798830570772-79-f108b9a4-ded4-4cf6-920a-4b5dff475d70.json` |
| Menü-Export Fahrerprofil **#80** | `~/idrive-lab/inbox/basic-menu/run-1798830657383-80-fa4ae16b-7637-4f85-80b0-26b4a2959c52.json` |
| Menü-Export E22 Spotify **#81** | `~/idrive-lab/inbox/basic-menu/run-1798830764820-81-b1ca9531-b2a9-4c99-a9f0-1efd82776fd7.json` |
| Verbindungs-Diagnosen (Auswahl) | `~/idrive-lab/inbox/basic-status/status-20270101-190644Z.json` … `…191417Z.json` |

**Vergleichsbasis 0.6.1 (gleicher Tag):** [Fahrerprofil #75](lab-results-20270101-f20-basic-0.6.1-run75-fahrerprofil-diagnose.md) · [PiDrive #74](lab-results-20270101-f20-basic-0.6.1-run74-diagnose.md)

---

## Kurzfazit

| Bereich | Urteil | Kurzbegründung |
|---------|--------|----------------|
| RHMI-Registrierung (Menü) | **PASS** | Alle drei Exporte: `rhmiPhase=READY`, `stateId=24`, `focusEventId=6`, leere `errors` |
| Privacy (Export-Text) | **PASS** | Keine Treffer auf `GEHEIM` / `spellerText` / GPS / VIN in #79–#81 |
| E22-Referenz (#81) | **PASS** | Volle Toolbar + Listen (**277/278/329**), erwartete Demo-Listen **458/473/475** |
| PiDrive (#79) | **PASS (mit bekannten ACK-Lücken)** | Wie #74: Browse-Nav **172/176/180**, **329** weiter `success=false`, **234** jetzt geACKt |
| **Fahrerprofil (#80)** | **TEIL / REGRESSION** | Neue **456**-lastige G-Kraft-Übertragung wirkt wie geplant — aber **Toolbar 198/201/204/207** löst erstmals **Browse-`setData` 168/172/176/180** aus (unter 0.6.1 #75: **nein**) |
| Vollbild-Mirror | **PASS (Diagnose)** | `id5-mirror-lab` in Status **READY** (`mirrorHu`), `mirror_cover`-Events — **kein** separater Menü-Export in dieser Session |

**Feld-Freigabe 0.6.2b für Fahrergrafik:** Nur **eingeschränkt** — Wire zeigt die gewünschte **456**-Dominanz und aktives **637**-Pedal-Takt, HU-Screenshot liegt weiterhin außerhalb des Repos ([screenshots/README](../basic/screenshots/README.md)). **Nicht** als stabile Fahrerprofil-Chrome-Freigabe, solange Toolbar-Druck auf Spotify-Shell-Modelle navigiert (**0.6.2c-Pflichtfix**).

---

## Session-Kontext (Status-Snapshots)

| Zeit (lokal) | Datei | Menü-Profil | Menü-RHMI | Mirror (Vollbild) |
|--------------|-------|-------------|-----------|-------------------|
| ~20:06 | `190644Z` | PiDrive | **OFF** | — |
| ~20:08 | `190828Z` | PiDrive | **READY** (H21) | — |
| ~20:13–20:14 | `191330Z` / `191406Z` | E22 Spotify | **OFF** | **mirror-lab READY** (H22) |
| ~20:14 | `191417Z` | E22 Spotify | **OFF** | (Mirror-Block endet) |

Operator hat damit **PiDrive-Menü**, **Fahrerprofil-Menü**, **E22-Menü** und **Vollbild-Lab (Mirror)** abgedeckt; die drei Menü-Läufe #79–#81 decken PiDrive / Fahrerprofil / E22 ab, Vollbild nur über Status + Mirror-RHMI.

---

## Menü-Exporte — Kennzahlen

| Run | Profil | Dauer | Timeline | RX Actions | ohne ACK | Dominante TX `setData` |
|-----|--------|-------|----------|------------|----------|-------------------------|
| **#79** | `id5-pidrive-basic-rhmi` | 131 s | 543 | 38 | 0 | Listen **445/517**, Pedal **636/637** |
| **#80** | `id5-fahrerprofil-basic-rhmi` | 75 s | 1534 | 10 | 0 | **447**×219, **456**×204, **637**×20, **455**×4 |
| **#81** | `id5-spotify-basic-rhmi` | 80 s | 611 | 59 | 0 | **458**×23, **447**×21, **473/475**×3 |

Alle: `launch=F20`, `referencePolicy=BASIC_LAB`, `endReason=EXPORT_SNAPSHOT`, RHMI-Handle **21** (0.6.1 #74/#75: Handle **22**).

---

## Fahrerprofil #80 im Detail (vs. #75 / 0.6.1)

### G-Kraft & Grafik-Pfad (0.6.2b-Ziel)

| Metrik | #75 (0.6.1) | #80 (0.6.2b) |
|--------|-------------|--------------|
| `setData` **456** | 128 | **204** |
| `setData` **455** | 128 | **4** |
| Anteil **456** an 455+456 | 50 % | **~98 %** |
| `setData` **451** (Elapsing / Spielzeit) | 71 | **2** |
| `setData` **637** / **636** (Kombi-Textzeilen, Pedalwerte nur eingebettet) | 6 / 9 | **20** / **2** |

Interpretation: Die in 0.6.2b eingeführte **Fahrergrafik-/Send-Policy** verschiebt G-Kraft-/Fahrgrafik-Updates stark auf Modell **456** (JPEG). **451** ist die Shell-Spielzeit, nicht das Cover. **637** ist keine Pedal-UI, sondern `MultimediaInfoPath.TEXT2` — die ~20 Änderungen korrespondieren im Stand mit Pedalwechseln (Kilometerstand konstant). Rohbytes für **456** sind im Export redigiert; Erfolg über `_result_rhmi_setData` / Latenz (s. Schritt 1).

### Toolbar-Chronologie #80 (Operator)

| Offset (s) | `actionId` | Wire-Folge (Auszug) |
|------------|------------|---------------------|
| 3,5 | **238** | Mark (Öffnen-Chrome) |
| 30,6 | **198** | Quellen → **`setData` 168** (neu vs. #75) |
| 35,8 | **201** | Druck → **`setData` 172** |
| 40,5 | **204** | Druck → **`setData` 176** |
| 48,0 | **207** | Druck → **`setData` 180** |

Unter **0.6.1 #75** waren **keine** `setData` auf **168/172/176/180**; **198** nur ACK ohne Popup. Das Verhalten von #80 entspricht damit eher **PiDrive/E22-Shell-Navigation** als [FAHRERPROFIL.md](../basic/FAHRERPROFIL.md) (`shellBindings=false`).

### Abdeckung

Nur **10** Toolbar-Aktionen in #80 (gegenüber **19** in #75) — Shuffle/Repeat-Matrix und längere CDS-Beobachtung in diesem Lauf **kürzer**; CDS-Zeilen **447** laufen dennoch durchgehend.

---

## PiDrive #79 und E22 #81

**#79:** Längerer Lauf (131 s), Nav- und Listenmuster konsistent zu #74; **234** (5×) vollständig geACKt (Verbesserung ggü. #74 mit 2× ohne ACK); **329** weiter mit `success=false` (Listen-Kontext, unverändertes HU-Verhalten).

**#81:** Referenz-Profil **READY**; Aktionen u. a. **277/278** (Listen), **473/475** nach Chrome — erwartetes E22-Verhalten. Jeweils 1× `setData` auf **168/172/176/180** im Gesamtlauf (Shell-Demo), plus dominante Demo-Listen **458**.

---

## Schritt 1 — Export-Auswertung (#79–#81, Inbox)

Auswertung mit `scripts/analyze-field-runs.py --deep` (2027-01-02). Keine Rohbytes im Repo.

### listIndex (277 / 278 / 329 / 334 / 234)

| Run | Profil | 277 | 278 | 329 | 334 | 234 |
|-----|--------|-----|-----|-----|-----|-----|
| **#79** PiDrive | basic | — | 0,1,… | 1–6,… | 1,2,0,… | 0,1,2,… |
| **#80** Fahrerprofil | basic | — | — | — | — | — |
| **#81** E22 | basic | 0–4,… | 0–5,… | 0–5,… | 0–2 | 0–5,… |

**#80:** Kein Listen-Traffic (nur Toolbar + CDS); `listIndex` für 277/278/329/334/234 **nicht belegbar**.

### Toolbar → Seitenwechsel (Event 1/11, `componentId` 11/16/12/18)

| Run | 198→11 | 201→16 | 204→12 | 207→18 |
|-----|--------|--------|--------|--------|
| **#79** | — | ja (≈251–259 ms nach Druck) | ja | ja |
| **#80** | ja (≈215–223 ms) | ja | ja | ja |
| **#81** | ja | ja | ja | ja |

Bestätigt Martins Beobachtung (#80): nach **198/201/204/207** öffnen die Shell-Seiten — nicht nur ACK.

### Weitere Fragen

| Frage | #79 | #80 | #81 |
|-------|-----|-----|-----|
| **336** (Öffnen-Ziel) | nein | nein | nein |
| **283 / 284** Rändel | — | — | — |
| **Event 146** | nein | nein | nein |
| **Event 2** (`requestFrom`/`requestCount`) | 1 Zeile | 0 | 1 Zeile |
| **329** `success=false` (App-seitig) | 7 | 0 | 10 |
| Nav-`setData` 168/172/176/180 | 172/176/180 | **168/172/176/180** | 168/172/176/180 |

### HU-Antwortzeit `rhmi_setData` (TX → `_result`, per `requestId`/`inReplyTo`)

| Run | Modell | n | Median | p95 | Max | max gleichzeitig offen |
|-----|--------|---|--------|-----|-----|------------------------|
| **#80** | **456** | 203 | **205 ms** | 284 ms | 592 ms | **12** |
| **#80** | Texte | 235 | 67 ms | 278 ms | 670 ms | (gemischt) |
| **#81** | Texte | 24 | 72 ms | 124 ms | 163 ms | 13 |

### Listen-Tabellen (515 / 530 / 554 / 556 / 570)

| Run | TX |
|-----|-----|
| **#79** | 515, 530, 554, 570 je 1× |
| **#80** | keine `dataTable`-TX (Fahrerprofil ohne Shell-Listen) |
| **#81** | 515, 530, 554, **556**, 570 je 1× |

Reihenfolge/Timing je Öffnen: in diesem Skript nur Häufigkeit; Detail-Timing **offen** (Auftrag 3 Simulator).

### `fahrerprofil_cover` (Status-Snapshots)

In den fünf Statusdateien dieser Session: **kein** `fahrerprofil_cover`-Eintrag (nur `mirror_cover` beim Vollbild-Mirror).

---

## Schritte 1a–1f / 2–4 (Abnahme gegen Wire)

| Step | Kriterium | Feld #80 |
|------|-----------|----------|
| 2 | Bremse/Kupplung CDS → **636/637** | **637**×20 sichtbar (Werte redigiert) |
| 3 | 320×320-Grafik / neues Panel | **456**-Burst; Desk-Tests `DriverGForcePanelTest` (nicht Feld-pixelgeprüft) |
| 4 | Send-Policy **456** vs **455** | **PASS** (Verhältnis 204:4) |
| 1a–1f | Capture/AM-Menü/Redaktion | Keine Privacy-Verletzung in Export; Details nur Desk/Unit (`AmMenuClientTest`, …) |

**Offen:** EN-`strings.xml`-Parität (`check-basic-release.sh`), iDriveSim-`privacy-scan` mit `exiftool`, Sim-T2–T8 auf 7T+Sim.

---

## Empfehlung nächste Version (0.6.2c)

1. **Fahrerprofil:** Toolbar **198/201/204/207** wieder **ohne** Nav-`setData` auf **168/172/176/180** (Regression #80 vs. #75) — vermutlich Zuordnung in `HuActionMap` / Profil-Gate `shellBindings=false`.
2. **HU-Foto** G-Kraft nach 0.6.2b-Policy + optional Pixel-Abgleich B7c.
3. Menü-Export: weiterhin keine Rohbytes für **456** (ok); ggf. Zähler `imageFrameBytes` nur lokal/debug.
4. **329** / Listen: E22-Baseline (#81) beibehalten; Fahrerprofil-Listen noch out-of-scope.

---

## Referenzen

- [lab-results-20270102-basic-062-plan.md](lab-results-20270102-basic-062-plan.md) — Gesamtplan 0.6.2  
- [lab-results-20270101-f20-basic-0.6.1-run75-fahrerprofil-diagnose.md](lab-results-20270101-f20-basic-0.6.1-run75-fahrerprofil-diagnose.md)  
- [FAHRERPROFIL.md](../basic/FAHRERPROFIL.md) · [FIELD-VERIFY-RHMI-DYNAMIC-20270101.md](../basic/FIELD-VERIFY-RHMI-DYNAMIC-20270101.md)