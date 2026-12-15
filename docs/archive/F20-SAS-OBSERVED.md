# Beobachteter SAS-Prozess am F20 (Felddaten Dez. 2026)

Stand: 11. Dezember 2026. Belege: Sessions unter `~/idrive-lab/inbox/` am Research-Host, vor allem **143009** (iDriveSim), **151529–153600** und **174846–175625** (F20 `D4:36:39:CF:E1:B5`, „BMW 38304“). App **0.3.15** für Sweep/Inventar-Sessions.

Siehe auch [F20-SAS-TECHNICAL-REPORT.md](F20-SAS-TECHNICAL-REPORT.md) (Gesamtbericht Audit × B3 × iDriveLab), [F20-FIRST-DRIVE.md](F20-FIRST-DRIVE.md) (Checkliste) und iDriveSim [F20-SAS-AUTHENTISIERUNG.md](https://github.com/MPunktBPunkt/iDriveSim/blob/feature/bluetooth-capture/docs/F20-SAS-AUTHENTISIERUNG.md) (B3-Referenz).

---

## 1. End-to-end Ablauf (logischer Kanal)

SAS läuft **nicht** über SPP-Rohbytes allein, sondern als **Etch-RPC** innerhalb von BCL-`DATA` auf Port **4004**, nachdem beide Seiten BCL-Handshake und `OPEN 4004` (plus Watchdog auf Port 3) etabliert haben.

```mermaid
sequenceDiagram
    participant Phone as iDriveLab / myBMW
    participant HU as F20 Head Unit
    Note over Phone,HU: RFCOMM ch 6 oder 10, INIT 12 34 56 78
    HU->>Phone: HANDSHAKE v5 inst 14 buf 16384
    Phone->>HU: HANDSHAKE v5 inst 14 buf 16384
    Phone->>HU: SELECT_PROTO, OPEN 4004/5001, Watchdog
    Phone->>HU: sas_certificate (PKCS#7 Bündel)
    alt Zertifikat akzeptiert
        HU->>Phone: _result_sas_certificate (16 B Challenge)
        Phone->>Phone: signChallenge via myBMW SecurityModule
        Phone->>HU: sas_login (512 B Signatur)
        HU->>Phone: _result_sas_login (Void / Erfolg)
    else Zertifikat abgelehnt (F20 beobachtet)
        HU->>Phone: _result_sas_certificate (Ausnahmetext, ~88 B Body)
    end
```

**Telefon (myBMW):** iDriveLab ruft per Reflection `SecurityModule.init("bmw")`, `createSecurityContext(lab.idrive.console, appName)`, `getCertificates(handle)` und später `signChallenge(handle, 16 B)`. Private Schlüssel verbleiben in der OEM-App (native `libaudio.so` / Binder), nicht in iDriveLab.

**Head Unit:** Prüft das PKCS#7 (APP_AUTH / App-Eligibility) **bevor** eine Challenge ausgegeben wird. Erfolg = `result` als **16 Byte** (`TC_BYTES`). Ablehnung = **keine** gültige Challenge; im F20-Mitschnitt ein lesbarer Fehlertext.

---

## 2. myBMW vs. iDriveLab-Socket (tauscht myBMW das Zertifikat mit der HU?)

Kurzantwort: **myBMW tauscht PKCS#7 und Signatur nicht „für euch“ direkt mit der HU** über euren Forschungs-Socket. **iDriveLab** ist die App mit offenem RFCOMM; **myBMW** ist die **Krypto- und Zertifikats-Schicht auf dem Telefon**, die iDriveLab per Reflection anzapft.

### Zwei getrennte Verbindungsideen

| Ebene | Wer spricht mit wem? | Was passiert? |
| --- | --- | --- |
| **Connected / myBMW** | myBMW ↔ BMW-Backend / Fahrzeugprofil | Konto, Fahrzeug „bekannt“, ggf. andere Dienste. Zeigt: Handy gehört zum Ökosystem. |
| **BMW Remote / SAS (SPP)** | **Eine** Handy-App ↔ HU über RFCOMM | SAS (`sas_certificate` → Challenge → `sas_login`) läuft in **dieser** Bluetooth-Sitzung. Pro Socket nur eine aktive Remote-App (AAIdrive **oder** iDriveLab). |

Dass myBMW am Auto eingeloggt ist, heißt **nicht**: „Die HU hat SAS schon mit myBMW erledigt, iDriveLab muss nur noch mitlesen.“ Beim eigenen Socket muss **die vorgelegte App-Identität** erneut bestanden werden.

### Wo das Zertifikat den Weg nimmt

```mermaid
flowchart LR
  subgraph phone [Telefon]
    Lab[iDriveLab]
    OEM[myBMW SecurityModule]
    Lab -->|"createSecurityContext, getCertificates"| OEM
    Lab -->|"signChallenge"| OEM
  end
  HU[F20 HU]
  Lab -->|"Etch sas_certificate PKCS#7"| HU
  HU -->|"Challenge oder Fehlertext"| Lab
  Lab -->|"Etch sas_login Signatur"| HU
```

1. **Telefon intern:** iDriveLab → `getCertificates` → PKCS#7-Bytes aus myBMW (gebunden an `lab.idrive.console` + gewählten `appName`).
2. **Über Bluetooth:** **iDriveLab** sendet diese Bytes als `sas_certificate` an die **HU** (nicht myBMW als separater RFCOMM-Client).
3. **HU:** PKI-Check für **diese** Remote-Session — gültig/freigegeben → 16-Byte-Challenge; sonst Fehler (Feldbefund: *invalid or expired*).
4. **Telefon intern:** `signChallenge` in myBMW.
5. **Über Bluetooth:** iDriveLab sendet `sas_login`.

Private Schlüssel verlassen myBMW nicht; iDriveLab sieht weder Schlüssel noch einen „fertigen grünen SAS“-Zustand der HU.

### Was iDriveLab kann — und was nicht

| Zugriff | Ja / Nein | Anmerkung |
| --- | --- | --- |
| PKCS#7 von myBMW holen | **Ja** | `OemSecurityBridge` / `getCertificates` (Sessions **153600**, `SAS_AUTH`) |
| Challenge signieren lassen | **Ja** | Nur sinnvoll nach echter 16-Byte-Challenge |
| SAS-Pakete zur HU schicken | **Ja** | Eigener RFCOMM-Link, eigene Session-Mitschnitte |
| An AAIdrives **bereits grünes** HU-SAS andocken | **Nein** | Anderer Socket, andere App-Identität; AAIdrive muss den Kanal loslassen |
| Automatisch dasselbe Trust wie AAIdrive | **Nein** | Gleiches Telefon reicht nicht; HU braucht passendes APP_AUTH/Bündel für **diese** App |
| HU-Trust nur durch „myBMW installiert“ | **Nein** | Installiert + sichtbar (`de.bmw.connected.mobile20.row`), trotzdem Zertifikatsablehnung am F20 |

### Warum das die Feldsessions erklärt

- **Transport grün**, **PKCS#7 raus**, **HU antwortet schnell mit Ablehnung** → myBMW liefert Material, Kommunikation funktioniert; der Engpass ist **Eligibility des vorgelegten Zertifikats für iDriveLabs Remote-Sitzung**, nicht fehlender myBMW-Zugriff.
- **AAIdrive grün, iDriveLab rot** mit **demselben Wire-PKCS#7 im Sim** → Simulator prüft PKI nicht; F20 schon; AAIdrive nutzt typischerweise **andere** `appName`/Bündel-Kombination (B3: `a4a_app_BMWTouchCommand_…`).

### Praktische Konsequenz

„myBMW-Zugriff“ im Sinne von **Signatur-OEM** haben wir. „myBMW-Zugriff“ im Sinne von **die HU akzeptiert jedes myBMW-Bündel auf unserem Socket** haben wir **nicht** — dafür braucht es ein HU-vertrauenswürdiges PKCS#7 (oder erfolgreichen Identitäts-Paritätstest), siehe Abschnitt 7.

---

## 3. Fall A / B / C — harte Klassifikation aus `_result_sas_certificate`

Der Ablauf auf dem Draht (iDriveLab sendet `sas_login`, myBMW signiert nur auf dem Telefon) ist in Abschnitt 1. Zur **Diagnose** zählt ausschließlich der dekodierte Inhalt von `_result_sas_certificate`:

| Fall | HU-Antwort | Bedeutung | F20-Stand (Dez. 2026) |
| --- | --- | --- | --- |
| **A** | Fehlertext (z. B. *Certificate is invalid or expired.*), body ~**88 B** | Zertifikat abgelehnt — **kein** `signChallenge`, kein `sas_login` | **Alle** F20-Sessions **151529–153600** |
| **B₁** | **16 B** Challenge (`challengeHex`, body ~**59 B**), danach **kein** `sas_login` auf dem Draht | PKCS#7 ok; Engpass **OEM-Brücke** oder iDriveLab nach Challenge | **Noch nicht** am F20 beobachtet |
| **B₂** | 16 B Challenge, `signed` + `sas_login` gesendet | App-Pfad ok; ggf. Login-Ablehnung (Fall C) | Simulator **143009** |
| **C** | 16 B Challenge, `sas_login` gesendet, HU lehnt Login ab | Signatur-/Context-Konsistenz (gleicher Security-Handle wie `getCertificates`) | **Noch nicht** am F20 beobachtet |

**Wichtig:** Eine 16-Byte-Challenge am **echten F20** wäre ein echter Fortschritt (PKCS#7/APP_AUTH-Schranke überwunden). In der Inbox liegt das **bislang nicht** vor — nur im Simulator mit gleichem Wire-PKCS#7.

Die HU **liefert keine Challenge**, weil sie das Zertifikat **zuvor** ablehnt — nicht weil myBMW „die Challenge noch nicht liefert“. `signChallenge()` ist in Fall A **noch nicht im Spiel**.

### Zustandsmaschine (hart)

```
sas_certificate
       │
       ├── HU: Fehlertext / kein 16-B-TC_BYTES ──► REJECTED ──► STOP
       │         (kein signChallenge, kein sas_login)
       │
       └── HU: 16-Byte-Challenge
                    │
                    ▼
              signChallenge()  (myBMW, gleicher Handle wie getCertificates)
                    │
                    ▼
              512-B-Signatur
                    │
                    ▼
              sas_login (iDriveLab auf dem Draht)
                    │
                    ▼
              _result_sas_login
```

**Session 153600 (0.3.11):** eindeutig oberer Zweig — `4b6ac182…` / 3252 B raus, ~27–49 ms später *invalid or expired*, kein `challenge_received`. Der **zweite** Anmeldeversuch (~13 s später) nutzte **dieselbe** Identität (`lab.idrive.console` + Handle 1, gleiche SHA) — erwartbar erneut Fall A, kein zweites HU-Ergebnis nötig.

### FACT / UNKNOWN (Stand Inbox Dez. 2026)

| | |
| --- | --- |
| **FACT** | `getCertificates()` über SecurityModule funktioniert (3252 B). |
| **FACT** | Dasselbe Material wird als Etch `sas_certificate` gesendet (`wireCertBytes` 3252). |
| **FACT** | F20 antwortet *Certificate is invalid or expired.* — Transport/BCL/OPEN 4004/Etch ok. |
| **FACT** | Keine 16-Byte-Challenge → `signChallenge()` in diesem Lauf nicht relevant. |
| **UNKNOWN** | Welcher `appName`/Kontext ein **vom F20 akzeptiertes** PKCS#7 liefert. |
| **UNKNOWN** | Ob andere Kandidaten **anderes** PKCS#7 (SHA) liefern (0.3.12+ `cert_probe`). |
| **UNKNOWN** | Ob ein anderes Bundle vom F20 eine Challenge auslösen würde. |
| **Noch nicht am F20** | Vergleich zu AAIdrives registriertem Kontext auf dem **Draht** (ein Sweep-Lauf mit 0.3.12+). |

**Denkfehler vermeiden:** Erfolgreiches `createSecurityContext` + `getCertificates` heißt nur „myBMW kann **ein** Bundle liefern“ — nicht „die HU autorisiert **diese** Remote-App-Identität“.

### Was 0.3.12+ beim F20-Test macht (und was nicht)

- **Ja:** Vor `sas_certificate` alle `appName`-Kandidaten per `getCertificates` sondieren → **`SAS_AUTH` `cert_probe`** (appName, Länge, SHA); gewählten Kontext (TouchCommand-Reihenfolge) für **einen** Wire-Versuch verwenden.
- **Erfolgskriterium am Auto:** `_result_sas_certificate` mit **`challengeHex` (16 B)** — nicht bloß erfolgreiches `getCertificates`.
- **Nein (aktuell):** Kein automatisches „pro Kandidat ein eigenes `sas_certificate` in einer Session“; wenn `cert_probe` mehrere **unterschiedliche** SHA zeigt, braucht es ggf. mehrere Anmelde-Läufe (oder spätere Auto-Sequenz).
- **Nein (sinnlos vor Challenge):** `signChallenge` umbauen, `sas_login` erzwingen, RFCOMM 6↔10, BCL tiefer debuggen.

### `SAS_AUTH`-Schritte in `events.jsonl` (ab 0.3.12)

| Schritt | Wann |
| --- | --- |
| `cert_probe` | F20: OEM-`appName`-Sweep (je Kandidat SHA) |
| `cert_prepared` / `cert_sent` | PKCS#7 von myBMW, dann auf Port 4004 |
| `hu_certificate_result` | HU `_result_sas_certificate` dekodiert |
| `cert_rejected` | Fall A |
| `challenge_received` | Fall B: 16 B Challenge |
| `signing` / `signed` | myBMW `signChallenge` |
| `login_sent` / `hu_login_result` | `sas_login` / `_result_sas_login` |

Referenz-Spuren (redigiert, **ohne** volles PKCS#7) im Repo:

- [docs/examples/sas-trace-f20-fall-a-153600.json](examples/sas-trace-f20-fall-a-153600.json) — Fall A, F20
- [docs/examples/sas-trace-sim-fall-b-143009-excerpt.json](examples/sas-trace-sim-fall-b-143009-excerpt.json) — Happy Path Simulator

### Wo liegen die vollständigen Logs?

| Artefakt | Ort |
| --- | --- |
| Volle Session (events.jsonl, packets.bin, …) | Research-Host `~/idrive-lab/inbox/session-<id>/` nach App **Senden** — **nicht** standardmäßig im Git |
| App-Status-Snapshot | `~/idrive-lab/inbox/status/status-<UTC>.json` |
| Kurz-Auszüge / Klassifikation | `docs/examples/sas-trace-*.json` (dieses Repo) |
| Feldbefund-Doku | Diese Datei: `docs/F20-SAS-OBSERVED.md` |

---

## 4. Was am echten F20 zuverlässig funktioniert

| Schicht | Beobachtung |
| --- | --- |
| Bluetooth | ACL „verbunden“ zum Fahrzeug; Peer `D4:36:39:CF:E1:B5` |
| RFCOMM | Kanal **6** direkt oder **Failover 6→10** (`RFCOMM_OPEN` in Session) |
| BCL | `INIT`, HU→Phone→HU **HANDSHAKE** mit `version=5`, `instanceId=14`, `bufferSize=16384` (`matchesF20Reference=true`) |
| Bootstrap 0.3.9+ | Phone **SELECT_PROTO**, **OPEN**, periodischer **Watchdog** mit HU **DATA_ACK** |
| Etch SAS (Senden) | `sas_certificate` mit **bodyLength 3283**, PKCS#7 (`BEGIN PKCS7` im Rohstream) |
| Latenz | Zertifikat → HU-Antwort typ. **&lt;100 ms** (z. B. Session **153600**: 49 ms) |

Damit ist der **Transport und die Protokollreihenfolge** am F20 vergleichbar mit dem Labor (**143009**): dort dieselbe Zertifikatsgröße, dort aber `_result_sas_certificate` mit **16-Byte-Challenge** (bodyLength **59**).

---

## 5. Wo wir scheitern (Root Cause)

### 5.1 HU lehnt das Zertifikat ab (nicht den Socket)

In allen F20-Sessions mit SAS-Versuch liefert die HU auf `_result_sas_certificate` **keine Challenge**, sondern (im Rohframe):

**`Certificate is invalid or expired.`**

- Etch-**bodyLength 88** (Simulator-Erfolg: **59**).
- Kein `sas_login`, keine `rhmi_getCapabilities`, kein Menü/CDS — erwartbar ohne gültiges SAS.

Das PKCS#7 auf dem Draht ist **byteidentisch** zum Simulator-Lauf (Wire-DER SHA256-Präfix **`2edc70a9…`**, 3291 B). Der **iDriveSim-Stub** prüft die PKI nicht; der **F20** schon.

### 5.2 App-Identität vs. AAIdrive

AAIdrive nutzt dieselbe **myBMW-Signatur-Pipeline**, aber eine beim Connected-Stack **registrierte `appName`**-Identität (B3-Referenz: APP_AUTH-CN z. B. `a4a_app_BMWTouchCommand_Connection_00.00.10`). iDriveLab 0.3.10/0.3.11 erreichte zunächst nur:

`createSecurityContext(lab.idrive.console, lab.idrive.console)` → Handle **1** → `getCertificates`.

Das liefert ein myBMW-Bündel, das die HU für **diese Remote-App** nicht als gültig einstuft. **Grünes AAIdrive** überträgt sich nicht: andere App-Identität, anderer Trust-Entscheid.

### 5.3 OEM-/Session-Diagnose (0.3.11, Session **153600**)

LOCAL-Events **`SAS_AUTH`** bestätigen:

| Schritt | Inhalt |
| --- | --- |
| `cert_prepared` | `oem=de.bmw.connected.mobile20.row`, `appNameUsed=lab.idrive.console`, `certSha256Prefix=4b6ac182…` (3252 B aus OEM, Wire weiter 3283 B) |
| `cert_sent` | Zertifikat auf Port 4004 |
| `hu_certificate_result` | `_result_sas_certificate` von HU |
| `cert_rejected` | Keine Challenge (UI/Logik 0.3.11) |

**Hinweis:** Doppeltes Tippen auf „Anmelden“ nach Ablehnung (153600, zweites `sas_certificate` ~13 s später) erzeugt **keine zweite HU-Antwort**; Status-Snapshot kann fälschlich noch `CERT_SENT` zeigen. Ab **0.3.12**: `REJECTED` sperrt erneutes Anmelden bis **Trennen**.

### 5.4 Decoder-Lücke (bis 0.3.11 auf dem Telefon)

F20-Ablehnungsframes kodieren den Fehlertext **nicht** als einfaches `TC_STRING` im `result`-Feld (iDriveSim: „typisierte Ausnahme ≠ Challenge“). Der Decoder schrieb deshalb oft nur `method=_result_sas_certificate` ohne `certificateError`. **0.3.12** nutzt `SasCertificateResult` (String-Scan + Etch-Strings) und setzt den HU-Text in `events.jsonl`.

---

## 6. Vergleich Simulator vs. F20 (gleiches Telefon, gleiches PKCS#7)

| Merkmal | iDriveSim **143009** | F20 **153600** / **152346** |
| --- | --- | --- |
| `linkProfile` | `idrivesim` (MAC `00:1A:7D:DA:71:02`) | `vehicle-bmw` (ab 0.3.11) |
| `_result_sas_certificate` | `challengeHex` 16 B | Fehlertext, body 88 B |
| `sas_login` | ja, angenommen | nein |
| Caps / CDS | 176 / 31 Register | nein |
| SAS blocker | — | **Zertifikats- / App-Eligibility** |

---

## 7. Was wir tun (Repo-Stand 0.3.15)

1. **Dekodierung** — `SasCertificateResult` für F20-Ablehnungen; HU-Text in UI und `events.jsonl`.
2. **Kit-Pfad + Wire-Sweep** — Bei `vehicle-bmw`: lokale Strategien `getCertificates`, `loadAppCert`, `mergeBMWCert` (siehe [F20-SAS-CERT-STRATEGY.md](F20-SAS-CERT-STRATEGY.md)); **Erfolg nur bei 16-Byte-Challenge** — `cert_wire_probe` / `cert_rejected` pro Strategie, nicht nur `cert_probe`.
3. **UX** — Nach finalem `REJECTED` (Sweep erschöpft) kein erneutes Anmelden ohne Trennen.
4. **Optional** — Manuelles PKCS#7: `Android/data/lab.idrive.console/files/secrets/sas-bundle.p7b` (überspringt Sweep).

### Was SAS-Grün am F20 wirklich braucht

Eines von:

- Ein von der HU akzeptiertes **APP_AUTH-PKCS#7** für die Remote-App-Identität, mit der signiert wird (offizielle Freigabe / gültiges Lab-Material), **oder**
- Einen OEM-`appName` + Zertifikatskette, die zusammen dasselbe leisten wie AAIdrive (Feldtest über `cert_probe`-Zeilen in der Session).

**Nicht** ausreichend: identische Wire-Bytes am Simulator, grünes AAIdrive, oder nur geänderter RFCOMM-Kanal.

---

## 8. Nächste Feld-Session (kurz)

1. **0.3.12** installieren, AAIdrive **nicht** verbunden, F20 verbinden (Kanal egal).
2. **Einmal** „Anmelden“ → UI **REJECTED** mit HU-Text; Session **Senden**.
3. In `events.jsonl`: `SAS_AUTH` mit `cert_probe` (verschiedene SHA?) und `_result_sas_certificate` mit `certificateError`.
4. Wenn alle Probes gleiche SHA und HU weiter ablehnt: Blocker ist **HU-Trust**, nicht falsches `appName`-Listing — dann nur `sas-bundle.p7b` / BMW-Freigabe oder tieferer AAIdrive-Parity-Test (Signatur + Login).

---

## 9. Session-Index (Auszug)

| Session | App | Peer | SAS-Ergebnis |
| --- | --- | --- | --- |
| 20261211-143009 | 0.3.10 | Sim | Challenge + Login OK |
| 20261211-151529 … 152346 | 0.3.10 | F20 | Zertifikat abgelehnt |
| 20261211-153600 | 0.3.11 | F20 | `SAS_AUTH` + abgelehnt |
| 20261211-153600+ | 0.3.12 | F20 | Zertifikats-Sweep + HU-Text im Decoder (erwartet) |
| 20261215-134131 | 0.3.46 | F20 Tunnel 4007 | **Kit-Merge 6774 B**, Challenge + Login **accepted** — [lab-results-20261215-f20-idrivelab-046-authenticated.md](../lab-results/lab-results-20261215-f20-idrivelab-046-authenticated.md) |

Lab-Report Simulator: [lab-results-20261211-143009.md](../lab-results/lab-results-20261211-143009.md).