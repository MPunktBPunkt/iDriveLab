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
| CDS `cds_create`, Subscribe, bis ~48 Properties aus Probe | Feld: **RESPONSE** für Kern-Idents; viele Slots **PLACEHOLDER** (A-2026-189) |
| `rhmi_getCapabilities` | Decoder schreibt `capabilities.json`; Auto-Daten kann anfragen — Feld oft leer wenn nicht getriggert |
| AM `am_registerApp` | Feld OK für Lab-Eintrag „iDriveLab“ |
| RHMI Car-App | `rhmi_create` → `rhmi_setResource` (DESCRIPTION) → `rhmi_initialize` → Screens/Content; **0.4.2** staged auf `_result_rhmi_setResource`; F20-Menü öffnen noch offen (204/setResource-Fehler auf 0.4.1) |
| Musik-Spine `rhmi_setData` Handle 23 | Legacy-Labpfad; nicht für eigenes HU-Menü |

Operator- und Felddoku: [PRODUCT-UI.md](PRODUCT-UI.md), [FIELD-F20-DATA.md](FIELD-F20-DATA.md), [DEVELOPER-RHMI.md](DEVELOPER-RHMI.md).

## Persistenz

Session-Verzeichnis ist die Quelle der Wahrheit; Rohbytes in `packets.bin` werden nicht durch Parser-Upgrades überschrieben. Schema: [DEVELOPER-SESSION-FORMAT.md](DEVELOPER-SESSION-FORMAT.md).

## Nächste Schichten (offen)

- RHMI Lab-Menü auf F20 zuverlässig öffnen (ohne setResource/204).
- Capabilities-Katalog in der UI vertiefen; CDS-Ident-Recherche für volle Probe-Listen.
- Job-Bridge auf dem Research-Host.
- Experiment-Runner ([archive/EXPERIMENTS-PLANNED.md](archive/EXPERIMENTS-PLANNED.md)).

Historische Erstfahrt-Checkliste: [archive/F20-FIRST-DRIVE.md](archive/F20-FIRST-DRIVE.md).