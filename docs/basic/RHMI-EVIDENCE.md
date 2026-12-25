# RHMI-Evidenztabelle (Basic)

Fortlaufende Aussagen — **nicht** normativ. Architektur: [DEVELOPER-MENU-RHMI.md](DEVELOPER-MENU-RHMI.md).
Bestehende IDs bleiben. Neue Messpunkte bekommen neue IDs.

| ID | Aussage | Status | Quelle | Nächster Messpunkt |
|----|---------|--------|--------|---------------------|
| E1 | Basic erreicht AUTHENTICATED am F20 | **FIELD** | lab-results-20261217, 0.2.1 | — |
| E2 | AM-Eintrag `lab.idrive.basic` sichtbar, Tipp → `am_onAppEvent` | **FIELD** | 0.2.1; Regression 0.2.3/0.2.4; **0.2.6.4** Läufe #1–#4, #7–#11 (`basic-menu` Senden) | [22.12. Tagesauswertung](../lab-results/lab-results-20261222-f20-basic-tagesauswertung.md) |
| E2c | Kategorie `VehicleInformation` (`am-alternative-category`) → **kein** HU-Eintrag | **FIELD** | 0.2.6.4 Läufe #5–#6, Operator-Kommentar | [22.12. Tagesauswertung](../lab-results/lab-results-20261222-f20-basic-tagesauswertung.md) |
| E2a | Tab-Kopieren: `_result_am_create` mit `resultKind=INT` | **FIELD** | 0.2.3/0.2.4 `am-only` | — |
| E2b | Basic-Diagnose-JSON deckt AM, kein Wire-Journal | **FIELD** | status-20261221-202155Z, 202446Z | — |
| E3 | `rhmi_create` liefert Handle (z. B. 21) | **FIELD** | 0.2.2 und 0.2.4 | — |
| E4 | `_result_rhmi_checkResource` mit dekodiertem `result` + `resultKind` | **FIELD** | F20 0.2.4: `result=false`, `resultKind=BOOL` | Pfad **CACHED** am F20 erst nach erfolgreichem Upload |
| E5 | Etch-Boolean für `checkResource`-`result` | **FIELD** | 0.2.4 F20 | — |
| E6 | Beobachteter Pfad: MISS → `setResource` → `setResource failed.` → kein `initialize` | **FIELD** | 0.2.4; **0.2.6.4** `basic-vehicle`, `basic-minimal`, `basic-static`, `basic-focus-only` | CACHED-Pfad ohne `setResource` |
| E6a | Antwort auf `rhmi_setResource` nach 56 ms | **MEASURED** | 08:20:40.488 → 08:20:40.544 | Weitere Läufe mit `elapsedMs` |
| E6b | Kurze Latenz spricht für eine frühe Policy-Entscheidung | **INFERENCE** | E6a | Nicht als Beweis werten |
| E6c | Ob CMS/ASN.1/Digest vollständig geprüft wurden | **UNKNOWN** | HU-Implementierung unbekannt | W0 + autorisiertes Referenzpaket |
| E6d | Ursache der Ablehnung ist eine fehlende oder unpassende Autorisierung | **FIELD SUPPORTED** für eigene Basic-Bytes (E6) und Smartthings-ID5 (E16a); für ID5 + Spotify-APP-Leaf **FIELD SUPPORTED** (E16b) | E6, E16a–E18; [Gesamtbericht 24.12.](../lab-results/lab-results-20261224-rhmi-gesamtbericht.md) | — |
| E7 | Basic-eigene DESCRIPTION-SHA in `sas-app.p7b` / smartthings-APP-Leaf | **DESK** `NO_MATCH` | W0 24.12., `tools/rhmi-digest-matrix.py` | — |
| E7a | B3 APP_AUTH-Leaf (0xAA9): `RHMI=false`, alle drei `SAS.Digests.*=0` | **DESK FACT** | B3 `SAS_LEAF_X509.txt` / PKCS#7-Leaf | — |
| E7b | APP_AUTH-Leaf mit NotAfter 2015 in erfolgreicher B3-Session (11/2026) | **FIELD SUPPORTED** | B3-Session + X509 | Kein einfacher NotAfter-Ausschluss als Erklärung |
| E7c | APP_AUTH-Leaf ist nicht die Quelle der RHMI-Digest-Freigaben | **DESK FACT** | E7a | — |
| E7d | APP-Leaf (B3/Spotify 0x5865) trägt `RHMI=true` und gefüllte `SAS.Digests.*` | **DESK FACT** | W0 B3 `SAS_CERTIFICATE.p7b` | — |
| E16 | Identische ID5-Bytes: F20 **READY** / `initialize` unter **AAIdrive** (Spotify-SAS + Musik-Metadaten) | **FIELD** | 23.12., [Tagesauswertung](../lab-results/lab-results-20261223-f20-combined-tagesauswertung.md), [Gesamtbericht 24.12.](../lab-results/lab-results-20261224-rhmi-gesamtbericht.md) | — |
| E16a | Basic + Smartthings-SAS: eigene/minimale RHMI → `checkResource` **MISS** → `setResource failed` | **FIELD** | Läufe #1–#14, Felddaten-Paket, [Tiefenanalyse 0.2.6.7](../lab-results/lab-results-20261223-f20-tiefenanalyse-0267.md) | — |
| E16b | Basic hat **dieselben** ID5-Bytes am F20 per `setResource` hochgeladen (`resourceBytes` > 0, kein reiner Cache-Hit) | **FIELD** (n=1) | [#27](../lab-results/lab-results-20261224-f20-basic-028-id5.md); #26 Gegenlauf failed | Repro nur cache-freie HU |
| E16c | #26 vs #27 gleiche Bytes/SAS: erster Upload fail, zweiter OK — Konfig im Export gleich | **FIELD** | #26–#27 | transient HU / Session, nicht W0 |
| E21 | ID5-Pfad nach `rhmi_initialize`: `rhmi_addHmiEventHandler` ok, `rhmi_addActionEventHandler` → `HU_EXCEPTION` (kein READY) | **FIELD** | [#27](../lab-results/lab-results-20261224-f20-basic-028-id5.md), [#30–#32](../lab-results/lab-results-20261224-f20-basic-0210-e21.md) | Repro |
| E21a | Ursache des Action-Handler-Rejects: fehlendes `actionId` auf dem Wire | **FIELD** | E21c–E21e; A/B #31 vs #33 | — |
| E21b | AAIdrive-Musik-Identität (AM+RHMI) behebt Action-Handler unter Basic am F20 | **REJECTED** | [#31](../lab-results/lab-results-20261224-f20-basic-0210-e21.md) | — |
| E21c | `actionId=-1` auf dem Wire (AAIdrive-Parität) | **DESK FIXED 0.2.11** | `RhmiActionHandlerWireTest` | erledigt FIELD E21d |
| E21d | Fehlendes `actionId` auf `rhmi_addActionEventHandler` → `HU_EXCEPTION`; mit `actionId=-1` → OK/READY (**A/B #31 vs #33**, Musik-Identität konstant) | **FIELD** | [#33](../lab-results/lab-results-20261224-f20-basic-0211-run33-ready.md) | iDriveSim **M3** (`f20-field`, `RhmiM3ActionHandlerTests`) |
| E21e | `actionId=-1` genügt auch unter `lab.idrive.basic.rhmi` (ohne Musik-AM) | **FIELD** | [#34](../lab-results/lab-results-20261224-f20-basic-0212-run34-ready.md) | Repro n>1 |
| E22 | ACK/`confirmId` und Einzeldruck → erwartete `actionId` | **TEIL** | Einzeldruck **FIELD** [#38](../lab-results/lab-results-20261225-f20-basic-0215-run38-e22-toolbar.md) (6 Toolbar-Icons, 198–213 / 238–243). ACK/`confirmId` **offen** (#39). Produkt-ACK nur 100/272/… | [E22](E22-ACTION-RESEARCH.md) |
| E23 | Basic ID5-Pfad erreicht `rhmiPhase=READY` am F20 | **FIELD** | [#33](../lab-results/lab-results-20261224-f20-basic-0211-run33-ready.md), [#34](../lab-results/lab-results-20261224-f20-basic-0212-run34-ready.md), #35–#37 | — |
| E24 | Unter Basic-ID5: Operator `VIEW_OPENED` + `CONTROLS_WORK` nach READY | **FIELD** | [#34](../lab-results/lab-results-20261224-f20-basic-0212-run34-ready.md) (0.2.12). [#38](../lab-results/lab-results-20261225-f20-basic-0215-run38-e22-toolbar.md) (0.2.15, Toolbar-Sweep). #35/#37: `CONTROLS_WORK=false` | #38a optional 0.2.12 |
| E25 | 0.2.15 sendet Shell-`setData` auf ID5-Modelle 447/445/456/455 | **FIELD** (Wire) | [#36/#37](../lab-results/lab-results-20261225-f20-basic-0215-dec25-tagesauswertung.md) | — |
| E26 | Debug-RPC setzt sichtbaren Titel/Cover auf der ID5-Shell | **DEBUG** | HU-Fotos 14:38–14:49, #37 | FIELD nur mit `launch=NORMAL` |
| E27 | Toolbar-Icons 465–475 sind `imageIdModel`; JPEG/`IMAGEDATA` leert die Toolbar, IMAGEID stellt sie wieder her | **DEBUG** | 25.12. Operator + RAW_ETCH | FIELD-Lauf ohne RAW |
| E28 | Playlist-Modell 458 nimmt Daten an; Zeilentext auf dem Foto 14:53 in Zeile 1–2 sichtbar | **DEBUG** | [Playlist-Foto](screenshots/f20-field-20261225-hu-1453-playlist-icons.jpg) | Spaltenencoding nach E22 |
| E29 | Sichtbare ID5-Shell ist `audioHmiState` 24; Toolbar-Druck/Select 198–213 / 238–243 | **FIELD** (Einzeldruck) | [ID5-DESCRIPTION-MAP](ID5-DESCRIPTION-MAP.md), [#38](../lab-results/lab-results-20261225-f20-basic-0215-run38-e22-toolbar.md) | #39 ACK |
| E29b | Toolbar-Tasten 1–6 HU-Labels (Apps…Play) ↔ AAIdrive `PlaybackView` + labdbg-ACK **198/238/…** | **DESK** | [Korrelation 25.12.](../lab-results/lab-results-20261225-f20-e22-toolbar-aaidrive-basic-desk-correlation.md) | — |
| E30 | Profil **`id5-basic-lab`**: Telefon-UI für Shell-Publish/Playlist/Monitor/Evidence, getrennt von `vehicleFieldRun` | **DESK** (0.2.16) | [Profil-Doku](ID5-BASIC-LAB-PROFILE.md), [Desk-Release](../lab-results/lab-results-20261225-f20-id5-basic-lab-profile-0216.md) | erster F20-Feldlauf |
| E17 | ID5-SHA-256 (92 085 / 393 / 162 483 B) ∈ B3/Spotify-APP-Leaf-Digests | **DESK FACT** | W0 24.12., `multimedia-reference.json` | — |
| E18 | Dieselben ID5-Bytes ∉ smartthings-APP-Leaf (`sas-app.p7b`) | **DESK FACT** | W0 24.12. | erklärt Basic-`multimedia-reference`-Reject mechanistisch |
| E19 | F20 akzeptiert Upload einer nicht in APP-Leaf gelisteten Ressource unter autorisierter Session | **UNKNOWN** | — | W1 Ein-Byte nur wenn Produktentscheid offen |
| E20 | `checkResource=true` = Ressource im HU-Cache, nicht „autorisiert“ | **MEASURED** | B3-Forensic | B0 Cache-Fingerprint getrennt führen |
| E8 | `basic-minimal` → `rhmi/ready` auf iDriveSim Lab-Profil | **SIM** | [7T 22.12.](../lab-results/lab-results-20261222-basic-7t-idrivesim-rhmi-menu.md) | — |
| E9 | Handle 21 ist eine Sequenz, keine fachliche Calendar-ID | **DESK** | Review | — |
| E10 | Menütipp nach `ready` löst `rhmi_triggerEvent` aus | **SIM** | [Abnahme 0.2.5 7T](../lab-results/lab-results-20261222-basic-7t-idrivesim-accept-025.md) | — |
| E11 | `rhmi_setData` ändert das HU-Modell | **SIM** | Abnahme 0.2.5, ConnectionDiag `rhmi/open` | — |
| E12 | Eigenes Layout wird sichtbar dargestellt | **SIM** | Abnahme 0.2.5, Operator + `/api/rhmi/preview-model` | E13 optional |
| E13 | Aktion auf der HU wird empfangen und bestätigt | **OPEN** | `AmMenuClientTest`: Aktion 101 und Ack im Fake-Link | 7T: „Aktualisieren“, beide Richtungen im Sim-Wire |
| E14 | Live-CDS-Wert erscheint im RHMI-Layout | **OPEN** | `VehicleRhmiTest` und `AmMenuClientTest`: Mapping und Versand | [7T: Modell 41 gezielt ändern](DEVELOPER-MENU-RHMI.md#abnahme-026--zwei-getrennte-läufe) |
| E15 | Wiederanmeldung und Cache-Hit reproduzierbar | **OPEN** | Sim-Paritätstest prüft den zweiten `checkResource` nur im Stub | 0.2.8 |

`resultKind=MALFORMED` heißt: der Etch-Decoder hat `result` nicht als BOOL/INT gelesen — **nicht** automatisch „Antwort syntaktisch kaputt“. Die HU hat geantwortet; der Feldbefund steht in `exceptionText` (z. B. `HU_EXCEPTION` auf `rhmi_addActionEventHandler`, E21). Bei `setResource` gilt dasselbe für die Ablehnungsursache vs. Decoder-Klassifikation.

**Produkt/UI:** SHA-256 allein ist keine Freigabe. Basic-ID5 unter Spotify-SAS ist am F20 als Upload/READY/View belegt; eigene Layouts und Lab-Bytes bleiben abgelehnt.
