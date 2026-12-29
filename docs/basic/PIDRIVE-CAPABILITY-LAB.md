# PiDrive RHMI Capability Lab (`id5-pidrive-basic-rhmi`)

**Version:** 0.4.0 · **Profil:** `id5-pidrive-basic-rhmi` · **Identität:** `lab.idrive.basic` (unverändert)

PiDrive bleibt die **operative** Multimedia-Shell auf der **MEASURED** ID5 State-24-Basis. Ab 0.4.0 ist jedes der sechs Menüsegmente einem **ResearchTechnique**-Schwerpunkt zugeordnet — ohne automatische F20-MEASURED-Upgrade.

Desk-Inventar: [A-2026-196](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/bmw-connected-analysis-coverage-2026-12) (`command-inventory.yaml`, `RESEARCH-MISSIONS.md`).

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
| Diagnose | `EVENT_EXPLORER` | Event 11, 7, 8, IC A/B | `E22-VISIBLE-011`, `MULTIMEDIA-007`, … |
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

- `requestedLogicalScreen` / `requestedHmiStateId` — Operator-Intent
- `observedLogicalScreen` / `visible` — default **UNKNOWN** bis Human/Event
- Nach Reconnect: `RhmiPidriveLab.onReconnect()` setzt observed zurück

## Code

| Artefakt | Pfad |
|----------|------|
| Lab-Logik | `feature-rhmi/.../RhmiPidriveLab.kt` |
| Techniken | `pidrive/PidriveResearchTechnique.kt` |
| Config / Missionen | `pidrive/PidriveResearchConfig.kt` |
| Wire-Pläne | `pidrive/PidriveResearchOperations.kt` |
| Tests | `PidriveCapabilityLabTest.kt`, `RhmiPidriveLabTest.kt` |

## Feldtest-Reihenfolge (empfohlen)

1. Path A Regression (State 24)
2. `E22-ACK-TARGET-STATE` (FM Suchlauf)
3. `E22-VISIBLE-011`
4. Popup A/B, Statusbar, MultimediaInfo, IC A/B (einzeln)
5. `FS-IMAGE-001` → `FS-IMAGE-002` → `FS-STREAM-001` nur bei positiver Vorstufe

Siehe auch [PIDRIVE-RHMI-PROFILE.md](PIDRIVE-RHMI-PROFILE.md), [RHMI-FIELD-PRIORITIES.md](RHMI-FIELD-PRIORITIES.md).