# AAIdrive labdbg — Research Capture (F20)

**Stand:** 30.12.2026 · **Evidence:** [A-2026-198](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/f20-rhmi-deep-audit-2026-12)

Beschreibt die **Instrumentierung** in AAIdrive **labdbg** (nicht iDrive Basic). Normative Mirror-Ebenen: [RHMI-SCREEN-MIRROR-F20.md](RHMI-SCREEN-MIRROR-F20.md).

## Artefakte pro Bundle

| Datei / Typ | Inhalt |
|-------------|--------|
| `capture.jsonl` | Zeilen-JSON: RHMI-RPC, CDS, AM, MediaSession, … |
| `BINARY_PAYLOAD` | Extrahierte Binärdaten aus `resourceData` (Classifier, MIME, Maße, `sha256`, optional `artifactPath`) |
| `MIRROR_CAPTURE` / `frame-stats.json` | Frame-Statistik, Integrität (wenn VirtualDisplay-Pfad aktiv) |
| `LabRhmiEtch` | Async/sync Etch-Taps (`rhmi_bg`, `rhmi_sync`, …) |
| `integrity.json` | Capture-Integrität am STOP |

**Build-Referenz Feld 30.12. Abend:** `252342d` (`nomapNonalyticsFull`).

## Was der Logger **kann** vs. **nicht** beweist

| Aussage | Klasse |
|---------|--------|
| Logger erfasst **JPEG/PNG** aus RHMI `resourceData` als `BINARY_PAYLOAD` | **F20-MEASURED** (**161554:** 194 Events, 16 unique Hashes, **456** bis ~16 700 B) |
| Logger erfasst **alle** Mirror-Frames oder garantiert Ebene-3-Transport | **REJECTED** — Mirror-Fenster **161427** hat `frameStats.frames = 0` trotz Handle-26-Shell |

## Async / Sync / Exceptions

- Music-Shell `setData` oft **`rhmi_bg`** (async).
- Mirror-Handle-26-Schreibvorgänge in **143542** als **`rhmi_sync`** sichtbar (Quellen-Trennung).
- Async-Exception-Logging und VirtualDisplay-**frameId** / **correlationId** — siehe [lab-results-20261230-aaidrive-screen-mirror-logging-audit.md](../lab-results/lab-results-20261230-aaidrive-screen-mirror-logging-audit.md).

## Replay / Auswertung im Repo

- Offline-Bundles: [../examples/f20-field-20261230-aaidrive-hu-captures/](../examples/f20-field-20261230-aaidrive-hu-captures/)
- Skript: `scripts/analyze-aaidrive-research-capture.py`
- Forensik-JSON: `forensic-*`, `analysis-hu.json`, `analysis-screen-mirror.json`

## E22-nahe Wire (labdbg, nicht Basic)

Capture **161554:** `actionId` **329** → mehrfach `rhmi_ackActionEvent` (4× `success=false`, 1× `success=true`); **kein** `targetModel`/`targetState` im Journal → semantische HU-Wirkung **UNKNOWN**. Geplanter Test: **E22-ACK-TARGET** auf **Basic**-Debug-RPC.

## Evidenz für Capability Map

- `research.logger.binary_payload.f20` → **MEASURED** (optionaler Eintrag, A-2026-198 proposal)
- `aaidrive.mirror.frame.transport` → **UNKNOWN** (trotz Logger-MEASURED)