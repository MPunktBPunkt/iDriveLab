# SAS-Authentifizierung mit myBMW — Entwicklerleitfaden (eigenständige App)

Stand: **15. Dezember 2026**. Ziel: den **Security Access Service (SAS)** so beschreiben, dass eine **eigene Android-App** (ohne AAIdrive/iDriveLab-Quellcode) den gleichen Ablauf wie Connected/myBMW/AAIdrive am **F20** nachbauen kann: **PKCS#7 an die HU**, **16-Byte-Challenge**, **Signatur über myBMW**, **`sas_login` → AUTHENTICATED**.

**iDriveLab-Feldnachweis:** [lab-results/lab-results-20261215-f20-idrivelab-046-authenticated.md](lab-results/lab-results-20261215-f20-idrivelab-046-authenticated.md) (`session-20261215-134131`, Kit-Merge **6774 B**). Fortschreibung: [lab-results/lab-results-20261215-f20-authenticated-audit.md](lab-results/lab-results-20261215-f20-authenticated-audit.md), technology-audit **A-2026-186**.

**Epistemik:** Ablauf und APIs aus **IDriveConnectKit**, **AAIdrive `CarProber`**, **iDriveLab-Feldsessions** und **technology-audit**. Die HU akzeptiert nur bestimmte **Wire-Bündel** — falsches PKCS#7 wird mit Text/Exception beantwortet, **ohne** Challenge.

**Siehe auch:** [archive/F20-IDRIVELAB-LOGIN-FIELD-PLAN.md](archive/F20-IDRIVELAB-LOGIN-FIELD-PLAN.md), [archive/F20-SAS-CERT-STRATEGY.md](archive/F20-SAS-CERT-STRATEGY.md), [archive/F20-SAS-AAIDRIVE-WIRE-PLAN.md](archive/F20-SAS-AAIDRIVE-WIRE-PLAN.md), [archive/F20-SAS-APP-P7B.md](archive/F20-SAS-APP-P7B.md), [LAB-TRANSPORT-TUNNEL.md](LAB-TRANSPORT-TUNNEL.md), [archive/AAIDRIVE-DEEP-ANALYSIS.md](archive/AAIDRIVE-DEEP-ANALYSIS.md).

---

## 1. Was SAS leistet

| Schritt | Wer | Was |
| --- | --- | --- |
| **Identität** | Drittapp | Sendet **öffentliches** PKCS#7 (APP + BMW-Connection-Zertifikate) an die HU. |
| **Challenge** | Head Unit | Prüft Kette/Policy; bei Erfolg **16 zufällige Bytes**. |
| **Signatur** | **myBMW** (Security Module) | Signiert Challenge mit **privatem Schlüssel**, der zur **APP_AUTH**-Identität in Connected gehört — Schlüssel **verlässt myBMW nicht**. |
| **Login** | Drittapp → HU | Sendet Signatur (~512 B RSA) via `sas_login`; HU setzt Remoting-Session auf **authentifiziert**. |

Erst danach sind **`rhmi_*`**, **`cds_*`**, **`am_*`** auf diesem Etch-Kanal zuverlässig (ohne „param handle is invalid“).

---

## 2. Rollenmodell (Android)

```mermaid
sequenceDiagram
  participant App as Eigene App
  participant OEM as myBMW SecurityModule
  participant TCP as 127.0.0.1:400x
  participant HU as Head Unit

  App->>App: PKCS#7 bauen (APP + connection)
  App->>TCP: sas_certificate(pkcs7)
  TCP->>HU: Etch RPC
  HU-->>App: 16-Byte-Challenge
  App->>OEM: signChallenge(challenge)
  Note over OEM: createSecurityContext(packageName, appName)
  OEM-->>App: ~512 B Signatur
  App->>TCP: sas_login(signature)
  HU-->>App: OK / SecurityException
```

| Komponente | Typische Pakete / Klassen |
| --- | --- |
| **myBMW / Connected** | `de.bmw.connected.mobile20.row` (ROW), `.eu`, … — [Liste in `OemSecurityBridge.kt`](../app/src/main/kotlin/lab/idrive/console/security/OemSecurityBridge.kt) `OEM_PACKAGES` |
| **Security Service** | Bound Service (`com.bmwgroup.connected.bmw.SECURITY_SERVICE`) — Kit `SecurityServiceManager` |
| **Security Module** | JNI/reflection: `createSecurityContext`, `getCertificates`, `loadAppCert`, `signChallenge`, `releaseSecurityContext` — Kit `SecurityModuleManager` |
| **Drittapp** | Eigene `applicationId`; für Signing muss **`createSecurityContext( yourPackage, appName )`** erfolgreich sein |

**Wichtig:** Die Drittapp speichert **keinen** privaten SAS-Schlüssel. Sie hält nur **öffentliche** `.p7b`-Bytes und ruft **myBMW** zum Signieren auf.

---

## 3. Etch-API (BMWRemoting)

Quelle: `IDriveConnectKit/idriveconnectkit-etch/BMWRemoting.etch`

```text
byte[] sas_certificate (byte[] data);   // PKCS#7 PEM/DER an HU
void   sas_login     (byte[] data);     // Signatur-Response
void   sas_logout    (byte[] data);     // Session beenden (optional)
```

Nach erfolgreichem Login typischerweise:

```text
Map rhmi_getCapabilities (string component, int handle);
```

**Transport:** Am Fahrzeug fast immer **TCP** `127.0.0.1:4004–4008` (myBMW-Proxy). Etch läuft **innerhalb** des Proxys; myBMW hält weiterhin **Bluetooth/BCL** zur HU.

---

## 4. PKCS#7-Wire-Bündel (was die HU sehen will)

### 4.1 Inhalt (logisch)

| Leaf-Typ | CN-Muster (vereinfacht) | Rolle |
| --- | --- | --- |
| **APP** | `a4a_app_*` (z. B. smartthings, multimedia, bmwconnected) | Identität der Car-App / Drittprodukt |
| **APP_AUTH / Connection** | enthält **`connection`** (z. B. `BMWTouchCommand_Connection`) | BMW-seitiges Touch-Command-Zertifikat |
| **CA** | `a4a_android-ca`, ggf. `a4a_root-ca` | Kette (root wird beim Merge oft gefiltert) |

F20-Feld (AAIdrive erfolgreich, Dez 2026): merged Wire **~6774 B** — APP aus **`smartthings.p7b` (6177 B)** + Connection aus OEM + `a4a_android-ca` (CarProber-Log `bundle-mergedWire_bmw.p7b`).

F20-Feld (iDriveLab fehlgeschlagen): rohes **`getCertificates()`** ~3252 B, APP-Typ **PIA_KML_VOICE** — **keine** 16-Byte-Challenge in den dokumentierten Sessions.

### 4.2 Kit-Merge (Pflichtlogik)

`CertMangling.mergeBMWCert(appP7b, bmwP7b)` ([IDriveConnectKitAndroid](https://github.com/BimmerGestalt/IDriveConnectKitAndroid)):

1. **APP-Seite:** alle Zertifikate **ohne** CN `a4a_root-ca`.
2. **BMW-Seite:** nur Zertifikate, deren CN **`connection`** enthält (APP_AUTH).
3. **CMS:** `CMSSignedData.replaceCertificatesAndCRLs` auf Basis des APP-PKCS#7 (nicht nur PEM-Zeilen konkatenieren).

**APP-Quelle** für eigene Apps (F20-Lab-Default):

```bash
./scripts/prepare-sas-app-smartthings.sh   # → sas-app-smartthings.p7b
./scripts/deploy-sas-app-p7b.sh              # → files/secrets/sas-app.p7b auf Telefon
```

**BMW-Seite** zur Laufzeit:

- `SecurityAccess.fetchBMWCerts(brandHint = "bmw"|"mini")` → `loadAppCert` im Security-Kontext (Kit), **oder**
- Connection-Leaf aus `getCertificates(handle)` extrahieren und mit externer APP-Datei mergen (iDriveLab `kit_merge_external_app_p7b`).

AAIdrive `CarProber` (Referenz — **genau dieser Pfad** bei „verbunden“-Status):

```kotlin
val appRaw = bmwCert  // aus Assets (z. B. smartthings/multimedia)
val bmwSide = securityAccess.fetchBMWCerts(brandHint = brand)
val signedCert = CertMangling.mergeBMWCert(appRaw, bmwSide)
val challenge = conn.sas_certificate(signedCert)
val login = securityAccess.signChallenge(challenge = challenge)
conn.sas_login(login)
```

`CarAppAssetResources.getAppCertificate(brand)` macht Merge **automatisch** vor jedem SAS-Versuch in Car-Apps (Maps, Musik, …).

---

## 5. Phase A — `sas_certificate`

### 5.1 Aufruf

- **Eingabe:** ein Byte-Array, PKCS#7 (**PEM** mit `BEGIN PKCS7` / eingebettete `CERTIFICATE`-Blöcke).
- **Ausgabe (Erfolg):** **exakt 16 Byte** Challenge (Etch `TC_BYTES` im `result`-Feld).

iDriveLab-Decoder (`SasCertificateResult.kt`): Nur `challenge.size == 16` **und** kein Exception-String → `authOutcome=challenge`.

### 5.2 Ablehnung (kein Erfolg)

HU antwortet häufig mit:

- Lesbarem Text (`Certificate expired`, `invalid`, …), oder
- `ServiceException` / `SecurityException` in Etch.

**Kein** gültiger Feld-Erfolg ohne **16-Byte-Challenge**. Längen ≠ 16 oder Exception-Text = weiter Phase-A-tunen (Material, nicht `signChallenge` debuggen).

### 5.3 F20-App-Regeln (iDriveLab 0.3.35+)

| Bedingung | Verhalten |
| --- | --- |
| `linkProfile = vehicle-bmw` | **`sas-app.p7b` Pflicht**; Strategie **`kit_merge_external_app_p7b`** |
| Transport | **myBMW-Tunnel** (`TCP_ETCH`); RFCOMM-Feld-SAS **gesperrt** |
| Wire-Versuche | **Ein** Credential pro Anmelden (`wire-one-shot.flag` / `sas-app.p7b`) |
| Override | Fertiges `sas-bundle.p7b` → kein Merge, direkt wire |

Referenz-Feldfehler: [lab-results/lab-results-20261214-f20-vehicle-aaidrive-idrivelab.md](lab-results/lab-results-20261214-f20-vehicle-aaidrive-idrivelab.md) (`missing_sas_app_p7b`, Tunnel-Ping ohne SAS). Erfolg: [lab-results/lab-results-20261215-f20-idrivelab-046-authenticated.md](lab-results/lab-results-20261215-f20-idrivelab-046-authenticated.md).

---

## 6. Phase B — `signChallenge` über myBMW

### 6.1 Kit-API (empfohlen)

```kotlin
SecurityAccess.getInstance(context).connect()
val signature = SecurityAccess.getInstance(context).signChallenge(
    appName = "",  // Kit: „doesn't really matter“ für Classic-Pfad
    challenge = challenge16,
)
```

Intern (`SecurityAccess.signChallenge`):

1. Verbunden mit **SecurityService** oder **SecurityModule**.
2. `handle = connection.createSecurityContext(
       customPackageName ?: context.packageName,
       appName,
   )`
3. `response = connection.signChallenge(handle, challenge)`
4. `releaseSecurityContext(handle)`
5. Leere Response → `IllegalArgumentException("Invalid challenge")` — Challenge war für dieses Credential **ungültig** (HU hätte eigentlich nicht challengen sollen, oder falscher Kontext).

**`customPackageName`:** Optional Setter auf `SecurityAccess` — wenn gesetzt, signiert myBMW **als** diese Paket-ID (selten; Standard = eigene App).

### 6.2 Kryptographie (was myBMW intern tut)

`PrivateKeyHandling.signChallenge` (Kit, Referenzimplementierung für Tests):

| Zertifikat-Typ | `applyXor` | Nachricht vor Signatur |
| --- | --- | --- |
| Legacy APP | `false` | Challenge roh (16 B) |
| **APP_AUTH** (Connection) | `true` | Byte-für-Byte **XOR** Challenge mit MD5-Präfix `(0x02,0,0,0)` |

Signatur: **`MD5withRSA`**, Ergebnis typisch **~512 Byte**.

Die **Drittapp** ruft nur OEM-JNI auf; XOR-Logik liegt in myBMW. Falsches Wire-Bündel → HU gibt ggf. trotzdem Challenge, Signatur/Login schlägt fehl — deshalb Wire **vor** Signatur-Tuning validieren.

### 6.3 iDriveLab (Reflection-Pfad)

`OemSecurityBridge.signChallenge(challenge)`:

- Erfordert `challenge.size == 16`.
- Lädt fremdes **`ClassLoader`** der myBMW-APK, `createSecurityContext` + `signChallenge` per Reflection (gleiche Semantik wie Kit).
- OEM muss in **`installedOemPackages()`** sichtbar sein (Android 11+ Paket-Sichtbarkeit: ggf. `queries` in Manifest).

---

## 7. Phase C — `sas_login`

- **Eingabe:** Byte-Array der Signatur (nicht die Challenge nochmal senden).
- **Erfolg:** Etch `_result_sas_login` ohne Exception; App-Status **AUTHENTICATED**.
- **Fehler:** `SecurityException`, Rate-Limit-Texte (`Too many login attempts`), abgelaufene Session.

Danach: `rhmi_getCapabilities`, `rhmi_create`, … — siehe [DEVELOPER-RHMI-GRAPHICS.md](DEVELOPER-RHMI-GRAPHICS.md).

**Logout:** `sas_logout` bei Trennung (AAIdrive/iDriveLab bei Link-Ende).

---

## 8. OEM-Kontexte: `appName` und `getCertificates`

myBMW exponiert pro **`createSecurityContext(clientPackage, appName)`** unterschiedliche Bündel:

| Methode | Liefert typisch |
| --- | --- |
| `getCertificates(handle)` | PKCS#7 für **clientPackage** (oft PIA/Voice-APP am F20) |
| `loadAppCert(handle)` | BMW-/Connection-Material (Kandidat für Merge) |

iDriveLab-Strategien (`F20-SAS-CERT-STRATEGY.md`):

| `strategyId` | Bedeutung |
| --- | --- |
| `kit_merge_external_app_p7b` | `merge(sas-app.p7b, OEM connection)` — **F20-Zielpfad** |
| `oem_merge_bmw_cert` | `merge(getCertificates, loadAppCert)` |
| `oem_getCertificates` | Roh-OEM — Sim ok, F20 meist **abgelehnt** |

**F20-Discovery (2026):** `appName`-Sweeps ändern oft **nichts**, wenn alle Kontexte dieselbe `getCertificates`-SHA liefern — dann zählt nur **externes APP-P7B + Merge**.

AAIdrive nutzt für Signing **`signChallenge` ohne appName-Sweep**; Car-Apps nutzen feste **Asset-APP** + `fetchBMWCerts(brand)`.

---

## 9. Transport & myBMW-Laufzeit

### 9.1 Voraussetzungen

1. **myBMW installiert**, Fahrzeugprofil, **eingeloggt**.
2. **BT zum Fahrzeug** aktiv (Connected hält Link); System-Bluetooth zeigt „verbunden“, nicht nur „gekoppelt“.
3. **TCP-Port** offen: Scan `127.0.0.1` **4004–4008** (150–250 ms Timeout reicht für Probe).
4. **Kein SPP-Konflikt:** Zweite App (AAIdrive) soll nicht parallel RFCOMM Kanal 6 blockieren, wenn myBMW proxyt.

### 9.2 Warum Tunnel, nicht RFCOMM (F20)

myBMW terminiert Etch auf **localhost**. Eine Drittapp, die **direkt** RFCOMM zur HU öffnet, umgeht den Proxy:

- BCL/Etch kann **`OPEN 4004`** zeigen, aber **SAS-Material/Session** ist nicht derselbe Pfad wie AAIdrive.
- iDriveLab **vehicle-bmw** verweigert SAS auf reinem RFCOMM absichtlich.

**iDriveSim / Desk:** RFCOMM + `oem_getCertificates` weiter gültig (Sim akzeptiert 3252 B).

### 9.3 Parallele Apps

- **AAIdrive „grün“** heißt: CarProber hat SAS + Capabilities über **denselben** Tunnel geschafft — **nicht**, dass iDriveLab dieselbe PKCS#7-Identität erbt.
- Jede App braucht **eigenes** akzeptiertes Wire (oder shared APP-P7B + **eigenes** `clientPackage` in `createSecurityContext`, sofern myBMW das für eure Paket-ID freigibt — am F20 oft **nur** freigegebene Connected-Apps).

---

## 10. Referenzsequenz für eine Mindest-App

### Variante A — IDriveConnectKit (produktionsnah)

1. Gradle: `IDriveConnectKitAndroid` + Etch-Bindings.
2. `SecurityAccess.getInstance(context).connect()` beim Start (oder vor Fahrt).
3. Tunnel: Host/Port aus Car-Accessory-Intent oder Port-Scan.
4. `BMWRemotingServer` / Etch-Client verbinden.
5. `val p7b = CarAppAssetResources(ctx, "smartthings").getAppCertificate("bmw").readBytes()`  
   — oder manuell `mergeBMWCert(appAssets, fetchBMWCerts("bmw"))`.
6. `challenge = server.sas_certificate(p7b)` — prüfen `challenge.size == 16`.
7. `sig = securityAccess.signChallenge(challenge = challenge)`.
8. `server.sas_login(sig)`.
9. RHMI/CDS/AM nach Bedarf.

### Variante B — Roh-Etch + manuelles PKCS#7 (Forschung)

Wie iDriveLab: Framing in `protocol`/`capture`, OEM-Bridge für Signatur, `files/secrets/sas-app.p7b` deployen.

### Variante C — Fertiges Golden-Wire (Diskriminator)

Ein komplettes Bündel ohne Merge:

```bash
./scripts/deploy-sas-bundle.sh ~/idrive-lab/dist/sas-bundle-golden.p7b
```

Nur für **kontrollierte** HU-Versuche (Cooldown, one-shot) — [F20-SAS-B3-GOLDEN-WIRE.md](F20-SAS-B3-GOLDEN-WIRE.md).

---

## 11. Erfolgskriterien & Telemetrie

| Metrik | Erfolg |
| --- | --- |
| `_result_sas_certificate` | `challengeLength=16`, `challengeHex` 32 Hex-Zeichen |
| Signatur-Länge | ~512 B (loggen nur SHA/Length, nicht Rohbytes in öffentliche Logs) |
| `_result_sas_login` | accepted |
| Folge-RPC | `rhmi_getCapabilities` liefert Map (nicht nur „param handle invalid“) |

iDriveLab Session: `SAS_AUTH` in `events.jsonl` — Steps `cert_wire_probe`, `challenge_received`, `signed`, `login_sent` ([F20-SAS-CERT-STRATEGY.md](F20-SAS-CERT-STRATEGY.md)).

AAIdrive labdbg: `sas-wire/` + `remoting-journal.jsonl` nach SFTP ([F20-Feldbericht](lab-results/lab-results-20261214-f20-vehicle-aaidrive-idrivelab.md)).

---

## 12. Fehlerkatalog

| Symptom | Wahrscheinliche Ursache | Maßnahme |
| --- | --- | --- |
| Kein TCP-Port 4004–4008 | myBMW nicht am Fahrzeug / nicht eingeloggt | Connected starten, BT „verbunden“ |
| `missing_sas_app_p7b` | Kein APP-Material auf Gerät | `deploy-sas-app-p7b.sh` |
| BCL ohne `sas_certificate` | F20 + RFCOMM ohne Tunnel-SAS | Transport **Tunnel** wählen |
| `param handle invalid` auf `rhmi_getCapabilities` | RPC **vor** SAS-Login | Erst Anmelden |
| Zertifikat-Exception, keine 16 B | Falsches PKCS#7 (APP-Typ, fehlende Connection, abgelaufen) | Merge + SPKI-Matrix, neues APP-P7B |
| `Invalid challenge` bei Signatur | Challenge passt nicht zum signierenden Key / leerer OEM-Response | Wire prüfen; `createSecurityContext` |
| `Too many login attempts` | Mehrfach-Sweep / Rate-Limit | Cooldown, **one-shot**, keine SHA-Duplikate |
| Signatur ok, Login fail | Session/Timing/anderer Kanal | Disconnect, einen Transport |

---

## 13. Checkliste: eigenständige SAS-fähige App

**Manifest / Betrieb**

- [ ] `queries` für myBMW-Paket(e) (Android 11+).
- [ ] myBMW installiert; Nutzer eingeloggt.
- [ ] Kein Debug-Log von PKCS#7/Signatur-Rohbytes in Produktion.

**Material**

- [ ] APP-P7B-Quelle definiert (z. B. smartthings aus AAIdrive-Assets).
- [ ] Merge mit `fetchBMWCerts` / Connection-Leaf verstanden und implementiert.
- [ ] Optional: Golden- oder Golden-ähnliches Bündel für A/B.

**Verbindung**

- [ ] Port-Scan oder Car-Accessory-Port.
- [ ] Etch-Client (Kit oder generiert).
- [ ] Ein Transport (F20: **nur** Tunnel).

**SAS-State-Machine**

- [ ] `sas_certificate` → parse 16 B.
- [ ] `signChallenge` nur bei 16 B.
- [ ] `sas_login` → Fehlerbehandlung.
- [ ] Erst dann RHMI.

**Recht / Compliance**

- [ ] Connected-Assets und Zertifikate **lizenz- und vertragskonform** nutzen; kein Commit von `.p7b` ins eigene öffentliche Repo.

---

## 14. Was bewusst nicht funktioniert (Anti-Patterns)

- Privaten Schlüssel aus myBMW extrahieren oder lokal nachbauen ohne OEM.
- `signChallenge` optimieren, solange die HU **keine** 16-Byte-Challenge liefert.
- Am F20 **`getCertificates()` allein** an die HU (ohne Kit-APP-Merge) als Hauptstrategie.
- Mehrere PKCS#7-SHAs pro Anmelden (Rate-Limit).
- Annehmen, AAIdrive-SAS gilt automatisch für **`lab.idrive.console`** oder eine neue `applicationId`.

---

## 15. Repo- & Audit-Index

| Thema | Ort |
| --- | --- |
| Etch SAS-Methoden | `IDriveConnectKit/idriveconnectkit-etch/BMWRemoting.etch` |
| Merge | `IDriveConnectKitAndroid/.../CertMangling.kt` |
| Sign API | `IDriveConnectKitAndroid/.../SecurityAccess.kt` |
| XOR/MD5-RSA (Spec) | `IDriveConnectKitAndroid/.../PrivateKeyHandling.kt` |
| Auto-Merge Assets | `IDriveConnectKitAndroid/.../CarAppAssetResources.kt` |
| F20-Probe | `AAIdrive/.../CarProber.kt` |
| Challenge-Decode | `iDriveLab/protocol/.../SasCertificateResult.kt` |
| OEM-Bridge | `iDriveLab/app/.../OemSecurityBridge.kt` |
| Deploy APP-P7B | `scripts/deploy-sas-app-p7b.sh`, `prepare-sas-app-smartthings.sh` |
| Audits | [idriveconnectkit-securityaccess-2026-11-19](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/idriveconnectkit-securityaccess-2026-11-19), [bmw-sas-auth-field-crypto-2026-11-21](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/bmw-sas-auth-field-crypto-2026-11-21), **Dec 2026:** [A-2026-186](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/f20-sas-wire-dec-2026-idrivelab-gap), [A-2026-187](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/mybmw-tunnel-sas-transport-2026-12) |

---

## 16. Zusammenfassung

**Ja — der Ablauf ist verstanden:** Die HU erwartet ein **Kit-äquivalentes PKCS#7** (`mergeBMWCert`: Connected-**APP** + BMW-**connection**-Leaf), antwortet mit **16 Byte Challenge**, und die **Signatur muss über myBMWs SecurityModule** laufen (`createSecurityContext` + `signChallenge`). Am F20 kommt das PKCS#7 über den **myBMW-Tunnel**; die APP-Seite liefert das Lab standardmäßig als **`sas-app.p7b` (smartthings)**. Eine eigenständige App implementiert dieselbe **Drei-Phasen-State-Machine** wie `CarProber` — Unterschiede liegen in **applicationId**, **RHMI-DESCRIPTION** und BMW-Freigabe, nicht im Grundprotokoll.