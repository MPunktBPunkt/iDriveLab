# F20 — iDrive Basic 0.6.1 Menü-Diagnose · Fahrerprofil (Versuch 75)

**Datum:** 2027-01-01 (lokal ~16:08–16:10 Europe/Berlin)  
**APK:** `0.6.1` / `versionCode` 110 (`lab.idrive.basic`)  
**Gerät:** OnePlus CPH2581 (Android SDK 37)  
**Fahrzeug:** F20-Feld (Bluetooth-Tunnel, SAS Spotify-Profil)  
**Profil (Menü-Tab):** `id5-fahrerprofil-basic-rhmi` · Launch `F20` · Policy `BASIC_LAB`  
**RHMI:** Handle 22 · Phase `READY` · State **24** (`focusEventId` 6) · DESCRIPTION **92085** B (Cache-Hits)

**Quellen (Research-Host-Inbox, nicht im Repo):**

| Artefakt | Pfad |
|----------|------|
| Verbindungs-Diagnose (nach Lauf) | `~/idrive-lab/inbox/basic-status/status-20270101-151253Z.json` (auch `…151120Z.json`) |
| Menü-Export Versuch 75 | `~/idrive-lab/inbox/basic-menu/run-1798816206137-75-8d188852-3cff-410f-a6b7-5ba715f628d3.json` |

**Zeitlicher Kontext am 01.01. (gleiche APK-Session):** PiDrive **#74** zweimal exportiert (`run-…5007331-74-…` und `run-…6091671-74-…`, identische Wire-Kennzahlen) · dazwischen/danach Status von 15:48 (`144821Z`, Menü noch `OFF`) über 16:11/16:12 (`151120Z`/`151253Z`, Fahrerprofil **READY**).

**Dauer Versuch 75:** ~70,3 s · Abbruch `EXPORT_SNAPSHOT` · App-Fehlerliste leer · `droppedEvents=0`.

---

## Kurzfazit

Fahrerprofil-Menü unter **0.6.1** am F20: **REGISTRIERT + READY**, CDS-Live dominiert das Wire-Log (**447/451/455/456**), Toolbar-Aktionen werden **vollständig geACKt** (19/19). Verhalten entspricht der Architektur in [FAHRERPROFIL.md](../basic/FAHRERPROFIL.md) (`shellBindings=false`, kein Browse/Warteschlange):

1. **Keine** Navigation auf Spotify-Shell-Modelle **168/172/176/180** — erwartet für Fahrerprofil, nicht wie PiDrive Versuch **74**.
2. **Toolbar 201/204/207:** ACK + erneute CDS-`setData` auf Dashboard-Modellen (**451** Cover, **447** Textzeilen, **455/456** G-Kraft), **kein** Screen-Wechsel.
3. **198 (Quellen):** nur ACK — **kein** Popup (**531/532**, `triggerEvent` **1**) — korrekt, weil kein `RhmiMultimediaShell`/Quellen-Popup im Fahrerprofil-Profil.
4. **Shuffle/Repeat (242/243, 210/213):** nur ACK + laufende CDS-Updates; **kein** erneutes `setData` auf **473/475** nach dem Ereignis (**F2-kompatibel**).
5. **Keine** Listen-Aktionen **277/278/329** in dieser Session — Listen-Paging/`listIndex` hier **nicht** getestet.
6. Gemeinsame Export-Lücken mit PiDrive **74:** **`confirmId`** und **`listIndex`** fehlen nur im **Menü-Export** (`MenuTrace`), nicht zwingend auf der Leitung — Korrektur **0.6.2** B5/B7a. **0× `rhmi_setProperty`** (Listen A5, Ziel **0.6.2b**).
7. **G-Kraft auf 456 (HU):** Stand-Foto 2027-01-01 ~16:11 — Bild sichtbar; `EXP-FAHRERPROFIL-GMETER` für **456** = **HUMAN-OBSERVED** (Einheit/Skala in **0.6.2** B7b). Foto-Ablage: [screenshots/README](../basic/screenshots/README.md).

**Status-Snapshot (15:12:53Z, `status-20270101-151253Z`):** `AUTHENTICATED`, `menuHu` **READY** Handle **22**, Profil `id5-fahrerprofil-basic-rhmi`, CDS live (`consumption_sample` / `engine.RPMSpeed` im Event-Ring). Vorangegangener Snapshot `151120Z` (16:11 lokal) gleiches Profil **READY**.

---

## Vergleich PiDrive (#74) vs. Fahrerprofil (#75)

| Aspekt | PiDrive #74 | Fahrerprofil #75 |
|--------|-------------|------------------|
| RX `onActionEvent` | 50 | **19** (nur Toolbar) |
| Ohne ACK | **234** (2×) | **0** |
| Nav-`setData` 172/176/180 | ja | **nein** |
| **198** → Popup 531/532 | ja | **nein** (nur ACK) |
| Dominante TX-Modelle | Listen **524/569** … | **447, 451, 455, 456** |
| `stateId` im Export | (PiDrive State 24) | **24** (HMI-Event **11** → **24**) |

---

## Wire-Zusammenfassung (Timeline)

| Metrik | Wert |
|--------|------|
| Timeline-Einträge | 1525 |
| RX `rhmi_onActionEvent` | 19 |
| TX `rhmi_ackActionEvent` | 19 |
| TX `rhmi_setData` (nach modelId) | **456**×128, **455**×128, **447**×91, **451**×71, **463**×20, **636**×9, **637**×6, **445**×4, **446**×2, **462/452**×2 |
| TX `rhmi_setProperty` | 0 |
| `rhmi_triggerEvent` | 1× (Focus **6**, State **24** — Öffnen) |
| Preload vor erster Toolbar-Aktion (~7 s) | **447/445/446/462/463/451/452/636/637/455/456** |

---

## Toolbar-Chronologie (Operator)

| Offset | Aktion | Beobachtung (TX-Kette ~500 ms) |
|--------|--------|--------------------------------|
| +7 s | **238** Mark | ACK; **456/455** (G-Kraft), kein Popup |
| … | **239/240/241** Mark | ACK + CDS-Refresh |
| +16,4 s | **201** Druck | **`setData` 451** dann ACK; **447/455/456** — **kein** Browse **172** |
| +17,8 s | **204** Druck | **447** + **455/456** — **kein** Warteschlange **176** |
| +18,6 s | **207** Druck | **451** + **455/456** — **kein** Aktionen **180** |
| +18,9–20,1 s | **242/210/243/213** | Shuffle/Repeat: ACK, **463** nur im allgemeinen CDS-Takt |
| +21,1 s | **198** Druck | nur ACK — **kein** Quellen-Popup |

---

## Bezug Fahrerprofil-Feldziele (0.6.x / 0.6.1)

| Prüfpunkt | Kriterium | Auswertung #75 |
|-----------|-----------|----------------|
| RHMI READY, State 24 | Menü zeigt CDS-Zeilen (**447/445/446**) | Preload + fortlaufende **447**/**445**; HMI-11 → **24** |
| Kein PiDrive-Shell | Keine Demo-Listen **458**/Browse-Nav | **keine** Nav-Modelle **172/176/180** |
| Toolbar wie Spotify-Chrome | Mark/Press ACK, Drehen ohne Wiedergabe-Umschaltung | **242/243/210/213** ohne **473/475** nach Event |
| **198** ohne Shell | Kein FM/DAB-Popup | **PASS** (Wire) |
| G-Kraft **455/456** | [EXP-FAHRERPROFIL-GMETER](../basic/FIELD-VERIFY-RHMI-DYNAMIC-20270101.md) | Dauerhafte **455/456**-TX; HU-Foto **fehlt** in diesem Lauf |
| HU sichtbar | Drehzahl/Tank/Geschwindigkeit | **nicht** fotografiert (vgl. 31.12. HU-Fotos in [FAHRERPROFIL.md](../basic/FAHRERPROFIL.md)) |

---

## Empfohlene nächste Schritte

1. Kurzer **HU-Foto**-Block nach Toolbar-Drehung (wie 12:51/12:52) + gleicher Export — Abgleich Textzeile vs. **447/445/446**.
2. Export: **`confirmId=1`** und **`listIndex`** (falls später Fahrerprofil-Listen) — wie bei PiDrive **74**.
3. Optional: `rhmi_setProperty` nur relevant, wenn Fahrerprofil je Tabellen-Sichtbarkeit bekommt (derzeit CDS-only).

---

## Referenzen

- [lab-results-20270101-f20-basic-0.6.1-run74-diagnose.md](lab-results-20270101-f20-basic-0.6.1-run74-diagnose.md) — PiDrive #74  
- [lab-results-20270101-basic-0.6.1-part-a.md](lab-results-20270101-basic-0.6.1-part-a.md) — Desk-Stand 0.6.1  
- [FAHRERPROFIL.md](../basic/FAHRERPROFIL.md) — `shellBindings=false`, Modell-Mapping  
- `scripts/analyze-field-runs.py` — L0 (Schema `runs[].timeline` noch nicht voll unterstützt)