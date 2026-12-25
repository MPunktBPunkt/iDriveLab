# Architektur

Stand: **0.4.2** (Dezember 2026). `UNVERIFIED` / `SIMULATOR` kennzeichnen unsichere Aussagen.

Simulator-Arbeit und iDriveSim-Inbox: [archive/SIMULATOR-TUNING-BACKLOG.md](archive/SIMULATOR-TUNING-BACKLOG.md). Gegenstelle: iDriveSim [IDRIVELAB-SESSION-INBOX.md](https://github.com/MPunktBPunkt/iDriveSim/blob/feature/bluetooth-capture/docs/IDRIVELAB-SESSION-INBOX.md).

## Zwei Ebenen

Aufnahme bleibt lokal auf dem Telefon. SFTP ist eine explizite Aktion danach.

```
Android → Bluetooth/RFCOMM oder TCP (myBMW-Tunnel) → BCL (nur RFCOMM) → Etch → Session-Verzeichnis
Android → SFTP (optional) → $HOME/idrive-lab/inbox/session-<id>/
```

`Status senden` schreibt JSON nach `idrive-lab/inbox/status/`. APK und `probe-f20-lab.json` kommen aus `~/idrive-lab/dist/`. Die Job-Bridge (`submit`, `status`, `result`) ist beschrieben in [INFRA-SSH-BRIDGE.md](INFRA-SSH-BRIDGE.md), nicht implementiert.

## Module

| Modul | Laufzeit | Rolle |
| --- | --- | --- |
| `:protocol` | JVM | BCL, Etch, String-Map, SDBM, `MenuCalls` / `RhmiCalls` / CDS |
| `:domain` | JVM | Session-, Job-, Evidence-, CDS-Datenklassen |
| `:session` | JVM | Verzeichnis schreiben/lesen, `capabilities.json` |
| `:capture` | JVM | Bytes → Ereignisse |
| `:app` | Android | Compose-UI, Bluetooth, Tunnel, myBMW-SAS, Keystore |

`:app` baut nur mit Android-SDK (`ANDROID_HOME` / `local.properties`).

## Verbindung (kurz)

1. Transport **myBMW-Tunnel** (F20) oder **RFCOMM** Kanal `[6, 10]` / SPP-UUID (Sim/Lab).
2. Tunnel: rohes Etch auf `127.0.0.1:4004–4008` (oft **4007** bei BT). RFCOMM: INIT `12 34 56 78`, dann BCL auf Port 4004.
3. Optional **Auto-Anmelden** → `sas_certificate` / `sas_login` über myBMW `signChallenge` (kein Privatkey in der App).
4. Nach **AUTHENTICATED**: optional **Auto-Daten** (Capabilities + CDS-Subscribe), optional **Auto-HU-Menü** (AM + RHMI-Lab-Menü).
5. Session schließt mit dem Link; Crash → `partial` beim nächsten Start.

Details: [DEVELOPER-PROTOCOL.md](DEVELOPER-PROTOCOL.md), Transport [LAB-TRANSPORT-TUNNEL.md](LAB-TRANSPORT-TUNNEL.md).

## Implementierungsstand (0.4.x)

| Schicht | Status |
| --- | --- |
| SAS Kit-Merge + Login am F20-Tunnel | Feld **FACT** (technology-audit A-2026-186); Implementierung in `ConsoleViewModel` |
| CDS `cds_create`, Subscribe, Kit-Katalog (**264**) | Feld **0.4.5** (`20261216-080626`): **179× RESPONSE** mit Overlay; ältere Läufe: 4 Kern + PLACEHOLDER (A-2026-189) |
| `rhmi_getCapabilities` | Decoder schreibt `capabilities.json`; Auto-Daten + Retry — Feld: Write-Fail direkt nach SAS (noch leer) |
| AM `am_registerApp` | Feld OK für Lab-Eintrag „iDriveLab“ |
| RHMI Car-App (Lab) | `rhmi_setResource` Lab **und** Minimal → F20 **`setResource failed.`** (16.12.2026); Menü-Spinner bei fehlendem `rhmi_initialize` |
| RHMI Car-App (Basic ID5) | Spotify-SAS + unveränderte ID5-Bytes: Upload #27, READY #33/#34, View #34; E22 ACK offen. [Basic-Menü](basic/DEVELOPER-MENU-RHMI.md) |
| Musik-Spine `rhmi_setData` Handle 23 | Legacy-Labpfad; nicht für eigenes HU-Menü |

Operator- und Felddoku: [PRODUCT-UI.md](PRODUCT-UI.md), [FIELD-F20-DATA.md](FIELD-F20-DATA.md), [DEVELOPER-RHMI.md](DEVELOPER-RHMI.md).

## Persistenz

Session-Verzeichnis ist die Quelle der Wahrheit; Rohbytes in `packets.bin` werden nicht durch Parser-Upgrades überschrieben. Schema: [DEVELOPER-SESSION-FORMAT.md](DEVELOPER-SESSION-FORMAT.md).

## Nächste Schichten (offen)

- RHMI Lab-Menü (`lab.idrive.console`) auf F20 zuverlässig öffnen. Basic-ID5 ist FIELD; E22 ACK offen (#39); **`id5-basic-lab`** (0.2.16) liefert Demo/Monitor auf derselben ID5-Shell — [Profil](basic/ID5-BASIC-LAB-PROFILE.md).
- Capabilities-Katalog in der UI vertiefen; CDS-Ident-Recherche für volle Probe-Listen.
- Job-Bridge auf dem Research-Host.
- Experiment-Runner ([archive/EXPERIMENTS-PLANNED.md](archive/EXPERIMENTS-PLANNED.md)).

Historische Erstfahrt-Checkliste: [archive/F20-FIRST-DRIVE.md](archive/F20-FIRST-DRIVE.md).