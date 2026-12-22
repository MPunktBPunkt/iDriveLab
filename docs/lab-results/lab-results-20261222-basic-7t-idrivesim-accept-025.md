# iDrive Basic **0.2.5** — 7T Abnahme gegen iDriveSim (E10–E12)

**Datum:** 2026-12-22 (Europe/Berlin)  
**Gerät:** OnePlus **7T** (`e095fdd8`, USB-ADB)  
**App:** `lab.idrive.basic` **0.2.5** (`versionCode` **47**)  
**Sim:** `idrivesim-web`, `IDRIVESIM_TCP_ETCH_TUNNEL=1`, `adb reverse` 4004–4008  
**Kein F20** — grüner Sim-Lauf ≠ Fahrzeugfreigabe.

## Gesamtergebnis

| ID | Kriterium | Status | Nachweis |
|----|-----------|--------|----------|
| E8 | `basic-minimal` → `rhmi/ready` | **SIM** | [rhmi-menu 22.12.](lab-results-20261222-basic-7t-idrivesim-rhmi-menu.md), Läufe 12:24–12:26 |
| E10 | HU-Menütipp → `rhmi_triggerEvent` | **SIM** | ConnectionDiag `rhmi/open {step=rhmi_triggerEvent}` |
| E11 | `rhmi_setData` aktualisiert Modell | **SIM** | ConnectionDiag `rhmi/open {step=rhmi_setData}` |
| E12 | Layout sichtbar auf simulierter HU | **SIM** | Operator: Eintrag in Media/Radio, Tipp → Folgebildschirm; API: `/api/rhmi/preview-model` Label Modell **444** = „iDrive Basic“ |
| E13 | `rhmi_onActionEvent` → `rhmi_ackActionEvent` | **OPEN** | Im Automationslauf keine stabile HU→Phone-Aktion; manuell nicht als Wire-Journal archiviert |

## Ablauf (Kette)

```text
AUTHENTICATED
  → Profil basic-minimal → Menüeintrag anmelden
  → rhmi/ready
  → Sim: „iDrive Basic“ in Media/Radio (app.lab-idrive-basic)
  → OK / Menütipp auf simulierter HU
  → am_onAppEvent (Sim→Phone)
  → rhmi_triggerEvent → rhmi_setData (Phone→Sim)
  → sichtbares RHMI (phone.app / RHMI-Vorschau)
```

## ConnectionDiag (nach Sim-Tipp, Auszug)

```text
am/app_event {app=lab.idrive.basic}
rhmi/open {step=rhmi_triggerEvent}
rhmi/open {step=rhmi_setData}
```

**Artefakte:** `~/idrive-lab/inbox/basic-verify/accept-manual-20261222T112515Z/logcat.txt`  
**Script:** `./scripts/lab-basic-idrivesim-accept-025.sh` (nach iDriveSim-Fixes: Tunnel-Projection + `TunnelPhoneControl`)

## iDriveSim-Änderungen (Voraussetzung)

Ohne diese Anpassungen erschien der AM-Eintrag nach Reload nicht bzw. ging der Sim-Tipp nicht auf den Tunnel:

- `AmRegisterAppDecoder`: `lab.idrive.basic`, „iDrive Basic“
- `TcpEtchTunnelHostedService`: Projection auch bei `IDRIVESIM_REAL_BT=1`
- `ServiceCollectionExtensions`: `TunnelPhoneControl` für Pfad B vor Real-BT-Coordinator
- Lab-Label **OnePlus 7T** in Medienliste / `lab_peers.json`

## Wiederholung

```bash
export ADB_SERIAL=e095fdd8
./scripts/lab-basic-idrivesim-accept-025.sh
# oder: lab-basic-idrivesim-rhmi-menu.sh, dann in der Sim-Vorschau iDrive Basic wählen + OK
```