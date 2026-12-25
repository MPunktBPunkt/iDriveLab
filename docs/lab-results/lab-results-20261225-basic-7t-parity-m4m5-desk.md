# Desk · Basic RHMI M4/M5 Parität (25.12.2026)

**Scope:** Golden-Traces F20 **#34** / **#36**, SAS-Leaf **spotify**, Verify-Skripte. **Kein** 7T-Telefon in diesem Lauf (adb: kein Gerät).

## M4 — Golden JSONL

| Fixture | Quelle | Inhalt |
|---------|--------|--------|
| `idrivesim/fixtures/golden/basic-id5-run34-etch.jsonl` | Inbox `run-…-34-a2cfbb46…json` | Bootstrap-Schritte → **CACHED** / **OK** |
| `idrivesim/fixtures/golden/basic-id5-run36-shell-setdata.jsonl` | Inbox `run-…-36-b78c5e27…json` | Modelle **447, 445, 456, 455** |

Generator: `idrivesim/scripts/normalize_basic_menu_export.py --create`.

Tests: `BasicId5GoldenTraceTests`, `BasicRhmiParityTests` (Spotify/Smartthings-Leaf).

## M5 — Deploy (Desk)

```text
/home/martin/projects/idrivesim/scripts/deploy-and-verify-basic-parity.sh  → PASS
systemctl --user is-active idrivesim-web.service                         → active
verify-idrivesim-f20-parity.sh                                           → PASS (F20 SAS + M2b/M3 + Basic + Golden)
```

## 7T (offen)

Mit angeschlossenem Lab-Phone:

```bash
cd /home/martin/projects/idrivelab
./scripts/lab-basic-parity-m5.sh
```

Erwartung: `lab-basic-idrivesim-verify.sh` + `lab-basic-idrivesim-rhmi-menu.sh` (Default + `basic-minimal`); Logs unter `~/idrive-lab/inbox/basic-verify/m5-parity-*`.

## Sim-Env (Referenz)

- `IDRIVESIM_PROFILE=f20-field` — Leaf default **spotify** (`IDRIVESIM_RHMI_SAS_LEAF`)
- `IDRIVESIM_TCP_ETCH_TUNNEL=1` — Ports **4004–4008**