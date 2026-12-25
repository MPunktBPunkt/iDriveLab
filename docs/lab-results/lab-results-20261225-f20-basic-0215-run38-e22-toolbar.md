# F20 · iDrive Basic **0.2.15** — E22 Toolbar-Einzeldruck (#38)

**Datum:** 25.12.2026 (~17:20–17:24 Ortszeit)  
**Profil:** `id5-spotify-basic-rhmi` · `launch=NORMAL` (kein Debug-RPC)  
**Normativ:** [E22](../basic/E22-ACTION-RESEARCH.md) · [ID5-DESCRIPTION-MAP](../basic/ID5-DESCRIPTION-MAP.md) · Referenz [#34](lab-results-20261224-f20-basic-0212-run34-ready.md)

**Methode:** Eine Session am F20; nach jedem Toolbar-Icon **ein** Tipp, dann Assistent-Export („gesendet“). Sechs JSON-Dateien, alle `number=38`.

---

## 1. Kernaussage

| Claim | Status |
|-------|--------|
| **Einzeldruck** liefert die zur Taste passenden **`rhmi_onActionEvent`-`actionId`s** (Select **238–243**, Druck **198–213**) | **FIELD** (6/6, Desk-Karte bestätigt) |
| **`CONTROLS_WORK=true`** nach Bedienung | **FIELD** (alle 6 Exports; Kontrast #35/#37) |
| **`rhmi_ackActionEvent`** / **`confirmId`** | **nicht** in Timeline · `ackSent=false` |
| **#38a** (0.2.12-Goldrepro) | **nicht** dieser Lauf (hier **0.2.15**) |
| **#39** (ein ACK mit `confirmId=1`) | **offen** |

**E22** bleibt insgesamt **teil-offen**: Einzeldruck-Kette ist am F20 belegt; ACK-Semantik fehlt noch.

---

## 2. Session & Exports (Inbox, nicht in Git)

Gemeinsame Session: `startedAtMs=1798215602604`, `rhmiPhase=READY`, `rhmiHandle=21`, ID5-SHAs wie #34.

| Export (Suffix) | Operator-Kommentar | Neue `actionId` in Timeline* |
|-----------------|-------------------|------------------------------|
| `…306d9f5b…` | erstes Icon | **238**, **198** |
| `…0053d96a…` | 2, Lupe | 239, 238, 239, **201** |
| `…0cc7c19a…` | 3, Notenliste | **240**, **204** |
| `…2a2059e3…` | 4, Buch | **241**, **207** |
| `…29a9e4e4…` | 5, Aktionen | **242**, **210** |
| `…8f2b31ef…` | 6, Play/Einstellungen | **243**, **213** |

\*Delta gegenüber dem vorherigen Export; Timeline ist **kumulativ**. Fette Paare = erwartetes Select+Druck-Paar laut [ID5-DESCRIPTION-MAP](../basic/ID5-DESCRIPTION-MAP.md) Taste 1–6.

**Hinweis Export-Metadaten:** In allen sechs Dateien sind `endedAtMs`, `presses=1` und die `steps[]`-Kurzliste **identisch zum ersten Snapshot** (~43,6 s Session-Anfang). Die **wachsende `timeline[]`** und die **unterschiedlichen `comment`-Felder** tragen die eigentliche E22-Evidenz. Bei Auswertung Timeline-Deltas verwenden.

Vollständige Pfade: `~/idrive-lab/inbox/basic-menu/run-1798215646214-38-306d9f5b-….json` … `run-1798215880006-38-8f2b31ef-….json`.

**Desk / AAIdrive:** [Toolbar-Korrelation Basic ↔ labdbg](lab-results-20261225-f20-e22-toolbar-aaidrive-basic-desk-correlation.md) (`scripts/compare-basic-aaidrive-toolbar-acks.py`).

---

## 3. Desk-Zuordnung (Toolbar `audioHmiState` 24)

| Taste | HU-Icon (Operator) | Select | Druck | In #38-Delta |
|------|-------------------|--------|-------|----------------|
| 1 | erstes Icon | 238 | 198 | ✓ |
| 2 | Lupe | 239 | 201 | ✓ (mit Zwischen-238/239) |
| 3 | Notenliste | 240 | 204 | ✓ |
| 4 | Buch | 241 | 207 | ✓ |
| 5 | Aktionen | 242 | 210 | ✓ |
| 6 | Play/Einstellungen | 243 | 213 | ✓ |

Öffnen der View (vor Taste 1): wie #34 zuerst **238**, dann **198** im ersten Export — konsistent mit automatischem Fokus Taste 1, nicht mit isoliertem Einzeldruck beweisbar.

---

## 4. Operator & Phase

Alle Exports:

```json
"observations": {
  "ENTRY_VISIBLE": true,
  "ICON_VISIBLE": true,
  "SPINNER": true,
  "VIEW_OPENED": true,
  "CONTROLS_WORK": true
}
```

- **`SPINNER=true`** weiterhin (wie #35).
- **`CONTROLS_WORK=true`** wieder wie **#34** (n=1 damals); unterscheidet diesen Lauf von #35/#37.

Bootstrap-Schritte in `steps[]`: unverändert **OK/CACHED**, keine `errors[]` (wie #34/#36).

---

## 5. Was offen bleibt (#39)

1. **Ein** Toolbar-Tipp in **frischer** Session, nur dieses Icon, Export.
2. Danach **ein** `rhmi_ackActionEvent` mit **`confirmId=1`** über Debug-RPC (`source=DEBUG_RPC`), **getrennter** Export oder klar getrennte Timeline-Provenance.
3. Messen: RX nach ACK, sichtbare HU-Änderung, ob Produkt-ACK ohne `confirmId` je nötig ist.

Produktcode (0.2.15): `AmMenuClient` ackt weiterhin nicht die IDs **198–213 / 238–243** — Feld zeigt, dass die HU **ohne** ACK Events sendet und der Operator Bedienung als funktional meldet.

---

## 6. Evidenz-IDs

| ID | Update |
|----|--------|
| **E22** | Einzeldruck **FIELD** (#38); ACK **`OPEN`** |
| **E24** | `CONTROLS_WORK=true` unter 0.2.15 **FIELD** (Operator, dieser Block) |
| **E29** | Desk-Karte **FIELD** gestützt durch #38-Deltas |

---

## 7. Nächster Schritt

- **#39** ACK-Lauf (siehe [E22 § #39](../basic/E22-ACTION-RESEARCH.md)).
- Optional **#38a** weiterhin mit **0.2.12**-APK für strikte Gold-Repro (build-version), unabhängig von diesem 0.2.15-Sweep.