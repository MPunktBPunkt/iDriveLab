# Lab: iDrive Basic 0.2.12 RHMI debug channel · 7T + iDriveSim (Morgen — abgebrochen)

> **Fortsetzung / tatsächliche Erfolge am Abend (0.2.14, SSH, Sim):**  
> [lab-results-20261224-basic-7t-0214-sim-ssh-debug.md](lab-results-20261224-basic-7t-0214-sim-ssh-debug.md)

**Datum:** 2026-12-24 (Vormittag)  
**Build:** 0.2.12 (63)  
**Gerät:** OnePlus 7T `e095fdd8`  
**Sim:** `idrivesim-web` aktiv, `127.0.0.1:4004–4008` (TCP-Etch-Tunnel)

## Gradle / JVM

Alle relevanten Module grün auf dem Research-Host:

- `:protocol:test`, `:domain:test`, `:session:test`, `:capture:test`
- `:feature-rhmi:test`, `:idrive-runtime:test`, `:app-basic:testDebugUnitTest`

## 7T (blockiert)

Nach Stromausfall / USB-Flap: `adb` zeigt **`e095fdd8 offline`**; Streamed Install brach ohne Gerät ab.  
WLAN-ADB auf `192.168.178.43` (Ports 38547, 40777, …) **nicht erreichbar**.

**Nach Reconnect ausführen:**

```bash
export ADB_SERIAL=e095fdd8
adb -s e095fdd8 install -r ~/idrive-lab/dist/iDriveBasic-debug.apk
./scripts/lab-basic-idrivesim-rhmi-menu.sh
./scripts/lab-basic-rhmi-debug-channel.sh
```

Erwartung Debug-Smoke: `debug_hello` → `debug_auth_result` ok → mindestens ein `rhmi_event` nach `rhmi/ready`.

## Host-Helfer

Normative Optionen (WLAN, SSH vs VPN, Agent-Konflikt **18765**): [DEVELOPER-LAB-EQUIPMENT.md](../DEVELOPER-LAB-EQUIPMENT.md#rhmi-debugkanal-idrive-basic-7t-schreibtisch).

- `scripts/rhmi-debug-cmd.sh` — ein RPC (7T-Desk: **`RHMI_DEBUG_PORT=18765`**, Host **`127.0.0.1`**, Transport **SSH**)
- `scripts/rhmi-debug-client.sh` — interaktiv (oft VPN/LAN-IP)
- `scripts/lab-basic-rhmi-debug-channel.sh` — UI **RPC+SSH** (Default), Token aus logcat `RhmiDebugChannel`

## Nächster Schritt

USB- oder WLAN-ADB stabil → Skripte oben → dann E22 RPC `rhmi_ack_action` gegen Sim (optional) bzw. F20 Phase-1-Trace.