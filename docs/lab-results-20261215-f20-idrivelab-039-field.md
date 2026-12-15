# Lab-Ergebnis 2026-12-15 — F20-Fahrt: iDriveLab 0.3.39 (Abbruch vor SAS) vs AAIdrive Referenz

**Fortsetzung (0.3.43 SAS-Wire, HU expired):** [lab-results-20261215-f20-idrivelab-043-cert-reject.md](lab-results-20261215-f20-idrivelab-043-cert-reject.md).

**Erfolg (0.3.46 AUTHENTICATED):** [lab-results-20261215-f20-idrivelab-046-authenticated.md](lab-results-20261215-f20-idrivelab-046-authenticated.md).

**Kontext:** Echte Head Unit **F20** (AAIdrive Capabilities `vehicle.type=F20`, GPS ~48.01°N, 10.30°E), Telefon **OnePlus 12** (`CPH2581`, SDK **36**), iDriveLab **0.3.39** (`versionCode` 42). myBMW-Tunnel **`127.0.0.1:4007`**.

**Inbox (Research-Host):**

| Artefakt | Pfad | Hochgeladen (~lokal CET) |
|----------|------|---------------------------|
| AAIdrive Lab-Diagnose #1 | `aaidrive-lab-20261215-072020/` | 08:20 |
| AAIdrive Lab-Diagnose #2 | `aaidrive-lab-20261215-072251/` | 08:22 |
| iDriveLab Session A | `session-20261215-072341/` | 08:24 |
| iDriveLab Session B | `session-20261215-072343/` | 08:24 |
| iDriveLab Session C | `session-20261215-072435/` | 08:25 |
| App-Status | `status/status-20261215-072524Z.json` | 08:25 |
| Diff (Skript) | `diff-f20-20261215-0723.md` | Host |

---

## Kurzfassung

| Komponente | Ergebnis |
|------------|----------|
| **AAIdrive labdbg** (07:19 UTC) | **Erfolgreich:** `carprober` SAS — APP **6177 B**, Merge **6774 B**, Challenge **`6a868260de3d4b0e16dd9ec1e618e435`**, Login **512 B**, RHMI **176** Caps (F20 / ID6L 800×480). |
| **iDriveLab 0.3.39** | **Kein SAS-Versuch** in allen drei Sessions — **C-SAS-008-B** weiter **OPEN**. |
| **„App beendet bei Anmeldung“** (Nutzer) | In der Inbox **kein** `SAS_AUTH` / `cert_sent` — Abbruch **vor** oder **ohne** persistierten SAS-Schritt. Wahrscheinliche Blocker: **FGS-Start** (Session A) und **auto Etch-Ping** statt Anmelden (B/C). |
| **Fix** | **0.3.40:** FGS `startSafely` + früher Tunnel-FGS; **kein** `rhmi_getCapabilities`-Ping bei `vehicle-bmw`; `startAuth` fängt Fatal Errors ab. |

```mermaid
sequenceDiagram
    participant HU as F20 HU
    participant myBMW as myBMW :4007
    participant AA as AAIdrive
    participant IL as iDriveLab 0.3.39

    Note over AA,myBMW: 07:19Z — Referenz OK
    AA->>myBMW: sas_certificate 6774 B
    HU-->>AA: Challenge 16 B
    AA->>myBMW: sas_login 512 B

    Note over IL,myBMW: 07:23Z — Session A FAIL
    IL->>myBMW: Tunnel connect
    Note over IL: FGS blockiert → LINK_FAULT

    Note over IL,myBMW: 07:23–07:24Z — B/C PARTIAL
    IL->>myBMW: TCP_TUNNEL_OPEN
    IL->>HU: rhmi_getCapabilities (ohne SAS)
    HU-->>IL: param handle is invalid
    Note over IL: Kein Anmelden in events.jsonl
```

---

## 1. AAIdrive — Referenzlauf (Journal 2026-12-15T07:19:16Z)

Quelle: `aaidrive-lab-20261215-072251/sas-wire/`, `remoting-journal.jsonl` (ab Zeile ~455).

| Messpunkt | Wert |
|-----------|------|
| Transport | `127.0.0.1:4007` |
| `bundle-appRaw_bmw.p7b` | **6177 B** |
| `bundle-bmwSide_bmw.p7b` | **3252 B** |
| `bundle-mergedWire_bmw.p7b` | **6774 B** |
| Challenge (`carprober`) | `6a868260de3d4b0e16dd9ec1e618e435` |
| `sas_login` | **512 B** Response |
| RHMI | **176** Capability-Keys, `vehicle.type=F20` |

Damit ist die HU am **15.12.** weiterhin auf der **gleichen PKCS#7-Klasse** wie am **14.12.** (6177/6774); nur die Challenge rotiert.

---

## 2. iDriveLab — Session A (`session-20261215-072341`)

| Feld | Wert |
|------|------|
| State | `complete` (~4 Events, **&lt;1 s**) |
| Profil | `vehicle-bmw` |
| Transport | Tunnel vorgesehen, **kein** `TCP_TUNNEL_OPEN` |

**Ablauf:**

1. `tunnel_preflight`, `BLUETOOTH_CONNECTED`.
2. `LINK_FAULT` / `RFCOMM_CLOSED`: **`startForegroundService() not allowed due to mAllowStartForeground false`** (`CaptureForegroundService`).

**Analyse:** Beim TCP-`onOpen`-Callback startete **0.3.39** den Foreground Service, obwohl Android den Prozess als **nicht foreground-fähig** einstufte (Display aus / App gewechselt / Timing). Die Exception brach den Tunnel-Connect ab, **bevor** `TCP_TUNNEL_OPEN` geloggt wurde.

---

## 3. iDriveLab — Sessions B & C (`072343`, `072435`)

| Feld | 072343 | 072435 |
|------|--------|--------|
| State | `partial` | `partial` |
| Profil | `vehicle-bmw` | `unknown` (brandHint fehlte in UI) |
| `TCP_TUNNEL_OPEN` | ja :4007 | ja :4007 |
| SAS | **nein** | **nein** |
| Ereignisse | 6 | 6 |

Gemeinsames Muster (wie **14.12. Session 151452**):

1. Tunnel offen.
2. Automatischer **`tunnel_etch_ping`** → `rhmi_getCapabilities`.
3. HU: **`param handle is invalid.`** (Etch-String im `_result_rhmi_getCapabilities`-Frame).

**Wichtig:** Das ist **kein** SAS-Fehler — es wurde **kein** `sas_certificate` gesendet. In `events.jsonl` fehlen `SAS_AUTH`, `cert_probe`, `kit_merge_external_app_p7b`, `cert_sent`.

**Status-Snapshot** (`status-20261215-072524Z.json`): `authPhase: IDLE`, leerer `sasTrace` — bestätigt: **Anmelden** hat keinen SAS-State hinterlassen.

---

## 4. Vergleich AAIdrive vs iDriveLab (15.12.)

| Thema | AAIdrive (07:19Z) | iDriveLab 0.3.39 |
|-------|-------------------|------------------|
| Transport | myBMW **4007** | Tunnel **4007** (wenn FGS OK) |
| SAS / PKCS#7 | **6774 B** Merge + Login | **Nicht versucht** |
| HU-Challenge | `6a868260…` | — |
| RHMI Capabilities | **176** Keys | Ping ohne SAS → **invalid handle** |
| Journal-Tiefe | `remoting-journal` + volles `sas-wire` | 4–6 Events, `packets.bin` klein |

Maschinelle Tabelle: Host-Datei `~/idrive-lab/inbox/diff-f20-20261215-0723.md` (erzeugt mit `compare-aaidrive-idrivelab-inbox.sh`).

---

## 5. Root Cause (Tiefe)

### 5.1 Warum kein C-SAS-008-B-Messpunkt?

Die Feldfahrt hat **nicht** die Frage „akzeptiert die HU `lab.idrive.console` + Kit-Merge?“ gestellt, weil iDriveLab **nie** `kit_merge_external_app_p7b` → `sas_certificate` auf dem Tunnel ausgeführt hat.

### 5.2 „App beendet bei Anmeldung“

Hypothesen, konsistent mit Inbox:

| # | Hypothese | Evidenz |
|---|-----------|--------|
| H1 | Nutzer tippte **Anmelden**, aber Prozess starb durch **FGS/Background**-Policy (OnePlus 12 / SDK 36) | Session A: explizite FGS-Meldung |
| H2 | Nutzer verwechselte **Tunnel-Connect** mit Anmelden; App wirkte „fertig“ nach **invalid handle** | B/C: nur Ping-Events, `authPhase` IDLE |
| H3 | Crash in `startAuth` **ohne** Upload einer längeren Session | Kein `SAS_AUTH` in Inbox — 0.3.40 loggt `fatal` in `cert_prepare_failed` |

AAIdrive zeigt: **HU und Material sind bereit** — Blocker liegt in **iDriveLab-Betrieb/Implementierung**, nicht im Fahrzeug.

### 5.3 Regressions gegenüber Feldplan

[F20-IDRIVELAB-LOGIN-FIELD-PLAN.md](F20-IDRIVELAB-LOGIN-FIELD-PLAN.md) §4: **kein** Capabilities-Ping vor **Anmelden**. **0.3.39** widerspricht dem noch im Code (`sendTunnelEtchPing` bei jedem Tunnel-Open). **0.3.40** deaktiviert Ping für `vehicle-bmw`.

---

## 6. Maßnahmen (umgesetzt → 0.3.40)

| P | Maßnahme |
|---|----------|
| **P0** | `CaptureForegroundService.startSafely` — kein Tunnel-Abbruch ohne Session-Hinweis |
| **P0** | FGS beim **Start** der Tunnel-Session (App noch im Vordergrund) |
| **P0** | **Kein** RHMI-Ping bei Profil **`vehicle-bmw`** nach Tunnel-Open |
| **P1** | `startAuth` — `try/catch` → `cert_prepare_failed` mit `fatal` statt Prozessende |
| **P1** | Nächster Feldversuch: **0.3.40**, `deploy-sas-app-p7b.sh`, Tunnel CONNECTED → nur **Anmelden** → **Senden** |

---

## 7. Nächster Feldversuch (Checkliste)

1. **Update holen** → **0.3.40** (`~/idrive-lab/dist/iDriveLab-debug.apk`).
2. iDriveLab **im Vordergrund** lassen bis **Anmelden** durch ist.
3. Profil **vehicle-bmw**, Port **4007**, warten bis **CONNECTED** (Hinweis: *Jetzt Anmelden — kein RHMI-Ping vor SAS*).
4. **Einmal** **Anmelden** (nach `deploy-sas-app-p7b.sh`).
5. **Senden** + AAIdrive **Lab-Diagnose senden** (Referenzpaar).
6. Host: `./scripts/compare-aaidrive-idrivelab-inbox.sh --latest-pair -o ~/idrive-lab/inbox/diff-f20-latest.md`

---

## 8. Reproduktion

```bash
# Inbox
ls -la ~/idrive-lab/inbox/aaidrive-lab-20261215-072251
ls -la ~/idrive-lab/inbox/session-20261215-072343
rg 'LINK_FAULT|TCP_TUNNEL|SAS_AUTH|param handle' \
  ~/idrive-lab/inbox/session-20261215-0723*/events.jsonl

# Diff
./scripts/compare-aaidrive-idrivelab-inbox.sh \
  --aaidrive ~/idrive-lab/inbox/aaidrive-lab-20261215-072251 \
  --idrivelab ~/idrive-lab/inbox/session-20261215-072343 \
  -o ~/idrive-lab/inbox/diff-f20-20261215-0723.md
```

*Bei Widerspruch gilt die Roh-Inbox vor diesem Bericht.*