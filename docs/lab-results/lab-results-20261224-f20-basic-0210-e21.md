# F20 · iDrive Basic 0.2.10 — E21 Handler-Vergleich (#30–#32)

**Datum:** 24.12.2026 (Nachmittag)  
**Build:** **0.2.10 (60)**  
**Exports:** `~/idrive-lab/inbox/basic-menu/run-1798117308312-30-*.json`, `…31-…`, `…32-…`  
**Kontext:** [Digest/Upload #25–#29](lab-results-20261224-f20-basic-028-id5.md) · [E21-Plan](../basic/DEVELOPER-MENU-RHMI.md#e21-handler-feldplan) · [RHMI-EVIDENCE](../basic/RHMI-EVIDENCE.md)

---

## 1. Kurzfassung

| # | Profil | SAS | Ressourcenpfad | `addHmi` | `addAction` | READY |
|---|--------|-----|----------------|----------|-------------|-------|
| 30 | `id5-spotify-basic-rhmi` | Spotify | Cache×3 (#27) | OK | **HU_EXCEPTION** | nein |
| **31** | `id5-spotify-music-am` | Spotify | Cache×3 | OK | **HU_EXCEPTION** | nein |
| 32 | `multimedia-reference` | Smartthings | Cache×3 | OK | **HU_EXCEPTION** | nein |

**E21-Identitätsexperiment (#31):** Vollständige AAIdrive-Musik-Identität auf AM **und** RHMI (`me.hufman.androidautoidrive.music`, Export bestätigt) ändert am **gleichen** Handler-Knoten **nichts** gegenüber #27/#30.

**Folge:** Die Hypothese „nach Upload blockiert nur die Basic-Identitätsbindung die Action-Handler-Registrierung“ ist **widerlegt** (für dieses Profilpaar am F20). Die Suche verlagert sich auf **Wire-/Parameter-Parität** (Desk) und HU-Semantik — nicht auf weiteres Profil-Roulette.

**#32:** Smartthings-SAS bei **HU-Cache** der ID5-Bytes (nach #27) → kein `setResource`, aber `initialize` und identischer Action-Handler-Fail. **Kein** Gegenbeweis zu E18/#25 (frischer MISS-Upload unter Smartthings).

---

## 2. Vergleich Baseline vs. Musik-AM (#30 vs. #31)

Konstant: Spotify-`sas-app-spotify.p7b`, ID5-SHA/Byte-Längen, Fokus 6→24, `shellBindings=false`.

| Feld | #30 Baseline | #31 Musik-AM |
|------|--------------|--------------|
| `amAppId` | `lab.idrive.basic` | `me.hufman.androidautoidrive.music` |
| `amEventIdent` | `lab.idrive.basic.am` | `me.hufman.androidautoidrive.music` |
| `rhmiMetaAppId` / `rhmiEventIdent` | `lab.idrive.basic.rhmi` / `.events` | `me.hufman.androidautoidrive.music` |
| `checkResource` | CACHED×3 | CACHED×3 |
| `rhmi_initialize` | OK | OK |
| `rhmi_addHmiEventHandler` | OK (`resultKind=MISSING` am Wire) | OK |
| `rhmi_addActionEventHandler` | **HU_EXCEPTION** (`resultKind=MALFORMED`, body 80 B) | **HU_EXCEPTION** (gleiches Muster) |
| UI | Eintrag + Icon, Spinner, kein VIEW | gleich |

Reproduktion der Upload-Kante: weiter **#27** (MISS×3 → `setResource` OK). #30/#31 messen nur die **post-initialize**-Kette auf gecachten Bytes.

---

## 3. Lauf #32 (Smartthings + Cache)

| Feld | Wert |
|------|------|
| `sasAppAsset` | `secrets/sas-app.p7b` (Smartthings) |
| `rhmiMetaAppId` | `lab.idrive.basic.rhmi` |
| `checkResource` | CACHED×3 (kein `setResource` in Timeline) |
| Handler | wie #30/#31 |

**Lesart:** Der HU-Ressourcen-Cache für die ID5-Hashes überlebt den SAS-Wechsel in dieser Session-Kette. `initialize` nutzt vorhandene Bytes — die **Upload-Policy** (E18) bleibt für MISS unter Smartthings unberührt (#25). Der Action-Handler scheitert **unabhängig** vom aktiven SAS-Asset.

---

## 4. Desk-Hinweis: Wire-Parität Action-Handler

AAIdrive Musik (`projects/AAIdrive/.../music/MusicApp.kt` auf dem Research-Host) ruft auf:

```text
rhmi_addActionEventHandler(handle, "<music-ident>", actionId = -1)
```

iDrive Basic [`RhmiCalls.rhmiAddActionEventHandler`](../../protocol/src/main/kotlin/lab/idrive/protocol/etch/RhmiCalls.kt) sendet heute nur **`handle`** + **`ident`** — kein **`actionId`**.  
`rhmi_addHmiEventHandler` in Basic enthält dagegen bereits `componentId=-1` und `eventId=-1` (AAIdrive-ähnlich).

Das erklärt, warum **#31** trotz korrekter Ident-Strings scheitern kann, ohne dass die HU „falsche App“ erkennt. **Nächster gezielter Schritt:** Protokollanpassung + erneuter F20-Lauf (0.2.11), nicht ein drittes Identitätsprofil.

---

## 5. Evidenz-Update (Ledger)

| ID | Aussage | Status nach #30–#32 |
|----|---------|---------------------|
| E21 | HMI-Handler ok, Action-Handler `HU_EXCEPTION` auf ID5-Pfad | **FIELD** (verstärkt: #30–#32) |
| E21a | Ursache Handler-Reject | **UNKNOWN** — Identitätswechsel **reicht nicht** (#31) |
| E21b | AAIdrive-Musik-Identität allein behebt Basic Action-Handler am F20 | **REJECTED** (#31) |
| E21c | Basic omitiert `actionId` in `rhmi_addActionEventHandler` vs. AAIdrive `-1` | **DESK FACT** (Codevergleich) |
| E20 | Cache-Hit ≠ Upload-Autorisierung | **FIELD SUPPORTED** (#32: Smartthings-SAS + Cache) |

---

## 6. UI / Operator

Alle drei Läufe: `ENTRY_VISIBLE`, `ICON_VISIBLE`, `SPINNER=true`, `VIEW_OPENED=false`, `CONTROLS_WORK=false` — konsistent mit fehlendem READY. Tipp löst `am_onAppEvent` aus (Spinner), keine RHMI-Ansicht.

---

## 7. Nächste Schritte

1. **Implementieren:** `actionId = -1` (optional konfigurierbar) in `RhmiCalls.rhmiAddActionEventHandler` + Installation — Version **0.2.11**.
2. **F20:** ein Lauf `id5-spotify-music-am` oder Baseline, Cache ausreichend; Auswertung nur Handler-Outcomes.
3. **Nicht:** weitere SAS/Profil-Kombinationen ohne Wire-Fix (verwässert Kausalität).
4. Frischen Smartthings-Upload nur auf HU **ohne** ID5-Spotify-Cache testen (E18), nicht über #32 interpretieren.