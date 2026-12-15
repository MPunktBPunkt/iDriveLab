# F20 — iDriveLab-Anmeldung: Feldplan (Operator)

Stand: **15. Dezember 2026** · Ziel-App **0.3.46+** (`versionCode` 49)

**Zweck:** Dokumentierter F20-Ablauf für SAS Phase A–C und die Schritte **nach** **[AUTHENTICATED](../lab-results/lab-results-20261215-f20-idrivelab-046-authenticated.md)** (Menü, Capabilities, Register).

**Erreicht (15.12. Nachmittag):** Claim **[C-SAS-008-B](https://github.com/MPunktBPunkt/technology-audit/blob/main/audits/f20-sas-wire-dec-2026-idrivelab-gap/claims.yaml)** **PARTIAL** — `kit_merge_external_app_p7b` **6774 B**, Challenge + Login **accepted** (`session-20261215-134131`, App **0.3.46**).

**Nächste Feldsessions:** RHMI/Menü sichtbar, Capabilities in Session, kein Doppel-**Anmelden** nach Auto-SAS.

---

## 1. Ausgangslage (nach 14.12.2026)

| Was | Stand |
| --- | --- |
| **AAIdrive labdbg** am gleichen F20 (38304) | **FACT:** smartthings APP **6177 B** → Merge-Wire **6774 B** → Challenge **16 B** → Login **512 B** über myBMW **`127.0.0.1:4007`** ([A-2026-186](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/f20-sas-wire-dec-2026-idrivelab-gap), Inbox `aaidrive-lab-20261214-150421`) |
| **iDriveLab 0.3.35** am Feldtag | Versuch 1: **RFCOMM** ohne `sas-app.p7b` → `missing_sas_app_p7b`. Versuch 2: **Tunnel** + `rhmi_getCapabilities` **vor** SAS → `param handle is invalid` (erwartbar) |
| **iDriveLab 0.3.38** | Default **smartthings** `sas-app.p7b`, CMS-Merge, F20-SAS nur über **myBMW-Tunnel**, Tunnel-Preflight — **7T-Desk** OK, **kein F20-Login** gemessen ([lab-results-20261214-idrivelab-038-p0p2-7t.md](../lab-results/lab-results-20261214-idrivelab-038-p0p2-7t.md)) |
| **iDriveLab 0.3.39–0.3.42** am F20 (15.12. Vormittag) | FGS / BT-MAC / fehlende P7B — **kein** SAS-Wire ([lab-results-20261215-f20-idrivelab-039-field.md](../lab-results/lab-results-20261215-f20-idrivelab-039-field.md)). |
| **iDriveLab 0.3.43** (15.12. ~08:53) | **Erster HU-Wire:** HU *invalid/expired* auf **3244 B** `oem_merge_split` — **`kit_merge_external_app_p7b` fehlte**; AAIdrive **08:55** gleicher Parkplatz: **6774 B** + Challenge ([lab-results-20261215-f20-idrivelab-043-cert-reject.md](../lab-results/lab-results-20261215-f20-idrivelab-043-cert-reject.md)). |
| **iDriveLab 0.3.46** (15.12. ~14:41 CET) | **SAS AUTHENTICATED:** `kit_merge_external_app_p7b`, **6774 B**, Challenge + Login OK — [lab-results-20261215-f20-idrivelab-046-authenticated.md](../lab-results/lab-results-20261215-f20-idrivelab-046-authenticated.md) |
| **Offen** | Reiner `lab.idrive.console`-appName; RHMI/CDS nach Auth; Dual-App-HU |

**Einschätzung:** Die Blocker vom 14.12. waren **Betrieb** (Material fehlend, falscher Transport, Ping ohne Auth). Ob die HU dieselbe PKCS#7-Klasse für **`lab.idrive.console`** akzeptiert, ist **ein Feldexperiment** — nicht durch Sim/7T vorhersagbar. AAIdrive-Grün **überträgt** sich nicht automatisch ([SAS-MYBMW-AUTHENTICATION-DEVELOPER-GUIDE.md](SAS-MYBMW-AUTHENTICATION-DEVELOPER-GUIDE.md) §9.3).

---

## 2. Erfolgskriterien

### Primär (Session schließt C-SAS-008-B)

- Profil **`vehicle-bmw`**, Transport **`TCP_ETCH`** (myBMW-Tunnel).
- Strategie **`kit_merge_external_app_p7b`** in `events.jsonl` / SAS-Trace.
- Gesendetes PKCS#7 in der Größenklasse **~6774 B** (nicht 3252 B Rohtext-`getCertificates`).
- Event **`challenge_received`** mit **16** Bytes Hex.
- **`signChallenge`** über myBMW → **`sas_login`** ohne Rate-Limit / invalid challenge; UI **`AUTHENTICATED`** (oder äquivalent in `status-*Z.json`).

### Sekundär (nachgelagert, andere Session)

- `rhmi_getCapabilities`, Menü/Register — siehe [README](../README.md), [F20-FIRST-DRIVE.md](F20-FIRST-DRIVE.md).

---

## 3. Vorbereitung (Research-Host + Telefon)

### 3.1 APK und Zertifikat

```bash
# Auf dem Host (Pfad anpassen)
cd /path/to/iDriveLab

# Optional: smartthings-APP aus labdbg-APK erzeugen
./scripts/prepare-sas-app-smartthings.sh ~/idrive-lab/dist/AAIdrive-labdbg-debug.apk

# Lab-APK bauen/installieren (Commit mit 0.3.39)
./gradlew :app:assembleDebug
adb -s <device> uninstall lab.idrive.console   # bei Signatur-Konflikt
adb -s <device> install -r ~/idrive-lab/dist/iDriveLab-debug.apk
adb -s <device> shell dumpsys package lab.idrive.console | rg versionName

# APP-P7B + ein Versuch pro Anmelden (wire-one-shot)
./scripts/deploy-sas-app-p7b.sh
# Erwartung: sas-app.p7b = 6177 B; files/secrets/wire-one-shot.flag gesetzt
```

Details: [F20-SAS-APP-P7B.md](F20-SAS-APP-P7B.md).

### 3.2 myBMW / Bluetooth

- **myBMW** installiert, Fahrzeugprofil, **eingeloggt**.
- System-Bluetooth: F20 **„verbunden“**, nicht nur „gekoppelt“.
- Während iDriveLab-SAS: **kein** paralleles AAIdrive-**RFCOMM** zum F20 (MyBMW soll BT halten). AAIdrive-Test **vorher** oder **nachher**, nicht während Anmelden.

### 3.3 Rate-Limit

- Nach fehlgeschlagener SAS-Serie: Zündung aus, BT trennen, **≥ einige Minuten** warten ([F20-SAS-TECHNICAL-REPORT.md](F20-SAS-TECHNICAL-REPORT.md) P0).
- Pro Session: **ein** identisches Credential-Versuch (`wire-one-shot.flag`); nicht siebenmal dieselbe SHA in einer Verbindung.

---

## 4. Ablauf im Fahrzeug (Reihenfolge strikt)

```mermaid
sequenceDiagram
    participant Op as Operator
    participant IL as iDriveLab
    participant myBMW as myBMW
    participant HU as F20 HU

    Op->>IL: Profil vehicle-bmw
    Op->>IL: Verbinden myBMW-Tunnel 127.0.0.1:400x
    IL->>myBMW: TCP (Preflight: App + Port)
    myBMW->>HU: BT-Proxy
    Note over IL: CONNECTED — noch kein RHMI-Ping
    Op->>IL: Anmelden
    IL->>IL: merge(sas-app.p7b, OEM connection)
    IL->>HU: sas_certificate(merged P7B)
    alt Phase A OK
        HU-->>IL: 16-Byte Challenge
        IL->>myBMW: signChallenge
        IL->>HU: sas_login(512 B)
        HU-->>IL: authenticated Etch
    else Fall A
        HU-->>IL: invalid or expired
    end
    Op->>IL: Senden (SFTP Inbox)
```

| Schritt | Aktion | Fehler vermeiden |
| --- | --- | --- |
| **1** | iDriveLab öffnen, Profil **vehicle-bmw** | |
| **2** | Tunnel-Host **`127.0.0.1`**, Port aus UI/Preflight (Feldtag: oft **4007**, nicht blind 4004) | Ohne offenen Port: Preflight-Hinweis lesen |
| **3** | **Verbinden** bis Phase **CONNECTED** | Nicht Anmelden bei RFCOMM-only |
| **4** | **Anmelden** (einmal) | **Nicht** vorher „Etch-Ping“ / Capabilities — das prüft RHMI **ohne** SAS-Handle |
| **5** | Warten auf Ergebnis (Challenge, Reject oder Timeout) | Bei REJECTED: trennen, neu verbinden, Cooldown |
| **6** | **Senden** → Research-Host `~/idrive-lab/inbox/session-…/` | Für Auswertung und Audit-Evidence |

---

## 5. Entscheidungsbaum (nach der Session)

| Ausgang | Bedeutung | Nächster Schritt |
| --- | --- | --- |
| **A — Challenge 16 B + Login OK** | C-SAS-008-B **PARTIAL FACT** (0.3.46, [046-Bericht](../lab-results/lab-results-20261215-f20-idrivelab-046-authenticated.md)) | Nächste Session: RHMI/Capabilities/Menü; kein Doppel-Anmelden nach Auto-SAS |
| **B — `invalid or expired`, keine Challenge** | Phase A: HU lehnt PKCS#7 ab — oft **Identität** `lab.idrive.console` vs. freigegebene Connected-Apps | SPKI-Matrix / Inventar; optional **ein** Golden-Wire-Diskriminator ([F20-SAS-B3-GOLDEN-WIRE.md](F20-SAS-B3-GOLDEN-WIRE.md)) — **nicht** OEM-`getCertificates`-Sweep |
| **C — Too many login attempts** | HU Rate-Limit | Keine inhaltliche Wertung; Cooldown, **kein** erneuter Versuch in derselben Fahrt |
| **D — Timeout / keine `_result_sas_certificate`** | Transport oder Session (BT „nur gekoppelt“, Tunnel falsch, myBMW nicht aktiv) | [A-2026-187](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/mybmw-tunnel-sas-transport-2026-12); BT/Tunnel-Checkliste §3.2 wiederholen |

---

## 6. Erwartete Artefakte (Triage)

In `events.jsonl` / SAS-Auth-Log (Auszug):

| Schlüssel / Event | Erwartung bei Erfolg |
| --- | --- |
| `cert_probe` / Strategie | `kit_merge_external_app_p7b` |
| `cert_sent` / Wire-Größe | ~**6774** B (Merge), nicht 3252 B |
| `challenge_received` | vorhanden, **16** Bytes |
| `sas_login` / `authPhase` | **AUTHENTICATED** in `status-*Z.json` |

**Negativbeispiele (14.12., nicht wiederholen):**

- `missing_sas_app_p7b` → `deploy-sas-app-p7b.sh` fehlt.
- `cert_field_transport_blocked` → RFCOMM statt Tunnel gewählt.
- `rhmi_getCapabilities` + `param handle is invalid` **ohne** vorheriges `sas_login` → kein SAS-Fehler.

Feldnarrativ: [lab-results-20261214-f20-vehicle-aaidrive-idrivelab.md](../lab-results/lab-results-20261214-f20-vehicle-aaidrive-idrivelab.md).

Host-Auswertung nach **gepaartem** Upload:

```bash
# Paar explizit (empfohlen nach Feldfahrt)
./scripts/compare-aaidrive-idrivelab-inbox.sh \
  --aaidrive ~/idrive-lab/inbox/aaidrive-lab-YYYYMMDD-HHMMSS \
  --idrivelab ~/idrive-lab/inbox/session-YYYYMMDD-HHMMSS \
  -o ~/idrive-lab/inbox/diff-f20-YYYYMMDD.md

# oder letztes Paar desselben Tages
./scripts/compare-aaidrive-idrivelab-inbox.sh --latest-pair -o ~/idrive-lab/inbox/diff-f20-latest.md
```

Struktur der Tabelle entspricht [lab-results-20261214-f20-vehicle-aaidrive-idrivelab.md](../lab-results/lab-results-20261214-f20-vehicle-aaidrive-idrivelab.md) §5.

---

## 7. Inbox-Paar: AAIdrive (Referenz) + iDriveLab

**Prinzip:** AAIdrive ist der **akzeptierte Goldpfad** (myBMW-Tunnel + Kit-Merge). Jede F20-Messung liefert **zwei** Uploads mit ähnlichem Zeitstempel — erst AAIdrive, dann iDriveLab (oder umgekehrt, aber **beide** in derselben Fahrt / nach Cooldown getrennt).

### 7.1 Reihenfolge im Auto

| # | App | Aktion | Inbox-Ziel |
| --- | --- | --- | --- |
| 1 | **AAIdrive labdbg** | Fahrzeug über **myBMW** verbinden, SAS/RHMI laufen lassen (Referenz) | — |
| 2 | AAIdrive | **Support → Lab-Update holen (SSH) → Lab-Diagnose senden** | `~/idrive-lab/inbox/aaidrive-lab-YYYYMMDD-HHMMSS/` |
| 3 | **iDriveLab** | Profil **vehicle-bmw**, Tunnel **CONNECTED**, **Anmelden** (§4), **Senden** | `~/idrive-lab/inbox/session-YYYYMMDD-HHMMSS/` |
| 4 | Host | `./scripts/compare-aaidrive-idrivelab-inbox.sh` (§6) | `diff-f20-*.md` |

**Nicht parallel:** kein iDriveLab-**RFCOMM** während AAIdrive/myBMW dieselbe F20-SPP-Session braucht.

### 7.2 Pflicht-Artefakte AAIdrive (Referenz vollständig?)

Nach **Lab-Diagnose senden** muss im Ordner mindestens:

| Pfad | Erwartung (F20-SAS OK) | Sim / leer |
| --- | --- | --- |
| `sas-wire/bundle-appRaw_bmw.p7b` | **6177 B** (smartthings-APP) | oft fehlend |
| `sas-wire/bundle-bmwSide_bmw.p7b` | **3252 B** (OEM-Connection) | — |
| `sas-wire/bundle-mergedWire_bmw.p7b` | **6774 B** — **Gold-Wire** | — |
| `sas-wire/last-challenge.bin` | **16 B** | — |
| `sas-wire/last-sign-response.bin` | **512 B** | — |
| `sas-wire/sas-wire-journal.jsonl` | `carprober` + `challenge` + `sign_response` | oft nur `context` |
| `remoting-journal.jsonl` | `sas_certificate` (6774), `sas_login` | oft fehlend |
| `rhmi/capabilities-latest.json` | nach Login (z. B. 176 Keys F20) | optional |

**Goldanker für Auswertung:** Phase **`carprober`**, Bundle **`mergedWire_bmw`** (nicht `music_app`/8001 B, außer RHMI-Vergleich).

Material fürs Lab: `bundle-appRaw_bmw.p7b` → `prepare-sas-app-smartthings.sh` → iDriveLab `deploy-sas-app-p7b.sh` ([F20-SAS-AAIDRIVE-WIRE-PLAN.md](F20-SAS-AAIDRIVE-WIRE-PLAN.md)).

### 7.3 Pflicht-Artefakte iDriveLab (Vergleich zu AAIdrive)

| Pfad / Event | Erfolg C-SAS-008-B |
| --- | --- |
| `metadata.json` → `linkProfile` | **`vehicle-bmw`** |
| `events.jsonl` → Transport | **`TCP_TUNNEL_OPEN`** (nicht RFCOMM-only) |
| `SAS_AUTH` Strategie | **`kit_merge_external_app_p7b`** |
| Wire-Größe / SHA | ~**6774 B**, SHA nähe AAIdrive `mergedWire_bmw` |
| `challenge_received` | **16** Byte Hex |
| `packets.bin` | Etch nach OPEN (nicht nur BCL) |
| `manifest.json` → `state` | `complete` (nicht `partial` ohne SAS-Versuch) |

### 7.4 Diff sofort nach Upload

```bash
AA=~/idrive-lab/inbox/aaidrive-lab-20261214-150421   # Beispiel
IL=~/idrive-lab/inbox/session-20261214-151452        # Beispiel
./scripts/compare-aaidrive-idrivelab-inbox.sh --aaidrive "$AA" --idrivelab "$IL"
```

Die Tabelle **„Vergleich (Struktur Feldtag 14.12.2026)“** plus **Pflichtfelder-Check** ersetzt eine manuelle Erstauswertung; für den Bericht kann `-o docs/lab-results-…md` gesetzt werden.

Log-Tiefe / Sim-Grenzen: [lab-results-20261215-sim-aaidrive-log-depth.md](../lab-results/lab-results-20261215-sim-aaidrive-log-depth.md).

---

## 8. Bewusst nicht in dieser Session

- appName-Sweeps und blindes `oem_getCertificates` am F20 ([F20-SAS-AAIDRIVE-WIRE-PLAN.md](F20-SAS-AAIDRIVE-WIRE-PLAN.md) §D)
- RFCOMM + Tunnel parallel
- Mehrere SAS-Credentials pro Verbindung
- Screen Mirroring / gmap labdbg (separates Vorhaben, [A-2026-188](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/bmw-rhmi-imagedata-wire-2026-12))

---

## 9. Querverweise

| Thema | Dokument |
| --- | --- |
| Kit-Wire-Theorie & Default smartthings | [F20-SAS-AAIDRIVE-WIRE-PLAN.md](F20-SAS-AAIDRIVE-WIRE-PLAN.md) |
| Technischer SAS-Bericht / C-SAS-008 | [F20-SAS-TECHNICAL-REPORT.md](F20-SAS-TECHNICAL-REPORT.md) |
| myBMW / Tunnel / signChallenge | [SAS-MYBMW-AUTHENTICATION-DEVELOPER-GUIDE.md](SAS-MYBMW-AUTHENTICATION-DEVELOPER-GUIDE.md) |
| APP-P7B Deploy | [F20-SAS-APP-P7B.md](F20-SAS-APP-P7B.md) |
| Audits Dec 2026 | [A-2026-186](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/f20-sas-wire-dec-2026-idrivelab-gap), [A-2026-187](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/mybmw-tunnel-sas-transport-2026-12) |

*Bei Widerspruch zwischen diesem Plan und neuer Inbox-Session gilt die Session ([F20-SAS-OBSERVED.md](F20-SAS-OBSERVED.md)).*