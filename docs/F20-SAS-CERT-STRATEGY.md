# F20 SAS — Zertifikatsstrategien (0.3.17+)

**Vollständiger Entwicklerleitfaden (eigenständige App):** [SAS-MYBMW-AUTHENTICATION-DEVELOPER-GUIDE.md](SAS-MYBMW-AUTHENTICATION-DEVELOPER-GUIDE.md).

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

| `strategyId` | Quelle | `strategyRole` (Log) |
| --- | --- | --- |
| `oem_getCertificates` | `SecurityModule.getCertificates(handle)` | `oem_getCertificates_output` |
| `oem_loadAppCert` | `SecurityModule.loadAppCert(handle)` | **`loadAppCert_output_oem_candidate_not_kit_fetchBMWCerts`** — Kit-`fetchBMWCerts()` ist gleichwertig *nicht* automatisch bewiesen; Zuordnung erst über CN/Extensions/SHA-Inventar |
| `oem_merge_split_get_cert` | `PemCertMerge.splitKitMergeFromGet(getCertificates)` wenn SHA ≠ Roh-`getCertificates` | Repack APP+connection ohne `loadAppCert` |
| `oem_merge_bmw_cert` | `PemCertMerge.mergeBmwCert(getCertificates, loadAppCert)` | `kit_style_merge_getCertificates_plus_loadAppCert` |
| `oem_merge_bmw_cert_rev` | Reverse-Merge | `control_merge_…` **nur** wenn SHA vom Kit-Merge abweicht (Kontrollstrategie) |
| `kit_merge_external_app_p7b` | `mergeBmwCert(sas-app.p7b, OEM connection)` | APP aus AAIdrive/Connected-Assets, Connection von OEM |

**Wire-Reihenfolge** (nach SHA-Dedup, Kit zuerst):  
`kit_merge_external_app_p7b` → OEM-Merges → `loadAppCert` → **`oem_getCertificates` zuletzt**.

Bei **`sas-app.p7b`** oder **`wire-one-shot.flag`** nur **ein** HU-`sas_certificate` pro Anmelden.

Merge-Regeln (Port von Kit `CertMangling.mergeBMWCert`):

- App-Seite: Zertifikate ohne CN `a4a_root-ca`
- BMW-Seite: nur CN mit `connection` (APP_AUTH / TouchCommand)

## Session-Log (`SAS_AUTH`)

| `step` | Bedeutung |
| --- | --- |
| `cert_probe` | Lokale Enumeration: SHA, Länge, `strategyId`, `strategyRole`, `certificateCount`, `commonNames`, `subjectDns`/`issuerDns`, `sasCertificateTypes` (kein Roh-P7B) |
| `cert_probe_all_same_sha` | Alle Strategien gleiche SHA → appName-Sweep ändert Material vermutlich nicht |
| `cert_probe_uniform_getCertificates_sha` | Jedes `appName` → gleiche `getCertificates`-SHA |
| `cert_probe_uniform_loadAppCert_sha` | Jedes `appName` → gleiche `loadAppCert`-SHA (OEM-Kandidat, nicht automatisch APP_AUTH) |
| `cert_wire_probe` | Aktuelle Wire-Probe (`wireIndex` / `wireTotal`) |
| `cert_sent` / `hu_certificate_result` | Etch + HU-Antwort |
| `cert_rejected` | Keine Challenge; bei Sweep → nächste Strategie |
| `cert_wire_deduped` | Gleiche SHA nur einmal an HU (vermeidet Rate-Limit) |
| `cert_probe_loadAppCert_missing` | OEM lieferte kein `loadAppCert`-Material (Reflection-Probe) |
| `cert_probe_validity` | NotBefore/NotAfter pro Leaf (`anyLeafExpired`) |
| `cert_material_compare` | `getCertificates` vs `loadAppCert` (Outcome + `materialRelationship`) |
| `cert_probe_external_app` | `sas-app.p7b` vorhanden, ob Kit-Strategie gebaut wurde |
| `cert_wire_one_shot` | Nur ein Credential an die HU (Flag oder `sas-app.p7b`) |
| `cert_wire_exhausted` | Alle Strategien abgelehnt (oder HU Rate-Limit) |
| `challenge_received` | Durchbruch Phase A (`challengeSha256Prefix`) |
| `signed` / `login_sent` | Phase B/C |

Roh-PKCS#7 und private Schlüssel **nicht** in Logs oder Git.

## Was wir bewusst nicht tun

- `signChallenge` debuggen, solange F20 **keine** Challenge liefert
- Kanal-Wechsel als Erklärung (Transport steht laut Inbox)
- Fake-Challenge / Fake-Login

## Manueller Override

| Datei | Zweck |
| --- | --- |
| `files/secrets/sas-bundle.p7b` | Fertiges PKCS#7 → kein Sweep, ein `sas_certificate` |
| `files/secrets/sas-app.p7b` | APP-P7B (z. B. aus AAIdrive/Connected) → Kit-Merge mit OEM-Connection |
| `files/secrets/wire-one-shot.flag` | Leere Flag-Datei → nur **eine** Wire-Strategie pro Anmelden |
| *(ab 0.3.35)* `vehicle-bmw` Feld | **Tunnel** + `sas-app.p7b` → nur `kit_merge_external_app_p7b`; kein rohes `getCertificates` |
| *(Sim)* `idrivesim` | Weiter `oem_getCertificates` (3252 B) — Sim-Parität |
| `files/secrets/wire-multi-sweep.flag` | Explizit mehrere SHA-Probes am F20 (Rate-Limit-Risiko, vgl. `142710`; default one-shot bestätigt in `150536`) |

## Feld-Checkliste

**F20-Discovery (Dez. 2026):** appName-Sweep und wiederholtes OEM-Wire ohne neues Material → **kein** weiterer Standardpfad. Nächster F20-Messpunkt: **Golden-Wire** ([F20-SAS-B3-GOLDEN-WIRE.md](F20-SAS-B3-GOLDEN-WIRE.md)) nach Offline-Inventar.

1. App **0.3.30+**, F20, **ein** bewusst gewähltes Credential (Golden **oder** ein neues Merge mit neuer SHA).
2. In `events.jsonl`: `challenge_received` oder saubere HU-Ablehnung / Rate-Limit dokumentieren.
3. Cooldown nach Reject; kein „zum Testen“-Mehrfach-Login.

**Golden B3-Wire (Diskriminator):** [F20-SAS-B3-GOLDEN-WIRE.md](F20-SAS-B3-GOLDEN-WIRE.md) — `prepare-b3-golden-bundle.sh`, `deploy-sas-bundle.sh` → `files/secrets/sas-bundle.p7b`.

Siehe auch [F20-SAS-APP-P7B.md](F20-SAS-APP-P7B.md) (Extraktion & `adb`), [F20-SAS-OBSERVED.md](F20-SAS-OBSERVED.md) und [F20-FIRST-DRIVE.md](F20-FIRST-DRIVE.md).