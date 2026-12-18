# myBMW-Tunnel vs. RFCOMM direkt

## Warum AAIdrive „von selbst grün“ wird

AAIdrive öffnet **keinen** eigenen RFCOMM-Socket zur Head Unit. **myBMW/Connected** hält Bluetooth inkl. SPP/BCL und stellt einen **TCP-Proxy** auf `127.0.0.1` bereit (Ports **4004–4008**).

1. myBMW verbindet zum Fahrzeug (BT/USB).
2. Broadcast `ACTION_CAR_ACCESSORY_ATTACHED` mit Host/Port.
3. **CarProber** (Hintergrund): alle ~2 s Scan `127.0.0.1:4004–4008`, bei offenem Port SAS + Capabilities → Status **verbunden**.

iDriveLab **0.3.37+** kann denselben Pfad nutzen:

- Transport **myBMW-Tunnel** wählen.
- **Auto verbinden** (Standard **an**): Ankündigung oder CarProber-Scan → Status **VERBUNDEN** / grüner Hero wie bei manuellem Connect.

**SAS bleibt pro App:** Grün bei AAIdrive überträgt nicht die PKCS#7-Identität von `lab.idrive.console`.

## RFCOMM Kanal 6 und 10

Nur der Transport **RFCOMM direkt** (Forschung, **iDriveSim**, historische F20-Laborkopplung):

| Kanal | Rolle |
|-------|--------|
| **6** | Primär (iDriveSim-Doku, CSR BMW 38304) |
| **10** | Fallback, wenn 6 nicht öffnet (ältere HU / zweite SPP-Registrierung) |

Die UI-Schaltfläche **Kanal 6** startet intern die Kette `[6, 10]` — es wird **nicht** zwei parallele Sockets geöffnet. Im Hero steht nach Connect der tatsächlich genutzte Kanal.

**SPP-UUID** (zweiter Button) ist ein dritter Weg über `00001101-…` ohne feste Kanalnummer.

Am **echten Fahrzeug im AAIdrive-Modus** → **myBMW-Tunnel**, nicht RFCOMM. Vor RFCOMM am Sim: **myBMW force-stop**, sonst blockiert Connected oft **Kanal 6**.

## Referenzen

- [DEVELOPER-BLUETOOTH-MYBMW-AAIDRIVE.md](DEVELOPER-BLUETOOTH-MYBMW-AAIDRIVE.md) — Schichten, AAIdrive-Setup-UI, Feld-Checkliste
- [archive/AAIDRIVE-DEEP-ANALYSIS.md](archive/AAIDRIVE-DEEP-ANALYSIS.md)
- [DEVELOPER-SAS-MYBMW.md](DEVELOPER-SAS-MYBMW.md)
- `AAIdrive/.../CarProber.kt` (`PORTS = 4004..4008`)
- iDriveLab `LinkPorts.RFCOMM_CHANNELS = [6, 10]`