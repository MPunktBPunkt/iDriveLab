# Lab-Stack — Möglichkeiten (Debian, iDriveSim, iDriveLab, ADB, Lab Agent)

Stand **2026-12-14**. Zentrale Übersicht für **OnePlus 7T** am **CSR-Lab** auf DebianCursor. Details: [LAB-PHONE-ADB-CAPABILITIES.md](LAB-PHONE-ADB-CAPABILITIES.md), [LAB-AGENT-IDRIVELAB.md](LAB-AGENT-IDRIVELAB.md), [LAB-B3-SAS-VERIFICATION.md](LAB-B3-SAS-VERIFICATION.md), Mobile-Lab [`LAB-MOEGLICHKEITEN.md`](../../mobile/android-lab/LAB-MOEGLICHKEITEN.md), [`AGENT-APK.md`](../../mobile/android-lab/AGENT-APK.md).

Legende: **TESTED** · **FACT** · **OUT_OF_SCOPE**

---

## 1. Rollen

| Komponente | Adresse / Paket | Aufgabe |
|------------|-----------------|--------|
| **DebianCursor** | CT, `192.168.178.187` | Cursor, `adb`, Gradle, SFTP-Inbox `~/idrive-lab/inbox/`, Captures |
| **iDriveSim.Web** | `:38304`, systemd `idrivesim-web` | HU-Stub, Preview, BCL/RFCOMM-Bridge |
| **Proxmox BlueZ** | `root@192.168.178.108`, CSR `00:1A:7D:DA:71:02` | RF-Gegenstelle **BMW 38304**, Kanal **6**, Bridge `127.0.0.1:38306` |
| **OnePlus 7T** | WLAN `192.168.178.43`, BT `48:01:C5:6A:4A:1C` | iDriveLab, AAIdrive labdbg, myBMW |
| **iDriveLab** | `lab.idrive.console` | RFCOMM/BCL, SAS, Session-Mitschnitt, SFTP Senden |
| **Lab Agent** | `lab.mobile.agent` **0.1.0**, `:18765` loopback | HTTP: Bond, RFCOMM-Probe, Pairing-UI |
| **myBMW** | `de.bmw.connected.mobile20.row` | OEM `getCertificates` / `signChallenge` |
| **AAIdrive labdbg** | `me.hufman.androidautoidrive.labdbg` | Referenz-App, Car/MyBMW-Tunnel |

**ADB steuert kein RF.** Kopplung = Bluetooth Handy ↔ CSR; Agent/ADB nur Vorbereitung und Diagnose.

---

## 2. Debian / Research-Host

| Möglichkeit | Nutzen |
|-------------|--------|
| **Gradle** | `iDriveLab-debug.apk` → `~/idrive-lab/dist/` |
| **SFTP-Inbox** | Sessions von App **Senden** → Analyse, Jobs (`SSH-RESEARCH-BRIDGE.md`) |
| **B3-Forensik** | `bt-analyzer` … `FIELD_B3_GATEB` auschecken, `prepare-b3-golden-bundle.sh` |
| **Offline SAS** | `inventory-sas-leaves.py`, `verify-sas-sign-response.py`, `build-sas-credential-matrix.py` |
| **iDriveSim** | Service-Status, `curl :38304/api/state`, Preview `http://192.168.178.187:38304` |
| **SSH zur Bridge** | Host `.108`: `bluetoothctl`, `idrivesim-rfcomm-bridge`, A2DP (`bt_host_a2dp.sh`) |
| **Skripte** | `scripts/lab-verify-b3-sas-stack.sh` — Pre-Flight B3/SAS-Lab |

**OUT_OF_SCOPE ohne Extra:** HCI `btsnoop` aus `/data/misc` (kein Root), Play-Store-Updates automatisieren.

---

## 3. iDriveSim

| Möglichkeit | Details |
|-------------|---------|
| **Real BT** | `IDRIVESIM_REAL_BT=1`, Peer-MAC 7T in `idrivesim-web.service` |
| **RFCOMM → BCL** | Phone INIT/HANDSHAKE, Etch **4004**, SAS-Stub (nimmt viele PKCS#7-Klassen an) |
| **Session-Inbox** | Tuning, RHMI-Spine, Analyzer — `IDRIVELAB-SESSION-INBOX.md` (idrivesim Repo) |
| **Tunnel-Doku** | `CONNECTED-LOCALHOST-TUNNEL.md` — **myBMW localhost 4004–8** ≠ Sim-Bridge **38306** |
| **Lab Agent Shell** | `idrivesim/scripts/lab_agent_phone.sh` — health, bond-bmw, rfcomm-probe |

**Grenze:** Sim-**grün** beweist **nicht** F20-Trust (Fall A vs Fall B).

---

## 4. iDriveLab (Phone)

| Bereich | Möglichkeit |
|---------|-------------|
| **RFCOMM** | Direkt zum CSR (Forschung / Sim); Kanal 6 / SPP |
| **myBMW-Tunnel** | TCP `127.0.0.1:400x` — **F20-Feldpfad**, nicht Sim-RFCOMM |
| **SAS** | `sas_certificate` → Challenge → OEM-`signChallenge` → `sas_login` |
| **Golden / Kit** | `files/secrets/sas-bundle.p7b`, `sas-app.p7b`, `sas-reference.p7b` |
| **Desk-SAS** | Kontext → **SAS testen (lokal)** → `desk-sas-journal` |
| **Lab Agent UI** | Verbindung → Karte **Lab Agent** (Status, BMW koppeln, RFCOMM ch6) |
| **Sessions** | `packets.bin`, `events.jsonl`, **Senden** → `192.168.178.187` |

Build: `~/idrive-lab/dist/iDriveLab-debug.apk` oder App **Update holen**.

---

## 4b. AAIdrive labdbg (Phone)

| Bereich | Möglichkeit |
|---------|-------------|
| **Paket** | `me.hufman.androidautoidrive.labdbg` (Debug-Build, `SAS_WIRE_DEBUG`) — **nicht parallel** zur Play-Store-AAIdrive (`INSTALL_FAILED_DUPLICATE_PERMISSION` wegen `io.bimmergestalt.permission.CDS_*`) |
| **OEM-SAS** | `SAS_USE_RELEASE_OEM_PACKAGE` → SecurityContext wie Release (`me.hufman.androidautoidrive`) |
| **SAS-Mitschnitt** | Nach HU-Verbindung: `files/lab/sas-wire/` (`last-wire-bundle.p7b`, Journal, Challenge/Sign) |
| **SSH** | Support → **Research-Host (SSH)** — **SAS-Diagnose senden** → `~/idrive-lab/inbox/aaidrive-sas-<stamp>/` |
| **Update** | **Lab-Update holen** → `idrive-lab/dist/AAIdrive-labdbg-debug.apk` |

Build/publish: AAIdrive-Repo `scripts/publish-lab-apk.sh` auf DebianCursor.

**Download (WLAN / VPN zum Research-Host):** [Lab-Index](http://192.168.178.187:8765/) · [AAIdrive-labdbg-debug.apk](http://192.168.178.187:8765/AAIdrive-labdbg-debug.apk) (`python3 -m http.server 8765` in `~/idrive-lab/dist`).

---

## 5. ADB (WLAN/USB)

| Möglichkeit | Beispiel |
|-------------|----------|
| Install/Update | `adb install -r …iDriveLab-debug.apk`, `deploy-sas-bundle.sh` |
| Secrets | `adb shell run-as lab.idrive.console …/files/secrets/` |
| Diagnose | `logcat`, `dumpsys bluetooth_manager`, Screenshot |
| BT-Hilfe | `svc bluetooth enable`, Bluetooth-Settings-Intent |
| PIN / UI | `input text`, `uiautomator dump` — siehe `mobile/android-lab/CAPABILITIES.md` |
| Port | **dynamisch** (35000–45000); `adb-wlan-connect.sh` |

Skripte unter `mobile/android-lab/scripts/`.

---

## 6. Lab Agent (`agent.apk`)

**API** (vom Host nach `adb forward tcp:18765 tcp:18765`):

| Endpoint | Zweck |
|----------|--------|
| `GET /api/health` | Version **0.1.0** |
| `GET /api/bt/status` | bonded/discovered, ACL, Accessibility |
| `POST /api/bt/bond-bmw` | Bond CSR |
| `POST /api/bt/rfcomm-probe` | SPP Kanal 6 Test |
| `POST /api/ui/confirm-pairing` | Accessibility Kopplungsdialog |

**TESTED 2026-12-14:** Bond + ACL zu **BMW 38304**, RFCOMM ch6 **OK**.

**Ersetzt nicht:** iDriveLab-BCL, SAS, Etch-Mitschnitt.

---

## 7. Typische Workflows

### B3 / SAS verifizieren

Siehe [LAB-B3-SAS-VERIFICATION.md](LAB-B3-SAS-VERIFICATION.md) und `./scripts/lab-verify-b3-sas-stack.sh`.

### Sim-Session (iDriveLab)

1. Agent: RFCOMM ch6 OK.  
2. Android: BMW **verbunden**.  
3. Host: Bridge + A2DP.  
4. iDriveLab: RFCOMM → Connect → **Anmelden** (oder ADB `START_AUTH` / Auto-Anmelden — [LAB-ADB-IDRIVELAB.md](LAB-ADB-IDRIVELAB.md)).  
5. **Senden** → Inbox analysieren.

### AAIdrive labdbg

myBMW verbunden am Fahrzeug/Sim; eigene Paket-Identität — Vergleich zu iDriveLab-SAS in [AAIDRIVE-DEEP-ANALYSIS.md](AAIDRIVE-DEEP-ANALYSIS.md).

---

## 8. Entscheidungsbaum

```text
Ziel?
├─ BT koppeln / RFCOMM testen     → Lab Agent oder adb-bt-bmw-pair.sh
├─ SAS ohne HU (B3-Challenge)     → iDriveLab Kontext → SAS testen (lokal)
├─ SAS mit Sim-HU                 → iDriveLab RFCOMM + Anmelden
├─ F20 SAS                        → Auto + myBMW-Tunnel / Golden-Wire (nicht Sim-only)
└─ Protokoll analysieren          → Session Inbox auf .187
```

---

## 9. Verweise

| Dokument | Inhalt |
|----------|--------|
| [LAB-PHONE-ADB-CAPABILITIES.md](LAB-PHONE-ADB-CAPABILITIES.md) | 7T, ADB-Matrix |
| [LAB-AGENT-IDRIVELAB.md](LAB-AGENT-IDRIVELAB.md) | Agent ↔ iDriveLab Backlog |
| [LAB-B3-SAS-VERIFICATION.md](LAB-B3-SAS-VERIFICATION.md) | B3-SAS-Stufen A–D |
| [lab-results-20261214-b3-sas-7t.md](../lab-results/lab-results-20261214-b3-sas-7t.md) | Messung 14.12.2026 |
| [lab-results-20261214-ab-sim-7t.md](../lab-results/lab-results-20261214-ab-sim-7t.md) | A/B AAIdrive vs iDriveLab (Sim, 14.12.) |
| [lab-results-20261214-idrivelab-036-preflight.md](../lab-results/lab-results-20261214-idrivelab-036-preflight.md) | iDriveLab **0.3.36** Link-Preflight |
| [lab-results-20261215-f20-idrivelab-046-authenticated.md](../lab-results/lab-results-20261215-f20-idrivelab-046-authenticated.md) | F20 SAS **AUTHENTICATED** (**0.3.46**, 15.12.) |
| [F20-CDS-DATA.md](F20-CDS-DATA.md) | CDS-Live / Capabilities nach SAS (**0.3.48**) |
| [SSH-RESEARCH-BRIDGE.md](SSH-RESEARCH-BRIDGE.md) | SFTP / Jobs |
| [F20-SAS-B3-GOLDEN-WIRE.md](F20-SAS-B3-GOLDEN-WIRE.md) | F20-Diskriminator |
| iDriveSim | `docs/LAB-REAL-BT-ONEPLUS.md`, `docs/LAB-AGENT-PHONE.md` |