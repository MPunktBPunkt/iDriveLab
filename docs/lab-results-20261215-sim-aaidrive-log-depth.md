# Lab-Ergebnis 2026-12-15 — Log-Tiefe Sim vs F20 (AAIdrive + iDriveLab)

**Zweck:** Referenz für den Feldtest — gleiche Upload-Pfade (**Lab-Diagnose senden** / **Senden**), Auswertung Sim vs echte HU.

## Heute am 7T (automatisiert)

| Aktion | Ergebnis |
| --- | --- |
| `lab-aaidrive-sim-diagnose-upload.sh` | Stack OK (B3, RFCOMM ch6, iDriveSim). **Kein neues SFTP** von der App: Gerät oft **gesperrt** (Keyguard), **LabUpdateActivity** nicht per `adb` startbar (`exported=false`). |
| AAIdrive vs iDriveSim | `files/lab/sas-wire/sas-wire-journal.jsonl` nur **`context`**-Zeilen (MainService), **kein** `bundle`/`challenge`, **kein** `remoting-journal.jsonl` — **kein Etch/SAS** gegen den Sim in diesem Lauf. |
| Host-Ingest (Ersatz bis UI frei) | `~/idrive-lab/inbox/aaidrive-lab-20261215-0705-sim-ref/` via `scripts/ingest-phone-lab-inbox.sh` |
| iDriveLab Sim-Referenz | `session-20261214-233433` (**0.3.39**, BCL+Etch OPEN, **ohne** `Anmelden` / SAS in dieser Session) |
| Vergleichsordner | `~/idrive-lab/inbox/comparison-sim-aaidrive-idrivelab-20261215-0705/` |

**Feldtest am Auto (von dir):** Entsperrtes Telefon → AAIdrive **Support → Lab-Update holen (SSH) → Lab-Diagnose senden**; iDriveLab **Anmelden** (F20-Ablauf) → **Senden**.

---

## Log-Tiefe — reicht das für Sim vs HU-Diff?

### AAIdrive labdbg (nach erfolgreichem **Lab-Diagnose senden**)

| Artefakt | Tiefe | HU vs Sim |
| --- | --- | --- |
| `remoting-journal.jsonl` | Etch-RPC (SAS, RHMI, AM, CDS-Callbacks) mit Zeitstempel | **Hoch** auf F20 ([150421](lab-results-20261214-f20-vehicle-aaidrive-idrivelab.md): 147+ Zeilen, `sas_certificate`/`sas_login`, 176 Caps). Am **Sim typisch leer**, wenn kein Car-Etch (myBMW-Tunnel oder BCL-Accessory-Pfad). |
| `sas-wire/` | PKCS#7 pro Phase, `last-challenge.bin`, `last-sign-response.bin`, Journal | **Hoch** wenn SAS läuft (F20: 6177/6774 B Bundles). Sim: oft nur `context` ohne Wire. |
| `rhmi/` | Capabilities-JSON, Resource-Blobs, `resources-index.jsonl` | **Mittel–hoch** nach RHMI-Login (F20 FACT). Sim: selten ohne vollständige SAS. |
| `screen-mirror-journal.jsonl` | Karten-Frames (`frame_sent`) | Nur **gmap**-Build; **nomap** labdbg → **kein** Mirror-Journal (F20 Dec-14 FACT). |

**Fazit AAIdrive:** Für **F20 vs iDriveLab**-Gap (C-SAS-008-B, Tunnel, Merge-Wire) ist die **F20 Lab-Diagnose** ausreichend **tiefgreifend**, sofern SAS+RHMI lief. Ein **Sim-Lauf** liefert nur dann vergleichbare Tiefe, wenn AAIdrive **tatsächlich Etch** zum Sim hat (direktes RFCOMM-Accessory; **nicht** myBMW `127.0.0.1:4007` — Sim hat keinen Tunnel-Stub).

### iDriveLab (nach **Senden**)

| Artefakt | Tiefe | HU vs Sim |
| --- | --- | --- |
| `events.jsonl` | Semantische Schritte (`SAS_AUTH`, `challenge_received`, Transport, Fehler) | **Sehr hoch** für Auth-Diff; strukturiert für Triage |
| `packets.bin` / `packets.jsonl` | Roh-BCL/Etch | **Sehr hoch** für Wire-Vergleich (Kanal, Port 4004, PDU-Reihenfolge) |
| `metadata.json` | Profil (`vehicle-bmw` vs `idrivesim`), Peer, `appVersion` | Pflicht für A/B |
| `capabilities.json`, `cds.jsonl`, `rhmi/` | Nach Login | F20 oft erst nach SAS; Sim nach `Anmelden` |

**Fazit iDriveLab:** Für **Transport + SAS-Phase A** ist iDriveLab **besser differenzierbar** als AAIdrive-Journals allein (`vehicle-bmw` + Tunnel vs `idrivesim` + RFCOMM explizit in Events). Für **„akzeptiert HU dieselbe PKCS#7-Klasse?“** brauchst du **F20**-Sessions (**0.3.39**, `kit_merge_external_app_p7b`), nicht Sim-`challenge` allein (Sim akzeptiert oft OEM-3252-B-Klasse, HU nicht).

### Gemeinsame Auswertung nach deinem Feldtest

1. Paarweise: `aaidrive-lab-<stamp>/sas-wire/` vs iDriveLab `SAS_AUTH` + gesendetes PKCS#7 in `packets.bin`
2. AAIdrive `remoting-journal` SAS-Zeilen vs iDriveLab `events.jsonl` (`challengeHex`, `certificateError`)
3. Optional: `technology-audit` Campaign [A-2026-186](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/f20-sas-wire-dec-2026-idrivelab-gap) Claims aktualisieren wenn **C-SAS-008-B** geschlossen

---

## Skripte

- `./scripts/lab-aaidrive-sim-diagnose-upload.sh` — Sim-Versuch + iDriveLab-Referenz (UI; `LAB_DEVICE_PIN` für Entsperren)
- `./scripts/ingest-phone-lab-inbox.sh <stamp> [session-id]` — Host-Ingest wenn SFTP von adb aus nachgezogen werden soll