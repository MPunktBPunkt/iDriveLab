# iDrive Basic 0.3.4 — LAB tab (7T partial)

| Item | Result |
|------|--------|
| **Build** | `versionCode` 79 · `0.3.4` · `publishBasicDist` OK |
| **Unit tests** | `RhmiLabOperatorCoordinatorTest` + `domain/RhmiDebugLabOperatorTest` PASS |
| **7T install** | WLAN ADB `192.168.178.43:40491` · `adb install -r` **PASS** (`versionName=0.3.4`) |
| **Debug channel auto** | `lab-basic-rhmi-debug-channel.sh` — **no token** (SSH/UI automation; needs saved lab password + drawer taps) |
| **Operator harness** | `scripts/rhmi-lab-operator-harness.sh` — **NOT RUN** (requires open channel + human LAB taps) |

**Manual 7T smoke:** Drawer → **LAB** (vor **Einstellungen**) → Einstellungen RHMI Debug **RPC+SSH** → Kanal öffnen → Host: `scripts/rhmi-lab-operator-harness.sh 127.0.0.1 "$TOKEN"`.

Normativ: [DEVELOPER-RHMI-DEBUG-CHANNEL.md](../basic/DEVELOPER-RHMI-DEBUG-CHANNEL.md) § LAB Operator.