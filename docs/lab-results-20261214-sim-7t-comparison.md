# Lab: 7T vs iDriveSim — Vergleichs-Logpaket (Dez 2026)

Stand **2026-12-14**. Ziel: parallele Artefakte **AAIdrive labdbg** (`f929252`) und **iDriveLab** (Phone ≥ 0.3.37) am **CSR-Sim** (`00:1A:7D:DA:71:02`, ch6) für Diff gegen spätere **`linkProfile=vehicle-bmw`**-Inbox.

## Ablage (Research-Host)

| Pfad | Inhalt |
|------|--------|
| `~/idrive-lab/inbox/comparison-sim-7t-20261214-final/` | Kanonisches Paket (README, RFComm-Probe, Logcats, AAIdrive `manifest.json`) |
| `~/idrive-lab/inbox/comparison-sim-7t-20261214-final/reference-inbox-sim-session` | Symlink → ältere vollständige Sim-Session `session-20261212-222437` (Referenz-Format) |
| `scripts/lab-ab-sas-sim-capture.sh` | Automatisierter A/B-Lauf (APK-Install, Agent-Probe, UI-Taps, Log-Pull) |

## 7T-Lauf (automatisiert)

- **RFComm-Probe (Lab Agent):** OK (~170–570 ms) solange **myBMW** nicht den SPP-Kanal blockiert (`agent-rfcomm-probe.json`).
- **AAIdrive labdbg:** APK **installiert** (`untagged-3-f929252-labdbg`); `files/lab/manifest.json` auf dem Gerät, **noch keine** Car-Session → keine `remoting-journal` / SAS-PKCS#7 in diesem Lauf.
- **iDriveLab:** dist-APK **nicht** downgrade-installiert (Phone neuer als `~/idrive-lab/dist/iDriveLab-debug.apk` vom 13.12.); UI-Automation legte leere Session-Stubs an, **kein** `events.jsonl` mit SAS/RHMI — für belastbare Sim-Sessions: manuell **RFCOMM direkt** → **Anmelden** → **Senden** (oder dist-APK via **Update holen** aktualisieren).

## HU-Vergleich (empfohlen)

1. Sim-Referenz: iDriveLab `idrivesim` + **Senden** (oder dieses Paket + `reference-inbox-sim-session`).
2. Feld: gleiche App-Version, **myBMW-Tunnel** oder RFCOMM je Profil, **Senden** → `session-*` mit `metadata.linkProfile=vehicle-bmw`.
3. AAIdrive: nach Fahrt **Support → Lab-Diagnose senden** → `inbox/aaidrive-lab-*` neben iDriveLab-Session diffen.

## APK

- AAIdrive labdbg: GitHub Release `labdbg-20261214-rhmi` (siehe README / Stack-Doc).
- iDriveLab: **Update holen** auf dem Phone (dist auf Host kann hinter main zurückliegen).