# F20 · iDrive Basic **0.4.3** — PiDrive Abend, Debug-RPC, Listen vs. Shell (29.12.2026)

**Datum:** 29.12.2026 (Abend, Europe/Berlin)  
**Fahrzeug:** BMW F20 (Connected)  
**Telefon:** OnePlus 12 · **APK:** **0.4.3** (`versionCode` **98**) · `lab.idrive.basic`  
**Launch:** `F20`  
**Profile:** `id5-pidrive-basic-rhmi` (primär), zwischendurch `id5-spotify-basic-rhmi` (E22-Referenz)  
**Debug-Kanal:** VPN **`192.168.178.205:18765`**, Token `-`, Modus **RPC**

**Vormittag/Nachmittag (0.4.2):** [lab-results-20261229-f20-basic-042-e22-pidrive-debug-field.md](lab-results-20261229-f20-basic-042-e22-pidrive-debug-field.md)

**Normativ:** [ID5-DESCRIPTION-MAP](../basic/ID5-DESCRIPTION-MAP.md) · [PIDRIVE-RHMI-PROFILE](../basic/PIDRIVE-RHMI-PROFILE.md) · [RHMI-OBSERVED-STATE-MACHINE](../basic/RHMI-OBSERVED-STATE-MACHINE.md)

---

## 1. Kernaussage

| Thema | Wire | HU (Operator) | Klassifikation |
|--------|------|---------------|----------------|
| **PiDrive Registrierung** | `REGISTERED`, `rhmi=READY`, Handle **21** | Menü öffnet | **WIRE-MEASURED** |
| **E22 Registrierung** | gleiches Muster, Handle **21/22** | Shell-Referenz | **WIRE-MEASURED** |
| **Popup A (13)** | `triggerEvent` **1**, `setData` **531** | Titel **„Grafik im Popup“**, Körper schwarz/leer; **Pfeil links** → Menü | **OPERATOR** + Wire |
| **Toolbar-Taps PiDrive** | `onActionEvent` → `setData` + `ackActionEvent` + Publisher-Stoß | Keine Browse-Liste **554**; Ansicht bleibt **Metadaten-Shell (24)** | **WIRE-MEASURED** / **HU REJECTED** (Listen) |
| **Medien / FM Sender 2 wählen** | **554** + **172→16** im TX | **Keine** Senderliste zum Antippen | **REJECTED** (Nav-UI) |
| **Shell-Metadaten 447/445** | Desk `shell_apply` / `setData` | **„FM Sender 2“**, **„PiDrive Lab · DEMO“** sichtbar | **F20-OPERATOR** |
| **Desk Vier-Wege-Test** | Focus **11/16/18/24**, `set_phone_menu` **515/554/570**, Titel-Strings | Operator-Rückmeldung zu **SICHTBAR/TEST**-Markern unvollständig; Shell-Texte wie oben | **WIRE-MEASURED**; Listen **UNKNOWN/REJECTED** |
| **Wire `MISSING` auf setData** | während HU in Nav-State **11/16/18**: `_result_rhmi_setData` **resultKind=MISSING** für Shell-Modelle **447+** | — | **WIRE-MEASURED** (State/Model-Mismatch) |

**Fazit:** **0.4.3** ist am F20 **betriebsstabil** (READY, ACK-Kette, Debug-RPC). **Path A (State 24, Strings/Cover)** bleibt der einzige zuverlässige **sichtbare** Pfad. **Navigations-`hmiState`s 11/16/18** mit **`raListModel`-Inhalt** sind am HU **nicht** als bedienbare Listen nachgewiesen — trotz vollem Publisher/Desk-`set_phone_menu`. Das ist **kein** reines Transportproblem; es blockiert den PiDrive-Minimalpfad *Quellen → Medien → Sender wählen*.

---

## 2. Ablauf (Abend)

1. **E22** `id5-spotify-basic-rhmi`: READY, ein Menü-Öffnen, Bootstrap `setData`/`triggerEvent` (Referenz).
2. **Popup A** per Desk-RPC: Titel sichtbar, Dismiss bestätigt.
3. **Profil PiDrive:** mehrere Öffnungen, Toolbar (Quellen/Medien), intensive ACK/`setData`-Bursts (**18:28–18:46**).
4. Operator: **Medien** zeigt **keine** Liste für **FM Sender 2**; UI springt gefühlt immer in **Metadatenansicht** (State-24-Mitte).
5. **Senden #58** + Desk-Probes **~17:46** / **~18:52** (Research-Host).
6. Korrelation **18:52:24** Desk-Batch, **18:52:28–30** zwei Toolbar-Taps im Menü-Log.

---

## 3. Warum „immer Metadatenansicht“

| Mechanismus | Effekt am HU |
|-------------|----------------|
| Menü-Open → **`focusEvent` 6→24** | Einstieg in **audioHmiState 24** (Cover + **447/445**) |
| Toolbar **Medien** → **`setData(172→16)`** + ACK + Publisher | Wire korrekt für Browse; **Liste 554** in State **16** **nicht sichtbar** |
| Jeder Tap → **`startMultimediaShell`** | Erneutes **`setData`** auf **447/445/446/456** → HU zeigt **Wiedergabe-Metadaten** |
| `handleListSelection` (intern) | Nach (hypothetischer) Zeilenwahl: Wechsel Richtung **Now Playing** — ohne Liste nicht erreichbar |

DESCRIPTION-FACT: Vollbild-Listen **515/554/570** gehören zu **`hmiState` 11/16/18**, **nicht** zur Mitte von **24** ([ID5-DESCRIPTION-MAP](../basic/ID5-DESCRIPTION-MAP.md)).

---

## 4. Desk-RPC (Research-Host)

Protokolle (Git):

- [docs/examples/f20-field-20261229-evening/desk-rpc-20261229-1746-pidrive-browse-test.json](../examples/f20-field-20261229-evening/desk-rpc-20261229-1746-pidrive-browse-test.json)
- [docs/examples/f20-field-20261229-evening/desk-rpc-20261229-1852-four-paths.json](../examples/f20-field-20261229-evening/desk-rpc-20261229-1852-four-paths.json)

**18:52 Vier-Wege-Marker:** `TEST Quellen|Medien|Aktionen HU-Test 18:52`, Listen **515/554/570**, Shell **SICHTBAR Sender 2** / **SICHTBAR Desk 18:52**, Album **ALBUM-Zeile …**, Playlist **458**.

---

## 5. Inbox (Host, nicht in Git)

| Artefakt | Inhalt |
|----------|--------|
| `basic-menu/run-1798566166374-58-….json` | **Senden #58**, PiDrive **0.4.3**, READY **21** |
| Weitere Läufe **54–57** (Journal-Snapshot) | PiDrive/E22-Wechsel, Debug-Schritte |
| `desk-rpc-20261229-*.json` | Duplikat der Desk-Probes unter `~/idrive-lab/inbox/basic-menu/` |

---

## 6. Software vs. Feld (0.4.3)

| Implementiert (Desk/`main`) | F20-Abend |
|-----------------------------|-----------|
| `setData(targetModel)` vor ACK (PiDrive **168/172/176/180** …) | **WIRE ja**, HU-Nav-Listen **nein** |
| `Id5ListWire` / `dataTables` im Snapshot | **WIRE ja**, HU-Zeilen **nein** |
| `listIndex` + SelectAction-ACK-Pfad | **nicht testbar** ohne sichtbare Liste |
| `rhmi_shell_apply` / **447/445** | **OPERATOR ja** (Titel **FM Sender 2**) |

---

## 7. Nächste Schritte (Desk)

1. **P0 F20:** Einzelmission nur **State 16 + 554** mit Custom-Actions-Encoder + ACK-Kette (ohne parallelen Shell-Republish), HU-Foto.
2. **Produkt:** PiDrive-Feld-UI optional **ohne** erzwungenes **172→16**, bis **16** gemessen — z. B. Wahl über **458** in **24**.
3. **`resultKind=MISSING`:** Journal filtern — keine Shell-**setData** in Nav-States senden, wenn HU dort Modelle nicht bindet.
4. **Capability Map:** Evidence an `media.state24.shell_metadata.apply`; neue **REJECTED**-Zeile Nav-Listen (dieser Bericht).

---

## 8. Gesamttag 29.12.2026

| Phase | APK | Ergebnis |
|-------|-----|----------|
| Fahrt + Fotos | **0.4.2** | READY; Popup/Apps-Chrome; **Aktionen** leer ([042](lab-results-20261229-f20-basic-042-e22-pidrive-debug-field.md)) |
| Abend | **0.4.3** | READY; **Shell-Metadaten** sichtbar; **Nav-Listen** blockieren PiDrive-Navigation |

---

*Erstellt aus Operator-Chat, Debug-RPC, Menü-Export #58 und Desk-Probes. Keine SAS-Rohdaten.*