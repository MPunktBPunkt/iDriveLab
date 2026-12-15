# F20 SAS — Technischer Gesamtbericht (Audit × B3 × iDriveLab)

Stand: **15. Dezember 2026** (F20 Feldlauf `134131`, App **0.3.46** erste iDriveLab-**AUTHENTICATED**; Epistemik Golden-Wire / NotAfter unverändert).  
Zweck: Eine zusammenhängende Referenz für **bekannte Mechanik** (technology-audit / B3), **erfolgreichen Feldpfad** (Gate B) und **aktuellen iDriveLab-Stand** (Dez. 2026 Inbox), ohne Crypto-/Transport-Ebenen erneut zu öffnen.

Verwandte Docs im Repo:

- [F20-SAS-OBSERVED.md](F20-SAS-OBSERVED.md) — Feldmitschnitte, Fall A/B/C
- [F20-SAS-CERT-STRATEGY.md](F20-SAS-CERT-STRATEGY.md) — 0.3.16+ Wire-Sweep / Strategien
- [F20-FIRST-DRIVE.md](F20-FIRST-DRIVE.md) — Operator-Checkliste

Externe Referenz-Audits (`technology-audit`):

| Audit | Rolle |
| --- | --- |
| [bmw-connected-sas-auth-2026-11-06](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/bmw-connected-sas-auth-2026-11-06) | Desk-RE: Etch `sas_*`, Zertifikats-Merge, OEM-Signatur |
| [idriveconnectkit-securityaccess-2026-11-19](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/idriveconnectkit-securityaccess-2026-11-19) | Kit: `getAppCertificate` → `fetchBMWCerts` / `mergeBMWCert` |
| [bmw-sas-auth-field-crypto-2026-11-21](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/bmw-sas-auth-field-crypto-2026-11-21) | B3-Capture: 18/18 RSA-VERIFY, Leaf-CN TouchCommand |
| [nbt-evo-bt-control-plane-closure-2026-11-21](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/nbt-evo-bt-control-plane-closure-2026-11-21) | Control-Plane CLOSED*; eigener Client OPEN |

Product-Evidence B3 (nicht in git): `bt-analyzer` → `FIELD_B3_GATEB_20261121T112446Z` (commit `4d05169`, laut Closure-Docs).

---

## 1. Executive Summary

| Ebene | Status | Kurz |
| --- | --- | --- |
| **Transport** (BT Classic, RFCOMM SCN 6/10, BCL, Etch 4004) | **FIELD FACT** | iDriveLab + B3 + ältere F20-Captures konsistent |
| **SAS-Wire** (`sas_certificate` → Challenge → `sas_login`) | **DESK + FIELD FACT** | Sequenz und Payload-Größen geschlossen |
| **SAS-Krypto** (Pad `0x02000000`, MD5-XOR, RSA-4096, 512 B) | **LAB + FIELD FACT** | B3: 18/18 VERIFY gegen TouchCommand-Leaf |
| **Gate B1** — F20 akzeptiert **autorisierten APP/APP_AUTH-Credential-Pfad** | **FIELD FACT / CLOSED** | B3 Run: Challenge + acceptierte Logins + RHMI/AM/CDS |
| **Gate B2** — **Standalone** / reproduzierter Credential ohne OEM | **OPEN** | Lab-sim Cert → F20 reject (historisch) |
| **iDriveLab** `lab.idrive.console` am F20 | **FIELD FACT: SAS OK (0.3.46)** | Kit-Merge **6774 B** + Challenge + Login **accepted** am Tunnel (`session-20261215-134131`); frühere Versuche weiterhin **Fall A** (3252/3244 B) |

**Kernurteil:** Transport und SAS-Sequenz sind geschlossen. Der **beobachtete Blocker** liegt in **Phase A** (HU-Akzeptanz des gesendeten Credentials). Ob die Ursache Zertifikatskonstruktion, Gültigkeit, CMS-Form oder Credential-/Session-Bindung ist, ist noch offen — nicht `signChallenge` (Gate B2-Hypothesen, nicht bewiesene Diagnose).

---

## 2. Gate-Modell (nach Crypto-Closure + B3)

Aus `F20_CONNECTED_GAP_AUDIT_20261120` (historisch) und `F20_BT_CONTROL_PLANE_CLOSURE_20261121` (aktuell):

```text
Gate A — Krypto-Korrektheit (Pad, Digest, RSA gegen Wire-Leaf)
         → CLOSED (Lab 8/8 + B3 18/18)

Gate B1 — F20 akzeptiert autorisierten MyBMW/AAIdrive-Live-Pfad
         → CLOSED (B3 FIELD FACT)

Gate B2 — F20 akzeptiert reproduzierten / standalone Credential-Kontext
         → OPEN (iDriveLab Ziel)

Gate D  — Eigener RHMI/AM-PoC nach Auth
         → OPEN (B3 beweist Relay-Pfad für AAIdrive, nicht für lab.idrive.console)
```

**Epistemik (verbindlich):**

| ≠ | |
| --- | --- |
| `getCertificates()` erfolgreich | HU gibt Challenge |
| iDriveSim Challenge | F20 Challenge |
| AAIdrive grün am HU | iDriveLab grün am gleichen oder neuen Socket |
| Transport OK | SAS AUTHENTICATED |

---

## 3. Referenzarchitektur — Schichten

```text
┌─────────────────────────────────────────────────────────────┐
│ Phone App (AAIdrive / iDriveLab / Connected CarAPI …)       │
│   • Etch-Client ODER BCL+RFCOMM (iDriveLab: direkt RFCOMM)  │
│   • sas_certificate / sas_login auf Port 4004 (innerhalb BCL)│
└───────────────────────────┬─────────────────────────────────┘
                            │
┌───────────────────────────▼─────────────────────────────────┐
│ OEM Security (MyBMW SecurityModule / Classic Binder)       │
│   createSecurityContext(clientPackage, appName)             │
│   getCertificates / loadAppCert / signChallenge             │
│   Private Key: OEM SecurityModule / native Implementierung     │
│   → Keys verlassen den OEM-Prozess nicht (Speicherort hier    │
│     nicht Bestandteil dieses Reports)                         │
└───────────────────────────┬─────────────────────────────────┘
                            │ BCL mux
┌───────────────────────────▼─────────────────────────────────┐
│ F20 HU — CarEtchServer (BMWRemoting)                          │
│   Validiert PKCS#7 → Challenge ODER Certificate-Exception     │
│   Verifiziert sas_login (512 B)                               │
│   Danach: RHMI / AM / CDS / AV                                 │
└─────────────────────────────────────────────────────────────┘
```

**myBMW ist kein zweiter RFCOMM-Peer** für iDriveLab: myBMW liefert **Zertifikat + Signatur**; **iDriveLab** schreibt Etch-Frames auf den Forschungs-Socket (siehe [F20-SAS-OBSERVED.md §2](F20-SAS-OBSERVED.md)).

---

## 4. SAS-Sequenz (Soll, audit-belegt)

```mermaid
sequenceDiagram
    participant App as Remote-App
    participant OEM as MyBMW SecurityModule
    participant HU as F20 HU

    Note over App,OEM: Zertifikat vorbereiten (Kit-Pfad)
    App->>OEM: createSecurityContext(pkg, appName)
    App->>App: optional mergeBMWCert(appP7b, connectionP7b)
    App->>HU: sas_certificate(merged PKCS#7)
    alt HU akzeptiert APP/APP_AUTH-Bundle für diese Session
        HU->>App: _result_sas_certificate (16 B)
        App->>OEM: signChallenge(handle, challenge)
        OEM-->>App: 512 B signature
        App->>HU: sas_login(signature)
        HU->>App: _result_sas_login (accepted)
    else HU lehnt ab (iDriveLab Fall A)
        HU->>App: _result_sas_certificate (exception text)
    end
```

**Erfolgskriterium Phase A (iDriveLab 0.3.15+):** HU liefert **genau eine 16-Byte-Challenge**, nicht nur lokales `getCertificates()`.

### 4.1 Zertifikatskonstruktion (Kit / Connected-Desk **FACT**)

| Schritt | Kit / AAIdrive | Befund |
| --- | --- | --- |
| App-Zertifikat | `CarAppAssetResources.getAppCertificate(brand)` aus **App-Assets** (oft aus offiziellen Connected-APKs extrahiert) | E2 |
| BMW Connection / APP_AUTH | `SecurityAccess.fetchBMWCerts()` → OEM `loadAppCert(handle)` | E2 |
| Merge | `CertMangling.mergeBMWCert(appCert, bmwCert)` — drop `a4a_root-ca`; behalte CN mit `connection` | E2 |
| Wire | `sas_certificate(merged P7B)` | E2 + B3 FIELD |
| Challenge | **HU** nach erfolgreicher Cert-Prüfung | E1+E2 |
| Signatur | **Phone** `signChallenge` (nicht `PrivateKeyHandling` in AAIdrive-Runtime) | E2 + Tests |

**Wichtig:** `MusicApp.kt` zeigt teils `sas_certificate(appCert)` ohne expliziten Merge im Snippet; `CarProber` macht Merge **explizit** vor `sas_certificate`. Produktionspfad für TouchCommand/Connection ist **APP + APP_AUTH im Bündel**, B3-Leaf: `a4a_app_BMWTouchCommand_Connection_00.00.10`.

### 4.2 Signatur (nach Challenge) — **geschlossen**

| Parameter | Wert | Evidence |
| --- | --- | --- |
| Challenge-Länge | 16 B | B3 + Desk |
| Pad-u32 | `0x02000000` (≠ X509-Serial `0x0AA9`) | LAB + B3 |
| Digest | `MD5(challenge XOR MD5(pad))` | VERIFY.json |
| Signatur | RSA-4096 PKCS#1 v1.5 DigestInfo-MD5, 512 B | 18/18 B3 |

iDriveLab muss **keinen** privaten Schlüssel halten; OEM-`signChallenge` reicht **nach** echter HU-Challenge.

---

## 5. B3-Feldlauf — Verfahren und Ergebnis

### 5.1 Ziel (Gap-Audit §7)

**Eine kontrollierte Variable:** autorisierter **APP/APP_AUTH**-Credential-Kontext (live MyBMW/AAIdrive-Signer), **kein** Key-Export.

**Zielkette:**

```text
autorisierter Kontext → realer F20 → sas_certificate → challenge → sas_login
→ HU-Ergebnis (Gate-Messpunkt) → bei ACCEPT: Run B (AM/RHMI/CDS)
```

**Konstant halten:** Phone/BT, BCL, Etch, Timing; nur Credential/Signer-Kontext variieren.

**Erforderliche Beobachtungen (Checkliste):**

1. Zertifikat (CN, Bundle-Quelle, APP vs APP_AUTH)
2. CertificateType / Pad-Kontext (`0x02000000` für Signatur)
3. Challenge (16 B hex)
4. Signatur (512 B)
5. Offline RSA-VERIFY = VALID
6. HU-Result (`CERTIFICATE_REJECTED` / `LOGIN_REJECTED` / `AUTHENTICATED`)
7. Run B nur nach Snapshot: AM/RHMI/CDS

### 5.2 Ergebnis B3 (`FIELD_B3_GATEB_20261121T112446Z`)

Laut `nbt-evo-bt-control-plane-closure` und `bmw-sas-auth-field-crypto`:

| Messgröße | B3 |
| --- | --- |
| `_result_sas_login` akzeptiert | FIELD FACT (mehrfach im Capture) |
| RSA-VERIFY | **18/18 VALID** |
| Leaf-CN (APP_AUTH) | `a4a_app_BMWTouchCommand_Connection_00.00.10` |
| Counts (Capture) | 12× cert, 19× challenge, 18× login, 18× accept (Raw) |
| Parallele BCL `src`→4004 | FIELD FACT |
| RHMI/AM/CDS/AV nach Auth | FIELD FACT (Methoden-Histogramm) |
| Lab-stub / falscher Cert → F20 | **REJECTED** (historische SAS_EVAL) |

**B3 beweist Gate B1**, nicht automatisch Gate B2 für `lab.idrive.console`.

### 5.3 Was B3 für einen eigenen Client **nicht** liefert

- Music DESCRIPTION-Blob (~92 085 B) vollständig im Repo
- Feld-Model/Action-IDs für **eigene** RHMI-App
- Standalone-Signer ohne MyBMW-Prozess
- Paket `lab.idrive.console` als von der HU freigegebene Identität

---

## 6. iDriveLab — Implementierung vs. Kit-Pfad

### 6.1 Was iDriveLab heute macht (0.3.27)

| Komponente | Verhalten |
| --- | --- |
| Transport | Eigener RFCOMM → BCL Phone bootstrap → OPEN **4004** + Watchdog **5001** |
| Connect-Diagnose | `LAB_DIAG` `connect_preflight`; UI: Profil, ACL, F20-Checkliste, Zertifikatszeile |
| OEM | `createPackageContext(…)` → `SecurityModule.init("bmw")` → Reflection |
| Kontext | `createSecurityContext(lab.idrive.console, appName)` — **appName-Sweep als Material-Selektor REJECTED** (gleiche SHA) |
| Zertifikat | Priorität: **`sas-bundle.p7b`** → **`sas-app.p7b` Kit-Merge** → OEM-Merge-Strategien → `getCertificates` |
| Desk-Test | Kontext **„SAS testen (lokal)“** → Session `desk-sas-journal` mit `SAS_AUTH` + `certHex` Snapshot |
| Kit-Override | `files/secrets/sas-app.p7b` (APP aus Connected/AAIdrive) + OEM-Connection-Leaf → `kit_merge_external_app_p7b` |
| Offline | `cert_probe_validity` (NotBefore/NotAfter), `cert_material_compare` (get vs loadAppCert) |
| Wire | F20: default **ein** HU-Versuch (`oem_getCertificates`); `wire-multi-sweep.flag` für Mehrfach-SHA |
| Signatur | `signChallenge` nach `challenge_received` (Wire) oder B3-Referenz-Challenge (Desk) |
| Diagnose | `SAS_AUTH` / `LAB_DIAG` in `events.jsonl`; Roh-PKCS#7 in Session-Uploads / extract JSON (§12) |

### 6.2 Abweichungen vom audit-referenzierten Happy Path

| Kit / B3 | iDriveLab Dez. 2026 | Bewertung |
| --- | --- | --- |
| App-P7B aus **eigenen Assets** (`getAppCertificate`) | Optional `sas-app.p7b`; sonst nur OEM `getCertificates` | **Testpfad offen** |
| `fetchBMWCerts` / `loadAppCert` + Merge | Feld: oft **kein** separates loadAppCert-Material; Merge ungetestet am F20 | **OPEN / HIGH-VALUE** |
| Ob `getCertificates()` bereits intern „fertig“ merged | Unbekannt — `cert_material_compare` unterscheidet IDENTICAL/SUBSET/DISJOINT | **OPEN** |
| `appName`-Sweep | 7 Kandidaten → **identische SHA** → kein Materialwechsel | **REJECTED** als Suchstrategie |
| HU akzeptiert aktuelles Bundle | Fall A: *Certificate is invalid or expired.* | **FIELD FACT** |

---

## 7. Feldbefunde iDriveLab (Dez. 2026, Inbox)

Research-Host: `~/idrive-lab/inbox/`. App **0.3.15**, F20 **BMW 38304**, `D4:36:39:CF:E1:B5`.

| Session | Zeit (UTC) | Kanal | SAS-Kern |
| --- | --- | --- | --- |
| **143009** | Sim `00:1A:7D:DA:71:02` | 6 | **Fall B** — Challenge + Login (Sim prüft PKI nicht strikt) |
| **153600** | früher | 6 | **Fall A** — ein `oem_getCertificates`, Reject |
| **174846** | 17:48 | 10 | Sweep 7× gleiche SHA; 1× invalid/expired, 6× *Too many login attempts* |
| **175549** | 17:55 | 6 | Gleich nach App-Neustart: identisch zu 174846 |
| **175625** | 17:56 | 6 | Nur **1×** cert gesendet, **keine** HU-Antwort in Session (evtl. Cooldown / früh getrennt) |

### 7.1 Stabiler OEM-Bundle-Inhalt (0.3.15 `cert_probe`)

Für **alle** `appName`-Kandidaten identisch:

| Feld | Wert |
| --- | --- |
| OEM-Paket | `de.bmw.connected.mobile20.row` |
| Bytes / SHA | 3252 B / `4b6ac182355c923d` |
| `certificateCount` | 2 |
| `sasCertificateTypes` | APP, APP_AUTH |
| CNs | `a4a_app_Android_FeatureCertificate_PIA_KML_VOICE_00.00.01` **\|** `a4a_app_BMWTouchCommand_Connection_00.00.10` |

**Interpretation:**

- **`certificateCount=2` + APP_AUTH=`BMWTouchCommand_Connection`** widerlegt die einfache Hypothese „iDriveLab hat überhaupt kein APP_AUTH-Material“. Die Frage ist jetzt: **Warum akzeptiert der F20 dieses konkrete APP/APP_AUTH-Bündel nicht?**
- Plausible Ursachen (**HYPOTHESIS**, nicht bewiesen): **effektive PKCS#7-Credential-Konstruktion** (APP + APP_AUTH + CMS/Ketten/CRL/Reihenfolge, nicht nur APP-CN); Abweichung vom feldbewährten B3-Bündel; Credential-Bindung an Session/Kontext. HU-Text *invalid or expired* ist **unspezifisch** — NotAfter allein erklärt den Reject nicht (B3: gleiches APP_AUTH-Leaf, Challenge + 18/18 VERIFY); die konkrete HU-Validierung bleibt **UNKNOWN**.
- **Unbewiesen:** dass `getCertificates()`-Output „ungemergt“ im Kit-Sinn ist (könnte OEM-intern bereits konstruiert sein).
- **appName-Sweep:** experimentell **REJECTED** — 7× gleiche SHA, danach Rate-Limit (`174846`); `175625` unter Cooldown kein sauberer Datenpunkt.
- **Kit-Merge** (inkl. externes `sas-app.p7b`) am F20: **noch nicht** erfolgreich (keine Challenge).

### 7.2 Vergleich Wire-SHA Sim vs. F20 (historisch)

Ältere Docs nannten Wire-Präfix `2edc70a9…` (Sim **143009**). Aktuelle OEM/F20-Läufe **0.3.15** nutzen konsistent **`4b6ac182…`** (3252 B OEM → ~3283 B Etch-Body). Simulator und Feldpfad können **unterschiedliche** myBMW-Bundles akzeptieren.

---

## 8. AAIdrive vs. iDriveLab (forensische Gegenüberstellung)

| Dimension | AAIdrive (B3 / Desk) | iDriveLab (Dez. 2026) |
| --- | --- | --- |
| Android-Paket | `me.hufman.androidautoidrive…` | `lab.idrive.console` |
| RFCOMM-Client | AAIdrive (eigener Tunnel) | iDriveLab direkt |
| App-Zertifikat | Aus AAIdrive-Assets / extrahierte Connected-P7B | **Keins** — OEM `getCertificates` für Lab-Paket |
| `appName` in OEM | Registrierte AAIdrive-ID im BMW-Stack | Sweep ohne SHA-Wechsel |
| Merge | `mergeBMWCert` in Prober / Asset-Pfad | Geplant, aber `loadAppCert` fehlt lokal |
| HU `sas_certificate` | Challenge (B3) | Exception *invalid or expired* |
| Nächster Schritt nach Cert OK | `signChallenge` → `sas_login` | **Nicht erreicht** |

**Schluss:** Parität ist **nicht** „gleiches Telefon + myBMW installiert“, sondern **gleiche effektive Credential-Konstruktion** wie der autorisierte Pfad (Gate B1) — übertragen auf Gate B2 für die Lab-App.

---

## 9. Phasenplan iDriveLab (align mit Audits)

| Phase | Inhalt | Erfolg | iDriveLab Status |
| --- | --- | --- | --- |
| **A** | BCL + `sas_certificate` | 16-B-Challenge | **OFFEN** (Fall A) |
| **B** | `signChallenge` | ~512 B, VERIFY-Formel | **LAB FACT** (C-SAS-006); Wire nach HU-Challenge am Sim **FACT** |
| **C** | `sas_login` | `_result_sas_login` accepted | **NOT_REACHED** |
| **D** | RHMI/Capabilities/CDS | Wie B3 Run B | **NOT_REACHED** |

**Nicht priorisieren ohne Phase A:** natives Signatur-Debugging, Kanal-Wechsel als Hauptthese, künstliche Login-Payloads.

---

## 10. Offene Arbeit (priorisiert)

### P0 — Zertifikat / Credential (Gate B2)

1. **Offline:** `cert_probe_validity` auf OEM-`getCertificates`-Bündel; Leaves mit B3/AAIdrive-Referenz vergleichen (CN, Types, NotAfter).
2. **`loadAppCert` forensisch:** `cert_material_compare` — METHOD_MISS / EMPTY / MATERIAL; Relation zu `getCertificates` (IDENTICAL, SUBSET, DISJOINT); `init("bmw")` vor Calls (**0.3.17**).
3. **Kit-Merge reproduzieren:** APP-P7B nach `files/secrets/sas-app.p7b` → `kit_merge_external_app_p7b` + OEM-Connection-Leaf; SHA/Länge/CNs vor Wire dokumentieren. Extraktion/Deploy: [F20-SAS-APP-P7B.md](F20-SAS-APP-P7B.md), Skripte unter `scripts/`.
4. **Ein F20-Versuch** pro neuem Credential (Cooldown, `wire-one-shot.flag` oder automatisch bei `sas-app.p7b`); **kein** weiterer appName-Sweep.

### P1 — Nach erster Challenge

5. `signChallenge` + `sas_login` mit Metadaten-Logging (Challenge-/Response-SHA).
6. Erst dann RHMI/Capabilities (B3 Run B analog).

### P2 — Forschungsdisziplin

7. Sessions weiter nach `~/idrive-lab/inbox/`; rohe PKCS#7 nicht in git.
8. Status-Snapshots nach Fahrt für UI-Korrelation.

---

## 11. Status-Tabelle (konsolidiert)

| Aussage | Status |
| --- | --- |
| RFCOMM + BCL + Etch am F20 | **FACT** |
| `sas_certificate` erreicht HU | **FACT** (iDriveLab Inbox) |
| myBMW `getCertificates` liefert PKCS#7 | **FACT** |
| HU gibt Challenge für iDriveLab-Bündel | **REJECTED** (Dez. 2026) |
| HU lehnt mit lesbarem Cert-Fehler ab | **FACT** |
| B3: autorisiertes Bündel → Challenge → Login OK | **FIELD FACT** |
| Krypto-Formel für akzeptierte Logins | **CRYPTO VERIFIED** |
| `appName`-Sweep ändert OEM-Bundle-SHA | **REJECTED** (0.3.15 Inbox) |
| APP_AUTH-Leaf fehlt in OEM-Bundle | **REJECTED** (TouchCommand_Connection in Inbox) |
| Kit-Merge liefert F20-Challenge | **HYPOTHESIS** (ungetestet am F20) |
| Leaf tatsächlich abgelaufen (NotAfter) als **alleinige** HU-Ursache | **REJECTED** (B3 mit gleichem APP_AUTH-Leaf); HU-Regelwerk insgesamt **UNKNOWN** |
| `signChallenge` ist aktueller Blocker | **REJECTED** (keine Challenge) |
| myBMW ist protokollpflichtig | **REJECTED**; Implementierungsträger **FACT** |

---

## 12. iDriveLab — Challenge anfordern und Zertifikat erzeugen (Implementierung)

Dieser Abschnitt beschreibt **genau**, was die App auf dem Telefon tut — für Auswertung durch Dritte (andere KI, Audits) ohne Repo-Lesen. Zwei Pfade: **Wire (HU)** und **Desk (ohne HU)**.

### 12.1 Wire-Pfad: 16-Byte-Challenge von der Head Unit

**Voraussetzung:** Bluetooth-RFCOMM zum Peer (F20 oder iDriveSim), myBMW sichtbar (`de.bmw.connected.mobile20.*`), **kein** paralleler SAS-Login in myBMW auf demselben Socket.

1. **Session starten** — `ConsoleViewModel.connect()` legt eine normale Capture-Session an, schreibt optional `LAB_DIAG` `connect_preflight` (ACL-Status, `linkProfile` aus MAC/Name).
2. **RFCOMM** — Kanal 6 bevorzugt (oder SPP-Record); `RfcommLink` sendt BCL-`INIT`, dann Phone-Bootstrap (`OPEN` Port **4004**, Watchdog **5001**).
3. **Zertifikat vorbereiten** — `OemSecurityBridge.prepareCertificate(sweepVehicleAppNames=true)`:
   - optional: `files/secrets/sas-bundle.p7b` (ganzes Bundle, kein OEM)
   - sonst: `buildVehicleCertStrategies()` (siehe §12.2), Dedup nach SHA, **Wire-Sweep** eine Variante nach der anderen
4. **Etch `sas_certificate`** — PKCS#7-Bytes als Body; dekodiert in `events.jsonl` als `sas_certificate` / Antwort `_result_sas_certificate`.
5. **HU-Antwort auswerten** — `maybeFinishSas()`:
   - `authOutcome=challenge` und `challengeHex` (32 Hex-Zeichen = 16 B) → `challenge_received`, UI speichert HU-Challenge für Kontext-Re-Tests
   - sonst `cert_rejected` mit `certificateError` (z. B. *invalid or expired*, *too many login attempts*)
6. **Signatur** — nur bei echter Challenge: `SecurityModule.signChallenge(handle, challengeBytes)` → 512 B
7. **Etch `sas_login`** — Signatur an HU; `_result_sas_login` → `hu_login_result`

**Wichtig:** Die Challenge kommt **ausschließlich** von Schritt 5. Ohne HU-Akzeptanz des PKCS#7 gibt es **keinen** gültigen `signChallenge`-Kontext für den F20-Login (Desk-Test nutzt eine **gespeicherte B3-Beispiel-Challenge**, siehe §12.3).

### 12.2 Zertifikat erzeugen (OEM, kein HU)

Implementierung: `OemSecurityBridge` (`app/.../security/OemSecurityBridge.kt`), Hilfen `PemCertMerge`, `CertBundleInventory`.

**Modul laden**

- Sichtbares OEM-Paket (z. B. `de.bmw.connected.mobile20.row`), `SecurityModule.init("bmw")` via Reflection.

**Pro `appName`-Kandidat** (Reihenfolge u. a. `a4a_app_BMWTouchCommand_Connection_00.00.10`, `BMWTouchCommand`, `AndroidAutoIdrive`, …):

1. `createSecurityContext(lab.idrive.console, appName)` → Handle (oder 0 = überspringen).
2. Auf diesem Handle:
   - `loadAppCert` (vor/nach `getCertificates`, falls Reflection verfügbar)
   - `getCertificates()` → Roh-PKCS#7 (**Baseline** in Probes oft **3252 B**, SHA **`4b6ac182355c923d`**)
3. **Abgeleitete Strategien** (`strategiesForHandle`):
   | `strategyId` | Bedeutung |
   | --- | --- |
   | `oem_getCertificates` | Unverändertes OEM-Bündel |
   | `oem_merge_split_get_cert` | **iDriveLab-Implementierung:** APP + APP_AUTH aus OEM-`getCertificates` splitten/neu mergen (**3244 B**, SHA **`0c476613c33d1683`**) — **nicht** identisch mit produktivem IDriveConnectKit-`mergeBMWCert` / B3-Wire (~6084 B, `84ed0a04…`) |
   | `oem_loadAppCert` | Nur `loadAppCert`, falls Material |
   | `oem_merge_bmw_cert` / `_rev` | `mergeBMWCert(get, load)` wie Kit-Audit |
   | `kit_merge_external_app_p7b` | externes `sas-app.p7b` + OEM-Connection |
4. **Wire-Auswahl** — `selectPreferredStrategy` / Dedup: bevorzugt Kit-Merge, dann `oem_merge_*`, zuletzt rohes `getCertificates`.
5. **Aktivierung für Signatur** — `activateStrategy` erneuert `createSecurityContext` mit dem gewählten `appName`; `signChallenge` nutzt diesen Handle.

**Desk-Vorbereitung** — `prepareLocalTestCertificate()`:

- wie oben, aber **ohne** `sas_certificate` an die HU;
- liefert dasselbe bevorzugte `CertStrategy` für UI/Vergleich.

Alles wird als **`SAS_AUTH`** mit `step` in `events.jsonl` geloggt (`cert_probe`, `cert_material_compare`, `cert_prepared`, …).

### 12.3 Desk-Pfad: PKCS#7 + signChallenge ohne Head Unit

**UI:** Tab **Kontext** → **SAS testen (lokal)** (`ConsoleViewModel.testCertificate()`).

1. Öffnet/hält Session **`desk-sas-journal`** (Bluetooth-Platzhalter `00:00:00:00:00:00`) — Events landen in einer **normalen Session** zum Upload.
2. `SAS_AUTH` `sas_test_started` → `prepareLocalTestCertificate()` → `sas_test_cert_ready`.
3. `logLocalCertProbes()` — alle `cert_probe`-Zeilen.
4. Challenge **nicht** von HU: feste B3-Referenz `0d92ddbdf2dca3b3bdfd1ba935c91af6` (`SasWireReference.B3_EXAMPLE_CHALLENGE_HEX`, Quelle Capture `FIELD_B3_GATEB_20261121T112446Z`).
5. `cert_test_local` + `sign_test_local_started` + `sign_test_local` (512 B) oder `sign_test_local_failed`.
6. `sas_material_snapshot` mit **`certHex`** (volles PEM als Hex) für Offline-Analyse.

Optional: `files/secrets/sas-reference.p7b` (B3-Golden) → `cert_reference_compare` wenn Datei auf dem Gerät liegt.

### 12.4 Felddaten-Extrakt Session `20261212-110642` (0.3.25, Desk)

| Feld | Wert |
| --- | --- |
| Session | `~/idrive-lab/inbox/session-20261212-110642/` |
| Telefon | OnePlus CPH2581, Android 36 |
| Gewählte Strategie | `oem_merge_split_get_cert` |
| `appNameUsed` | `a4a_app_BMWTouchCommand_Connection_00.00.10` |
| OEM-Paket | `de.bmw.connected.mobile20.row` |
| PKCS#7 | **3244 B**, SHA-256-Präfix **`0c476613c33d1683`** |
| B3-Beispiel-Challenge | `0d92ddbdf2dca3b3bdfd1ba935c91af6` |
| `signChallenge` (Desk) | **512 B**, Response-SHA-Präfix **`804bb130d7b30009`** |
| `getCertificates` (Probe) | **3252 B**, SHA **`4b6ac182355c923d`** (nicht identisch mit Desk-Zertifikat) |
| `loadAppCert` | `METHOD_MISS_OR_EMPTY` auf diesem Gerät |

**Vollständige Rohkopie für andere Tools:** [session-20261212-110642-desk-sas-extract.json](examples/session-20261212-110642-desk-sas-extract.json) (enthält `certHex` komplett, Challenge, Signatur-Metadaten, B3-Vergleichstabelle).

#### Vergleich mit B3 Gate B Wire-Mitschnitt

| Größe | B3 Feld (`FIELD_B3_GATEB`) | iDriveLab OEM `getCertificates` | iDriveLab Desk `oem_merge_split_get_cert` |
| --- | --- | --- | --- |
| Bytes (PKCS#7 PEM) | **6084** | **3252** | **3244** |
| SHA-256-Präfix | **`84ed0a045208bc7a`** | **`4b6ac182355c923d`** | **`0c476613c33d1683`** |
| Challenge (Beispiel) | `0d92ddbdf2dca3b3bdfd1ba935c91af6` | *(nur nach HU-Akzeptanz)* | dieselbe Hex (Desk-Test) |
| Leaf-CN (B3) | `a4a_app_BMWTouchCommand_Connection_00.00.10` | APP + APP_AUTH in Probes (u. a. PIA_KML_VOICE + TouchCommand) | Repack aus getCertificates |

**Interpretation (Dez. 2026):**

- Desk-Test beweist: OEM **`signChallenge`** funktioniert mit der gewählten Strategie und der **historischen** B3-Challenge — **nicht**, dass der F20 dieses PKCS#7 akzeptiert.
- Keines der drei Bündel ist byte-identisch: B3-AAIdrive-Wire ≠ kurzes OEM-`getCertificates` ≠ Kit-Repack `oem_merge_split_get_cert`.
- Referenz-Metadaten: [b3-gateb-sas-wire-reference.json](examples/b3-gateb-sas-wire-reference.json).

#### Challenge (Session, zum Kopieren)

```text
0d92ddbdf2dca3b3bdfd1ba935c91af6
```

#### Zertifikat (Session)

Vollständiges PKCS#7 als Hex (6488 Zeichen) — siehe JSON-Extract `oemCertificate.certHex`. PEM beginnt mit:

```text
-----BEGIN PKCS7-----
-----BEGIN CERTIFICATE-----
MIIDxTCCAq2gAwIBAgICAbswDQYJKoZIhvcNAQELBQAwPzELMAkGA1UEBhMCREUx
```

*(Rest nur in der Extract-Datei, absichtlich nicht inline in diesem Bericht dupliziert.)*

Session `20261212-110642` enthält **kein** `responseHex` (App vor **0.3.26**). Für Offline-Verify Signatur erneut erfassen (siehe §12.5).

### 12.5 Offline-Analyse (Dez. 2026) — Verify, Leaf-Vergleich, Claim-Level

#### Epistemische Kette (präzise, nach GPT/Mistral-Review)

| Stufe | Status Dez. 2026 | Evidence |
| --- | --- | --- |
| OEM `signChallenge` liefert 512 B (Desk, B3-Challenge) | **LAB FACT** | Session `110642`, `sign_test_local` |
| Response verifiziert gegen **OEM APP_AUTH**-SPKI + B3-Digestformel | **LAB FACT** | Session `134922`, Skript `verify-sas-sign-response.py`; B3-Challenge-Testvektor |
| Response verifiziert gegen separates **B3-Wire-P7B**-File | **OFFEN** | `b3-gateb-reference.p7b` auf dem Host noch PKCS#7-parsebar neu deployen |
| HU akzeptiert iDriveLab-Credential | **OFFEN** | Fall A weiterhin |
| „Nur APP-Leaf unterscheidet sich“ | **NICHT BEWIESEN** | Leaf-Inventar + CMS/Ketten möglich |

**Nicht behaupten:** „Phase B geschlossen“ oder „produktionsvalide“ ohne erfolgreichen RSA-Verify gegen das **feldbeobachtete** APP_AUTH-Leaf. Erfolgreicher Verify zeigt nur: *lokaler OEM-Signer passt kryptographisch zum gewählten APP_AUTH-Public-Key und der B3-Formel* — nicht automatisch HU-`sas_login`-Akzeptanz.

#### Skripte (Repo `scripts/`)

| Skript | Zweck |
| --- | --- |
| `inventory-sas-leaves.py` | Leaf-für-Leaf: CN, SAS.CertificateType, Validity, **SPKI SHA-256** |
| `verify-sas-sign-response.py` | RSA-MD5-Verify: Challenge + 512-B-Signatur + Referenz-P7B (APP_AUTH) |
| `extract-sas-wire-reference.sh` | PKCS#7 aus Session/Bin/Forensic DER; validierte PEM-Blöcke |
| `prepare-b3-golden-bundle.sh` | B3-Golden → `~/idrive-lab/dist/sas-bundle-golden.p7b` |
| `deploy-sas-bundle.sh` | `sas-bundle.p7b` / `sas-reference.p7b` auf Lab-Telefon |

Beispiel nach Desk-Lauf mit **0.3.26+** (`responseHex` in `sign_test_local` / `sas_material_snapshot`):

```bash
# Signatur aus events.jsonl oder Snapshot in sig.hex legen (1024 hex chars)
python3 scripts/verify-sas-sign-response.py \
  --challenge 0d92ddbdf2dca3b3bdfd1ba935c91af6 \
  --signature sig.hex \
  --p7b ~/idrive-lab/dist/b3-gateb-reference.p7b

python3 scripts/inventory-sas-leaves.py --json docs/examples/sas-leaf-inventory-20261212.json
```

**B3 Golden-Wire (Felddiskriminator):** Vergleich B3 (`84ed0a04…`) vs. OEM-3252 (`4b6ac182…`) am gleichen F20-Pfad. **Challenge bei Golden** → starkes Indiz, dass Phase-A-Mechanik und dieses Credential zusammenpassen; **primärer** Forschungsgegenstand wird die **Differenz der PKCS#7-Konstruktion** (CMS, Ketten, Leaves), nicht erneuter OEM-Sweep. **Golden auch rejected** → Credential-/Deploy-Annahmen neu bewerten. HU-Text *invalid or expired*: siehe Formulierung in [F20-SAS-B3-GOLDEN-WIRE.md](F20-SAS-B3-GOLDEN-WIRE.md). Operator-Pflicht: Offline-Inventar **vor** Wire.

**Hinweis B3-Referenzdatei:** Rohextrakt aus `d4918fa…phone-to-hu.bin` kann **BCL-Binary** im PEM mischen → OpenSSL fail. `prepare-b3-golden-bundle.sh` bevorzugt `FIELD_B3_GATEB/forensic/SAS_CERTIFICATE.{p7b,der}`; sonst blockweise Extraktion mit OpenSSL-Check in `extract-sas-wire-reference.sh`.

#### Leaf-Inventar (12.12.2026, ohne parsebare B3-Datei)

Quelle: [sas-leaf-inventory-20261212.json](examples/sas-leaf-inventory-20261212.json) — Desk-Repack (Session `110642`), AAIdrive-Assets `multimedia/bmw`, `basecore/bmw`.

| Bundle | APP (CN / SPKI-Präfix) | APP_AUTH (CN / SPKI-Präfix) |
| --- | --- | --- |
| Desk `oem_merge_split_get_cert` | `PIA_KML_VOICE_00.00.01` / `c00b5bac4b136d50` | `BMWTouchCommand_Connection_00.00.10` / `3291483fe3170ccf` |
| `sas-app-multimedia-bmw.p7b` | `bmwconnected…bmw_usa_00.00.02` / `93803aafba3e7641` | — |
| `sas-app-basecore-bmw.p7b` | `bmw_one_app___basecore_00.00.14` / `5c65d571caa787d8` | — |

**Befund:** Unterschiede B3 vs. OEM vs. `oem_merge_split_get_cert` betreffen **nicht nur** den APP-Leaf (Containergröße, CMS, Encoding, Ketten/CRLs). Multimedia/basecore APP-SPKI ≠ Desk-APP-Leaf (**Fall C**). APP_AUTH TouchCommand im OEM-Bundle vorhanden; offen bleibt die **gesamte effektive Credential-Konstruktion** und HU-Kontext.

#### Geplante Claim-Einträge (technology-audit)

| ID | Aussage | Voraussetzung |
| --- | --- | --- |
| **C-SAS-006** | Lokale OEM-`signChallenge` verifiziert gegen **TouchCommand_Connection** APP_AUTH + B3-Digest | **ERREICHT** 12.12. `134922` (Desk), `135440` (frische Sim-Challenge) |
| **C-SAS-007** | Kit-APP-Leaf SPKI ≡ B3-APP-Leaf SPKI | Leaf-Inventar nach sauberem B3-P7B |
| **C-SAS-008** | F20 liefert Challenge für bewusst abgestimmtes Merge | **TEIL** — AAIdrive 6774 B Wire **FACT** 14.12. ([A-2026-186](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/f20-sas-wire-dec-2026-idrivelab-gap)); iDriveLab `kit_merge` am F20 **OPEN** (`C-SAS-008-B`) |

#### Ergebnisse 12.12.2026 (Sessions `134922`, `135029`, `135440`)

- **Desk `134922`:** `responseHex` vollständig; `rsa_verify_ok=true` für B3-Challenge gegen APP_AUTH im `oem_merge_split_get_cert`-Bündel (**C-SAS-006**).
- **Sim `135029`:** `btAclUp=false` → `sas_certificate` ohne `_result_sas_certificate` (Hänger wie am F20 „wartet auf Challenge“).
- **Sim `135440`:** `btAclUp=true` → Challenge `8f873bb7…` → Login **accepted**; RSA-Verify **OK** mit `oem_getCertificates` (3252 B).
- Feldbefund ausführlich: [lab-results-20261212-135440.md](../lab-results/lab-results-20261212-135440.md).

#### F20 Feldlauf `20261212-142710` (0.3.27)

- **vehicle-bmw**, ACL ok, Kanal 10: Sweep Probe 1 `oem_merge_split_get_cert` → *invalid or expired*; Probe 2 `oem_getCertificates` → *too many login attempts* (Rate-Limit nach Doppelversuch).
- Offline **EXPIRED** auf TouchCommand-Leaf (2015); Sim akzeptiert `4b6ac182` dasselbe Tag → **Fall A** unverändert.
- Detail: [lab-results-20261212-142710.md](../lab-results/lab-results-20261212-142710.md).

#### F20 Feldlauf `20261212-150536` (0.3.28)

- **vehicle-bmw**, ACL ok, Kanal 10: nach Dedup **`cert_wire_one_shot`** → nur **`oem_getCertificates`** (3252 B, SHA `4b6ac182355c923d`); `cert_validity_warning` (TouchCommand EXPIRED).
- HU: *Certificate is invalid or expired.* — **keine** 16-Byte-Challenge, kein `sas_login`; `cert_wire_exhausted` ohne zweiten Probe (kein Rate-Limit wie bei `142710`).
- **Challenge:** `null` am Wire; Desk/B3-Referenz `0d92ddbdf2dca3b3bdfd1ba935c91af6` nur für offline C-SAS-006, nicht HU-issued.
- Vollständiges Wire-**`certHex`:** [session-20261212-150536-f20-sas-extract.json](examples/session-20261212-150536-f20-sas-extract.json).
- Detail: [lab-results-20261212-150536.md](../lab-results/lab-results-20261212-150536.md).

#### Nächste Operator-Reihenfolge (F20)

**Primär (Dec 2026):** [F20-IDRIVELAB-LOGIN-FIELD-PLAN.md](F20-IDRIVELAB-LOGIN-FIELD-PLAN.md) — **0.3.44+**, smartthings `sas-app.p7b` (APK-Asset oder SFTP), myBMW-Tunnel, **ein** `kit_merge_external_app_p7b` **~6774 B**; Ziel Claim **C-SAS-008-B**.

#### F20 Feldfahrt `2026-12-15`

- **Vormittag (0.3.39–0.3.42):** kein SAS-Wire — FGS, `127.0.0.1` als BT-MAC, fehlende P7B — [lab-results-20261215-f20-idrivelab-039-field.md](../lab-results/lab-results-20261215-f20-idrivelab-039-field.md).
- **AAIdrive** (`aaidrive-lab-20261215-075511`, 07:54:59Z): **6774 B**, Challenge `cf14f02b…`, Login 512 B.
- **iDriveLab 0.3.43** (`session-20261215-075301`): Wire **3244 B** → HU *invalid or expired*; `kitMergeStrategy=false` — [lab-results-20261215-f20-idrivelab-043-cert-reject.md](../lab-results/lab-results-20261215-f20-idrivelab-043-cert-reject.md).
- **Nachmittag iDriveLab 0.3.46** (`session-20261215-134131`, 13:41 UTC): **`kit_merge_external_app_p7b`**, Wire **6774 B** (SHA `b512116d5a65f0fc`), Challenge `10c3a8cd…`, Login **accepted**, Status **AUTHENTICATED** — [lab-results-20261215-f20-idrivelab-046-authenticated.md](../lab-results/lab-results-20261215-f20-idrivelab-046-authenticated.md). AAIdrive-Referenz `aaidrive-lab-20261215-134300` (13:42 UTC).
- **C-SAS-008-B:** **PARTIAL CLOSED** (Challenge + Login iDriveLab **FACT**); OEM-Kontext **`a4a_app_BMWTouchCommand_Connection_00.00.10`**, nicht reiner `lab.idrive.console`-Sweep.

**Operator:** Am Tunnel **Auto-Anmelden** standardmäßig **an** — **kein** zweites **Anmelden** nach **AUTHENTICATED** (HU lehnt Doppel-SAS ab). Ab **0.3.47** blockiert die App erneutes Anmelden im Erfolgszustand.

**Strategie:** Kein OEM-/appName-Sweep zur „Treffer-Jagd“. Nach erfolgreichem Kit-Merge: RHMI/Menü/CDS; optional Golden-Wire-Diskriminator nur bei erneutem **Fall A** mit korrektem 6774-B-Material.

---

## 13. Literatur- und Evidence-Index

| Thema | Wo nachlesen |
| --- | --- |
| RE-Geschichte / Architektur | `bmw-connected-sas-auth-2026-11-06` AUDIT-REPORT §3–8 |
| SecurityAccess / Merge | `idriveconnectkit-securityaccess` SECURITY-PATH.md |
| B3 Crypto Closure | `bmw-sas-auth-field-crypto-2026-11-21` |
| Control Plane CLOSED* | `nbt-evo-bt-control-plane-closure-2026-11-21` |
| Gap → B3 Experimentdesign | `technology-audit/docs/analysis/F20_CONNECTED_GAP_AUDIT_20261120.md` §7 |
| Post-B3 Status | `F20_BT_CONTROL_PLANE_CLOSURE_20261121.md` |
| **Nächste F20-Anmeldung (Operator)** | [F20-IDRIVELAB-LOGIN-FIELD-PLAN.md](F20-IDRIVELAB-LOGIN-FIELD-PLAN.md) |
| iDriveLab Felddaten | `F20-SAS-OBSERVED.md`, Inbox `session-20261211-17*`, Desk `20261212-110642` |
| Dec 2026 F20 SAS + Tunnel + RHMI wire audits | [A-2026-186](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/f20-sas-wire-dec-2026-idrivelab-gap), [A-2026-187](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/mybmw-tunnel-sas-transport-2026-12), [A-2026-188](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/bmw-rhmi-imagedata-wire-2026-12) |
| Desk-SAS Extract (KI) | `docs/examples/session-20261212-110642-desk-sas-extract.json` |
| F20 Wire Extract `150536` | `docs/examples/session-20261212-150536-f20-sas-extract.json` |
| Leaf-Inventar / Offline-Tools | `docs/examples/sas-leaf-inventory-20261212.json`, `scripts/inventory-sas-leaves.py`, `scripts/verify-sas-sign-response.py` |
| iDriveSim Referenz | iDriveSim `F20-SAS-AUTHENTISIERUNG.md` (B3-Spine) |

---

*Dieser Bericht ersetzt keine Roh-Captures; er verknüpft audit-geschlossene Mechanik mit dem messbaren iDriveLab-Stand. Bei Widerspruch zwischen Bericht und neuer Inbox-Session gilt die Session (OBSERVED).*