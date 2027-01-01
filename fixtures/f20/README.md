# F20 RHMI fixtures

## `f20-rhmi-contract.json` (required for V / contract tests)

Place the AAIdrive-derived contract here (178 actions, 2026-12-30 capture). Both **iDriveLab** and **iDriveSim** must hold **identical** bytes.

```bash
sha256sum fixtures/f20/f20-rhmi-contract.json
# Compare with iDriveSim copy and with scripts/check-f20-rhmi-contract-sha.sh
```

**Status:** File not yet in repo — attach/copy from lab host before running contract-driven tests.

## `fahrerprofil-grafik-vorschau.png`

Target reference for B7c (`DriverGForcePanel`). Copy to `docs/basic/screenshots/fahrerprofil-grafik-vorschau.png` when available.