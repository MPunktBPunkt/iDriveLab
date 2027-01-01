# F20 — iDrive Basic 0.6.1 Menü-Diagnose (Versuch 74)

**Datum:** 2027-01-01 (lokal 15:48–15:50 Europe/Berlin)  
**APK:** `0.6.1` / `versionCode` 110 (`lab.idrive.basic`)  
**Gerät:** OnePlus CPH2581 (Android SDK 37)  
**Fahrzeug:** F20-Feld (Bluetooth-Tunnel, SAS Spotify-Profil)  
**Profil (Menü-Tab):** `id5-pidrive-basic-rhmi` · Launch `F20` · Policy `BASIC_LAB`  
**RHMI:** Handle 22 · Phase `READY` · Ressourcen DESCRIPTION/TEXTDB/IMAGEDB (Cache-Hits)

**Quellen (Research-Host-Inbox, nicht im Repo):**

| Artefakt | Pfad |
|----------|------|
| Verbindungs-Diagnose | `~/idrive-lab/inbox/basic-status/status-20270101-144821Z.json` |
| Menü-Export Versuch 74 | `~/idrive-lab/inbox/basic-menu/run-1798815007331-74-497c9721-0d2b-4094-9d96-f3eb5bd0c57b.json` |

Gleicher Zeitblock: Connection `AUTHENTICATED`, SAS `login_result=accepted`, Profil-Asset `secrets/sas-app-spotify.p7b`. Parallel war der **Vollbild-Tab** (`id5-mirror-lab`, RHMI Handle 21) einmal `READY` — nicht Teil dieses Menü-Versuchs.

**Dauer Versuch 74:** ~90,6 s · Abbruch `EXPORT_SNAPSHOT` · App-Fehlerliste leer · `droppedEvents=0`.

---

## Kurzfazit

Teil A **0.6.1** verbessert auf der Leitung: **Drücken vs. Markieren**, Toolbar-Navigation (**201→172**, **204→176**, **207→180**), **PiDrive-Quellen-Popup** nur bei **Druck 198**, **329** mit `success=false` wie in den Captures. Blocker für den geplanten Feldtest bleiben:

1. **`listIndex` fehlt im Export** bei allen 50 `rhmi_onActionEvent` — in **0.6.1** filtert `MenuTrace` den Decoder-Wert heraus (**Exportfehler**, kein Wire-Befund; AAIdrive sieht `args[1]` am selben F20). Ab **0.6.2** im Export.
2. **`confirmId` fehlt** in allen 48 `rhmi_ackActionEvent`-TX-Feldern — **Exportfehler** (`sendActionAck(…, confirmId = 1)` im Code; Etch-Frame unverändert). Ab **0.6.2** im Export.
3. **`rhmi_setProperty`:** 0× TX — Listen-Sichtbarkeit vor Tabellen (A5) weiterhin **nicht** sichtbar im Wire-Log.
4. **Aktion 234** (2× RX) **ohne ACK** — **geklärt:** `audioHmiState` 24 `playListAction` → XML **233** / Wire **234** (`playListAction` auf der Startseiten-Playlist). Fix in **0.6.2** (Parser B1 + ACK).
5. Export-Felder (`valueType`, `intValue`, Zeilen metadaten) in der Timeline noch **dünn** (A10 offen).

---

## Verbindung & SAS (`status-20270101-144821Z`)

| Prüfpunkt | Ergebnis |
|-----------|----------|
| App-Version | 0.6.1 (110) |
| Phase | `AUTHENTICATED` |
| SAS | `challenge` → `login_result accepted` · Strategie `kit_merge_external_app_p7b` |
| OEM-Paket | `de.bmw.connected.mobile20.row` |
| Menü-Tab (Snapshot) | Profil UI: `id5-fahrerprofil-basic-rhmi` · AM/RHMI `IDLE`/`OFF` (nicht der aktive PiDrive-Lauf) |
| Vollbild-Tab | `id5-mirror-lab` · RHMI `READY` Handle 21 · `mirror_cover` OK |

---

## Wire-Zusammenfassung (Timeline, Versuch 74)

| Metrik | Wert |
|--------|------|
| RX `rhmi_onActionEvent` | 50 |
| TX `rhmi_ackActionEvent` | 48 |
| Ohne ACK | **234** (2 Ereignisse) |
| TX `rhmi_setData` | 84 |
| TX `rhmi_setProperty` | 0 |
| Navigation `setData` (Modelle 168/172/176/180/302/331 …) | 201→**172**, 204→**176**, 207→**180**; 329→**331** (mehrfach) |
| Markieren **278** | 7× nur ACK, kein Navigations-`setData` |
| Drücken **277** | 5× ACK; **listIndex** überall `null` |
| Toolbar Shuffle/Repeat | **242/243** (Mark), **210/213** (Press): ACK, **kein** erneutes `setData` auf **473/475** nach dem Ereignis (nur Initial-Shell) → **F2-Verhalten erfüllt** |
| Quellen **198** | `setData` **531/532** + `triggerEvent` **1** + ACK (Popup State 13) |
| Erstes **238** | ~5,8 s nach Versuchsstart (Markierung), ACK, **kein** Popup-Trigger |

---

## Bezug Feldmessplan F1–F7 (0.6.1-Prompt)

| Schritt | Erfolgskriterium | Auswertung Export | Foto |
|---------|------------------|-------------------|------|
| **F1** | State 24, kein Popup beim Öffnen, 238 im Export | 238 mehrfach, nur ACK; kein Popup bei 238; **State 24 nicht** aus Timeline abgeleitet (kein Event-11-Spur in diesem Export) | fehlt |
| **F2** | Drehen schaltet nicht, nur ACKs | 242/243/210/213 ohne Shuffle/Repeat-`setData` nach Event | fehlt |
| **F3** | Warteschlange: State 12, Liste gefüllt | 204 → 176 + `setData` **524**; **kein** `setProperty`/Paging | fehlt |
| **F4** | Zeile 3: **277** + `listIndex=2` | **277** ohne Index → **nicht belegbar / vorauss. FAIL** | fehlt |
| **F5** | Durchsuchen State 16 | 201 → **172** belegt | fehlt |
| **F6** | Aktionen Zeile 2: **329** + Index | **329** 6× mit ACK **`success=false`**; **listIndex** fehlt | fehlt |
| **F7** | Beenden/Neu: ein AM-Eintrag | nicht Gegenstand dieses Exports | fehlt |

**Hinweis:** Ohne Fotos und ohne HU-Sicht-Notizen bleiben F1/F3 **teilweise offen**, auch wenn die TX-Kette plausibel ist.

---

## Auffällige Sequenz (Auszug)

1. Markieren Toolbar (**238**, **239**, **240**) — nur ACK.  
2. **198** Druck → Quellen-Popup (531/532, Event 1).  
3. **201** → Browse-Navigation (**172**).  
4. **204** → Warteschlange (**176**, Liste **524**).  
5. **278** (Mark) / **277** (Press) auf Warteschlange — ACKs, aber **kein listIndex**.  
6. **207** → Aktionen (**180**, **569**).  
7. **334**/**329**-Burst (Mark/Press Aktionenliste) — **329** mit `success=false`.  
8. Abschluss: erneutes Toolbar-Markieren (**238**–**240**).

---

## Empfohlene nächste Schritte (Desk)

1. **RX:** `listIndex` aus `rhmi_onActionEvent`-Args dekodieren und in Menü-Timeline schreiben (T11/Export); ggf. Feld-Check, ob HU bei Listen-Press überhaupt Index sendet.  
2. **ACK:** `confirmId=1` in TX-Feldern und Etch-Frame (Spec 0.6.1).  
3. **`rhmi_setProperty`** vor erster Tabelle je Liste (A5) + Export `valueType`.  
4. **234:** XML/Wire-Recherche — ACK-Regel oder Ignore mit Log.  
5. Wiederholung F1–F4 mit **Fotos** + frischem Export nach Fix (1)–(3).

---

## Referenzen

- [lab-results-20270101-basic-0.6.1-part-a.md](lab-results-20270101-basic-0.6.1-part-a.md) — Desk-Stand 0.6.1  
- `scripts/analyze-field-runs.py` — L0-Auswertung (noch nicht auf Timeline-Schema angepasst)