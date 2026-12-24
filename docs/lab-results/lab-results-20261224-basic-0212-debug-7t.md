# Lab: iDrive Basic 0.2.12 RHMI debug channel · 7T + iDriveSim

**Datum:** 2026-12-24  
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

- `scripts/rhmi-debug-client.sh` — manuell mit Token aus Einstellungen
- `scripts/lab-basic-rhmi-debug-channel.sh` — UI TRACE + `adb reverse tcp:18765` + Auth (Token aus logcat `RhmiDebugChannel`, nur Debug-APK)

## Nächster Schritt

USB- oder WLAN-ADB stabil → Skripte oben → dann E22 RPC `rhmi_ack_action` gegen Sim (optional) bzw. F20 Phase-1-Trace.