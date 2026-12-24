# F20 · iDrive Basic 0.2.8 — ID5-Digest + E21-Handler (#25–#29)

**Datum:** 24.12.2026  
**Exports:** `~/idrive-lab/inbox/basic-menu/run-179810*`  
**Normativ:** [RHMI-EVIDENCE](../basic/RHMI-EVIDENCE.md) · [E21-Feldplan](../basic/DEVELOPER-MENU-RHMI.md#e21-handler-feldplan)

---

## 1. Evidenzstand (nach #27)

| Aussage | Status |
|---------|--------|
| Basic authentifiziert sich mit Spotify-SAS | **FIELD FACT** |
| Basic verwendet `lab.idrive.basic.rhmi` (#27) | **FIELD FACT** |
| ID5 DESCRIPTION 92 085 B unter Basic hochgeladen | **FIELD FACT** (E16b) |
| ID5 TEXTDB 393 B unter Basic hochgeladen | **FIELD FACT** (E16b) |
| ID5 IMAGEDB 162 483 B unter Basic hochgeladen | **FIELD FACT** (E16b) |
| Alle drei `setResource` akzeptiert (#27) | **FIELD FACT** |
| `rhmi_initialize` danach akzeptiert (#27) | **FIELD FACT** |
| Digest-Paarung (Spotify-APP-Leaf) für Upload kompatibel | **FIELD FACT** / starke Kausalindikation |
| Spotify-SAS allein = fertige RHMI-App (READY) | **REJECTED** |
| „RHMI-Ressourcen“ blockieren noch den Gesamtpfad | **REJECTED** (Upload geklärt) |
| `rhmi_addActionEventHandler` scheitert (#27–#29) | **FIELD FACT** (E21) |
| Ursache des Handler-Rejects | **UNKNOWN** (E21a) |

**Goldlauf #27:**

```text
Spotify-SAS → checkResource MISS×3 → setResource OK×3 → initialize OK
→ addHmiEventHandler OK → addActionEventHandler HU_EXCEPTION → kein READY
```

**Nicht als Autorisierungsbelege nutzen:** #28 / #29 (Cache **true** nach #27). #29 beantwortet **keinen** Smartthings-Upload.

---

## 2. AM vs. Spotify-OEM

AAIdrive: `am_registerApp` + RHMI = `me.hufman.androidautoidrive.music`; kein `com.spotify.music`-RHMI.

Basic **bis 0.2.8** bei ID5-Profilen: AM = **`lab.idrive.basic`**, nur Icon Spotify — **kein** OEM-Spotify-Start.

**0.2.10 Feldmenü:** nur zwei ID5-Läufe (eine Variable: Identität):

| Profil | AM | RHMI |
|--------|----|------|
| `id5-spotify-basic-rhmi` | `lab.idrive.basic` | `lab.idrive.basic.rhmi` |
| `id5-spotify-music-am` | `…music` | `…music` |

Upload-Kontrolle Smartthings: **`multimedia-reference`** (MISS erwartbar, kein Cache von #27 nötig).

Entfernt **0.2.10:** `id5-spotify`, `id5-smartthings-control` (Ergebnis bekannt bzw. durch Cache konfundiert).

---

## 3. Läufe #25–#29 (Kurz)

| # | Profil | Ergebnis |
|---|--------|----------|
| 25 | `multimedia-reference` | MISS → setResource failed |
| 26 | `id5-spotify-basic-rhmi` | MISS → setResource failed (Gegenlauf zu #27, gleicher Export-Kontext) |
| **27** | `id5-spotify-basic-rhmi` | **MISS×3 → upload OK → initialize OK → Action-Handler FAIL** (E16b n=1) |
| 28 | `id5-spotify` | Cache×3 → initialize → Action-Handler FAIL |
| 29 | `id5-smartthings-control` | Cache×3 → initialize → Action-Handler FAIL |

---

## 4. Decoder-Hinweis (Ledger)

Bei **`rhmi_addActionEventHandler`**: `resultKind=MALFORMED` = Etch-Dekodierung des `result`-Felds, **nicht** die fachliche HU-Aussage. Feldbefund: **`HU_EXCEPTION`** auf diesem Schritt (E21). `exceptionText` oft nicht als lesbarer String im Export.

---

## 5. Forschungsfrage (aktualisiert nach #31)

Upload (E16b): **geschlossen** (#27).

**E21 Identitätsvergleich 0.2.10:** [#30–#32 Auswertung](lab-results-20261224-f20-basic-0210-e21.md) — **`id5-spotify-music-am` ändert den Action-Handler nicht** (E21b REJECTED). Offen: Wire-Parität **`actionId=-1`** (E21c).

Vergleichspunkte im Export: `amAppId`, `amEventIdent`, `rhmiEventIdent`, Outcomes der beiden Handler-Schritte.

---

## 6. Läufe #30–#32 (0.2.10, Kurz)

| # | Profil | SAS | Upload-Pfad | Action-Handler |
|---|--------|-----|-------------|----------------|
| 30 | `id5-spotify-basic-rhmi` | Spotify | Cache | FAIL |
| 31 | `id5-spotify-music-am` | Spotify | Cache | FAIL |
| 32 | `multimedia-reference` | Smartthings | Cache | FAIL |

Details: [E21-Bericht 24.12.](lab-results-20261224-f20-basic-0210-e21.md).