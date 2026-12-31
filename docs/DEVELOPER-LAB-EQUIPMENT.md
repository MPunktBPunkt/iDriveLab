# Lab-Ausstattung — Hardware, Hosts und Testwege

Normative Übersicht für **Entwickler und Agenten**: welche Maschinen, Geräte und Dienste zum Testen von **iDriveLab**, **iDrive Basic**, **iDriveSim** und **AAIdrive labdbg** gehören. Detail-Handbücher verlinken; IP-Adressen und Seriennummern können sich ändern — vor Automatisierung live prüfen.

**Stand:** Dezember 2026

## Kurzüberblick

| Rolle | Was | Typische Adresse / ID |
|-------|-----|------------------------|
| **Research-Host (Cursor)** | Gradle, `adb`, SFTP-Inbox, Dist-APKs | LXC **DebianCursor**, `192.168.178.187`, User `martin` |
| **Proxmox / RF-Host** | USB-Durchreichung, BlueZ, CSR-„BMW“ | **`root@192.168.178.108`** |
| **Lab-Handy** | iDriveSim-Schreibtisch, Regression | OnePlus **7T** (`HD1900`), ADB **`e095fdd8`**, WLAN **`192.168.178.43`** |
| **Feld-Handy** | F20 im Auto, myBMW-Tunnel | z. B. OnePlus **CPH2581** / **12** — nicht der Standard-7T-Sim-Peer |
| **Sim** | HU-Stub, Etch-Tunnel, optional Real-BT | Repo **`idrivesim`**, User-Unit **`idrivesim-web`** |
| **Fahrzeug** | Referenz-HU | BMW **F20** (iDrive), myBMW **`de.bmw.connected.mobile20.row`** |

---

## Netz-Topologie (Heim-Lab)

```mermaid
flowchart LR
  subgraph lan["Heimnetz 192.168.178.0/24"]
    CT["DebianCursor CT .187\nGradle adb SFTP dist"]
    PVE["Proxmox .108\nBlueZ CSR BMW 38304"]
    PH7["OnePlus 7T .43\nWLAN/USB ADB"]
    PHF["Feld-Handy\nmyBMW F20"]
  end
  F20["F20 Headunit"]
  PHF <-->|BT Classic / myBMW| F20
  PH7 <-->|RFCOMM Sim optional| PVE
  CT <-->|adb reverse 4004-4008| PH7
  CT -->|127.0.0.1 Etch| SIM["idrivesim-web"]
  PH7 -->|127.0.0.1:400x tunnel| SIM
```

**ADB ersetzt kein Bluetooth.** Am Schreibtisch: Phone ↔ CSR (Sim) oder Phone ↔ localhost (Tunnel-Pfad B). Im Auto: Phone ↔ F20 über myBMW; der Research-Host sieht nur SFTP/JSON-Uploads und optional WLAN-ADB.

---

## Research-Host (PC / Container)

### DebianCursor (Haupt-Arbeitsplatz)

| | |
|--|--|
| **Zweck** | Cursor/Agent, Git-Repos, Android-Build, Session-Analyse |
| **IP** | `192.168.178.187` (SSH/SFTP User **`martin`**) |
| **Repos (lokal)** | `/home/martin/projects/idrivelab`, `idrivesim`, `mobile`, ggf. AAIdrive-Spiegel |
| **Lab-Daten (nicht Git)** | `~/idrive-lab/dist/` (APKs, `sas-*.p7b`, `basic-rhmi/`), `~/idrive-lab/inbox/` (Sessions, Status-JSON) |
| **Android SDK** | `$HOME/Android/Sdk` — `ANDROID_HOME` setzen, wenn `local.properties` `sdk.dir` stale ist |
| **JDK** | Temurin **17** für Gradle, z. B. `$HOME/.gradle/jdks/eclipse_adoptium-17-amd64-linux.2` |
| **Debug-Keystore** | `~/.idrivelab/debug.keystore` (in-place Updates per **Update holen**) |

### Verzeichnis `~/idrive-lab/`

| Pfad | Inhalt |
|------|--------|
| `dist/iDriveLab-debug.apk` | Lab-App nach `publishLabDist` |
| `dist/iDriveBasic-debug.apk` | Basic nach `publishBasicDist` (**0.2.6.8+**: SAS+ID5 im APK, ~20 MiB) |
| `dist/iDriveBasic-debug.version.txt` | `versionName (versionCode)` für Button-Check |
| `dist/AAIdrive-labdbg-debug.apk` | AAIdrive-Lab-Build (`AAIdrive/scripts/build-lab-apk.sh` → `publish-lab-apk.sh`) |
| `secrets/aaidrive-gradle.properties` | Spotify/Maps-Keys für labdbg-Build (nicht Git); Vorlage in AAIdrive `docs/lab-music-build.example.properties` |
| `dist/sas-app.p7b` | Kit-Merge-Material (Pre-Build in Apps, nicht committen) |
| `dist/basic-rhmi/` | SFTP-Katalog für Basic Menü-Profile (`sync-basic-rhmi-dist.sh`) |
| `dist/probe-f20-lab.json` | CDS-Probe-Referenz |
| `inbox/session-*/` | iDriveLab **Senden** (`events.jsonl`, `packets.bin`, …) |
| `inbox/status/` | iDriveLab **Status senden** |
| `inbox/basic-status/` | iDrive Basic **Diagnose senden** |
| `inbox/basic-verify/` | Agent-/Skript-Logcat (`lab-basic-idrivesim-*.sh`) |
| `inbox/basic-debug-probes/` | Cursor-Batch `rhmi-debug-remote-lab.sh` (RPC-JSONL) |

### HTTP-Download (WLAN)

```text
http://192.168.178.187:8765/
```

`python3 -m http.server 8765` in `~/idrive-lab/dist/` — `index.html` listet Debug-APKs. Nur Heim-WLAN/VPN.

Ausführlich: [INFRA-SSH-BRIDGE.md](INFRA-SSH-BRIDGE.md).

---

## Proxmox und Bluetooth-Host

| | |
|--|--|
| **Host** | **`192.168.178.108`** (Proxmox) |
| **LXC** | **CT 100** = DebianCursor (`.187`) |
| **RF** | CSR-Adapter, Gegenstelle alias **„BMW 38304“**, Kanal **6** / SPP für iDriveSim Real-BT |
| **Dienste (Host)** | `idrivesim-rfcomm-bridge`, Pair-Agent, ggf. A2DP (`bt_host_a2dp.sh`) |
| **USB → CT** | OnePlus per `lxc` cgroup/mount; Gerätenummer wechselt — Skript `mobile/android-lab/scripts/sync-oneplus-usb-to-ct.sh` |

**Konflikt:** Nur **ein** `adb`-Server (Host **oder** CT) soll das USB-Gerät halten. Lange Läufe: **WLAN-ADB** zum 7T bevorzugen; USB für kurze Installs.

---

## OnePlus 7T (Dediziertes Lab-Handy)

| Feld | Wert (Stand 2026-12) |
|------|----------------------|
| Modell | **HD1900** (OnePlus 7T), Android **12**, SDK **31** |
| USB-Seriennummer | **`e095fdd8`** |
| WLAN | **`192.168.178.43`** — Wireless-Debugging-**Port dynamisch** (35000–45000) |
| Bluetooth-MAC | **`48:01:C5:6A:4A:1C`** (Sim-Peer) |
| Apps (typisch) | `lab.idrive.console`, `lab.idrive.basic`, `de.bmw.connected.mobile20.row`, AAIdrive labdbg |

**Zugang**

```bash
# Empfohlen (USB wenn online, sonst WLAN-Scan):
/home/martin/projects/mobile/android-lab/scripts/adb-lab-connect.sh
source /home/martin/projects/mobile/android-lab/logs/adb-lab.env

# Nach Stromausfall: zuerst WLAN, USB-Modus per ADB vorbereiten:
# adb-lab-connect.sh --wlan-only --prepare-usb  →  Kabel neu  →  adb-lab-connect.sh
```

Siehe **`~/projects/mobile/android-lab/LAB-ADB-WORKFLOW.md`**.

```bash
export ONEPLUS_ADB_PORT=<port>    # optional, vom Handy „Wireless debugging“
/home/martin/projects/mobile/android-lab/scripts/adb-wlan-connect.sh
```

**Entsperren / Display:** Für UIAutomator-Läufe Keyguard beachten — Ablauf und Grenzen in  
`/home/martin/projects/mobile/android-lab/CAPABILITIES.md` (Umgebungsvariable **`LAB_DEVICE_PIN`** für Skripte).

**Nicht der 7T:** Feldmessungen am **F20** (Tunnel **4007**, `lab.idrive.basic` AUTHENTICATED) laufen auf dem **Auto-Handy**, nicht am Sim-7T.

Canonical ADB-Doku (Mobile-Repo): [android-lab/CAPABILITIES.md](https://github.com/MPunktBPunkt/mobile/blob/main/android-lab/CAPABILITIES.md) (Pfad lokal: `~/projects/mobile/android-lab/CAPABILITIES.md`).

### WLAN-ADB — Optionen am 7T

| Weg | Wann | Befehl / Hinweis |
|-----|------|-------------------|
| **USB** | Kurze Installs, erste Paarung | `export ADB_SERIAL=e095fdd8` |
| **WLAN** | Lange Läufe, `adb reverse`, Logcat, Debug-RPC | Port vom Handy (**Drahtloses Debugging**), nicht fest **40777** |
| **Port finden** | `adb-wlan-connect.sh` ohne `ONEPLUS_ADB_PORT` scannt idealerweise **35000–45000** (`nmap`); sonst manuell TCP-Scan oder Anzeige auf dem Gerät | Beispiel **2026-12-24:** `40203` |
| **Connect** | `adb connect 192.168.178.43:<port>` | `export ADB_SERIAL=192.168.178.43:<port>` |
| **Parallel USB+WLAN** | Beide `adb devices` möglich | Kaltstart Basic bis **`AUTHENTICATED`** kann bei **`sas/start`** hängen — App neu starten oder für diesen Schritt **einen** Transport nutzen |
| **APK ohne Reinstall** | WLAN-Install hängt oft | `BASIC_APK=/tmp/skip` (nicht existierender Pfad) bei `lab-basic-idrivesim-rhmi-menu.sh` |
| **SAS-Wartezeit** | WLAN langsamer | `AUTH_WAIT_SEC=90` |

`adb reverse tcp:4004–4008` funktioniert mit **WLAN-Serial** genauso wie über USB (iDriveSim auf dem Research-Host).

Erstes Pairing von neuem Host: ggf. `adb pair <ip>:<pair-port>` (6-stelliger Code auf dem Handy, nicht die Display-PIN).

---

## RHMI-Debugkanal (iDrive Basic, 7T-Schreibtisch)

Der **7T** hat **kein VPN** — am Desk **Transport SSH**, nicht VPN. Feldtelefon im Heimnetz kann **VPN** nutzen (Bind `0.0.0.0:18765`).

| Transport | Handy bindet | Research-Host verbindet zu |
|-----------|--------------|----------------------------|
| **SSH** | `127.0.0.1:18765` + JSch **Reverse-Forward** auf **192.168.178.187** | **`127.0.0.1:18765`** |
| **VPN** | `0.0.0.0:18765` | **LAN-IP des Handys** `:18765` |
| **adb reverse** (optional) | Loopback auf dem Phone | `ADB_REVERSE_PORT=28765` → Gerät `18765` (nur wenn kein SSH-Forward nötig) |

**Voraussetzungen SSH:** In Basic **Einstellungen** Lab-SSH gespeichert (Host **192.168.178.187**, User **martin**, Passwort wie für SFTP/Diagnose). UI: **RPC** (oder TRACE) → **SSH** → **Debug-Kanal öffnen**. Volltoken nur in Logcat: Tag **`RhmiDebugChannel:I`**, Zeile `lab token (logcat only, do not forward): …`.

**Port-Konflikt:** **`lab.mobile.agent`** (Lab Agent HTTP) lauscht ebenfalls auf **`127.0.0.1:18765`**. Vor dem Basic-Debugkanal:

```bash
adb -s "$ADB_SERIAL" shell am force-stop lab.mobile.agent
```

**Smoke vom Host:**

```bash
TOKEN=$(adb -s "$ADB_SERIAL" logcat -d -s RhmiDebugChannel:I \
  | sed -n 's/.*lab token (logcat only, do not forward): //p' | tail -1)
RHMI_DEBUG_PORT=18765 ./scripts/rhmi-debug-cmd.sh 127.0.0.1 "$TOKEN" rhmi_diagnose
```

`rhmi_diagnose` liefert **`rhmi_session_inactive`**, bis ein Menüprofil angemeldet ist (`rhmi/ready` in `ConnectionDiag`). Protokoll und RPC-Allowlist: [basic/DEVELOPER-RHMI-DEBUG-CHANNEL.md](basic/DEVELOPER-RHMI-DEBUG-CHANNEL.md).

**UI-Automation:** Drawer **Einstellungen** zuverlässig vom Tab **Fahrt** (**Menü öffnen** ~119×186 → **Einstellungen**). Vom Tab **Menü** (Feldtest-Assistent) fehlen Hamburger/Einstellungen oft im UIAutomator-Dump — manuell navigieren oder zuerst **Fahrt** wählen. Shared Helfer: `idrivelab/scripts/lib/basic-ui-adb.sh`. **LAB Operator Akzeptanz (7T):** [basic/RHMI-LAB-OPERATOR-7T.md](basic/RHMI-LAB-OPERATOR-7T.md) · `rhmi-lab-operator-harness-7t.sh`.

**Empfohlene Reihenfolge (Desk):** Agent stoppen → `adb reverse` 4004–4008 → Basic **AUTHENTICATED** → Menü **Menüeintrag anmelden** → `rhmi/ready` → Debugkanal **RPC+SSH** → Host-RPC.

---

## ADB — was wir damit machen

| Aufgabe | iDriveLab | iDrive Basic |
|---------|-----------|----------------|
| APK installieren | `adb install -r ~/idrive-lab/dist/iDriveLab-debug.apk` | `…/iDriveBasic-debug.apk` |
| Tunnel zum Sim | `adb reverse tcp:4004-4008 tcp:4004-4008` | gleich |
| Ferne SAS (Lab) | Intents `CONNECT_TUNNEL`, `START_AUTH` | — |
| Logcat | `ConnectionDiag`, Session-Tags | `ConnectionDiag`, `MyBmwTunnelSas` |
| UI-Hilfe | `content-desc` **Anmelden** | Menü-Tab, `uiautomator dump` |

Lab-Intents und Auto-Anmelden: [LAB-ADB.md](LAB-ADB.md).

**iDriveLab Lab-Agent** (`lab.mobile.agent`, HTTP loopback): [LAB-AGENT.md](LAB-AGENT.md).

---

## iDriveSim (Simulationsprojekt)

| | |
|--|--|
| **Repo** | `/home/martin/projects/idrivesim` |
| **Dienst** | `systemctl --user is-active idrivesim-web` |
| **Etch-Tunnel (Pfad B)** | `IDRIVESIM_TCP_ETCH_TUNNEL=1`, Listener **`127.0.0.1:4004–4008`** |
| **Preview / API** | oft **`http://192.168.178.187:38304/`** (Port je nach Unit-Env) |
| **Real-BT** | `IDRIVESIM_REAL_BT=1`, Peer-MAC 7T in Service-Datei |
| **Tests** | `dotnet test tests/iDriveSim.Parity.Tests` (z. B. `BasicRhmiParityTests`) |

**Wichtig:** Sim-**lab**-Profil kann Basic-RHMI **`rhmi/ready`** liefern; **F20**/`f20-field` lehnt dieselbe DESCRIPTION ohne SAS-Digest ab — Parität bewusst getrennt dokumentiert.

Transport: [LAB-TRANSPORT-TUNNEL.md](LAB-TRANSPORT-TUNNEL.md) · Sim-Doku im **idrivesim**-Repo (`docs/`, `CONNECTED-LOCALHOST-TUNNEL.md`).  
**Basic RHMI → Sim (Implementierungsplan inkl. 7T-Skripte):** [PLAN-BASIC-RHMI-PARITAET-20261225.md](https://github.com/MPunktBPunkt/iDriveSim/blob/main/docs/PLAN-BASIC-RHMI-PARITAET-20261225.md).

---

## Software-Repos und Gradle-Module

| Repo | Paket(e) | Dist-Task |
|------|----------|-----------|
| **idrivelab** | `lab.idrive.console`, `lab.idrive.basic` | `:app:publishLabDist`, `:app-basic:publishBasicDist` |
| **idrivesim** | HU-Runtime, BCL/Etch | `dotnet build` / User-Service |
| **mobile** | `lab.mobile.agent`, ADB-Skripte | Agent-APK separat |

iDrive Basic Baukasten: [basic/DEVELOPER-BASIC.md](basic/DEVELOPER-BASIC.md) · Architektur: [DEVELOPER-ARCHITECTURE.md](DEVELOPER-ARCHITECTURE.md).

---

## Typische Test-Pfade

### A — 7T + iDriveSim (Schreibtisch, Tunnel)

Voraussetzungen: `idrivesim-web` aktiv, `adb reverse`, myBMW auf dem 7T für `signChallenge`.

```bash
export ADB_SERIAL=e095fdd8 ANDROID_HOME=$HOME/Android/Sdk   # oder 192.168.178.43:<wlan-port>
cd /home/martin/projects/idrivelab
./scripts/lab-basic-idrivesim-verify.sh          # SAS + CDS
./scripts/lab-basic-idrivesim-rhmi-menu.sh       # Menü → rhmi/ready (Sim-Lab-Profil)
./scripts/lab-basic-rhmi-debug-channel.sh        # optional: RPC+SSH, Token, Auth-Smoke
```

Erwartung: `ConnectionDiag` → `state/AUTHENTICATED`, `cds/subscribed`, ggf. `rhmi/ready`.  
Berichte: [lab-results/](lab-results/) (`*7t-idrivesim*`).

**Basic 0.2.16 (E22 + Lab):** `lab-basic-idrivesim-rhmi-menu.sh` default **`id5-spotify-basic-rhmi`**; optional `BASIC_RHMI_PROFILE=id5-basic-lab`. Sim-Regression weiter mit `BASIC_RHMI_PROFILE=basic-minimal` (volle Matrix nur bei `MenuLaunch.SIMULATOR`). Feldplan: [E22](basic/E22-ACTION-RESEARCH.md) · [id5-basic-lab](basic/ID5-BASIC-LAB-PROFILE.md).

### A′ — RHMI-Debug über SSH (ohne F20)

Wie Pfad **A**, danach Debugkanal (siehe Abschnitt **RHMI-Debugkanal**). Für E22-RPC (`rhmi_shell_apply`, …) Kanal **RPC** + transport **SSH**; Host **`rhmi-debug-cmd.sh`** / `rhmi-debug-client.sh`.

### B — F20 + myBMW (Feld)

- Apps auf **Feld-Handy**; Tunnel meist `127.0.0.1:4007`.
- **Kein** paralleler iDriveLab Auto-HU-Menü-Sweep, wenn Basic-Menü gemessen wird.
- Nachrichten: **Diagnose senden** / **Status senden** → `~/idrive-lab/inbox/`.
- Protokoll oft aus App **Kopieren** (Menü-Tab bei Basic) → `docs/lab-results/`.

### C — RFCOMM + Real-BT (Sim gegen CSR)

Phone: iDriveLab **RFCOMM direkt**, Kanal **6**, gekoppelt mit **BMW 38304** auf `.108`. Separat vom myBMW-localhost-Pfad — siehe [LAB-TRANSPORT-TUNNEL.md](LAB-TRANSPORT-TUNNEL.md) und idrivesim **LAB-REAL-BT-ONEPLUS.md**.

---

## Skript-Index (idrivelab)

| Skript | Zweck |
|--------|--------|
| `scripts/lab-basic-idrivesim-verify.sh` | Basic AUTHENTICATED + CDS auf Sim |
| `scripts/lab-basic-idrivesim-rhmi-menu.sh` | Basic Menü RHMI UI + `rhmi/ready` (Sim-Lab-Profile; E22-UI: siehe Pfad A) |
| `scripts/lab-basic-idrivesim-diagnose-hu-compare.sh` | Basic Dist + RHMI-Smoke, Debug-Diagnose, F20-Golden-Diff, Sim-State → `~/idrive-lab/inbox/basic-verify/diagnose-hu-compare-*` ([Gesamtbericht 31.12.](lab-results/lab-results-20261231-gesamtbericht-f20-aaidrive-basic-sim.md)) |
| `scripts/lab-basic-rhmi-debug-channel.sh` | Einstellungen: RPC+**SSH** (Default), Agent-Stop, Auth-Smoke Host `:18765` |
| `scripts/rhmi-debug-cmd.sh` | Ein RPC-Befehl (Token aus App/Logcat) |
| `scripts/rhmi-debug-client.sh` | Interaktiver Trace-Client (VPN/LAN-IP) |
| `scripts/sync-basic-rhmi-dist.sh` | `docs/basic/assets/basic-rhmi` → `~/idrive-lab/dist/basic-rhmi/` |
| `scripts/sync-basic-drawable-sources.sh` | Basic-PNG-Assets |
| `scripts/check-basic-release.sh` | Pre-Release Checks |
| `scripts/lab-verify-b3-sas-stack.sh` | B3/SAS-Lab Pre-Flight (Lab-App) |
| `../idrivesim/scripts/adb-tunnel-reverse.sh` | `adb reverse` 4004–4008 |

Mobile-Repo: `android-lab/scripts/adb-wlan-connect.sh`, `adb-bt-bmw-pair.sh`, …

---

## OEM und Zertifikate

| Thema | Ort |
|-------|-----|
| SAS Kit-Merge | `~/idrive-lab/dist/sas-app.p7b` → App-Assets (Pre-Build) |
| RHMI Whitelist | `SAS.Digests.RHMIDescriptions` — Desk: `tools/rhmi-digest-matrix.py` |
| myBMW signiert Challenges | Installiertes **`de.bmw.connected.mobile20.row`** auf dem **gleichen** Phone wie die Test-App |

---

## Verwandte Dokumente

| Dokument | Inhalt |
|----------|--------|
| [INFRA-SSH-BRIDGE.md](INFRA-SSH-BRIDGE.md) | SFTP, Inbox-Layout |
| [LAB-ADB.md](LAB-ADB.md) | Intents, Auto-Anmelden |
| [LAB-AGENT.md](LAB-AGENT.md) | Lab Agent APK |
| [LAB-TRANSPORT-TUNNEL.md](LAB-TRANSPORT-TUNNEL.md) | Tunnel vs RFCOMM |
| [basic/DEVELOPER-RHMI-DEBUG-CHANNEL.md](basic/DEVELOPER-RHMI-DEBUG-CHANNEL.md) | Debug-RPC, SSH vs VPN, Allowlist |
| [archive/LAB-STACK-CAPABILITIES.md](archive/LAB-STACK-CAPABILITIES.md) | Historische Stack-Übersicht (2026-12-14) |
| [basic/RELEASE-CHECKLIST.md](basic/RELEASE-CHECKLIST.md) | Dist + 7T-Checks vor Basic-Release |
| **mobile** `android-lab/LAB-MOEGLICHKEITEN.md` | Alle Wege am 7T |
| **idrivesim** `docs/` | Sim-Parität, Inbox-Tuning |

---

## Pflege dieser Seite

Bei neuer Hardware, geänderten IPs/Ports oder neuen Standard-Skripten: diese Datei und den Eintrag in [README.md](README.md) aktualisieren. Feldspezifische **Ergebnisse** gehören nach [`lab-results/`](lab-results/), nicht hierher.