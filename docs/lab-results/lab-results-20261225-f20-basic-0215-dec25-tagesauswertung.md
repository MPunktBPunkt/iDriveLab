# F20 · iDrive Basic **0.2.15** — Tagesauswertung 25.12.2026 (E22 #35–#37 + Debug-Session)

**Zeitraum:** 25.12.2026, ca. 10:44–15:54 Ortszeit (Menü-Senden + Debug-RPC bis Session-Ende)  
**Gerät:** OnePlus 12 (**CPH2581**), Android SDK 36, Tunnel myBMW, SAS `secrets/sas-app-spotify.p7b`  
**Profil (normativ E22):** `id5-spotify-basic-rhmi` · `lab.idrive.basic` / `lab.idrive.basic.rhmi`  
**Referenz eingefroren:** [#34](lab-results-20261224-f20-basic-0212-run34-ready.md) (0.2.12, `CONTROLS_WORK=true`)  
**Vorgänger-Auswertung:** [#35 / 0.2.14](lab-results-20261225-f20-basic-0214-run35-e22-field.md)  
**Doku Debug:** [DEVELOPER-RHMI-DEBUG-CHANNEL](../basic/DEVELOPER-RHMI-DEBUG-CHANNEL.md)

**Repo:** `main` nach **7be960b** (0.2.15 Shell-Bindings); Nachreichung Protocol/Script siehe §7.

---

## 1. Kurzfassung der Erfolge

| Erfolg | Beleg | E22-Gate |
|--------|--------|----------|
| **0.2.15** behebt leere Shell-`setData` (#35 `shell_bindings_empty`) | #36/#37: TX `rhmi_setData` auf **447/445/456/455** in Timeline | **FIELD** (Wire) |
| RHMI-Bootstrap weiterhin stabil (CACHED + `initialize` OK) | Alle Runs `rhmiPhase=READY`, Handle **21** | FIELD |
| **Metadaten + Cover** per Debug-RPC auf HU sichtbar (Operator) | `hello world`, orangefarbenes Cover, Basic-Icon-Cover | **DEBUG** (Inhalt) |
| **Toolbar-Icons** nach IMAGEID-Restore (nicht JPEG auf 465–475) | `raw_etch_send` ×6 + Operator „Menü links wieder da“ | **DEBUG** |
| **Playlist 458** Wire OK | Battery-Script / `raw_etch_send`; Operator bestätigt RPC ok | **DEBUG** |
| **HU→Phone Actions** massiv vs. #35 ohne sichtbare Bedienung | #37-Export: **70×** `rhmi_onActionEvent`; Status-Log **20+** Events | **FIELD** (Matrix) |
| Diagnose-Snapshot nach Debug-Ende | `status-20261225-135430Z.json`: `menuHu.rhmiPhase=READY`, Steps **DONE** | FIELD |

**Noch offen (Operator / Produkt):**

- Assistent weiter **`SPINNER=true`**, **`CONTROLS_WORK=false`** (#37 — anders als #34).
- Playlist **458**: Icons und Zeilentext in Zeile 1–2 sichtbar (`iDrive Basic`, `hello world`); dritte Zeile ohne Icon. Spaltenencoding bleibt Protocol-Arbeit (§7).
- Einmalig **JPEG auf `imageIdModel` 465–475** geleert Toolbar — nur **IMAGEID** verwenden.

HU-Fotos 14:38–14:53: [§9](#9-hu-fotos).

---

## 2. Build- und Profilstände

| Build | `versionCode` | Inhalt relevant für den Tag |
|-------|---------------|-----------------------------|
| **0.2.14** | 65 | #35: reichhaltige `onActionEvent`, aber **keine** Shell-`setData` (Bindings leer) |
| **0.2.15** | 66 | Explizite ID5-Shell-IDs in `multimedia-shell-bindings.json` + Parser-Fallback |

ID5-Ressourcen unverändert zu #34 (SHA256-Präfixe): DESCRIPTION `8e1d0b21…`, TEXTDB `075b21ee…`, IMAGEDB `bb927bab…`.

---

## 3. Menü-Läufe (Senden-Export)

### 3.1 Run **#35** (0.2.14) — Passiv + frühe DEBUG-ACKs

| Feld | Wert |
|------|------|
| **Kanonischer Export** | `~/idrive-lab/inbox/basic-menu/run-1798196192571-35-895b6b57-6931-4e21-bbc2-2db1d069c20c.json` |
| `rhmiPhase` | READY · am=1 · rhmi=21 |
| Operator | VIEW_OPENED, **SPINNER**, **CONTROLS_WORK=false** |
| `onActionEvent` | **85** (Timeline) |
| DEBUG | 3× `rhmi_ackActionEvent` / `DEBUG_WIRE` (actionId **239**, **198** mit `confirmId=1`) |

Detailbericht: [lab-results-20261225-f20-basic-0214-run35-e22-field.md](lab-results-20261225-f20-basic-0214-run35-e22-field.md).

**HU-Antworten (typisch):** `_result_rhmi_*` mit **`resultKind=MISSING`** (28 B Void-Accept) auf Handler/ACK; keine `HU_EXCEPTION` in Export-`errors`.

---

### 3.2 Run **#36** (0.2.15) — erster Shell-Wire nach Fix

| Feld | Wert |
|------|------|
| **Export** | `~/idrive-lab/inbox/basic-menu/run-1798196611127-36-b78c5e27-5e2c-421b-a8a8-dc5a5b1c306e.json` |
| `presses` | 2 |
| Shell-`setData` (TX) | Modelle **447, 445, 456, 455** (je 2× in Timeline) |
| `onActionEvent` | **19** |
| Operator-Notiz | (leer) — Symbole/Titel-Teilbefund mündlich im Lab |

**Erfolg:** Erstmalig nachweisbarer **Shell-Publisher-Pfad** unter 0.2.15 (Gegenstück zu #35 ohne Model-TX).

---

### 3.3 Run **#37** (0.2.15) — Static/Lab-UI + lange Debug-Session

Zwei Exports desselben Laufzählers:

| Export | Dauer / Inhalt |
|--------|----------------|
| `run-1798205765397-37-9fe961a0-0d97-42a0-90b4-079bcb1d4a4f.json` | Kurz-Snapshot nach Open (~53 s), **4×** Shell-`setData`, 1× `onActionEvent` |
| **`run-1798206883663-37-99edd24c-262d-41ef-84c5-bd7c52e0f250.json`** | **Volltimeline** inkl. **56× DEBUG_HOST** |

**Operator (#37):** Kommentar *„Lab static shell mit blauem Hintergrund sichtbar“*; Assistent **SPINNER**, **CONTROLS_WORK=false** (wie #35, nicht wie #34).

**Voll-Export (#37 lang):**

- **70×** `rhmi_onActionEvent` (HU sendet Actions — Kontroll-Matrix aktiv).
- **56×** `DEBUG_WIRE` (`source=DEBUG_HOST`).
- **112×** TX `rhmi_setData` / **70×** RX `_result_rhmi_setData`.
- RX `resultKind`: **64× MISSING**, **6× MALFORMED** (siehe §4.3 — MALFORMED korreliert mit falschem Ressourcentyp auf Toolbar-ImageId-Modellen).

**Diagnose nach Übertragung:** `~/idrive-lab/inbox/basic-status/status-20261225-135430Z.json` — `connection.phase=AUTHENTICATED`, `menuHu.rhmiPhase=**READY**`, `rhmiHandle=21`, alle `rhmiSteps` **DONE**.

---

## 4. Debug-Session — Kommandos, Wirkung, HU-Antworten

**Voraussetzungen:** Debug-APK **0.2.15**, Modus **RPC** (+ **`RAW_ETCH`** für Base64-Frames), Transport **VPN** (z. B. Telefon `192.168.178.205:18765`) oder **SSH-Reverse-Forward** auf `127.0.0.1:18765`.  
**Host-Hilfen:** `scripts/rhmi-debug-cmd.sh`, `scripts/rhmi-debug-field-battery.sh` (Nachreichung im Repo).

Provenance in Export: `DEBUG_WIRE` + `source=DEBUG_HOST`. Basic bleibt einziger Etch-Writer zur HU.

### 4.1 JSON-RPC (Allowlist)

Format (eine Zeile JSON pro Nachricht):

```text
debug_auth → debug_auth_result { ok: true }
debug_command { id, command, source: "DEBUG_HOST", args }
debug_result { id, ok, error?, data? }
```

| Kommando (RPC `command`) | Typische `args` | Phone → HU | HU → Phone (beobachtet) |
|--------------------------|-----------------|------------|-------------------------|
| `rhmi_diagnose` | — | kein Wire | `debug_result.ok=true`, Session/Handle-Metadaten |
| `rhmi_shell_apply` | `trackIndex=1` oder `title` / `artist` / optional `imageBase64` | `rhmi_triggerEvent` (6/24) + `rhmi_setData` Strings/JPEG an Shell-Modelle (**447, 445, 456, 455**, …) | `_result_rhmi_setData` **MISSING** (28 B); Operator: **Titel „hello world“**, **orange** / Icon-Cover sichtbar |
| `rhmi_shell_publish` | — | erneutes Pushen des Shell-Snapshots | wie `setData` |
| `rhmi_trigger_event` | `handle=21`, `eventId=6`, `stateId=24` | `rhmi_triggerEvent` | `_result_rhmi_triggerEvent` **MISSING** |
| `rhmi_set_data` | `handle`, `modelId`, `text` | `rhmi_setData` String | `_result_rhmi_setData` **MISSING** (Text-Modelle **449, 446, 444** probiert) |
| `rhmi_set_data_image` | `handle`, `modelId`, `imageBase64` | `rhmi_setData` `IMAGEDATA` | **MISSING** auf **454, 457, 456, 455**; **MALFORMED** wenn fälschlich auf **465–475** |
| `raw_etch_send` | `frameBase64` | fertiger Etch-Frame (`session.send`) | `_result_rhmi_setData` je nach Frame |

**Wichtig:** `resultKind=MISSING` auf `_result_rhmi_setData` / `_result_rhmi_triggerEvent` ist am F20 der **normale Void-Accept** (kein Fehlschlag der TX).

### 4.2 `raw_etch_send` — Battery / Toolbar / Playlist (0.2.15)

Ausgeführt über `scripts/rhmi-debug-field-battery.sh <host> <token>` (Frames aus Gradle-Test `RhmiImageIdWireTest`):

| Schritt | Wire-Inhalt | Modelle | Operator / Log |
|---------|-------------|---------|----------------|
| Toolbar-Restore | `rhmi_setData` **IMAGEID** (nicht JPEG) | **465→154, 467→155, 469→156, 471→157, 473→158, 475→159** | RPC **ok** ×6; Toolbar-Symbole wieder sichtbar |
| Playlist | `RHMIDataTable` auf **458** | Zeilen-Payload (Menü-/Playlist-Experiment) | RPC **ok**; Liste links zurück, **Text** noch unvollständig |
| State öffnen | `rhmi_triggerEvent` | event **6**, state **24** | **ok** |
| Shell | `rhmi_shell_apply` / `rhmi_shell_publish` | Demo-Metadaten | **ok** |

**Fehler vermieden:** `rhmi_set_data_image` auf **465–475** löscht Toolbar (Typ **imageIdModel** — nur **IMAGEID**).

### 4.3 Aggregat aus Run-#37-Vollexport (`99edd24c-…`)

| DEBUG/RPC-Pfad | Anzahl (DEBUG_WIRE → TX) |
|----------------|--------------------------|
| `RAW_ETCH` | **14** |
| `rhmi_setData` → **447** (track) | **7** |
| `rhmi_setData` → **445** (artist) | **7** |
| `rhmi_setData` → **456** (cover groß) | **7** |
| `rhmi_setData` → **455** (cover klein) | **7** |
| `rhmi_triggerEvent` (event **6**) | **3** |
| Einzelversuche | **449, 446, 444, 454, 457**, je 1×; Toolbar **465, 467, 469, 471, 473, 475** je 1× |

**Menü-Tab-Textexport** (nach Session-Ende, ~14:42–14:53): Bootstrap-`measurements` vollständig OK; Log mit vielen `_result_rhmi_setData` und **`rhmi_onActionEvent`**-Bursts; Statuszeile `rhmi=OFF` / `rhmi=-` **nicht** als Wire-Ausfall werten (Post-Close-Snapshot, siehe #35-Doku).

---

## 5. Vergleich #34 / #35 / #37

| | **#34** (Referenz) | **#35** (0.2.14) | **#37** (0.2.15 + Debug) |
|--|-------------------|------------------|---------------------------|
| Shell `setData` | (0.2.12 Publisher) | **fehlend** (Bindings) | **ja** (447/445/456/455) |
| `onActionEvent` | 9 | 85 | 70 (+ längere HU-Bedienung) |
| Operator Bedienung | **CONTROLS_WORK=true** | false | false |
| Zentrum Inhalt | Metadata OK | Spinner | Static/blau + RPC-Text/Cover (**DEBUG**) |
| Playlist links | — | — | Icons ja; Text Zeile 1–2 sichtbar |

---

## 6. E22-Status (25.12.2026)

**Nachtrag abend:** Toolbar-Einzeldruck [#38](lab-results-20261225-f20-basic-0215-run38-e22-toolbar.md) — 6 Icons, `actionId` 198–213 / 238–243, `CONTROLS_WORK=true`. ACK (#39) offen.

**Nachtrag spät:** App-Lauf **39** = nur Einzeldruck Taste 1 (**238**), **kein** ACK —
[Klärung](lab-results-20261225-f20-basic-run39-einzeldruck-clarification.md).
Desk: [AAIdrive ↔ Basic Toolbar](lab-results-20261225-f20-e22-toolbar-aaidrive-basic-desk-correlation.md).

| ID | These | Status |
|----|--------|--------|
| E21e | Basic-Identität READY + View (#34) | **FIELD** (eingefroren) |
| E22 #35 | Action-Matrix unter Spinner | **FIELD** |
| E22 #36 | Shell-Wire nach 0.2.15 | **FIELD** |
| E22 #37 | Repro + Debug-Inhalt | **FIELD** (Wire) + **DEBUG** (Inhalt) |
| E24 | `CONTROLS_WORK` wie #34 | **FIELD** [#38](lab-results-20261225-f20-basic-0215-run38-e22-toolbar.md) (0.2.15 Toolbar) |
| Phase C | Playlist-Text + Custom-Zeilen-Icons | **in Arbeit** (Protocol) |

---

## 7. Repo-Nachreichung (mit diesem Push)

Lab-Protokoll für Debug/Forensik (ohne App-Version-Bump):

- `protocol/…/RhmiResourceWire.kt` — Etch `IMAGEID` / `IMAGEDATA` Zellen
- `protocol/…/RhmiDataTable.kt` — Phone-Menü (3 Spalten) + Audio-HMI-Playlist (10 Spalten, AAIdrive-`PlaylistItem`)
- `protocol/…/RhmiCalls.kt` — `rhmiSetDataValue`, `rhmiSetDataImageId`
- Tests + `scripts/rhmi-debug-field-battery.sh`

**Nachreichung 0.2.16 (Abend):** Profil **`id5-basic-lab`** + Telefon-UI statt nur Host-RPC — [Desk-Auswertung](lab-results-20261225-f20-id5-basic-lab-profile-0216.md), [CHANGELOG 0.2.16](../basic/CHANGELOG.md). E22 **#39** weiter unter **`id5-spotify-basic-rhmi`**.

**Nächster sinnvoller Schritt:** Feld #39 ACK ([E22](../basic/E22-ACTION-RESEARCH.md)); erster **`id5-basic-lab`**-Feldlauf mit Evidence + HU-Foto. DESCRIPTION: [ID5-DESCRIPTION-MAP](../basic/ID5-DESCRIPTION-MAP.md).

---

## 8. Artefakt-Index (Research-Host)

| Artefakt | Pfad |
|----------|------|
| #35 | `basic-menu/run-1798196192571-35-895b6b57-…json` |
| #36 | `basic-menu/run-1798196611127-36-b78c5e27-…json` |
| #37 kurz | `basic-menu/run-1798205765397-37-9fe961a0-…json` |
| **#37 Debug voll** | `basic-menu/run-1798206883663-37-99edd24c-…json` |
| Status | `basic-status/status-20261225-{105645,133741,135430}Z.json` |

**Sicherheit:** Debug-Token nur in der App rotieren — nicht in Repo/Chat archivieren.

---

## 9. HU-Fotos

Aufnahmen der F20-Anzeige am 25.12.2026, 14:38–14:53. Ablage:
[`docs/basic/screenshots/`](../basic/screenshots/).

| HU | Datei | Sichtbar |
|----|-------|----------|
| 14:38 | [Lab Static Shell](../basic/screenshots/f20-field-20261225-hu-1438-lab-static-shell.jpg) | Blaues Cover, Titel `Lab Static Shell`, Toolbar links. Passt zum Operator-Kommentar in #37. |
| 14:43 | [hello world + Cover](../basic/screenshots/f20-field-20261225-hu-1443-hello-world-cover.jpg) | Basic-Icon als Cover, Titel `hello world`, Toolbar links. Debug-Inhalt auf der HU. |
| 14:49 | [Lab Shell](../basic/screenshots/f20-field-20261225-hu-1449-lab-shell-cover.jpg) | Kopfzeile `Lab Shell`, Cover mit kleinem Overlay, `hello world` blass. |
| 14:53 | [Playlist-Icons](../basic/screenshots/f20-field-20261225-hu-1453-playlist-icons.jpg) | Liste links: Basic-Icon + `iDrive Basic`, blaues Cover + `hello world`, dritte Zeile `iDrive Basic` ohne Icon. |
| 14:53 | [Suchfokus](../basic/screenshots/f20-field-20261225-hu-1453-search-focus.jpg) | Native HU-Suchzeile fokussiert; übrige Toolbar-Icons sichtbar. Kein App-Erfolg. |

![14:38 Lab Static Shell](../basic/screenshots/f20-field-20261225-hu-1438-lab-static-shell.jpg)

![14:43 hello world und Basic-Cover](../basic/screenshots/f20-field-20261225-hu-1443-hello-world-cover.jpg)

![14:49 Lab Shell mit Cover](../basic/screenshots/f20-field-20261225-hu-1449-lab-shell-cover.jpg)

![14:53 Playlist mit Icons](../basic/screenshots/f20-field-20261225-hu-1453-playlist-icons.jpg)

![14:53 Suchzeile fokussiert](../basic/screenshots/f20-field-20261225-hu-1453-search-focus.jpg)