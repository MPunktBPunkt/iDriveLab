# F20 · iDrive Basic **0.2.16.1** — Feldtag 26.12.2026

**Build:** `0.2.16.1` · OnePlus CPH2581 · SAS **AUTHENTICATED** (Status `status-20261226-112601Z.json`)  
**Inbox:** `~/idrive-lab/inbox/basic-menu/run-179828*.json` (9 Exports), `basic-status/status-20261226-*.json` (3×)

Normativ: [E22](../basic/E22-ACTION-RESEARCH.md) · [ID5-DESCRIPTION-MAP](../basic/ID5-DESCRIPTION-MAP.md) · [ID5-BASIC-LAB-PROFILE](../basic/ID5-BASIC-LAB-PROFILE.md)

---

## 1. Kurzfassung

| Versuch | Profil | `launch` | Ergebnis |
|---------|--------|----------|----------|
| **#41** | **`id5-basic-lab`** (neu) | `NORMAL` | **sofort `reference_unavailable`** — kein AM/RHMI, HU „nichts sichtbar“ (Operator) |
| **#40** | `id5-spotify-basic-rhmi` | `NORMAL` | **READY** h21 · **238/198** auf der Leitung · kein Feld-Kommentar |
| **#42** | `id5-spotify-basic-rhmi` (E22) | `F20` | **READY** h21 · Shell **`setData`** · Icons **1–3** getestet · **Debug-ACK** nur **238/198** · **kein Produkt-ACK** für **201/204** |

**Kanonischer #42-Export (vollständige Timeline):**  
`run-1798284689674-42-cc8a4f65-191e-42cc-9915-a6d1a93debb1.json`  
(Kommentar Operator: `notenzeichen` — umfasst zuvor Lupe + Notenliste in derselben Session.)

Die **sieben früheren #42-Uploads** sind Snapshots derselben Session (`startedAtMs=1798283914286`); nur Kommentar und Timeline-Länge unterscheiden sich. Für Auswertung **nur den letzten** verwenden; Duplikate nicht separat zählen.

---

## 2. #41 — `id5-basic-lab` schlägt fehl (erwartbarer Modus-Fehler)

**Export:** `run-1798283880492-41-2efda14b-c713-4271-86cb-4f083d3a0427.json`

```json
"profile": "id5-basic-lab",
"launch": "NORMAL",
"amPhase": "FAILED",
"rhmiPhase": "OFF",
"failure": "reference_unavailable",
Dauer ~28 ms (`endedAtMs` − `startedAtMs`)
```

- Timeline: nur `SESSION_START` → `RHMI_RESOURCES` → `CONNECTION` (AUTHENTICATED) → `SESSION_END` (`MENU_ENDED`).
- **Kein** `am_create`, **kein** `rhmi_create`.
- Operator: alle Beobachtungen **false**, Kommentar *„nichts sichtbar“*.

**Ursache (Code):** `RhmiMenuMode.RHMI_REFERENCE` mit `vehicleFieldRun=false` benötigt am echten F20 **`f20ReferenceConfirmed`** (Feld-Freigabe / passender Menü-Modus). Unter **`launch=NORMAL`** ohne E22-Feldtest-Freigabe antwortet `AmMenuClient.referenceAllowed()` mit **false** → `reference_unavailable` ([`AmMenuClient.kt`](../../feature-rhmi/src/main/kotlin/lab/idrive/feature/rhmi/AmMenuClient.kt)).

**Nicht** ein RHMI-Byte- oder SAS-Defekt: dieselben ID5-Ressourcen-SHAs wie E22; anderes **AM-Icon** (`iconSha256` `ebf4f635…` vs. E22 `ac4c432a…`).

**Nächster Feldlauf Lab-Profil:** Menü **F20 Lab / Demo** (nicht E22-Feldtest `NORMAL`), Fahrzeugfreigabe bestätigen — siehe [ID5-BASIC-LAB-PROFILE](../basic/ID5-BASIC-LAB-PROFILE.md). E22 strikt weiter unter **`id5-spotify-basic-rhmi`**.

---

## 3. #40 — Kurzer NORMAL-Lauf E22

**Export:** `run-1798281944976-40-2348368a-3fa9-4c1c-810c-24c37ba49062.json`

- **READY**, `rhmiHandle=21`, Bootstrap **OK/CACHED**, ~113 s bis `EXPORT_SNAPSHOT`.
- **`rhmi_onActionEvent`:** **238**, **198** (Icon 1 / Fokus+Druck).
- **Kein** `rhmi_ackActionEvent` in der Timeline (reiner NORMAL-Pfad).
- Keine Operator-Beobachtungen/Kommentar im Export.

---

## 4. #42 — E22-Feldsession (eine Session, kumulativ)

Gemeinsam: `launch=F20`, Profil `id5-spotify-basic-rhmi`, `version=0.2.16.1`, Handle **21**, ID5-SHAs wie #34.

### 4.1 Bootstrap & Shell

- AM **REGISTERED**, RHMI **READY**, `errors=[]`.
- Nach HU-Öffnen (~**226 s** nach Session-Start): `rhmi_triggerEvent` (state **24**, event **6**), dann **`setData`** **447, 445, 456, 455** (Lab-Metadaten/Cover) — wie #36/#37.
- Operator (finaler Export): `ENTRY_VISIBLE`/`ICON_VISIBLE`/`SPINNER`/`VIEW_OPENED` **true**, **`CONTROLS_WORK=false`**.

### 4.2 Toolbar-Wire (kanonische Timeline)

| Taste (Operator) | `rhmi_onActionEvent` (Anzahl) | `rhmi_ackActionEvent` (App/Debug) |
|------------------|-------------------------------|-----------------------------------|
| 1 (erstes Icon) | **238**×1, **198**×4 | **238**×1, **198**×3 via **DEBUG_WIRE** (`confirmId=1`) |
| 2 (Lupe) | **239**×2, **201**×5 | **kein** ACK |
| 3 (Notenliste) | **240**×2, **204**×1 | **kein** ACK |

Alle empfangenen `_result_rhmi_ackActionEvent`: **`resultKind=MISSING`** (28 B Void-Accept) — konsistent mit #35-Debug.

**Operator (Lupe):** Kommentar `Lupe` in `run-1798284545437-42-….json` — HU bleibt bei „iDrive Basic“, nach Sekunden Rückfall in **Metadaten-Ansicht** (Shell-Publisher), **kein** Browse/Suche. Passt zu fehlendem Produkt-Handler für Toolbar-**201** (Bindings kennen nur **298/336/…**, nicht **198–213**).

**Operator (Notenliste):** final `notenzeichen` — Wire zeigt **240/204**; ohne ACK/Queue-`setData` keine AAIdrive-Queue-UI erwartbar.

### 4.3 Debug-Kanal (Session, nicht im finalen Export-Provenanc)

In der **langen** Timeline tauchen **vier** `DEBUG_WIRE`-ACKs nur für **238** und **198** auf. **201/204** wurden auf der Leitung gesehen, aber **nicht** per RPC bestätigt (oder nach Kanal-Schließen nicht mehr). `analysis.interaction.ackSent=false` im JSON bleibt irreführend, solange nur Debug-ACKs in der Timeline stehen.

### 4.4 Export-Duplikate & veraltete Kommentare

| Suffix (Auszug) | Kommentar | Hinweis |
|-----------------|-----------|---------|
| `…3569b3b2…` | icon noch nicht angetippt | `presses=0`, kurze Timeline |
| `…6ea83981…` | icon noch nicht angetippt | **`presses=1`** — Kommentar veraltet |
| `…cc8a4f65…` | notenzeichen | **vollständig** (86 Timeline-Einträge mit Actions) |

---

## 5. Claims (Evidenzstufe)

| Claim | Stufe |
|-------|--------|
| `id5-basic-lab` unter `NORMAL` am F20 startet nicht (`reference_unavailable`) | **FIELD** (#41) |
| E22 **0.2.16.1** READY + Shell-`setData` am F20 | **FIELD** (#42) |
| Toolbar **201/239** (Lupe) und **204/240** (Queue) kommen auf der Leitung an | **FIELD** (#42 final) |
| Lupe/Queue ohne Produkt-ACK → keine sichtbare Browse/Queue (Operator) | **FIELD** (konsistent mit Desk-Bindings) |
| Debug-ACK **198/238** + Void-Accept | **FIELD+DEBUG** (gemischt in #42-Session) |

E22 gesamt: **teil-offen** — Einzeldruck weiter belegt (#38/#42); normatives **#39-ACK** (ein klar getrennter Lauf mit `confirmId=1` und Operator-HU-Vergleich) noch nicht als eigener Run abgeschlossen.

---

## 6. Umsetzung nach Feldtag (0.2.17.0)

- **`RhmiReferencePolicy`:** `BASIC_LAB` / `E22_FIELD` — Lab-Profil unter **`MenuLaunch.F20`** (nicht `NORMAL`).
- **Lab Console:** IMAGEDATA-Testbild + Slideshow (456/455), ACK aus Action Monitor, `referencePolicy` im Feldexport.
- Siehe [CHANGELOG 0.2.17](../basic/CHANGELOG.md) · [ID5-BASIC-LAB-PROFILE](../basic/ID5-BASIC-LAB-PROFILE.md).

## 7. Empfehlung nächste Session

1. **Lab-Profil:** Menümodus **F20**, nicht `NORMAL` (#41 nicht wiederholen).
2. **E22:** weiter `id5-spotify-basic-rhmi` + Assistent **F20**; pro Icon ein Senden **oder** ein Export am Ende mit aktuellem Kommentar (2–3 s warten nach Kommentar-Edit).
3. **Lupe/Queue:** erst nach Produkt- oder gezieltem Debug-ACK (**201** / **204** + `confirmId=1`) sichtbare HU-Änderung erwarten; sonst nur Metadaten-Rückfall dokumentieren.

---

## 8. Diagnose-Snapshots (26.12.)

| Datei | `capturedAt` (UTC) |
|-------|-------------------|
| `status-20261226-104315Z.json` | ~10:43 |
| `status-20261226-111630Z.json` | ~11:16 |
| `status-20261226-112601Z.json` | ~11:26 |

Alle: `connection.phase=AUTHENTICATED`, App `0.2.16.1`.