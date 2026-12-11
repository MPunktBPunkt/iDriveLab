# F20 SAS — Zertifikatsstrategien (0.3.14+)

Ziel am echten F20: **16-Byte-Challenge** nach `sas_certificate` — nicht nur erfolgreiches `getCertificates()` auf dem Telefon.

Referenz-Audits (technology-audit):

- [idriveconnectkit-securityaccess-2026-11-19](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/idriveconnectkit-securityaccess-2026-11-19) — `getAppCertificate` → `fetchBMWCerts` / `loadAppCert` → `CertMangling.mergeBMWCert` → `sas_certificate` → Challenge
- [bmw-sas-auth-field-crypto-2026-11-21](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/bmw-sas-auth-field-crypto-2026-11-21) — F20-Feld: APP_AUTH-Leaf `a4a_app_BMWTouchCommand_Connection_00.00.10`, Challenge/Login verifiziert
- [bmw-connected-sas-auth-2026-11-06](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/bmw-connected-sas-auth-2026-11-06) — Merge APP + APP_AUTH vor Wire

## Ablauf in iDriveLab

| Phase | Schritt | Erfolg |
| --- | --- | --- |
| **A — Zertifikat** | BCL + OPEN 4004, OEM-Kontexte enumerieren, je Strategie `sas_certificate` | HU: `_result_sas_certificate` mit **16 B** Challenge |
| **B — Signatur** | `signChallenge(handle, challenge)` über myBMW SecurityModule | ~512 B Response (nur Metadaten/SHA loggen) |
| **C — Login** | `sas_login(response)` | `_result_sas_login` accepted |
| **D — RHMI** | `rhmi_getCapabilities`, Menü, CDS | erst nach AUTHENTICATED |

Bei `linkProfile=vehicle-bmw` (ohne manuelles `files/secrets/sas-bundle.p7b`) führt **0.3.14** einen **Wire-Sweep** aus: jede lokale Strategie wird nacheinander an die HU gesendet, bis eine Challenge kommt oder die Liste leer ist.

### Lokale Strategien (pro `appName` + Handle)

| `strategyId` | Quelle |
| --- | --- |
| `oem_getCertificates` | `SecurityModule.getCertificates(handle)` |
| `oem_loadAppCert` | `SecurityModule.loadAppCert(handle)` (Kit: `fetchBMWCerts`) |
| `oem_merge_bmw_cert` | `PemCertMerge.mergeBmwCert(getCertificates, loadAppCert)` |
| `oem_merge_bmw_cert_rev` | Merge mit vertauschter Reihenfolge (nur wenn SHA abweicht) |

Merge-Regeln (Port von Kit `CertMangling.mergeBMWCert`):

- App-Seite: Zertifikate ohne CN `a4a_root-ca`
- BMW-Seite: nur CN mit `connection` (APP_AUTH / TouchCommand)

## Session-Log (`SAS_AUTH`)

| `step` | Bedeutung |
| --- | --- |
| `cert_probe` | Lokale Enumeration (SHA, Länge, `strategyId`) |
| `cert_probe_all_same_sha` | Alle Kandidaten gleiche SHA → appName-Sweep ändert Material vermutlich nicht |
| `cert_wire_probe` | Aktuelle Wire-Probe (`wireIndex` / `wireTotal`) |
| `cert_sent` / `hu_certificate_result` | Etch + HU-Antwort |
| `cert_rejected` | Keine Challenge; bei Sweep → nächste Strategie |
| `cert_wire_exhausted` | Alle Strategien abgelehnt |
| `challenge_received` | Durchbruch Phase A (`challengeSha256Prefix`) |
| `signed` / `login_sent` | Phase B/C |

Roh-PKCS#7 und private Schlüssel **nicht** in Logs oder Git.

## Was wir bewusst nicht tun

- `signChallenge` debuggen, solange F20 **keine** Challenge liefert
- Kanal-Wechsel als Erklärung (Transport steht laut Inbox)
- Fake-Challenge / Fake-Login

## Manueller Override

Vertrauenswürdiges PKCS#7 (z. B. nach offizieller Freigabe):

`Android/data/lab.idrive.console/files/secrets/sas-bundle.p7b`

→ kein Wire-Sweep, einzelnes `sas_certificate`.

## Feld-Checkliste

1. App **0.3.14+**, F20 verbinden, **einmal** Anmelden
2. Session senden; in `events.jsonl` nach `challenge_received` oder `cert_wire_exhausted` suchen
3. Wenn `cert_probe_all_same_sha` und `cert_wire_exhausted`: Blocker = HU-Trust / fehlendes Kit-Merge-Material (App-P7B aus Connected-Assets), nicht Transport

Siehe auch [F20-SAS-OBSERVED.md](F20-SAS-OBSERVED.md) und [F20-FIRST-DRIVE.md](F20-FIRST-DRIVE.md).