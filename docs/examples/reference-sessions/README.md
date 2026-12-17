# Reference sessions (in git)

Vollständige iDriveLab-Aufnahmen zum Offline-Nachvollziehen von **CDS** und **RHMI** ohne Research-Host-Inbox. Schema: [DEVELOPER-SESSION-FORMAT.md](../../DEVELOPER-SESSION-FORMAT.md).

| Session | App | Fokus |
|---------|-----|--------|
| `session-20261216-080626/` | **0.4.5** | F20 myBMW-Tunnel: **264** CDS-Subscribe, **179** distinct **RESPONSE**; RHMI Lab + Minimal DESCRIPTION abgelehnt; `LAB_DIAG` Capabilities/Overlay |
| `session-20261216-075256/` | **0.4.4** | Gleicher Tag, schmalere Probe: **4×** CDS **RESPONSE**, **`hu_menu_blocked`** / `am_onAppEvent`, RHMI `setResource failed` |
| `session-20261217-074424/` | **0.4.10** | F20 CDS-**Einmallese** (kein Dauer-Subscribe): **167** distinct **RESPONSE**; Referenz ergänzt **`vehicle.fasStatus`** (ident **746**); siehe [lab-results-20261217-f20-idrivelab-0410-cds-rhmi-tab.md](../../lab-results/lab-results-20261217-f20-idrivelab-0410-cds-rhmi-tab.md) |

Kein `vehicle.VIN` in diesen Mitschnitten. Ursprung: `~/idrive-lab/inbox/` (Research-Host). Auswertung: [lab-results-20261216-f20-idrivelab-044-hu-menu-cds.md](../../lab-results/lab-results-20261216-f20-idrivelab-044-hu-menu-cds.md).

```bash
rg 'LAB_DIAG|rhmi_|cds_onPropertyChangedEvent' docs/examples/reference-sessions/session-20261216-075256/events.jsonl
wc -l docs/examples/reference-sessions/session-20261216-080626/cds.jsonl
```