# iDriveSim parity slices S1–S4 (31.12.2026)

**Repo:** [iDriveSim](https://github.com/MPunktBPunkt/iDriveSim) · **Evidence:** [F20 end-to-end flow](f20-end-to-end-protocol-flow-20261230.md), Basic **0.5.x** Fahrerprofil CDS

| Slice | Sim change | Regression |
|-------|------------|------------|
| **S1** State-aware shell `setData` | `audioHmiState` per handle; shell models **447/445/456/455** → **MISSING** in nav states **11/16/18** (`f20-field`, `IDRIVESIM_RHMI_STRICT_STATE`); `rhmi_setState` / `rhmi_getState` | `BasicId5StatePolicyTests`, golden `basic-id5-state-shell-missing.jsonl` |
| **S2** PiDrive listen | Fixture `pidrive-list-570-sample.json` (rows from F20 **161554** wire) | `BasicId5StatePolicyTests.PiDrive_list_fixture_*` |
| **S3** `rhmi_setProperty` | VISIBLE + list column width (property **6**) → `RhmiLayoutBook` / Web-Preview revision | Stub `NoteLayoutProperty`, `RhmiSetPropertySeen` |
| **S4** CDS Fahrerprofil | Default profile `cds_idle_sport.json`: `driving.averageSpeed`, `driving.acceleratorPedal`, `speedDisplayed` synced | Desk: Basic Fahrerprofil tab against Sim CDS push |
| **S5** Now-playing display | Rotate + 5 s auto-cycle (Cover/Metadata/Progress); optional playback sim for **451/452/462** wire | `NowPlayingLabTests` |
| **S6** Screen mirror | Handles **25+26**, **531** IMAGEDATA, `inject-frame?mirror=1` (A-2026-199 desk) | `ScreenMirrorSetDataTests` |

**Desk verify (host):**

```bash
cd ~/projects/idrivesim
./scripts/verify-idrivesim-f20-parity.sh
dotnet test tests/iDriveSim.Bcl.Tests -c Release --filter FullyQualifiedName~BasicId5
```

**7T:** `./scripts/lab-basic-idrivesim-rhmi-menu.sh` (optional `BASIC_RHMI_PROFILE=id5-pidrive-basic-rhmi`).