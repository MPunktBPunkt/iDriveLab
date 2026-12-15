# Lab-Ergebnis 2026-12-14 — A/B SAS vs iDriveSim (OnePlus 7T, B3-Material)

**Ziel (Luna/Martin):** Unverändert **AAIdrive labdbg** vs **iDriveLab 0.3.35** auf dem **selben 7T**, **myBMW 6.11.4**, **BMW 38304** (iDriveSim), Messpunkte `sas_certificate` → `_result_sas_certificate` (16 B Challenge) — **beobachten, nicht umbauen**. Kein F20-Wire-Sweep.

**Gerät:** OnePlus 7T, WLAN-ADB `192.168.178.43:38547`  
**Sim:** `idrivesim-web` auf `.187`, CSR **00:1A:7D:DA:71:02**, Peer-Handy-MAC `48:01:C5:6A:4A:1C`  
**Skript:** `scripts/lab-ab-sas-sim-capture.sh` (Automation; manuelle Nachläufe am 14.12.)

---

## Kurzfassung

| Messpunkt | Experiment A (AAIdrive) | Experiment B (iDriveLab) |
|-----------|-------------------------|---------------------------|
| Telefon | 7T | 7T |
| myBMW | 6.11.4 (installiert) | 6.11.4 (für signChallenge vorgesehen) |
| HU / BT-Ziel | BMW 38304 gebunden, ACL laut Agent | gleich |
| Transport | **myBMW-Car/Tunnel-Pfad** (nicht RFCOMM in AAIdrive) | **RFCOMM Kanal 6** (Forschungspfad) |
| Localhost `4004–4008` | **nicht** sichtbar (idle, kein aktiver Car-Link in den Läufen) | n/a (direkt RFCOMM) |
| `sas-bundle.p7b` (nur B) | — | **8001 B**, SHA **`b4364f34…`** (B3 Golden, = Referenz auf Gerät) |
| `sas_certificate` / Challenge | **nicht** beobachtet | **nicht** beobachtet |
| `challenge_received` in Session | — | **nein** (`events.jsonl` / `packets.bin` fehlen) |
| RFCOMM ch6 (Agent-Probe) | mit laufendem myBMW oft **belegt** | nach `force-stop` myBMW **OK** (~50–400 ms) |

**Epistemik:** Die **A/B-Matrix Challenge ja/nein** ist mit diesem Lauf **noch nicht geschlossen**. Bestätigt sind **Stack-Bereitschaft**, **B3-Material am Gerät**, **SPP-Konflikt myBMW ↔ direktes RFCOMM**, und **Automation-Grenzen** (BT-Runtime-Permission, Display-Sperre, Sim-Bridge).

---

## Was funktioniert hat (LAB FACT)

1. **Lab Agent:** `GET /api/bt/status` — BMW 38304 bonded, `aclConnected: true`; `POST /api/bt/rfcomm-probe` ch6 **ok**, wenn weder myBMW noch iDriveLab den Socket halten.
2. **iDriveLab SAS-Material:** `files/secrets/sas-bundle.p7b` **8001 B**, SHA **`b4364f34ebc4bf282eeb2c8f97723011357d56db5d22477c47496e545ef28e49`**; `sas-reference.p7b` identisch; `wire-one-shot.flag` gesetzt.
3. **Desk B3-Kette** (separater Lauf): weiterhin gültig — siehe [lab-results-20261214-b3-sas-7t.md](lab-results-20261214-b3-sas-7t.md).
4. **myBMW vs RFCOMM:** In Logcat schließt **`de.bmw.connected.mobile20.row`** bei aktivem Connected-Stack wiederholt **BluetoothSocket channel: 6** — erklärt, warum iDriveLab **RFCOMM direkt** nur zuverlässig nach **`am force-stop de.bmw.connected.mobile20.row`** + **kein AAIdrive** starten sollte.

---

## Experiment A — AAIdrive labdbg (unverändert)

- App per `monkey` gestartet, **myBMW** im Hintergrund installiert/gestartet.
- **Ports:** nur Lab Agent **`127.0.0.1:18765`**; **kein** Listener auf **4004–4008** ohne aktive Fahrzeug-/Accessory-Session (erwartbar im Idle).
- **Logcat:** keine Treffer für `sas_` / `signChallenge` / `SecurityModule` in den gefilterten Fenstern (~30 s Wartezeit, kein Sim-Car-Link in der UI automatisiert).

**Interpretation:** Der **Referenzpfad** AAIdrive → myBMW-Tunnel → HU wurde **nicht** bis zum SAS-Write geschaltet. Für die Matrix fehlt ein **operatorgeführtes** „myBMW mit 38304 verbinden“ + Mitschnitt **während** der Session (Ports, Prozess, Logcat, ggf. Sim-Capture auf `.187`).

---

## Experiment B — iDriveLab 0.3.35 (unverändert, RFCOMM Sim)

- **Transport:** **RFCOMM direkt** (nicht Tunnel — bewusst anderer Transport als AAIdrive; Vergleich der HU-Antwort auf **gleiches PKCS#7** setzt voraus, dass beide Wege dieselbe HU erreichen).
- **Bluetooth-UI:** Erstes Mal **`BLUETOOTH_CONNECT`/`SCAN` denied** → Liste „Gekoppelt“ leer; nach Tipp auf **„Gekoppelt“** Runtime-Grant, dann **BMW 38304** + **Kanal 6** sichtbar.
- **Connect-Versuche:** Mehrere UI-Automation-Läufe; teils **Sperrbildschirm** / Launcher verdrängt `lab.idrive.console` → **kein** stabiler CONNECTED-Zustand.
- **Sessions:** neue Ordner `session-20261214-095934`, `…100111`, `…100219` — jeweils nur Unterverzeichnis **`rhmi/`**, **ohne** `metadata.json` / `events.jsonl` / `packets.bin` → **`store.create()`/Wire-Pipeline nicht abgeschlossen**.
- **Sim-Bridge:** SSH zu **192.168.178.108** (RFCOMM/A2DP-Bridge laut Doku) von dieser Umgebung **nicht** erreichbar (`Permission denied`). Entspricht bekanntem Operator-Risiko: Sim antwortet oft erst mit **Host-Bridge + „verbunden“** ([LAB-B3-SAS-VERIFICATION.md](../archive/LAB-B3-SAS-VERIFICATION.md)).

**iDriveLab-Kontext (Desk, nicht Wire):** Golden-Bundle und B3-Signer sind verifiziert; Wire-Diskriminator **Challenge ja/nein** bleibt offen.

---

## A/B-Vergleichstabelle (Soll vs Ist)

| Messpunkt | AAIdrive (Soll-Ist) | iDriveLab (Soll-Ist) |
|-----------|---------------------|----------------------|
| Tunnel / Port | **?** / nicht gemessen (kein 400x idle) | RFCOMM ch6 / Probe OK nach myBMW-Stop |
| appName / APP / APP_AUTH | **?** / — | Desk: B3 APP_AUTH signiert; Wire: — |
| Credential SHA | **?** / — | **`b4364f34…`** (bundle) |
| PKCS#7 Länge | **?** / — | **8001 B** |
| Challenge | **?** / **nein** (kein Wire) | **nein** (kein Wire) |
| Login | **?** / — | — |

**Offene Kernfrage** (*Credential vs Kontext vs Sequenz*) ist damit **noch nicht** empirisch trennbar — nur **Infrastruktur-Hypothesen** verstärkt (myBMW SPP, Bridge, Permissions).

---

## Nächste Schritte (operator, kein iDriveLab-Umbau)

1. **Einmal** BT-Runtime auf dem 7T für iDriveLab bestätigen (Einstellungen oder einmal **Gekoppelt** tippen).
2. **Vor Experiment B:** `adb shell am force-stop de.bmw.connected.mobile20.row` und `me.hufman.androidautoidrive.labdbg`.
3. **Bridge `.108`:** `idrivesim-rfcomm-bridge` / A2DP laut iDriveSim-Doku; dann **Kanal 6** → warten auf **HANDSHAKE** → **Anmelden** (ein Shot wegen `wire-one-shot.flag`).
4. **Experiment A:** myBMW + AAIdrive **manuell** an 38304 koppeln; parallel `ss -tln` auf dem Handy, Logcat `de.bmw.connected.*` + `androidautoidrive`, Sim-`journalctl` auf `.187`.
5. **Erst danach** F20-Referenzlauf (Rate-Limit).

---

## Artefakte

- Skript: `scripts/lab-ab-sas-sim-capture.sh`
- Lokale Capture-Versuche: `/tmp/lab-ab-sim-20261214b`, manuelle Schritte 11:00–11:07 UTC+1
- Verwandt: [lab-results-20261214-b3-sas-7t.md](lab-results-20261214-b3-sas-7t.md), [LAB-STACK-CAPABILITIES.md](../archive/LAB-STACK-CAPABILITIES.md)