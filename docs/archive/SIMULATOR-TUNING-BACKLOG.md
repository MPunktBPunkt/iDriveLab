# Backlog: iDriveLab → F20 (Simulator-Tuning)

Stand: 11. Dezember 2026.  
Kontext: Sessions unter `~/idrive-lab/inbox/` werden gegen **iDriveSim** (`linkProfile=idrivesim`) getunt, bevor **`linkProfile=vehicle-bmw`** am echten F20 als Referenz dient. Ablage und Agent-Workflow: [iDriveSim `docs/IDRIVELAB-SESSION-INBOX.md`](https://github.com/MPunktBPunkt/iDriveSim/blob/feature/bluetooth-capture/docs/IDRIVELAB-SESSION-INBOX.md).

Dieses Dokument listet **nur iDriveLab-/App-Arbeit**. Änderungen am Simulator liegen im iDriveSim-Repo (CDS-Profil, wire-exakte Capabilities 5306 B, `IDRIVESIM_STRICT_BCL`, **F20 SAS** `IDRIVESIM_F20_SAS_CERT_POLICY=observed`, Analyse-Skripte). **Anleitung Sim ≈ F20:** iDriveSim [`docs/F20-FIELD-PARITY.md`](https://github.com/MPunktBPunkt/iDriveSim/blob/main/docs/F20-FIELD-PARITY.md); Verifikation: `./scripts/verify-idrivesim-f20-parity.sh`. **Sim-Roadmap (RHMI, Screen Mirroring, Tunnel):** [`docs/SIMULATION-IMPROVEMENT-PLAN.md`](https://github.com/MPunktBPunkt/iDriveSim/blob/main/docs/SIMULATION-IMPROVEMENT-PLAN.md).  
**Basic RHMI Parität (24.12. Feld, Agent-Auftrag, 7T):** [`docs/PLAN-BASIC-RHMI-PARITAET-20261225.md`](https://github.com/MPunktBPunkt/iDriveSim/blob/main/docs/PLAN-BASIC-RHMI-PARITAET-20261225.md).

---

## Auswertung der aktuellen Inbox (nur iDriveSim, Dez 2026)

| Thema | Befund |
|--------|--------|
| SAS | Ab 0.3.4+ typisch erfolgreich am Sim (`AUTHENTICATED`) |
| Capabilities | Ab 0.3.8: 176 Einträge in `capabilities.json` |
| CDS | Nur **4** Register (Probe); `driving.speedActual` / `sensors.temperatureExterior` oft **PLACEHOLDER** (`ident 0`) am **alten** Sim — nach iDriveSim-CDS-Update neu messen |
| BCL | **Kein** Phone-`HANDSHAKE`, kein `OPEN`, kein Watchdog in `events.jsonl` — Etch direkt auf 4004 |
| Sessions | Teilweise **Menü ohne SAS** (0 cds); Manifest oft `state=recording` ohne `endedAt` |

---

## P0 — Vor dem ersten F20-Trip

### 1. Voller BCL-Client (wie AAIdrive) — **0.3.9**

**Problem:** Nach HU-`HANDSHAKE` sendet die App heute sofort Etch-`DATA` auf Port 4004 (`EtchCalls` → `BclEncoder.frame`). Am F20 fehlen damit Phone-`HANDSHAKE`, `SELECTPROTO`, `OPEN` (4004 + 5001) und der **Watchdog** (~2,5 s, Port 5001).

**Ziel:**

- State-Machine nach `RfcommLink` / eigener `BclPhoneSession`: INIT → HU-HS → Phone-HS (Version 5, Instanz 14, `0x4000`) → Proto → Open Etch + Watchdog → Hintergrund-Ping/Echo.
- Decoder-Ereignisse `HANDSHAKE`, `OPEN`, `watchdog` in `events.jsonl` sichtbar machen.
- Gegen iDriveSim mit `IDRIVESIM_STRICT_BCL=1` testen (Etch wird ohne HS/Open abgewiesen).

**Referenz:** iDriveSim [BT-PARAMETERS.md](https://github.com/MPunktBPunkt/iDriveSim/blob/feature/bluetooth-capture/docs/BT-PARAMETERS.md), `protocol/…/Bcl.kt` (WATCHDOG_PORT 5001).

### 2. UI: Menü und Register nur nach `AUTHENTICATED` — **0.3.9**

**Problem:** Sessions **122759** / **124016**: `am_*` / `rhmi_setData` ohne `sas_*` — am Simulator möglich, am Auto nutzlos.

**Ziel:** `MenuCard`-Buttons wie Capabilities nur bei `authPhase == AUTHENTICATED` aktiv; klare Meldung wenn der Nutzer zu früh tippt.

### 3. Session sauber abschließen — **0.3.9**

**Problem:** `manifest.state=recording`, `endedAt` fehlt nach **Senden** bei offener Verbindung.

**Ziel:** Vor SFTP-Upload **Trennen** oder automatisch `close(endedAt)`; `state=complete` als Standard für hochgeladene Bundles.

---

## P1 — Simulator-Regression und F20-Vorbereitung

### 4. Probe erweitern (`probe.json` / Beispiel) — **0.3.9**

Aktuell vier CDS-Namen (`docs/examples/probe.example.json`). AAIdrive/iDriveSim-Labor liste ~30+ Properties (siehe iDriveSim `capabilities.md` / `FIELD-CDS.md`).

**Ziel:** zweite Probe-Datei z. B. `probe-f20-lab.json` mit der Labor-Tabelle; optional vom Server unter `~/idrive-lab/dist/` ausliefern.

### 5. RFCOMM Kanal 10 — **0.3.9**

**Problem:** Nur Kanal 6; Failover 10 manuell (Hinweis in SESSION).

**Ziel:** Nach Timeout auf Kanal 6 automatisch Kanal 10 versuchen; in `metadata.json` den genutzten Kanal protokollieren.

### 6. Register-Outcome und `ident` — **0.3.9** (`outcome` in `cds.jsonl`)

App wertet `ident 0` als PLACEHOLDER (`ConsoleViewModel`). Telefon sendet **kein** `ident` in `cds_getPropertyAsync` — korrekt, HU muss es liefern.

**Ziel:** Nach Sim-Update erneut vier Register; Status `registerSummary` in `status-*.json` als Regression prüfen. Optional: in `cds.jsonl` explizites Feld `outcome` pro Property (nicht nur Roh-Events).

---

## P2 — Nach erster `vehicle-bmw`-Session

### 7. F20 vs. Sim diff (Prozess)

1. Session `vehicle-bmw` per **Senden** nach `inbox/`.
2. Auf Debian: iDriveSim `scripts/analyze_idrivelab_session.py` + `import_idrivelab_cds.py` (ohne `--simulator-only`).
3. CDS-Profil / Capabilities in iDriveSim nachziehen; erneuter `idrivesim`-Lauf.

### 8. RHMI / Menü auf der HU

Bewusst noch nicht im Scope ([F20-FIRST-DRIVE.md](F20-FIRST-DRIVE.md)): kein `rhmi_setResource`, kein `rhmi_checkResource`. Erst wenn SAS + CDS + BCL am Auto stabil sind.

### 9. SAS / myBMW — **0.3.9** (`SecurityException` → REJECTED)

Kein eingebetteter Schlüssel. Blocker dokumentieren (`SecurityException`, leere Signatur, fehlendes `sas-bundle.p7b`) in Session-`notice` / Status-Upload.

---

## Abhängigkeiten iDriveSim (bereits umgesetzt oder geplant dort)

| iDriveSim | Nutzen für iDriveLab |
|-----------|----------------------|
| CDS-Profil `cds_idle_sport.json` + Idents | Keine `ident 0` für Standard-Register |
| Wire-exakte Capabilities **5306 B** | `bodyLength` in Sessions wie Feld |
| `IDRIVESIM_STRICT_BCL=1` | Erzwingt BCL-Reife vor Etch |
| `analyze_idrivelab_session.py` | Schnell-Report pro Inbox-Ordner |
| `import_idrivelab_cds.py` | F20-Werte ins Sim-Profil |

---

## Erfolgskriterien „Sim-Tuning fertig“

Referenz-Messung (erfüllt): [lab-results-20261211-143009.md](../lab-results/lab-results-20261211-143009.md).

- Neue `idrivesim`-Session: Phone-`HANDSHAKE`, `OPEN`, Watchdog in `events.jsonl`.
- SAS + 176 Capabilities + **alle Probe-Register** RESPONSE (kein `ident 0` für die vier Basis-Register).
- `manifest.state=complete` nach Upload.
- Erste `vehicle-bmw`-Session: mindestens SAS; CDS-Import verbessert Sim-Profil messbar.

Siehe auch: [F20-FIRST-DRIVE.md](F20-FIRST-DRIVE.md), [SESSION-FORMAT.md](../DEVELOPER-SESSION-FORMAT.md), [ARCHITECTURE.md](../DEVELOPER-ARCHITECTURE.md).