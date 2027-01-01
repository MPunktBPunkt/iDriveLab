# PiDrive RHMI Capability Lab (`id5-pidrive-basic-rhmi`)

**Version:** 0.4.4 · **Profil:** `id5-pidrive-basic-rhmi` · **Identität:** `lab.idrive.basic` (unverändert)

Ab **0.4.1+** ist die **Execution Layer** an `AmMenuClient` / Debug-RPC angebunden. **0.4.2:** Mirror-Observation (`RhmiMirrorObservedSession`), ACK-/SETSTATE-Journal, State-18 über **triggerEvent(6)** (nicht nur `setState`), Mission **SETSTATE-VERIFY** / **FS-0**. Menü-Auswahl und Event-Explorer-Diagnose lösen `PidriveCapabilityLabExecutor` aus (setData, setProperty, triggerEvent, ACK-Kette). **Capability-Lab Execution vollständig implementiert; F20-Capabilities bleiben bis zur jeweiligen Feldmission UNKNOWN.**

PiDrive bleibt die **operative** Multimedia-Shell auf der **MEASURED** ID5 State-24-Basis. Ab 0.4.0 ist jedes der sechs Menüsegmente einem **ResearchTechnique**-Schwerpunkt zugeordnet — ohne automatische F20-MEASURED-Upgrade.

Desk-Inventar: [A-2026-196](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/bmw-connected-analysis-coverage-2026-12) (`command-inventory.yaml`, `RESEARCH-MISSIONS.md`).

**F20-Konsolidierung:** [A-2026-198](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/f20-rhmi-deep-audit-2026-12) — AAIdrive labdbg-Captures ≠ PiDrive-Feldbeweis.

## Evidenzkette

```text
Menüpunkt (Operator)
    → ResearchTechnique
    → Protokoll-Primitive (setData / triggerEvent / ACK / LISTINDEX …)
    → Quelle (BCA / Kit / DESCRIPTION)
    → Wire-Plan (IMPLEMENTED)
    → F20-Evidenz (UNKNOWN bis Feldtest)
    → Mission-ID (A-2026-196)
```

**ACK_SENT ≠ ACK_ACCEPTED.** `debug_result.ok` ≠ HU-Erfolg.

## Menü → Technik → Mission

| Screen | Primärtechnik | Fokus | Mission (Beispiel) |
|--------|---------------|-------|---------------------|
| Quellen | `LIST_APP_SWITCHER` | LISTINDEX, FOCUS | `LISTINDEX-001`, `FOCUS-001` |
| Medien | `IMAGEID` / `IMAGEDATA` | Spaltenlayout je View | `570-IMAGEDATA-001` (Actions-Liste) |
| Aktionen | `ACK_TARGET_STATE` | POPUP, VISIBLE, IC, Statusbar | `E22-ACK-TARGET-STATE`, `POPUP-001/005` |
| Aktuelle Wiedergabe | Path A | 447/445/446/456/455/458 | *(MEASURED baseline)* |

**Changelog-Hinweis (0.5.7, SOURCE-CODE-FACT):** Bis **0.5.6** waren die State-24-Toolbar-`selectAction`-IDs **240/241** für **Aktionen** vs. **Aktuelle Wiedergabe** vertauscht — HU-Navigation wich von den Tooltip-Labels ab. Alte Lab-Reports mit „Aktionen öffnet Warteschlange“ beziehen sich auf diesen Bug, nicht auf aktuelle `main`.
| Diagnose | `EVENT_EXPLORER` | Event 11, 7, 8, IC A/B | `E22-VISIBLE-001`, `E22-MULTIMEDIA-001`, … |
| PiDrive | `FULLSCREEN_IMAGE` | FS / Stream / Map | `FS-IMAGE-001`, `FS-STREAM-001`, `MAP-001` |

## Path A (MEASURED) — nicht vermischen

| Modell | Rolle |
|--------|--------|
| 447 / 445 / 446 | Track / Artist / Album |
| 456 / 455 | Cover |
| 458 | Playlist (audioHmiState 24) |

**Getrennt (UNKNOWN bis Feldtest):**

| Pfad | Modelle | Event |
|------|---------|-------|
| MultimediaInfo | **636 / 637** | **7** |
| Statusbar | **638** | **8** (≠ **461** Shell-Statusbild) |
| IC-A direkt | **540 / 539** | — |
| IC-B | **636 / 637** | **7** (≠ IC-A) |
| Popup | — | **1 → 13**, **5 → 19** |

## State / Observation

- `requestedLogicalScreen` / `requestedVisibleHmiStateId` (Navigation) vs. `requestedOwningHmiStateId` (DESCRIPTION-Listenbesitzer, z. B. **570→18**)
- `observedLogicalScreen` / `visible` — default **UNKNOWN** bis Human/Event
- Nach Reconnect: `RhmiPidriveLab.onReconnect()` setzt observed zurück

## Code

| Artefakt | Pfad |
|----------|------|
| Lab-Logik | `feature-rhmi/.../RhmiPidriveLab.kt` |
| Techniken | `pidrive/PidriveResearchTechnique.kt` |
| Config / Missionen | `pidrive/PidriveResearchConfig.kt` |
| Wire-Pläne | `pidrive/PidriveResearchOperations.kt` |
| Executor | `pidrive/PidriveCapabilityLabExecutor.kt` |
| Journal | `pidrive/PidriveResearchJournal.kt` |
| Tests | `PidriveCapabilityLabTest.kt`, `PidriveCapabilityLabExecutorTest.kt`, `RhmiPidriveLabTest.kt` |

## Implemented (Code / Wire)

- Debug-RPC: `rhmi_set_data`, `rhmi_set_property` (1/2/3/6), `rhmi_trigger_event` (args map), `rhmi_ack_action` (+ optional setData chain)
- PiDrive list select + Diagnose-Menü → `PidriveResearchWirePlan` → Executor
- `requestedState` vs `observedState`; reconnect → UNKNOWN
- Journal: `COMMAND_REQUESTED`, `WIRE_TX`, `RHMI_EVENT`, `OPERATOR_RESPONSE`, `RECONNECT`

## Source documented (BCA / AAIdrive / DESCRIPTION)

- LISTINDEX param **1**, Focus event **6** `{0:list, 41:index}`, Visible **11** `{23:bool}`, Popup **1/5**, Statusbar **8** + model **638**, MultimediaInfo **7** + **636/637**, IC **539/540**, EntIC **534/535/536**

## F20 measured

- Path A State-24 toolbar + shell **447/445/446/456/455/458** + toolbar **465–475** (unchanged from prior field runs)

## F20 UNKNOWN

- All Capability-Lab primitives above except Path A — including ACK chain, popups, **VISIBLE** (Property 3), statusbar, multimedia, IC A/B, **list 570 @ State 18** (separat von State-24/458-MEASURED), **LISTINDEX**, **FocusEvent**, selection chain, fullscreen/stream/map
- **`rhmi_set_property`:** RPC + Wire **implementiert**; **HUD-Wirkung** pro Property am F20 **UNKNOWN** (A-2026-198)

## Scoped REJECTED

- *(none new from desk — only prior scoped rejects in capability-map)*

## Feldtest-Reihenfolge (empfohlen)

1. Path A Regression (State 24)
2. `E22-ACK-TARGET-STATE` (FM Suchlauf)
3. `E22-VISIBLE-001`
4. `E22-POPUP-001` / `E22-POPUP-002`, `E22-STATUSBAR-001`, `E22-MULTIMEDIA-001`, `E22-IC-A-001` / `E22-IC-B-001` (einzeln)
5. `RHMI-LIST-570-001`, `RHMI-LISTINDEX-001`, `RHMI-FOCUS-001`
6. `FS-IMAGE-001` → `FS-FRAME-001` → `FS-STREAM-001` nur bei positiver Vorstufe

Siehe auch [PIDRIVE-RHMI-PROFILE.md](PIDRIVE-RHMI-PROFILE.md), [RHMI-FIELD-PRIORITIES.md](RHMI-FIELD-PRIORITIES.md).