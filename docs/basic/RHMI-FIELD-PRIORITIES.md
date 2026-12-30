# RHMI — Feldprioritäten und Forschungsarchitektur

**Stand:** 29.12.2026

Normative Protokollsemantik: [RHMI-PROTOCOL-REFERENCES.md](RHMI-PROTOCOL-REFERENCES.md) · DESCRIPTION-Landkarte: [ID5-DESCRIPTION-MAP.md](ID5-DESCRIPTION-MAP.md) · Desk-Audits **A-2026-194**, **A-2026-195**.

## Drei Ebenen (kein Vermischen)

```text
BMWConnectedAnalysis (SOURCE-DOCUMENTATION-FACT)
        ↓ normative Semantik
AAIdrive / IDriveConnectKit (SOURCE-CODE-FACT)
        ↓ Implementierungsmuster
F20 DESCRIPTION + Wire (DESCRIPTION-FACT / WIRE-MEASURED)
        ↓ konkrete IDs
F20-MEASURED (Operator + Journal)
```

**Leseregel:** Doku liefert Testrezepte und Begriffe — keine fertigen F20-Fakten, bis ein Feldversuch sie schließt.

## P0 — Protokollmechanik (vor breitem Listen-/Icon-Experiment)

| # | Ziel | Evidenz heute | Nächster Versuch |
|---|------|---------------|------------------|
| 1 | **E22** State-Wechsel nach Toolbar-`combinedAction` | SOURCE-DOCUMENTATION-FACT: `setData(targetModel, hmiStateId)` → `ackActionEvent` | DESCRIPTION: Druck/Select → `hmiAction` → `targetModel`; dann setData + ACK; optional `onHmiEvent` **11** VISIBLE |
| 2 | **VISIBLE** Event **11** als Sichtbarkeitssignal | SOURCE-DOCUMENTATION-FACT | Mit P0.1 korrelieren; nicht allein `rhmiPhase==READY` |
| 3 | **570 / State-18-Widerspruch** im 28.12.-Trace | WIRE-MEASURED: `setData` auf **570** bei FOCUS `componentId=24` | Journal neu lesen: war State 18 aktiv? Test **570+IMAGEDATA** erst **nach** Klärung ([RHMI-LIST-MECHANICS.md](RHMI-LIST-MECHANICS.md)) |

Prior #38 Toolbar-Einzeldruck erledigt; offen bleibt **#39** mit **vollständiger** ACK-Kette (siehe [E22-ACTION-RESEARCH.md](E22-ACTION-RESEARCH.md)).

## P1 — Neue, risikoarme Ausgabeflächen

| # | Mechanismus | DESCRIPTION-FACT (Haupt-`pluginApp`) | F20 |
|---|-------------|--------------------------------------|-----|
| 4 | **multimediaInfoEvent** **7** → Text **636/637** | Ja | **FIELD UNKNOWN** — siehe IC-B unten |
| 5 | **statusbarEvent** **8** → Text **638** | Ja | **FIELD UNKNOWN** |
| 6 | **popupEvent** **1** → State **13**, **5** → State **19** | Ja | **FIELD UNKNOWN** (Overlay ohne State-Wechsel) |
| 7 | **LISTINDEX** bei echter Selektion **334** / Modell **570** | `ACTION_PARAM_LISTINDEX=1` (Doku) | Wire einer HU-Selektion prüfen |
| 8 | **focusEvent** **6** (bekannt) + programmatischer Fokus `{0:listId, 41:index}` | SOURCE-DOCUMENTATION-FACT | **FIELD UNKNOWN** |
| 9 | **action** **328** vs **selectAction** **334** auf Liste **570** | DESCRIPTION-FACT | **FIELD UNKNOWN** (Basic-Handler) |

### Instrument Cluster — zwei getrennte Testfälle

**DESCRIPTION-FACT:** `instrumentCluster id=146` steht **außerhalb** der `hmiState`-Liste (globale RHMI-Fläche im XML). Keine XML-Kante **636/637 → 540/539**.

```text
IC-A (direkt):  setData(540), setData(539)  — ohne triggerEvent
IC-B (Event 7): setData(636), setData(637) → rhmi_triggerEvent(7, {0: null})
```

Beobachtung: **Kombiinstrument**, Center Display, `onHmiEvent`, Wire — nicht nur eine Fläche.

**Desk-Audit A-2026-195:** AAIdrive `GlobalMetadata` nutzt **beide** Pfade in `showSong` (IC-Text **540** + `multimediaInfoEvent.triggerEvent()`); `showQueue` setzt **536**=`EntICPlaylist` und **535** mit **7 Spalten/Zeile**. B3-Wire referenziert dieselbe Use-Case-Zeichenkette. **EntICDetails** **534** — Spaltenlayout **OPEN**.

**Offen:** Ob NBT Evo F20 Connected-Apps das Kombiinstrument für diese App-Klasse freischaltet — eigener **VEHICLE LIMITATION**-Befund, unabhängig von RHMI-Mechanik.

## P2 — Strukturierte Daten und Navigation

| # | Thema | Stand |
|---|--------|--------|
| 10 | **playListModel** **458** (10 Felder) | SOURCE-DOCUMENTATION-FACT; Wire **MEASURED** 28.12.; Spaltenrender **FIELD UNKNOWN** |
| 11 | Browse-/Queue-/Shelf-States **11/12/16/…** | Landkarte **DESCRIPTION-FACT**; Übergänge **FIELD UNKNOWN** |
| 12 | Properties **1/2/3/6** Runtime | Doku **FACT**; `rhmi_set_property` RPC **implementiert** (0.4.1+); F20-Wirkung **UNKNOWN** |

## P3 — Strukturell vorhanden, F20 / Sicherheit

| # | Thema | Klasse |
|---|--------|--------|
| 13 | **linkAction** **641** navigate → **571**, **642** call → **572** | **STRUCTURALLY AVAILABLE / F20 UNKNOWN** — kein Beweis, dass Multimedia-Identität Nav/Telefonie annimmt |
| 14 | **actionEvent** **2/3** triggert linkActions | Nur mit Vorsicht / nicht während Fahrt testen |

## Bewusst offen (Doku ändert daran nichts)

- **State ↔ Modell-Bindung:** Darf **570** bei aktivem State **24** sichtbar rendern? Wichtigste Forensik-Frage; 28.12.-Epistemik.
- **RHMIActionAbort / Dwell:** **SOURCE-CODE-FACT** (CustomActionsView), nicht BMWConnectedAnalysis-Protokollblatt.
- **State 23 / 616:** **F20-MEASURED** Sichtbarkeit **REJECTED**; Property-Klarstellung macht den Befund **schärfer**, löst ihn nicht (**VISIBLE** in DESCRIPTION nicht gesetzt).

## Gestaltungsfreiheit (Zusammenfassung)

**MEASURED (State 24):** freier Text, **IMAGEDATA** Cover, Toolbar-**IMAGEID**-Pool (inkl. **1000**), Host-Listen **515/554/530**; **570** nur im kontaminierten 28.12.-Kontext — normativ **hmiState 18** (**A-2026-198**).

**DESCRIPTION-FACT, ungetestet:** 16 States, Popups, Event-API, Instrument Cluster — „Einrichtung in autorisierter Hülle“, kein neuer DESCRIPTION-Digest.

**Harte Grenze:** Komponentenanzahl/-layout in signierter XML; SHA-256-Whitelist (**24.12.**).

## Folge-Audit (technology-audit) — Empfehlung

| Option | Lohnt sich? | Begründung |
|--------|-------------|------------|
| **A-2026-194 wiederholen** | Nein | Geschlossen; gleiche Protokoll-FACTs. |
| **A-2026-195** (ID5 events + EntIC + B3) | **Erledigt (29.12.)** | Desk closed; siehe [technology-audit](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/bmw-rhmi-id5-events-entic-desk-2026-12). |
| **A-2026-196** (BCA full coverage) | **Erledigt (29.12.)** | [Command inventory](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/bmw-connected-analysis-coverage-2026-12), [RESEARCH-MISSIONS](https://github.com/MPunktBPunkt/technology-audit/blob/main/audits/bmw-connected-analysis-coverage-2026-12/RESEARCH-MISSIONS.md). |
| **PiDrive Capability Lab (0.4.0)** | **Desk IMPLEMENTED** | [PIDRIVE-CAPABILITY-LAB.md](PIDRIVE-CAPABILITY-LAB.md) — Operator-Menü → Mission; F20 weiter mission-by-mission. |
| **Feld-Audit erst nach IC-A/B oder E22-P0** | Ja | TA-Policy: offene **F20-MEASURED**-Claims, nicht erneut volle SAS-Kampagnen. |