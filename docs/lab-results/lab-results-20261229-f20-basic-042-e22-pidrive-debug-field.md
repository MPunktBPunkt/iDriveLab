# F20 · iDrive Basic **0.4.2** — E22 + PiDrive, Debug-RPC, Popup & Apps (29.12.2026)

**Datum:** 29.12.2026 (Nachmittag, Europe/Berlin)  
**Fahrzeug:** BMW F20 (Connected)  
**Telefon:** OnePlus 12 (`CPH2581`, SDK 36)  
**APK:** **0.4.2** (`versionCode` **97**) · `lab.idrive.basic`  
**Launch:** `F20`  
**Verbindung:** myBMW / Tunnel **AUTHENTICATED** während der Fahrt (Status-Snapshots Inbox)  
**Debug-Kanal:** VPN **`192.168.178.205:18765`**, Token `-`, Modus **RPC** (Cursor/Research-Host)

**Normativ / Querschnitt:** [ID5-DESCRIPTION-MAP](../basic/ID5-DESCRIPTION-MAP.md) · [E22-ACTION-RESEARCH](../basic/E22-ACTION-RESEARCH.md) · [RHMI-PROTOCOL-REFERENCES](../basic/RHMI-PROTOCOL-REFERENCES.md) · [PIDRIVE-CAPABILITY-LAB](../basic/PIDRIVE-CAPABILITY-LAB.md) · [lab-results-20261228-f20-basic-state24-menu-lab-field.md](lab-results-20261228-f20-basic-state24-menu-lab-field.md) (Path A State 24 — **nicht downgraden**)

---

## 1. Kernaussage

| Thema | Wire (Inbox / Debug) | HU (Operator) | Klassifikation |
|--------|----------------------|---------------|----------------|
| **Menü-Registrierung** E22 `id5-spotify-basic-rhmi` | `rhmi=READY`, Handle **22**, Ressourcen **CACHED** | Menü öffnet, Shell sichtbar | **WIRE-MEASURED** |
| **Menü-Registrierung** PiDrive `id5-pidrive-basic-rhmi` | `READY` Handle **22** (Lauf **54**); Lauf **53** `am_create` **MALFORMED** | View/Spinner/Controls (Lauf **54**) | **WIRE-MEASURED** / ein fehlgeschlagener Open |
| **Popup A** (`popupEvent` **1** → Overlay **13**) | `rhmi_triggerEvent` + `rhmi_setData` **531** OK | Titel **„Grafik im Popup“**; Listen leer; **Pfeil links** → zurück | Titel + Dismiss **F20-OPERATOR**; Listen **UNKNOWN** |
| **Popup-Listen** (**532**) mit IMAGEDATA (Host-Raw-Frame) | `raw_etch_send` / `set_phone_menu` **ok** | keine sichtbaren Zeilen/Icons | **WIRE ohne HU-Liste** |
| **Apps** Toolbar / **State 11** | Massen-`setData` + `focusEvent` **6→11**; viele `_result_rhmi_setData` | **„Apps“** + **Pfeil links** (Shelf/Overlay), **keine** 5-Spalten-Listen | Titel-Chrome **OPERATOR**; App-Switcher **UNKNOWN** |
| **Aktionen** Desk · **State 18** (nach Apps-Batch) | **569/570** per `set_phone_menu`, **180=18**, ACK **241**, `focusEvent` **6→18**, `rhmi_setState(18)` | Schwarzes Popup **„Aktionen“** (nur Titel-Chrome); **Pfeil links** → darunter liegendes schwarzes **„Apps“**-Popup (gleiches Muster) | **F20-OPERATOR**; **Overlay-Stack** (§5.1) |
| **Apps-Tap** (ohne `targetModel` **168**) | `rhmi_onActionEvent` (**198/238**-Klasse) in AM-Log; **kein** `setData(168,11)` im Tap-Kontext | kein sichtbarer Wechsel vor Host-Füllung | **Lücke bestätigt** (s. §5) |
| **PiDrive Toolbar-Taps** | viele `onActionEvent` ↔ `rhmi_ackActionEvent` in Menü-Export **54** | verzögert/partielle Metadaten (**FM Sender 1**), Quellen oft **ohne** Listensicht | **WIRE-MEASURED** ACK-Kette; **HU PARTIAL** |
| **Path A State 24** (Toolbar IMAGEID, Cover, Tooltips) | unverändert gültig seit 28.12. | in dieser Session nicht neu kalibriert | **F20-MEASURED** (scoped 28.12., §8) |

**Fazit:** **0.4.2** ist am F20 **betriebsstabil** (READY, Debug-RPC, PiDrive/E22-Profile). Sichtbare **Shelf-/Popup-Chrome** (Titel + Zurück) reagiert auf **String-`setData`** und **Focus/Popup-Events**. Die **OEM-Mehrspalten-Flächen** (Apps **11**, Popup-Listen **13**) und **Toolbar→State-Wechsel** per **Combined Action** sind **methodisch unvollständig** in der App und **am HU nicht als gefüllte Listen** beobachtet.

---

## 2. Ablauf (Operator + Host)

1. **PiDrive** (`id5-pidrive-basic-rhmi`): Menü registriert, Debug-Kanal offen, Handle **22**.
2. **Toolbar / Quellen / Medien:** Taps erzeugen Wire (Actions, teils ACK); Operator: oft **keine** sofortige UI-Änderung, später **blaue Cover-Fläche + „FM Sender 1“** (Path-A-Metadaten **verzögert**), **Quellen** ohne sichtbare Liste. HU-Fotos in §2.1.
3. Profilwechsel auf **E22** (`id5-spotify-basic-rhmi`) als Referenz; gleicher Handle-Typ, Bootstrap `setData` + `triggerEvent` **6→24**.
4. **Ad-hoc Debug-RPC** (Research-Host über VPN):
   - **Popup A:** `rhmi_trigger_event eventId=1 popup=true` → leeres Overlay + Chrome; später Titel **531** + Listen-**532**-Frame + erneutes Popup → **Titel ja, Listen nein**.
   - **Apps-Füllung:** Titel/Spalten **511–514**, `rhmi_set_phone_menu` auf **515,517,519,521,523**, `setData` **168=11**, `focusEvent` **6→11** → Operator: **„Apps“ + Pfeil links** (keine Spalten).
5. Session-Ende: **Senden** / Inbox auf Research-Host; Fahrt beendet (~16:23 Ortszeit letzter Status).
6. **Desk-Nachzug** (Debug-Kanal noch offen, E22 Handle **21**/**22**, ~**16:51**): erneut **Apps**-Batch (**168→11**, ACK **238**), danach **Aktionen** (**180→18**, **569/570**, ACK **241**). Operator: oben **Aktionen**-Shelf schwarz/leer; **Zurück** zeigt nicht State **24**, sondern das zuvor erzwungene **Apps**-Shelf (ebenfalls schwarz/leer).

### 2.1 HU-Fotos

Die Aufnahmen um **15:56** zeigen die **Audio-Shell** von PiDrive, nicht das Popup-Overlay (§4) und nicht den Apps-Switcher (§5). Die Aufnahme um **16:52** zeigt die Überschrift **Aktionen**, einen roten Pfeil links und eine leere Fläche. Der rote Pfeil sitzt in der Inhaltsfläche.

| HU | Datei | Sichtbar |
|----|--------|----------|
| 15:56 | [PiDrive Lab · DEMO](../basic/screenshots/f20-field-20261229-hu-1556-pidrive-lab-demo.jpg) | Kopfzeile `FM · FM · DEMO · 91.0 MHz`, Zeile `PiDrive Lab · DEMO` mit kleinem blauen Quadrat |
| 15:56 | [FM Sender 1](../basic/screenshots/f20-field-20261229-hu-1556-fm-sender-1-cover.jpg) | Großes blaues Cover, Beschriftung `FM Sender 1` |
| 16:52 | [Aktionen](../basic/screenshots/f20-field-20261229-hu-1652-aktionen.jpg) | Überschrift `Aktionen`, roter Pfeil links, leere Fläche, Statuszeile `ANTENNE 16:52` |

![15:56 PiDrive Lab DEMO](../basic/screenshots/f20-field-20261229-hu-1556-pidrive-lab-demo.jpg)

![15:56 FM Sender 1 Cover](../basic/screenshots/f20-field-20261229-hu-1556-fm-sender-1-cover.jpg)

![16:52 Aktionen](../basic/screenshots/f20-field-20261229-hu-1652-aktionen.jpg)

Die Cover-Aufnahme belegt die im Ablauf genannte **verzögerte** Metadaten-/Cover-Anzeige. Sie belegt keine gefüllte Quellenliste und kein Popup.

Die Aufnahme **16:52** zeigt keine Zeilen unter `Aktionen`. Sie zeigt weder den Popup-Titel **„Grafik im Popup“** noch die Überschrift **„Apps“** und keine fünf Spalten. Die Operator-Zeile zu **„Apps“** in §1 und §5 bleibt eine Chat-Beobachtung.

---

## 3. Evidenz (Inbox, nicht in Git)

Basis: `~/idrive-lab/inbox/`

| Artefakt | Inhalt |
|----------|--------|
| `basic-status/status-20261229-145318Z.json` (und Folge) | **0.4.2**, **AUTHENTICATED**, OnePlus 12 |
| `basic-status/status-20261229-152303Z.json` | nach Ausstieg **WAITING_CAR** / Tunnel `no_port` |
| `basic-menu/run-1798556031207-53-…` | PiDrive **53**: `am_create` **MALFORMED**, RHMI **OFF** |
| `basic-menu/run-1798556229839-54-…` (und Duplikate **54**) | PiDrive **READY** **22**, `VIEW_OPENED` / `SPINNER` / `CONTROLS_WORK`, intensive **ack**-Kette |
| `basic-menu/run-1798556786364-55-…` … `run-1798557778800-55-…` | E22 **55**, **READY** **22**, Debug-`setData`/`triggerEvent`-Steps im Export (Popup/Apps-RPC) |
| Chat / AM-Zwischenexporte (29.12.) | Korrelation **16:06** Menü-open, **16:08–16:13** Popup, **16:16** Apps-Batch, **16:16:57** Dismiss |

**Handle:** durchgehend **22** in der Hauptsession (E22-Lauf **55**).

**Open-Verhalten (Profil):** `focus.json` → `focusEventId=6`, `stateId=24` (Shell), nicht **11**.

---

## 4. Popup Overlay State **13**

| Schritt | Mechanismus | Operator |
|---------|-------------|----------|
| Öffnen | `popupEvent` **1**, `arg0=true` | Overlay mit **Pfeil links** |
| Titel | `rhmi_setData` Modell **531** | **„Grafik im Popup“** über leerem Bereich |
| Listen | `raListModel` **532/533** (DESCRIPTION) | **leer** (auch nach Host-`phone_menu` + optional IMAGEDATA-Export) |
| Schließen | HU **Pfeil links** | zurück ins **Menü** / Shell |

**DESCRIPTION-FACT:** `popupHmiState` **13** hat **kein** `raImageModel`-Widget; „Grafik im Popup“ ≠ Cover **456**. Große Bilder gehören zur **audioHmiState 24**-Shell (historisch **MEASURED** mit Cover-Tests).

**Epistemik:** Overlay-**Chrome** + **Titel-String** am F20 **beobachtet**; **Popup-Listen** und **IMAGEDATA in Zellen** **F20 FIELD UNKNOWN**.

---

## 5. Apps · `hmiState` **11**

**DESCRIPTION-FACT (Toolbar Apps):**

- `raAction` **198** / Select **238** → `hmiAction` → `targetModel` **168** (`raIntModel`).
- Normative Kette ([E22-ACTION-RESEARCH](../basic/E22-ACTION-RESEARCH.md)):  
  `setData(168 → 11)` → `rhmi_ackActionEvent(..., confirmId=1)` → HU zeigt **App-Switcher**.

**Was Basic 0.4.2 tut:** Bei Toolbar-Taps `RhmiId5MenuLab.destinationFor` + **ACK** + `RhmiMultimediaPublisher` (Listen **515…523** im Snapshot), **ohne** zuverlässiges **`setData` auf 168/172/176/180** vor ACK.

**Was der Host-Feldversuch tat:** Listen/Titel befüllt + `setData(168,"11")` + `focusEvent 6→11`.

**Operator:** **„Apps“**-Überschrift mit **Zurück-Pfeil** — analog Popup-Chrome, **nicht** die fünf OEM-Listen nebeneinander.

**HU-Foto 16:52** (§2.1): sichtbare Überschrift **„Aktionen“**, roter Pfeil links, leere Fläche. Das Foto zeigt die Apps-Überschrift nicht.

**Epistemik:** **Viel `setData` WIRE-MEASURED** (~70 TX um **16:16:31–35**); **HU App-Switcher-Inhalt UNKNOWN/REJECTED** für diesen Methodenmix.

### 5.1 Aktionen · `hmiState` **18** (Desk-Nachzug)

**DESCRIPTION-FACT:** Toolbar **Aktionen** → `combinedAction` mit `targetModel` **180** → State **18**; Titelleiste **569**, Liste **570** (Custom Actions, 3-Spalten — s. [28.12. §11–12](lab-results-20261228-f20-basic-state24-menu-lab-field.md)).

**Desk-Versuch:** Wie §2 Schritt 6 — `set_phone_menu` auf **570** (Phone-Menu-Encoder, nicht Custom-Actions-**57,0,\***), plus **`rhmi_setState(18)`** nach ACK.

**Operator:** Nur **Titel-Chrome „Aktionen“** auf schwarzem/leerem Körper. **Pfeil links** schließt nicht in die Audio-Shell **24**, sondern deckt das **frühere Apps-Overlay** (**511**-Titel) auf — gleiches leeres Shelf-Muster.

**Interpretation (INFERENCE, konsistent mit Wire):** Zwei aufeinander gestapelte **Shelf-/Popup-Hüllen** (Apps dann Aktionen), jeweils mit **String-Titel** aber **ohne gerenderte Listenzeilen** — passt zu fehlendem/falschem List-Encoding (**515…523** / **570**) und zu Navigation per **`setState`/`focusEvent`** statt vollständiger OEM-**Combined-Action**-Kette. **Kein** Beleg, dass **570**-Text bei **aktivem State 18** sichtbar wäre, wenn der Encoder stimmte (weiter **UNKNOWN** bis gezielter F20-Test mit **CustomActions**-Frames).

---

## 6. PiDrive vs. E22 (diese Fahrt)

| Aspekt | PiDrive `id5-pidrive-basic-rhmi` | E22 `id5-spotify-basic-rhmi` |
|--------|----------------------------------|------------------------------|
| Registrierung | **READY** (nach Retry) | **READY** |
| ACK bei Toolbar | Menü-Export **54**: **viele** `rhmi_ackActionEvent` | AM-Kurzlog: viele `onActionEvent`, **ACK nicht** in Steps-Liste (Timeline ggf. unvollständig im Export) |
| Operator Shell | verzögerte **FM-/Cover**-Anzeige; Quellen/Medien schwach sichtbar | Referenzprofil; Popup/Apps-Versuche |
| Capability-Lab-Missionen | **SETSTATE-VERIFY**, E22-ACK-Vergleich, Diagnose-Missionen **nicht** abgeschlossen | gleich |

PiDrive **Executor / Journal** (0.4.2) war **nicht** Gegenstand der Operator-Checkliste an diesem Nachmittag; Bewertung stützt sich auf **Menü-Export + Debug-RPC + Operator-Meldungen**.

---

## 7. Debug-RPC & Host (Cursor)

| RPC | Ergebnis |
|-----|----------|
| `rhmi_trigger_event` Popup **1** | `ok`, `rhmiPhase=READY` |
| `rhmi_set_data` **531** | Titel am HU sichtbar |
| `rhmi_set_phone_menu` **532** + Raw-Frame mit Icon | `ok`, **keine** HU-Liste |
| Apps-Batch **511–523**, **168**, `focusEvent` **6→11** | `ok`, Operator nur Titel-Chrome |
| Desk: **Aktionen** **569/570**, **180=18**, ACK **241**, `setState(18)` | `ok`, Operator: **Aktionen**-Shelf leer; **Zurück** → **Apps**-Shelf leer (Stack) |
| Nebenwirkung | `set_phone_menu` triggert **Shell-Republish** (viele **447/445/464…** TX) — erwartbar |

**Hinweis Desk:** Für Popup-Listen-IMAGEDATA wurde am Research-Host kurz `RHMI_ICON_B64` im Gradle-Export `exportPhoneMenuFromEnv` ergänzt (Wire-Hilfe, **kein** neues HU-MEASURED).

---

## 8. Abgrenzung zu 28.12.2026 (Path A)

Die folgenden Claims bleiben durch [lab-results-20261228-…](lab-results-20261228-f20-basic-state24-menu-lab-field.md) **F20-MEASURED** (scoped):

- Toolbar **IMAGEID** **465–475** @ **State 24**
- Tooltips **464–474**, Shell-Strings **447/445/446**, Cover **456**
- Listen-**Text** auf **515** o. ä. **wenn** Operator Listen sah (28.12.); **29.12.** Apps/Popup-Listen **nicht** gleichwertig bestätigt

**29.12.** ergänzt: **Popup-/Apps-Chrome** und **Combined-Action-Lücke** — kein Widerspruch zu State-24-Toolbar.

---

## 9. Software-Befunde (0.4.2 → 0.4.3)

| Priorität | Änderung | Status nach Desk-Session |
|-----------|----------|-------------------------|
| **P0** | Vor ACK `setData(targetModel, stateId)` (**168/172/176/180** → **11/16/12/18**) | **implementiert** in `AmMenuClient` (noch **nicht** F20-MEASURED) |
| **P0** | Listen **515…523 / 554 / 530 / 570** als Tabellen-Encoder, nicht Phone-Menu | **implementiert** (`Id5ListWire`) |
| **P0** | Listen-`onActionEvent` ohne **handle** → ACK (**299/315/334** …) | **implementiert** (Ack-Gate) |
| **P0** | Debug `rhmi_ack_action` + `targetModelId`/`targetStateId` (war schon im Debug-Pfad) | unverändert dokumentieren |
| **P1** | PiDrive: expliziter **Focus** auf Beschreibungs-`hmiState` bei Screen-Wechsel (Quellen **11** / Medien **16**), falls Feld weiter **LIST_NOT_VISIBLE** |
| **P1** | Popup-Missionen: getrennte Evidenz **Titel (531)** vs. **Listen (532/533)**; ggf. `LIST_COLUMNWIDTH` / Encoder **57,100,\*** |
| **P2** | AM-Menü-Export: `rhmi_ackActionEvent` konsistent in **steps** für E22-Läufe (Transparenz) |
| **P2** | Feldmissions **SETSTATE-VERIFY**, **FS-0** Mirror, **E22-ACK-001** nach P0 |

---

## 10. Nächste Schritte (Desk / nächste Fahrt)

1. **Implementieren & Dist 0.4.3:** Combined-Action-`targetModel` vor ACK (E22 + PiDrive-Bindings prüfen).
2. **7T/Sim:** Regression `RhmiId5MenuLabTest` + ACK-Integrationstest.
3. **F20:** Ein Tap **Apps** mit neuer APK — Operator: **5 Spalten** ja/nein; ein Tap **Quellen** PiDrive mit Journal.
4. Inbox-Bundle **`basic-menu/run-1798557778800-55-…`** als Referenz für Debug-Korrelation behalten.

---

## 11. Klassifikations-Legende (dieser Bericht)

- **F20-MEASURED:** scoped HU-Beobachtung mit klarer Repro (oder Verweis auf prior lab-results).
- **F20-OPERATOR:** mündlich/chat in dieser Session. Popup-Titel und die **Apps**-Überschrift sind nicht fotografiert. **PiDrive-Shell 15:56** und **leere Aktionen-Fläche 16:52** ([PR #31](https://github.com/MPunktBPunkt/iDriveLab/pull/31)) sind in §2.1 fotografiert.
- **WIRE-MEASURED:** TX/RX/Inbox ohne HU-Sicht.
- **UNKNOWN:** bewusst offen.
- **REJECTED:** erwarteter Effekt ausblieb trotz Wire.

---

## 12. Session-Gesamtauswertung (Fahrt + Desk)

| Phase | Ergebnis |
|-------|----------|
| **Fahrt · PiDrive/E22** | **READY**, Path-A-Shell teils sichtbar; Toolbar-Ziele ohne vollständige OEM-Kette |
| **Foto 16:52 · PR #31** | **F20-MEASURED (scoped):** State-**18**-Chrome (**569** „Aktionen“), Zurück-Pfeil, **keine Listenzeilen** auf **570** |
| **Desk ~16:51–17:01** | Host erzwang Navigation per Debug; **Durchsuchen**-Seite öffnet, Inhalt/Selektion scheitern an Encoder + fehlenden Listen-ACKs |
| **AM-Log Desk** | Viele `rhmi_onActionEvent` (**16:53–16:59**) **ohne** `rhmi_ackActionEvent` → Zeilenwahl blockiert |

**PR #31** schließt die Lücke „Aktionen nur mündlich“: das HU-Bild bestätigt **Shelf-Titel**, widerlegt **gefüllte Custom-Actions-Liste** unter 0.4.2 + Host-`set_phone_menu` auf **570**.

---

## 13. Wie Inhalte in die Fenster kommen (OEM-Kette)

Normativ ([E22-ACTION-RESEARCH](../basic/E22-ACTION-RESEARCH.md), AAIdrive-Referenz):

1. **Menüpunkt / Toolbar** → `rhmi_onActionEvent` (**198/238** Apps, **201/239** Durchsuchen, **204/240** Queue, **207/241** Aktionen).
2. **`rhmi_setData(raIntModel, hmiStateId)`** — **168→11**, **172→16**, **176→12**, **180→18**.
3. **`rhmi_ackActionEvent(..., confirmId=1)`** → HU wechselt in den Ziel-**`hmiState`** (neue Seite).
4. **`rhmi_setData` auf `raListModel`** mit **layout-spezifischer Tabelle** + Titel-Strings (**511/550/524/569** …).

| Fenster | State | Titel | Liste(n) | Wire-Encoder (DESCRIPTION) |
|---------|-------|-------|----------|----------------------------|
| **Apps** | **11** | **511** (+ **513/514**) | **515–523** | App-Switcher (**3 Spalten**) |
| **Durchsuchen** | **16** | **550** | **554** | **`57,100,*`** → Custom-Actions-Zellen |
| **Warteschlange** | **12** | **524** | **530** | **`57,100,*`** |
| **Aktionen** | **18** | **569** | **570** | **`57,0,*`** |
| **Popup A** | **13** | **531** | **532/533** | eigenes Overlay (nicht Toolbar-**combinedAction**) |

**0.4.2-Lücke:** Schritt **2** fehlte in der App; Schritt **4** nutzte oft **Phone-Menu**-Encoder statt Tabellen → leere Körper trotz Titel (**16:52**).

**Produktpfad ab 0.4.3 (`versionCode` 98, `main`):** `AmMenuClient` setzt **combinedAction**-`targetModel` vor ACK (E22 + PiDrive); `RhmiMultimediaShell` sendet Listen als **`dataTables`** (`Id5ListWire` / App-Switcher bzw. Custom-Actions); Listen-**`onActionEvent`** ohne **handle** werden bei Reference-Profilen geackt (`confirmId=1` inkl. **315/334**); **`listIndex`** aus dem Action-Event setzt die Zeile vor **SelectAction**.

**Zeilenwahl:** Nach ACK muss die App **SelectAction** (**315→554**, **334→570**, **272→515** …) bestätigen und optional Metadaten (**447/445**) setzen — ohne ACK reagiert die HU nicht (Desk-Log).

### 13.1 Demo-Inhalte (0.4.3 — erwartetes HU-Verhalten)

| Profil | Seite | Listen | Inhalt (wählbar) |
|--------|-------|--------|------------------|
| **E22** | Apps | **515–523** | je 10 Zeilen `App n (Spalte)` |
| **E22** | Durchsuchen | **554** | `Bibliothek 1…10` |
| **E22** | Warteschlange | **530** | `Titel 1…10` (ohne „Nächster“-Label) |
| **E22** | Aktionen | **570** | `Aktion 1…10` |
| **PiDrive** | Quellen | **515** | FM, DAB, Webradio, MP3, Airband, Scanner |
| **PiDrive** | Medien | **554** | quellabhängig (z. B. `FM Sender 1…4`, Webradio-Sender, MP3-Titel mit Cover) |
| **PiDrive** | Aktionen | **570** | Suchlauf/Genre/Scan + Lab-Probes (Popup, Statusleiste, …) |
| **PiDrive** | Warteschlange | **530** | Zurück · aktueller Titel · Weiter (Titelwechsel in der Quelle) |
| **PiDrive** | Diagnose | **517** | Capability-Lab-Einträge |
| **PiDrive** | PiDrive | **519** | Advanced-Lab-Einträge |

---

*Bericht erstellt aus Inbox-Artefakten, AM-Exports und Operator-Chat 29.12.2026; §13.1 beschreibt Dist **0.4.3** — Feldnachweis Listenkörper steht noch aus; keine PKCS#7-/SAS-Rohdaten.*