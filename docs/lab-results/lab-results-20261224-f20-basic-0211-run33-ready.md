# F20 · iDrive Basic 0.2.11 — E21d A/B: **READY** (#33)

**Datum:** 24.12.2026  
**Export:** `~/idrive-lab/inbox/basic-menu/run-1798126611359-33-b34577c0-befe-4098-967a-74b288b51722.json`  
**Normativ:** [RHMI-EVIDENCE](../basic/RHMI-EVIDENCE.md) · [0.2.11-Plan](lab-results-20261224-f20-basic-0211-plan.md)

---

## 1. Kernaussage (kontrolliertes A/B)

**Nicht** „0.2.11 funktioniert“, sondern: bei **konstanter Musik-Identität** ändert nur das Wire-Feld **`actionId`** das Handler-Ergebnis.

| Lauf | Build | Profil | `actionId` auf TX | `addActionEventHandler` | `rhmiPhase` |
|------|-------|--------|-------------------|-------------------------|-------------|
| **#31** | 0.2.10 | `id5-spotify-music-am` | *(fehlt)* | **HU_EXCEPTION** | FAILED |
| **#33** | 0.2.11 | `id5-spotify-music-am` | **-1** | **OK** | **READY** |

Gleich in beiden relevanten Läufen: `me.hufman.androidautoidrive.music` (AM + RHMI), Spotify-SAS, ID5-Cache, `initialize` + `addHmi` bereits OK in #31.

**E21d (unter Musik-Identität):** Die F20-HU erwartet für `rhmi_addActionEventHandler` die explizite **`actionId=-1`**. Weglassen → `HU_EXCEPTION`; mit `-1` → erfolgreiche Registrierung und **READY**.

Generalisierung auf `lab.idrive.basic.rhmi`: **belegt** → [#34 READY + View](lab-results-20261224-f20-basic-0212-run34-ready.md).

---

## 2. Wire (#33)

**TX** `rhmi_addActionEventHandler` (requestId 55):

```text
handle=21
ident=me.hufman.androidautoidrive.music
actionId=-1
```

**RX** `_result_rhmi_addActionEventHandler`: `resultKind=MISSING`, **bodyLength=28** (Void-Akzept-Muster).

Vergleich Reject (#31/#30): **~80 B**, `resultKind=MALFORMED`, `exceptionText=HU_EXCEPTION`.

---

## 3. Laufzeit nach READY

- Zwei **`rhmi_onActionEvent`** mit **`actionId=336`** (HU-initiiert, ID5-typisch).
- **`ackSent=false`** — Basic hat **kein** `rhmi_ackActionEvent` gesendet (P2 offen).
- Operator: `SPINNER=false`, **`VIEW_OPENED=false`**, **`CONTROLS_WORK=false`**.

READY belegt die **Registrierungs**-Barriere, nicht sichtbare View. `VIEW_OPENED=false` ist hier **kein** Gegenbeweis gegen READY.

---

## 4. Nächste Schritte

| Prio | Was |
|------|-----|
| **#34** | `id5-spotify-basic-rhmi`, 0.2.11+, nur Identität wechseln → Matrix E21d vs. Identitätsbindung |
| **P2 (nach #34)** | `rhmi_ackActionEvent` mit **`confirmId`** (AAIdrive nutzt `1`), dann Tipp → Fokus → ACK → VIEW |
| ~~0.2.12~~ | Handler-Reihenfolge — nach #33 **nicht** priorisiert |

### Paritätslücke P2 (Desk)

AAIdrive: `rhmi_ackActionEvent(handle, actionId, confirmId=1, success)`. Basic sendet heute **kein** `confirmId` → **E22 OPEN** (nicht mit #33 vermischen).

---

## 5. Ledger

| ID | Status nach #33 |
|----|-----------------|
| **E21** | FIELD — Handler-Kante geschlossen (für Musik-AM + actionId) |
| **E21d** | **FIELD** (stark, Musik-Identität) — A/B #31 vs #33 |
| **E21e** | `actionId=-1` unter Basic-RHMI-Identität | **FIELD** ([#34](lab-results-20261224-f20-basic-0212-run34-ready.md)) |
| **E22** | `confirmId` auf ACK-Wire | **OPEN** (Desk, P2) |
| **E23** | READY unter Basic am F20 (ID5-Pfad) | **FIELD** (#33) |