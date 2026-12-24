# F20 · iDrive Basic 0.2.11 — Wire-Parität Action-Handler (P0)

**Datum:** 24.12.2026  
**Vorgänger:** [E21 #30–#32](lab-results-20261224-f20-basic-0210-e21.md) · [Upload #25–#29](lab-results-20261224-f20-basic-028-id5.md)  
**Normativ:** [RHMI-EVIDENCE](../basic/RHMI-EVIDENCE.md) · [DEVELOPER-MENU-RHMI](../basic/DEVELOPER-MENU-RHMI.md#e21-handler-feldplan)

---

## 1. Ziel (eine Variable)

`rhmi_addActionEventHandler` sendet **`actionId = -1`** (AAIdrive-Parität) zusätzlich zu `handle` und `ident`.

| Version | `actionId` | Handler-Reihenfolge |
|---------|------------|---------------------|
| 0.2.10 | fehlt | HMI → Action |
| **0.2.11** | **-1** | HMI → Action |
| 0.2.12 (P1) | -1 | **Action → HMI** |

Keine neuen Identitätsprofile, kein SAS-Wechsel, keine ID5-Byte-Änderung.

---

## 2. Desk vor Feldlauf (#33)

| Prüfung | Status in 0.2.11 |
|---------|------------------|
| `EtchInts.encode(-1)` = ein Byte `0xFF` | `RhmiActionHandlerWireTest` |
| Feldreihenfolge `handle`, `ident`, `actionId` | gleicher Test |
| Dekodierbarkeit: handle=23, ident Musik, actionId=-1 | gleicher Test |
| Frame-Determinismus (TCP_ETCH) | gleicher Test |

Sim-`READY` allein belegt **keine** HU-Validierung von `actionId` — F20 bleibt maßgeblich.

**Export-Pflicht (#33):** Timeline-TX `rhmi_addActionEventHandler` mit `handle`, `ident`, **`actionId=-1`**, `requestId`; RX `_result_*` mit `inReplyTo`, `resultKind`, `exceptionText`.

---

## 3. Meilenstein #33 (erledigt)

**`id5-spotify-music-am`**, 0.2.11: A/B gegen #31 → **READY**. Bericht:
[run33-ready](lab-results-20261224-f20-basic-0211-run33-ready.md).

## 4. Feldprofil P0 — **#34** (erledigt)

**Ergebnis:** [Run #34 READY + View](lab-results-20261224-f20-basic-0212-run34-ready.md) — Profil **`id5-spotify-basic-rhmi`**, 0.2.12, `actionId=-1`, Operator **VIEW_OPENED** / **CONTROLS_WORK**.

Ursprüngliche Auswertungs-Pflicht (Registrierung):

```text
rhmi_addHmiEventHandler      → outcome
rhmi_addActionEventHandler   → outcome
rhmi_initialize              → (bereits OK in #27–#32)
READY                        → sekundär
```

---

## 5. Fallback vor weiterem Feld (wenn #33 weiter HU_EXCEPTION)

1. **Desk:** vollständiges `_result_rhmi_addActionEventHandler`-Etch dekodieren (alle Felder, bodyLength) — unterscheidet (a) Kodierung vs. (c) Policy ohne neuen Lauf, soweit die HU Payload liefert.
2. **0.2.12 P1:** nur Handler-Reihenfolge tauschen (Action vor HMI), `actionId=-1` bleibt.
3. **Nicht:** weiteres Profil-Roulette (#31 hat Identität ausgeschlossen, E21b).

---

## 6. Ledger-Hinweise (Methodik)

### E16b Upload-Repro

**n = 1** (#27). #28/#29/#30–#32 und #33 bei Cache liefern **keinen** zweiten Upload-Beweis. Repro offen bis HU **ohne** ID5-Spotify-Cache (P3: `multimedia-reference` MISS unter Smartthings = E18, nicht #32).

### #26 vs #27 (gleiche SAS-Klasse, unterschiedlich)

| # | setResource DESCRIPTION |
|---|-------------------------|
| 26 | MISS → **failed** (`setResource failed.`) |
| 27 | MISS → **OK** |

Export beider Läufe: gleiches Profil, Spotify-SAS, gleiche SHA — kein Config-Drift sichtbar. Wahrscheinlich transientes HU-/Session-Verhalten im selben Feldblock (Minutenabstand), nicht W0-Widerspruch. **E16b** stützt sich auf #27; #26 als Gegenlauf „noch nicht stabil“ führen, nicht als gleichwertiger Upload-Beleg.

---

## 7. Nach #34 — P2 (confirmId vor UI)

1. Wire: `rhmi_ackActionEvent` + **`confirmId`** (AAIdrive `1`) — **nicht** mit #33/#34 vermischen.
2. Tipp → Fokus → ACK auf `rhmi_onActionEvent` (z. B. 336) → **VIEW_OPENED**.

---

## 8. Testbaum (Kurz)

```text
0.2.11 actionId=-1
    ├─ Handler OK → READY? → P2 UI
    └─ HU_EXCEPTION → Desk RX → ggf. 0.2.12 Reihenfolge
```