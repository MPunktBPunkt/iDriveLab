# RHMI-Gesamtbericht — Stand 24.12.2026, Nachtrag 25.12.2026

**Gegenstand:** iDrive Basic HU-Menü / RHMI, AAIdrive-Musikreferenz, B3-Mitschnitt, W0-Digest-Matrix.  
**Repo-Stand:** `main` nach **0.2.16 (67)**; SAS-/ID5-Assets gebündelt seit 0.2.6.8. Nachreichung **7T/SSH-Debug:** [basic-7t-0214-sim-ssh-debug](lab-results-20261224-basic-7t-0214-sim-ssh-debug.md). **Feld 25.12.:** [0.2.15 Tagesauswertung #35–#37](lab-results-20261225-f20-basic-0215-dec25-tagesauswertung.md).  
**Desk-Nachrechnung:** `tools/rhmi-digest-matrix.py` gegen die APK-Assets, 24.12.2026.  
**Feldstand:** Basic-Senden-Läufe #1–#14 (22.–23.12.), AAIdrive 22.–23.12., B3 Gate B 21.11.2026.  
**Nachreichung:** [Basic 0.2.8 ID5-Feld #25–#29](lab-results-20261224-f20-basic-028-id5.md) (Senden-Exports in `~/idrive-lab/inbox/basic-menu/`).

Verwandt: [RHMI-EVIDENCE](../basic/RHMI-EVIDENCE.md), [BUNDLED-LAB-ASSETS](../basic/BUNDLED-LAB-ASSETS.md), [DEVELOPER-MENU-RHMI](../basic/DEVELOPER-MENU-RHMI.md), [Tiefenanalyse 0.2.6.7](lab-results-20261223-f20-tiefenanalyse-0267.md), [kombinierte Tagesauswertung 23.12.](lab-results-20261223-f20-combined-tagesauswertung.md), [AAIdrive Sessions](lab-results-20261223-f20-aaidrive-sessions-auswertung.md).

---

## 1. Kurzfassung

Drei Fragen bleiben getrennt ([RHMI-PLAN-032](../basic/RHMI-PLAN-032.md)):

| Frage | Stand 24.12. |
|-------|----------------|
| **RHMI-Funktion** (sichtbar, bedienbar) | **SIM belegt** für Minimal (E8) und ID5 (`rhmi/ready` 7T). F20: View #34 (n=1); #35/#37 View mit `CONTROLS_WORK=false`. Shell-Wire 0.2.15 FIELD. DEBUG-Inhalt und HU-Fotos 25.12. |
| **Fahrzeugfreigabe** | Upload E16b (#27). **READY** #33 + **#34**. **E22 offen:** #35–#37 lieferten Trace, Shell-Wire und DEBUG-Inhalt; Einzeldruck und ACK/`confirmId` folgen in #38/#39. |
| **Simulationsparität** | iDriveSim akzeptiert LAB_MINIMAL; die reale HU hat dieselben Bytes abgelehnt (`known-divergent`). |

**Kernbefund:** Die akzeptierte Menübeschreibung liegt als Bytes vor (ID5: 92 085 / 393 / 162 483 B). Die HU koppelt **Identität + APP-Leaf-Digests + unveränderte Bytes**. AAIdrive Musik hat diese Paarung am F20. Basic mit Smartthings-APP-Leaf hat sie nicht.

**W0 ist nicht mehr UNREADABLE.** Das reparierte Tool liest jedes X.509 im PKCS#7 und die Extension `1.3.6.1.4.1.513.59.4.2` nur vom **APP**-Leaf. Nachrechnung 24.12.:

| SAS-Asset | APP-Leaf | ID5 DESCRIPTION / TEXTDB / IMAGEDB |
|-----------|----------|-------------------------------------|
| `sas-app-spotify.p7b` | `…spotify_music…` 0x5865 | **MATCH / MATCH / MATCH** |
| `sas-b3-session-reference.p7b` | dasselbe Spotify-APP 0x5865 | **MATCH / MATCH / MATCH** |
| `sas-app.p7b` (Smartthings) | `…smartthings_android…` 0x36A7 | **NO_MATCH / NO_MATCH / NO_MATCH** |
| `sas-app-multimedia-bmw.p7b` | `…bmwconnected…` 0x3654 | **NO_MATCH** (andere Multimedia-Hashes) |
| Smartthings vs. `basic-minimal` 933 B | 0x36A7 | **NO_MATCH** (`7a68e6b5…` ∉ `ab8f2a86…`) |

**Feldlücke (geschlossen 24.12.):** Lauf **#27** (`id5-spotify-basic-rhmi`): MISS×3 → `setResource` OK×3 → `initialize` OK → **E16b FIELD**. E16 bleibt AAIdrive-READY mit **Musik-**Identität; Basic-Upload ≠ AAIdrive-READY.

**E21:** #33 **READY** (Musik-AM) — [E21d](lab-results-20261224-f20-basic-0211-run33-ready.md). **#34 READY + View** (Basic-RHMI) — [E21e](lab-results-20261224-f20-basic-0212-run34-ready.md). **25.12.:** #35–#37 ausgewertet ([Tagesbericht](lab-results-20261225-f20-basic-0215-dec25-tagesauswertung.md)). Nächster Schritt: **#38/#39** ([E22](../basic/E22-ACTION-RESEARCH.md)); Landkarte [ID5-DESCRIPTION-MAP](../basic/ID5-DESCRIPTION-MAP.md).

---

## 2. Was am Draht passiert

```text
SAS: sas_certificate + Challenge/Signatur
  APP_AUTH-Leaf  → nur Login (B3: RHMI=false, Digests=0)
  APP-Leaf       → SAS.Digests.RHMIDescriptions / ImageDatabases / TextDatabases

AM:  am_create → am_addAppEventHandler → am_registerApp
RHMI: rhmi_create(meta.id)
  → rhmi_checkResource(MD5, Größe, Typ)     Cache, nicht Autorisierung
  → bei MISS: rhmi_setResource / setResourceCached
  → HU verifyResource: SHA-256 ∈ Digests(APP-Leaf)?
  → rhmi_initialize → Handler → READY
  → Tipp: rhmi_triggerEvent, rhmi_setData, rhmi_ackActionEvent
```

`checkResource=true` heißt: die HU meldet den Blob als cache-gültig (E20). Es heißt **nicht**, dass das aktuelle APP-Leaf den Upload autorisiert.

`setResource failed.` ist der gemessene Ablehnungstext. `resultKind=MALFORMED` beschreibt nur den Decoder. 56 ms (E6a) und 70–122 ms (0.2.6.4) sind Latenzen, kein Ursachenbeweis (E6b/E6c).

---

## 3. Identitäten und Zertifikate

### 3.1 Drei Ebenen

| Ebene | Basic (Standard) | AAIdrive Musik | B3-Session 11/2026 |
|-------|------------------|----------------|---------------------|
| Android-Paket | `lab.idrive.basic` | `me.hufman.androidautoidrive` / labdbg | Connected/AAIdrive-Pfad |
| SAS APP-Leaf | Smartthings 0x36A7 | Spotify 0x5865 (B3) bzw. Feature-P7B je Dienst | Spotify 0x5865 |
| SAS APP_AUTH | `BMWTouchCommand_Connection` 0xAA9 | dasselbe Connection-Leaf | 0xAA9, NotAfter 30.07.2015 |
| RHMI `meta.id` | `lab.idrive.basic.rhmi` | `me.hufman.androidautoidrive.music` | Musik-Handle 23 |
| AM-Eintrag | `lab.idrive.basic` | Spotify oft **nicht** in AM (`spotifyExcludedFromAm`) | — |

SAS authentifiziert die **App**. Die Ressourcenprüfung ist eine zweite Policy. Ein erfolgreiches `AUTHENTICATED` sagt nichts über `setResource`.

### 3.2 B3-Leafs (Forensik, nachgelesen)

Quelle: `esp32.bt-analyzer` …/`SAS_CERTIFICATE.p7b` (8001 B PEM, drei Zertifikate) und `SAS_LEAF_X509.txt`.

| Rolle | CN | Serial | RHMI | Digests |
|-------|----|--------|------|---------|
| APP | `a4a_app_spotify___com_spotify_music_00.00.04` | 0x5865 | `true` | DESCRIPTION 3, IMAGEDB 12, TEXTDB 12 Einträge; ID5-SHA enthalten |
| CA | `a4a_android-ca` | 0x53F | — | keine SAS-Extension |
| APP_AUTH | `a4a_app_BMWTouchCommand_Connection_00.00.10` | 0xAA9 | `false` | alle drei Listen `=0` |

Das APP_AUTH-Leaf mit NotAfter 2015 wurde in der erfolgreichen B3-Session 2026 akzeptiert (E7b). Ein einfacher NotAfter-Ausschluss erklärt die Basic-Ablehnung nicht.

Das alte W0 las das Roh-P7B als Latin-1-ASCII. Die Digest-Listen stehen in der X.509-Extension, nicht als Klartext im Container. Deshalb war E7 `UNREADABLE`, nicht `NO_MATCH`.

### 3.3 Basic-Wire-Merge

Feld-Snapshots 22.12.: `kit_merge_external_app_p7b`, Wire **6774 B**, SHA-Prefix `b512116d5a65f0fc`, `pkg=lab.idrive.basic`. Session 16.12. zeigt die drei CNs: Smartthings-APP, `a4a_android-ca`, Connection-APP_AUTH. Das ist dieselbe Smartthings-APP-Liste, gegen die W0 jetzt `NO_MATCH` für ID5 und für `basic-minimal` liefert.

---

## 4. Ressourceninventar

### 4.1 ID5 Spotify (jetzt in der APK)

Pfad `app-basic/src/main/assets/rhmi/id5/`, Inventar `inventory.json`, Fokus `focus.json` (`focusEventId=6`, `stateId=24`).

| Typ | Bytes | SHA-256 | MD5 (`checkResource`) |
|-----|------:|---------|------------------------|
| DESCRIPTION | 92 085 | `8e1d0b21f6d7d554683e341d47d57aa50768a81679d9846c2b02306dfefafd76` | `e9e31c31110680e13b7a112a7d77eb55` |
| TEXTDB | 393 | `075b21ee7693ccf289679a24ff9b5e3dbe380b132e9d5eab4d8866769fdfdbea` | `1a1f84fb6bf6504db2494dd274a72efc` |
| IMAGEDB | 162 483 | `bb927bab7d37519c0ee39f48e91c466e31165ff8ab5a5ec675c4cc7647733d40` | `0b010109a0fd4f3c7aced4fd0b4dcbd9` |

Dieselben Größen und DESCRIPTION-SHA stehen in den AAIdrive-Feldsessions 23.12. (`8e1d0b21…`, 92 085 B).

### 4.2 Eigene Basic-Layouts

`basic-minimal` DESCRIPTION: **933 B**, SHA-256 `7a68e6b55cf815c4464c97b3b66e91dcdedef76c40f7056e83541b2e1a737e7e`. Nicht in der Smartthings-Liste.

`basic-vehicle`: eigene DESCRIPTION, Modelle 41–45, Aktion **101**. F20-Bediennachweis bleibt dieses Profil, nicht die ID5-Shell.

### 4.3 Andere OEM-Listen (Desk)

Smartthings-APP DESCRIPTION-Digest: `ab8f2a86e7f648fa4c3399b52d8001a5fe109bcefea790ccbd98f04a9301f93c` (Kartenlayout, nicht ID5).

Multimedia-BMW-APP DESCRIPTION-Digests enthalten `d29028f7830d353fedbf7e03635292c4b2e0a9f0189b1270e3bbe624a4136983` (86 307-B-Multimedia-XML), nicht `8e1d0b21…`.

Spotify-APP DESCRIPTION-Liste enthält zusätzlich `d8dcd4c90bf5d3a66e056f2564e7c047fd57b36f2730d5c1cf4849cd372095fe` (weitere Layout-Variante, nicht die gebündelte ID5-Datei).

`SAS.Digests.WidgetDatabases` fehlt in allen geprüften APP-Leaves → Tool meldet `UNREADABLE` für diesen einen Schlüssel. Für ID5 irrelevant.

---

## 5. Feldstand Basic am F20

Quellen: 14 Senden-Läufe im Paket `docs/examples/f20-field-20261222-23/`, Status-Snapshots, Tagesauswertungen 21.–23.12.

### 5.1 Stufe 1 — AM

| Profil | Ergebnis |
|--------|----------|
| `am-only` | Eintrag, Tipp → `am_onAppEvent`, Ladekreis |
| `am-custom-icon` | Eintrag **und** Icon |
| `am-alternative-category` (`VehicleInformation`) | **kein** sichtbarer Eintrag |

SAS/`AUTHENTICATED` und AM sind nicht der Blocker.

### 5.2 Stufe 2 — eigene RHMI-DESCRIPTION

Sechs Layout-Läufe 0.2.6.4 (`basic-minimal`, `basic-static`, `basic-focus-only`, `basic-vehicle`):

```text
rhmi_create → Handle z. B. 21
rhmi_checkResource(DESCRIPTION) → MISS (BOOL false), 24–72 ms
rhmi_setResource(DESCRIPTION) → setResource failed., 70–122 ms
kein rhmi_initialize
```

TEXTDB/IMAGEDB wurden nicht angefragt. Operator: Eintrag sichtbar, Ladekreis, keine Ansicht.

0.2.6.5-Läufe #12–#14 waren nur AM-Kontrollen (`launch=F20`). `basic-vehicle` + Aktion **101** ist in den 14 Läufen **nicht** ausgeführt.

### 5.3 ID5 unter Basic — nicht als Senden-Lauf gemessen

Die [Tiefenanalyse 0.2.6.7](lab-results-20261223-f20-tiefenanalyse-0267.md) hält fest: **kein** Lauf mit `multimedia-reference`. Status-Snapshots 22.12. 14:54/14:55 zeigen `selectedProfileId=multimedia-reference`, aber `descriptionBytes=0`, `rhmiPhase=OFF`. Die `setResource failed.`-Ereignisse in denselben Snapshots gehören zu vorherigem `basic-vehicle` (14:52).

Spätere Texte (BUNDLED-LAB-ASSETS, E16) schreiben „RHMI-ID5 Reject 22.–23.12.“ bzw. „FIELD“. Das ist durch die Senden-Läufe **nicht** gedeckt. Belastbar ist:

- AAIdrive + ID5-Bytes → `initialize` (FIELD, 23.12.)
- Basic + eigene Bytes + Smartthings-SAS → `setResource failed.` (FIELD)
- Basic + ID5-Bytes + Smartthings-SAS → W0 `NO_MATCH` (DESK); Feldlauf fehlt

0.2.6.7 konnte im Auto keinen Shell-Unterschied zeigen, weil die Shell erst nach `READY` startet und Basic-RHMI vorher abbricht. Zusätzlich setzte der Telefon-ZIP-Pfad damals keine `shellBindings`.

---

## 6. Feldstand AAIdrive Musik am F20

| Messung | Befund |
|---------|--------|
| 22.12. | Musik-RHMI, DESCRIPTION 92 085 B, SHA `8e1d0b21…`; Journal mit `rhmi_setData`; Aktion 336 |
| 23.12. Vormittag | `setResourceCached` ×3, `initialize` Handle 23/24; Aktionen 272/334/315/298/336 mit Ack |
| 23.12. Nachmittag | 13× `checkResource`, DESCRIPTION 92 085 B; APK `18a19de` |
| Cover | Operator: sichtbar, bei Titelwechsel teils doppelt (zwei Albumart-Modelle). Journal 23.12.: **0** `rhmi_setData` — Logging-Lücke von `18a19de`, kein Beweis fehlender Cover |
| Spotify-Suche | `spotify_connect_failed` / `UserNotAuthorizedException` — OAuth fehlt |
| AM | Audible/VLC registriert; Spotify aus AM gefiltert, Steuerung über ID5-RHMI |

AAIdrive Musik und **Basic #34** (`id5-spotify-basic-rhmi`) erreichen am F20 dieselbe ID5-**READY**-Kette; **View** ist für Basic mit #34 belegt ([E21e](lab-results-20261224-f20-basic-0212-run34-ready.md)). AAIdrive bleibt Referenz für Bedienung/Cover im Tagesbetrieb.

---

## 7. Simulator / 7T

| ID | Aussage | Status | Beleg |
|----|---------|--------|--------|
| E8 | `basic-minimal` → `rhmi/ready` | **SIM** | 7T 22.12. + 24.12. USB (`lab-basic-idrivesim-rhmi-menu.sh`) |
| E8b | `id5-spotify-basic-rhmi` → `rhmi/ready` | **SIM** (Desk) | Menü **E22** / Standardprofil; Skript-Default ab 0.2.14-Doku |
| E10–E12 | Tipp, `triggerEvent`/`setData`, sichtbares Layout | SIM | 0.2.5 Abnahme 22.12. |
| E13 | Aktion 101 + Ack | OPEN | `basic-vehicle` |
| E14 | Live-CDS im RHMI | OPEN | |
| E15 | Cache-Hit reproduzierbar | OPEN | |
| **E22-Desk** | RHMI-Debug **RPC+SSH**, Host `127.0.0.1:18765` | **DESK PASS** (Auth/Forward) | 7T 24.12. Abend; kein VPN am 7T |
| **E22-Desk** | `rhmi_diagnose` nach `ready` | **teilweise** | ohne Session: `rhmi_session_inactive` |

**24.12. Abend (0.2.14, 7T):** WLAN-ADB (`192.168.178.43:<port>`, z. B. **40203**), USB `e095fdd8`, `adb reverse` 4004–4008 über WLAN serial. Details: [lab-results-20261224-basic-7t-0214-sim-ssh-debug.md](lab-results-20261224-basic-7t-0214-sim-ssh-debug.md). Betrieb: [DEVELOPER-LAB-EQUIPMENT.md](../DEVELOPER-LAB-EQUIPMENT.md).

`lab-basic-multimedia.py` bleibt der isolierte Sim-Pfad (Cache, `adb reverse` 43804). Die APK enthält dieselben ID5-Bytes unter `rhmi/id5/`. Ein grüner Sim-Lauf ist keine Fahrzeugfreigabe.

---

## 8. Softwarestand Basic 0.2.16

`versionName` **0.2.16**, `versionCode` **67**. Dist: `~/idrive-lab/dist/iDriveBasic-debug.apk`.

### 8.1 Profile (Debug)

| ID | Menü am Telefon (0.2.13+) | Rolle |
|----|---------------------------|--------|
| `id5-spotify-basic-rhmi` | **E22 Referenz** (einziges F20-Gate) | #34 frozen; #38 Toolbar; **#39 ACK**; **Shell** + Debug-RPC |
| `id5-basic-lab` | F20 Lab Console (kein `vehicleFieldRun`) | [0.2.16 Desk](lab-results-20261225-f20-id5-basic-lab-profile-0216.md); erster Feldtest offen |
| `basic-minimal`, `basic-vehicle`, `am-only`, … | Vollmatrix nur **`MenuLaunch.SIMULATOR`** / Tunnel-Experiment | Sim-Regression E8, E13 |
| `id5-spotify-music-am`, `multimedia-reference` | aus Telefon-Dropdown (IDs geschützt) | Sim / Historie |

`SasProfileSync` schreibt beim Profilwechsel das gewählte P7B nach `files/secrets/sas-app.p7b` und reconnectet.

### 8.2 Meilensteine seit 0.2.6.8

- **0.2.7–0.2.10:** siehe vorherige Abschnitte (W0, #27, E21-Menüreduktion).
- **0.2.11:** `actionId=-1` Wire; **#33 READY** ([E21d](lab-results-20261224-f20-basic-0211-run33-ready.md)).
- **0.2.13:** Menü-Tab **E22-only** am Fahrzeug; Sim behält volle Builtin-Liste.
- **0.2.14:** Debug-RPC `rhmi_shell_apply` / `rhmi_set_data_image`; **SSH**-Debugkanal; #35 Feld.
- **0.2.15:** Shell-Bindings 447/445/456/455; #36/#37 Wire; DEBUG-Inhalt und HU-Fotos.
- **0.2.16:** Profil **`id5-basic-lab`** — Menü-UI Metadata/Cover/458/Monitor/Evidence ([Profil](../basic/ID5-BASIC-LAB-PROFILE.md)).

Normativ: [DEVELOPER-MENU-RHMI](../basic/DEVELOPER-MENU-RHMI.md), [DEVELOPER-RHMI-DEBUG-CHANNEL](../basic/DEVELOPER-RHMI-DEBUG-CHANNEL.md), [CHANGELOG](../basic/CHANGELOG.md).

### 8.3 Shell und Debug-Host

Nach `READY`: In-App-Shell und per **RPC** (`rhmi_shell_apply`, `rhmi_shell_publish`) Demo-Titel/Cover — Provenance `DEBUG_RPC`. Host: `scripts/rhmi-debug-cmd.sh` nach Token (SSH-Forward). **`lab.mobile.agent`** blockiert Port **18765** auf dem Telefon, falls aktiv.

---

## 9. Evidenz — belastbar vs. überzeichnet

| ID | Aussage | Bewertung in diesem Bericht |
|----|---------|-----------------------------|
| E1–E6 | Basic AUTH, AM, Handle, MISS → `setResource failed.` | FIELD, unverändert |
| E6d | Ablehnung durch fehlende/unpassende Autorisierung | FIELD SUPPORTED inkl. Smartthings-ID5; Spotify-ID5-Upload #27 |
| E16b | Basic-ID5-Upload | **FIELD** (#27) |
| E21 | HMI-Handler ok, Action-Handler `HU_EXCEPTION` | **FIELD** (#27, #30–#32) |
| E21b | Musik-Identität allein behebt Action-Handler | **REJECTED** (#31) |
| E21c–E21e | `actionId=-1` → READY; Basic-Identität READY+View | **FIELD** (#33, #34) |
| E22 | ACK / `confirmId` / Einzeldruck | **OPEN** (#38/#39) |
| E25–E28 | Shell-Wire, DEBUG-Inhalt, IMAGEID-Toolbar, Playlist 458 | FIELD Wire / DEBUG — [Evidenz](../basic/RHMI-EVIDENCE.md) |
| E7 | eigene DESCRIPTION-SHA in Smartthings-APP | DESK `NO_MATCH` (W0 24.12., nachgerechnet) |
| E7a–E7d | APP_AUTH ohne Digests; APP-Leaf trägt Digests | DESK FACT |
| E16 | identische ID5-Bytes: AAIdrive READY | AAIdrive FIELD; Basic **Upload** E16b; **READY+View** Basic-ID5 **#33/#34** FIELD |
| E17 | ID5-SHA ∈ Spotify-/B3-APP-Digests | DESK FACT, nachgerechnet MATCH |
| E18 | ID5-SHA ∉ Smartthings-APP-Digests | DESK FACT, nachgerechnet NO_MATCH |
| E19 | HU akzeptiert unbekannten Upload unter autorisierter Session | UNKNOWN |
| E20 | `checkResource=true` = Cache, nicht Autorisierung | MEASURED |
| E8–E12 | Sim-Funktion | SIM |
| E13–E15 | Aktion 101, Live-CDS, Cache-Hit | OPEN |

W0 beweist die **Listenmitgliedschaft**, nicht dass die HU genau diese Liste prüft (E6c bleibt UNKNOWN). #27/#34 schließen Upload und **READY/View** unter Basic-ID5; #36/#37 schließen den Shell-Wire. Offen bleibt **E22 ACK/`confirmId`**, #34-Repro und reproduzierbare Sim-RPC in einem Lauf.

---

## 10. Warum die Sourcen die Freigabe nicht „liefern“

Die AAIdrive-Sourcen und das Repo liefern die **Bytes** und jetzt auch die **APP-P7B**. Sie liefern kein Recht, beliebige Bytes unter `lab.idrive.basic.rhmi` + Smartthings-SAS zu installieren.

Kopieren der ID5-XML ohne passendes APP-Leaf ändert nichts am Upload (#26 vs #27). `id5-spotify-music-am` testet nur, ob **Musik-Identität** nach erfolgreichem Upload die Handler-Kette freigibt — Diagnose, keine Produktfreigabe.

Selbst gebaute Zertifikate scheitern an der `a4a`-Kette. Digest-Listen stehen BMW-signiert im APP-Leaf.

---

## 11. Nächste Schritte

1. **F20 E22:** ~~Einzeldruck~~ **FIELD** [#38](lab-results-20261225-f20-basic-0215-run38-e22-toolbar.md) · **#39** ein ACK (`confirmId=1`) — [E22](../basic/E22-ACTION-RESEARCH.md); Laufnummer 39 (25.12.) war **kein** ACK ([Klärung](lab-results-20261225-f20-basic-run39-einzeldruck-clarification.md)); optional #38a 0.2.12-Goldrepro.
2. **Desk:** [Basic #38 ↔ AAIdrive Toolbar/ACK](lab-results-20261225-f20-e22-toolbar-aaidrive-basic-desk-correlation.md) · `compare-basic-aaidrive-toolbar-acks.py`; 7T-Kette **E22 `rhmi/ready` → SSH → `rhmi_diagnose`**; danach Phase C (leere Listeneinträge).
3. **`basic-vehicle` + Aktion 101** — Bedienabnahme eigene Layouts (Smartthings-SAS); E13 OPEN.
4. **Sim:** E14 Live-CDS; Paritätstests bei Profilwechsel E8 vs E8b.
5. Export-Felder: `amAppId`, `amEventIdent`, `rhmiEventIdent`, Timeline `RHMI_RESOURCES`, RPC-`source=DEBUG_RPC`.
6. **Nicht tun:** #28/#29 als Upload-Beweise; mehrere E21-Variablen in einem Feldlauf ändern.

Abbruch: `setResource failed.`, Fehler 204, unklare HU-Reaktion, Bewegung.

---

## 12. Quellenlage dieser Auswertung

| Quelle | Nutzung |
|--------|---------|
| `main` a8aa472 | Code, Assets, aktuelle Entwicklerdoku |
| W0-Nachrechnung 24.12. | MATCH/NO_MATCH, Leaf-CN/Serial, ID5-SHA/MD5 |
| B3 `SAS_CERTIFICATE.p7b` / Leaf-Dump | APP vs. APP_AUTH, NotAfter 2015 |
| Felddaten-Paket 22.–23.12. | 14 Basic-Läufe, Status-Snapshots |
| AAIdrive-Berichte 22.–23.12. | READY, Aktion 336, Cover, Logging-Lücke |
| Tiefenanalyse 0.2.6.7 | kein Basic-ID5-Senden-Lauf |

Live-Inbox `~/idrive-lab/inbox/` war für diesen Bericht nicht gemountet. Nachmittags-AAIdrive-Kennzahlen stammen aus der Sessions-Auswertung.
