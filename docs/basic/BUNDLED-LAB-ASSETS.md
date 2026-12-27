# Gebündelte SAS- und RHMI-Assets (privates Repo)

Stand **0.2.16** — Material liegt **im APK**, nicht nur auf `~/idrive-lab/dist/`.
DESCRIPTION-Landkarte (States, Modelle, Toolbar-Action-IDs): [ID5-DESCRIPTION-MAP.md](ID5-DESCRIPTION-MAP.md).
Lab und Auto nutzen denselben Debug-Build (**iDrive Basic holen** / SFTP).

## SAS (PKCS#7) in der APK

Pfad in der APK: `assets/secrets/`. Beim ersten SAS-Login oder beim **Profilwechsel** schreibt
`SasProfileSync` die gewählte Datei nach `files/secrets/sas-app.p7b` (Kit-Merge-Seite) und löst
bei Bedarf **Reconnect** aus.

| Asset-Datei | APP-Leaf (CN, Serial) | Desk W0 (24.12.) | Feld |
|-------------|------------------------|------------------|------|
| `sas-app.p7b` | `…smartthings_android…` 0x36A7 | ID5-Spotify-Hashes **NO_MATCH** (E18) | Basic **AUTHENTICATED**; ID5-Upload **reject** (`multimedia-reference` #25); eigene Layouts **reject** |
| `sas-app-spotify.p7b` | `…spotify_music…` 0x5865 | ID5 **MATCH** (E17, ≡ B3-Session-APP) | AAIdrive Musik **READY** 23.12.; Basic **`id5-spotify-basic-rhmi` upload OK** #27 (E16b) |
| `sas-app-multimedia-bmw.p7b` | `…bmwconnected…` 0x3654 | Multimedia-Assets **MATCH**, ID5-Spotify **NO_MATCH** | Desk only |
| `sas-b3-session-reference.p7b` | Spotify-APP + APP_AUTH 0xAA9 | B3-Wire-Bundle (Forensik) | B3 Gate B 11/2026 |

W0-Tool: [`tools/rhmi-digest-matrix.py`](../../tools/rhmi-digest-matrix.py) (PKCS#7 pro Leaf,
`APP` ≠ `APP_AUTH`). Evidenz: [RHMI-EVIDENCE.md](RHMI-EVIDENCE.md) E7a–E18.

**Nicht** dasselbe wie ein kopierbares „Freigabe-Paket“: die HU koppelt **Identität + Digest-Liste +
unveränderte Bytes** (Paarungsmodell, [DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION.md](../DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION.md)).

## ID5 Spotify-Layout (RHMI-Ressourcen)

Pfad: `assets/rhmi/id5/` — Inventar [`inventory.json`](../../app-basic/src/main/assets/rhmi/id5/inventory.json),
Fokus [`focus.json`](../../app-basic/src/main/assets/rhmi/id5/focus.json) (6 → State 24).
IMAGEDB-Icon-Pool: [technology-audit Inventar](https://github.com/MPunktBPunkt/technology-audit/blob/main/technologies/bmw-rhmi/IMAGEDB-ICON-INVENTORY.md).

| Typ | Größe | SHA-256 (SHA-256 des Dateiinhalts) |
|-----|-------|-------------------------------------|
| DESCRIPTION | 92 085 B | `8e1d0b21f6d7d554683e341d47d57aa50768a81679d9846c2b02306dfefafd76` |
| TEXTDB | 393 B | `075b21ee7693ccf289679a24ff9b5e3dbe380b132e9d5eab4d8866769fdfdbea` |
| IMAGEDB | 162 483 B | `bb927bab7d37519c0ee39f48e91c466e31165ff8ab5a5ec675c4cc7647733d40` |

MD5 (HU-`checkResource`-Cache): DESCRIPTION `e9e31c31…`, TEXTDB `1a1f84fb…`, IMAGEDB `0b010109…`.

Quelle der Bytes: AAIdrive `carapplications/spotify/rhmi/` (ID5 v3). **Kein** Spotify-OAuth in Basic.

## AM-Icon (Experiment)

| Asset | Profil |
|-------|--------|
| `am_id5_spotify_icon.png` | `id5-spotify-basic-rhmi`, `id5-spotify-music-am` |
| `am_basic_icon.png` (debug) | `am-custom-icon` |

## Console-App (`lab.idrive.console`)

Zusätzlich unter `app/src/main/assets/secrets/`: `sas-app.p7b`, `sas-app-spotify.p7b`,
`sas-app-multimedia-bmw.p7b` (gleiche Desk-Tests, RHMI-Tab).

## Dist / Button „iDrive Basic holen“

```bash
export JAVA_HOME=…   # JDK 17+ mit Compiler
./gradlew :app-basic:publishBasicDist
```

→ `~/idrive-lab/dist/iDriveBasic-debug.apk` und `iDriveBasic-debug.version.txt`
(aktuell **0.2.16 (67)**, ~20 MiB mit gebündelten Assets).

Am Telefon: **iDriveLab → Host → iDrive Basic holen** (SFTP, wie AAIdrive Lab). Optional HTTP:
[DEVELOPER-LAB-EQUIPMENT.md](../DEVELOPER-LAB-EQUIPMENT.md) Port **8765**.