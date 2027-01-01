# 7T + iDriveSim — iDrive Basic RHMI `basic-minimal` (automatisierter Lauf)

**Datum:** 2026-12-22, ~09:33 (Europe/Berlin)  
**Gerät:** OnePlus **7T** (`e095fdd8`, USB-ADB)  
**App:** `lab.idrive.basic` **0.2.4** (46), `~/idrive-lab/dist/iDriveBasic-debug.apk`  
**Sim:** `idrivesim-web` aktiv, `IDRIVESIM_TCP_ETCH_TUNNEL=1`, `adb reverse` 4004–4008  
**Parity (Desk):** `dotnet test … --filter BasicRhmiParityTests` — **2/2 PASS**  
**Artefakte:** `~/idrive-lab/inbox/basic-verify/basic-7t-rhmi-menu-20261222T083432Z.log` (Script `./scripts/lab-basic-idrivesim-rhmi-menu.sh`), UI `ui-rhmi-20261222T083432Z/`

## Gesamtergebnis

| Schritt | Ergebnis |
|---------|----------|
| Tunnel + SAS + CDS | **PASS** (AUTHENTICATED ~6 s nach App-Start, wie Morgen-Lauf) |
| UI: Menü-Tab → Profil **basic-minimal** → **Menüeintrag anmelden** | **PASS** (UIAutomator + Scroll) |
| RHMI-Kette | **`rhmi/ready`** in ~760 ms nach AM-Create |

## ConnectionDiag (Auszug)

```text
am/create {app=lab.idrive.basic}
am/handle {id=11}
rhmi/bootstrap {app=lab.idrive.basic.rhmi, profile=basic-minimal, types=DESCRIPTION}
am/registered {app=lab.idrive.basic}
rhmi/handle {id=12}
rhmi/ready {app=lab.idrive.basic.rhmi}
```

## Einordnung vs. F20 (22.12.)

| Profil | iDriveSim (lab) | F20 Feld |
|--------|-----------------|----------|
| `basic-minimal` | **MISS → setResource OK → initialize → ready** | **MISS → `setResource failed.`** (Digest) |
| `am-only` | (nicht dieser Lauf) | **AM OK**, `am_onAppEvent` |

Die Simulation verhält sich damit wie geplant **toleranter** als die HU für nicht-whitelistete DESCRIPTION — siehe [idrivesim lab-results 22.12.](https://github.com/MPunktBPunkt/iDriveSim/blob/main/docs/lab-results-20261222-basic-7t-idrivesim-tunnel.md) und `BasicRhmiParityTests`.

## Wiederholung

```bash
export ADB_SERIAL=e095fdd8 LAB_DEVICE_PIN='(aus Umgebung / Keystore, nicht im Repo)'
systemctl --user is-active idrivesim-web
cd /home/martin/projects/idrivelab
./scripts/lab-basic-idrivesim-rhmi-menu.sh
```

**Siehe auch:** [F20 checkResource 22.12.](lab-results-20261222-f20-basic-0.2.4-checkresource.md), [RHMI-EVIDENCE](../basic/RHMI-EVIDENCE.md)