# F20 AAIdrive labdbg Research Captures (30.12.2026)

Vollständige Offline-Kopie der HU-Feld-Captures und Sim-Referenz für Auswertung ohne SFTP.

| Pfad | Inhalt |
|------|--------|
| [`captures/`](captures/) | **4 HU-Bundles** nach Lab-Diagnose-Upload `aaidrive-lab-20261230-144132` |
| [`screen-mirror-captures/`](screen-mirror-captures/) | HU Screen Mirror + Desk-Sim Mirror-Tests (`CAP-20261230-161427` Abend, `252342d`) |
| [`captures/CAP-20261230-161554/`](captures/CAP-20261230-161554/) | Spotify + `BINARY_PAYLOAD`-Logger (`252342d`, ~2.9 MiB) — [`forensic-spotify-capture-161554.json`](forensic-spotify-capture-161554.json) |
| [`sim-reference/CAP-20261230-7T-SPOTIFY/`](sim-reference/CAP-20261230-7T-SPOTIFY/) | iDriveSim Spotify-Referenz (`am_registerApp` + Browse) |
| [`lab-diagnosis/`](lab-diagnosis/) | Desk-Kontext vor Fahrt + Hinweis zum Diagnose-Upload |
| [`analysis-hu.json`](analysis-hu.json) | Maschinenindex HU-Captures (`scripts/analyze-aaidrive-research-capture.py`) |
| [`analysis-screen-mirror.json`](analysis-screen-mirror.json) | Maschinenindex Mirror |
| [`forensic-round2-deep.json`](forensic-round2-deep.json) | Forensik Runde 2 (Lifecycle, Cross-Layer, Mirror-Binary) |

**Quelle (Host):** `~/idrive-lab/inbox/aaidrive-captures/` und `~/idrive-lab/inbox/aaidrive-lab-20261230-144132/captures/`.

**Auswertungsberichte:**  
- HU gesamt: [`docs/lab-results/lab-results-20261230-f20-aaidrive-hu-captures.md`](../lab-results/lab-results-20261230-f20-aaidrive-hu-captures.md)  
- Screen Mirroring: [`docs/lab-results/lab-results-20261230-f20-aaidrive-screen-mirror-hu.md`](../lab-results/lab-results-20261230-f20-aaidrive-screen-mirror-hu.md) · **Abend:** [`lab-results-20261230-f20-screen-mirror-capture-161427.md`](../lab-results/lab-results-20261230-f20-screen-mirror-capture-161427.md)  
- Spotify Abend: [`lab-results-20261230-f20-spotify-capture-161554.md`](../lab-results/lab-results-20261230-f20-spotify-capture-161554.md)  
- End-to-End Protocol Flow: [`f20-end-to-end-protocol-flow-20261230.md`](../lab-results/f20-end-to-end-protocol-flow-20261230.md)  
- Gemeinsame Timeline/Diff: [`docs/lab-results/lab-results-20261230-f20-aaidrive-cross-capture-forensics.md`](../lab-results/lab-results-20261230-f20-aaidrive-cross-capture-forensics.md)  
- Forensik Runde 2: [`docs/lab-results/lab-results-20261230-f20-aaidrive-capture-forensic-round2.md`](../lab-results/lab-results-20261230-f20-aaidrive-capture-forensic-round2.md)  
- Forensik Round 2, Rohdatenauswertung: [`docs/lab-results/lab-results-20261230-aaidrive-capture-forensics-round2.md`](../lab-results/lab-results-20261230-aaidrive-capture-forensics-round2.md)  
- Maschinenindex: [`cross-capture-timeline.json`](cross-capture-timeline.json), [`cross-capture-diff.json`](cross-capture-diff.json), [`cross-capture-models.json`](cross-capture-models.json), [`cross-capture-handles.json`](cross-capture-handles.json), [`cross-capture-evidence.json`](cross-capture-evidence.json)  
- Round-2-Daten: [`forensic-model-lifecycle.json`](forensic-model-lifecycle.json), [`forensic-cross-layer-correlation.json`](forensic-cross-layer-correlation.json), [`forensic-image-payloads.json`](forensic-image-payloads.json), [`forensic-handles.json`](forensic-handles.json), [`forensic-resource-plane.json`](forensic-resource-plane.json), [`forensic-errors.json`](forensic-errors.json), [`forensic-capture-integrity.json`](forensic-capture-integrity.json), [`forensic-evidence-graph.json`](forensic-evidence-graph.json), [`capability-update-proposed.json`](capability-update-proposed.json)

**HU-Fotos AAIdrive, übergeben 31.12.2026:** [`docs/basic/screenshots/`](../../basic/screenshots/README.md). Die Durchsuchen-Ansicht liegt unter [`f20-field-20261231-hu-1225-aaidrive-durchsuchen.jpg`](../../basic/screenshots/f20-field-20261231-hu-1225-aaidrive-durchsuchen.jpg). Die Fotos gehören nicht zu den Captures vom 30.12.

**labdbg:** Vormittag `01e11e7` · Abend **`252342d`** (`nomapNonalyticsFull`) · **Phone:** OnePlus 12 (HU-CDS: `Bluetooth: OnePlus 12`)

**Developer-Evidenz (normativ):** [RHMI-SCREEN-MIRROR-F20.md](../../basic/RHMI-SCREEN-MIRROR-F20.md) · [AAIDRIVE-RESEARCH-CAPTURE.md](../../basic/AAIDRIVE-RESEARCH-CAPTURE.md) · Audit **A-2026-198**