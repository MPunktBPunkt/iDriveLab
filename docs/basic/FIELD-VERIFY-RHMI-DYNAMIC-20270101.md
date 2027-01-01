# Feldverifikation RHMI Dynamic Capability (Pflicht vor Merge-Claim)

**Stand:** 01.01.2027 · **App-Ziel:** Basic **0.5.7** (`versionCode` 107)

Jeder Punkt braucht **F20-MEASURED** (HU-Foto + optional Wire-Capture). Bis dahin im Changelog **SOURCE-CODE-FACT** / **DESK** nur.

| ID | Experiment | Erfolg |
|----|------------|--------|
| `EXP-PIDRIVE-TOOLBAR-NAV` | Nach Fix 0.5.7 alle 6 State-24-Toolbar-Buttons drücken; Screen = Tooltip | offen |
| `EXP-STATE23-PROPERTY-VISIBLE` | `rhmi_setProperty(3,true)` auf State-23-Button; Sichtbarkeit HU | offen |
| `EXP-FAHRERPROFIL-GMETER` | G-Kraft-Cover **455/456** aktualisiert bei CDS-Beschleunigung | offen |
| `EXP-STATUSBAR-WARNING` | Mock/echt niedriger Tank → Statuszeile **638** sichtbar | offen |

Skripte: `lab-basic-idrivesim-rhmi-menu.sh` (Sim-Regression), `lab-basic-idrivesim-diagnose-hu-compare.sh` (Golden-Diff).