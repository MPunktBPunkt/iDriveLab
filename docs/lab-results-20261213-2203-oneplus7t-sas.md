# Lab-Ergebnis 2026-12-13 — OnePlus 7T SAS-Desk (0.3.35)

**Gerät:** OnePlus 7T `e095fdd8`, WLAN-ADB `192.168.178.43:40777`  
**Apps installiert:** `lab.idrive.console` **0.3.35**, `me.hufman.androidautoidrive.labdbg` (untagged labdbg)

## Erledigt (Host + ADB)

| Schritt | Ergebnis |
|--------|----------|
| B3-Forensic aus `bt-analyzer` ausgecheckt | `SAS_CERTIFICATE.p7b` parsebar, **8001 B**, SHA **`b4364f34…`** (stimmt mit `SAS_CRYPTO_VERIFY.json` `cert_sha256`) |
| `prepare-b3-golden-bundle.sh` | OK → `~/idrive-lab/dist/b3-gateb-reference.p7b` + `sas-bundle-golden.p7b` |
| Deploy auf Handy | `files/secrets/sas-bundle.p7b`, `sas-reference.p7b`, `sas-app.p7b`, `wire-one-shot.flag` |
| Leaf-Inventar | B3: APP Spotify CN + **APP_AUTH TouchCommand** (`3291483fe3170ccf`) — Matrix **B3-app/auth-match=True** |
| Kit `sas-app.p7b` | APP Connected USA `93803aaf…` — **kein** B3-APP-Match, kein APP_AUTH-Leaf |
| Desk-Merge-Referenz (OP12-Session) | `0c476613@3244B` — APP **PIA_KML_VOICE**, APP_AUTH TouchCommand wie B3 |

## Blockiert (Handy-UI)

1. **SIM-PIN-Lock** — NotificationShade / „Bitte geben Sie die PIN ein“; UI-Automatisierung für **SAS testen (lokal)** nicht möglich ohne Entsperren.
2. **Kein myBMW / Connected** (`de.bmw.connected.mobile20.*`) auf dem 7T — `installedOemPackages()` leer → **signChallenge deaktiviert** in iDriveLab.
3. **Kein gekoppeltes BMW-Gerät** in `dumpsys bluetooth_manager` (nur Self-MAC) — Sim-RFCOMM-Test steht aus.

## AAIdrive labdbg

APK installiert und per `monkey` startbar; ohne Retail-**Connected/MyBMW**-APK auf dem 7T kein sinnvoller Car-/SAS-Pfad (kein `external/` OEM auf dem Host).

## Nächste Schritte (Operator)

1. 7T entsperren (SIM-PIN).
2. **myBMW** (`de.bmw.connected.mobile20.row` o. ä.) installieren und einloggen.
3. iDriveLab → **Kontext** → **SAS testen (lokal)** → Session `desk-sas-journal` per **Senden** nach `192.168.178.187`.
4. Optional Lab-Sim: `BMW 38304` koppeln, **RFCOMM** + ein Anmelden (Golden-Bundle liegt bereits auf dem Gerät).
5. AAIdrive labdbg: gleiches Connected-Paket, dann Car-Verbindung / Prober gegen Sim dokumentieren.

## Artefakte

- Screenshot Pin-Lock: `~/idrive-lab/dist/lab-7t-20261213-pin-lock.png`
- Matrix: `/tmp/sas-matrix-lab2.json` (Host, nicht committed)