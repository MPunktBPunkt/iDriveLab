# F20 — B3 Golden-Wire Diskriminator (Phase A)

**Zweck:** Einmalig prüfen, ob die HU das **feldbewährte AAIdrive/MyBMW-PKCS#7** (`FIELD_B3_GATEB`) auf dem **gleichen Transport-/Socket-Pfad** akzeptiert — unabhängig von iDriveLab-OEM-`getCertificates` (3252 B, SHA `4b6ac182…`).

**Gate-Einordnung:** Der Blocker liegt in **Phase A** (HU-Akzeptanz des Credentials). Golden-Wire ist der beste nächste **F20**-Messpunkt; weitere OEM-/appName-Sweeps ohne neues Material gelten als **ausgeschlossen** (Negativwissen, vgl. [F20-SAS-TECHNICAL-REPORT.md](F20-SAS-TECHNICAL-REPORT.md) §12).

## Epistemik (Interpretation der Wire-Ergebnisse)

| Ergebnis am Wire | Was daraus folgt — und was nicht |
| --- | --- |
| **Challenge** nach Golden-`sas_certificate` | **Indiz:** Transport, SAS-Wire-Sequenz und HU-Vertrauen für **diesen Credential-Typ an diesem Pfad** reichen für Phase A. Der **Unterschied B3-Golden vs. iDriveLab-OEM-PKCS#7** wird zum **primären** Untersuchungsgegenstand (**effektive PKCS#7-Credential-Konstruktion**: CMS, Ketten, Leaves, Reihenfolge — nicht nur APP-CN). **Nicht bewiesen:** dass `lab.idrive.console` als Paketidentität ohne dieses konkrete Bündel akzeptiert wird. |
| **`invalid or expired`** wie bei `150536` | Golden wird **ebenfalls** abgelehnt → Annahmen über B3-Credential und/oder Feld-Deploy (Byte-Identität, Session) **neu bewerten**; nicht automatisch „nur OEM-Leaf“. |
| **`too many login attempts`** | Messung **ungültig** — kein Credential-Schluss; Cooldown. |
| **Keine Antwort / Hang** | Transport, Session, Cooldown — **nicht** als SAS-Credential-Ergebnis werten. |
| Kein zweiter Wire ohne Cooldown | Rate-Limit wie `142710` vermeiden. |

### HU-Text „invalid or expired“ vs. NotAfter

TouchCommand APP_AUTH hat offline `NotAfter` in der Vergangenheit (2015), während B3 mit demselben APP_AUTH-Leaf **Challenge + Login ACCEPTED** und **18/18 RSA VERIFY** zeigt.

**Saubere Aussage (verbindlich in Docs):**

> Der HU-Fehlertext *invalid or expired* kann den beobachteten Reject **nicht allein** durch den sichtbaren NotAfter-Wert erklären, weil ein Feld-Credential mit demselben APP_AUTH-Leaf erfolgreich verwendet wurde. Die konkrete Validierungsbedingung der HU bleibt unbekannt.

**Nicht behaupten:** „F20 lehnt ab, weil abgelaufen“ **oder** „F20 ignoriert Ablauf.“

Referenz: [b3-gateb-sas-wire-reference.json](../examples/b3-gateb-sas-wire-reference.json), Feldbefund OEM one-shot [lab-results-20261212-150536.md](../lab-results/lab-results-20261212-150536.md).

## Offline **vor** dem F20-Test (Pflicht)

1. **Golden parsebar:** `./scripts/prepare-b3-golden-bundle.sh` (Forensic `SAS_CERTIFICATE.{p7b,der}` bevorzugt).
2. **Leaf-Inventar** nebeneinander (mindestens):

| Kandidat | Typische SHA / Größe |
| --- | --- |
| B3 Golden | `84ed0a04…`, ~6 k PEM |
| OEM `getCertificates` | `4b6ac182…`, 3252 B |
| `oem_merge_split_get_cert` (Desk-Repack) | `0c476613…`, 3244 B |
| `sas-app.p7b` (extern) | dist-Assets |

```bash
cd ~/projects/idrivelab
python3 scripts/inventory-sas-leaves.py \
  ~/idrive-lab/dist/b3-gateb-reference.p7b \
  ~/idrive-lab/dist/sas-app.p7b \
  --json docs/examples/sas-leaf-inventory-golden-prep.json
# OEM-3252 aus Session-Extract oder dist-Kopie, sobald als .p7b vorliegt
```

Vergleichsfokus: **APP / APP_AUTH SPKI SHA-256**, `SAS.CertificateType`, CN, Validity, Issuer/Chain/CRL — plus **Containergröße/CMS** (B3 ≠ OEM ≠ eigenes Repack ist bereits belegt).

3. **Signatur-Korrelation (Desk):** B3-Referenz-Challenge `0d92ddbdf2dca3b3bdfd1ba935c91af6` + `signChallenge` → RSA-Verify gegen APP_AUTH in jedem parsebaren Bündel (`verify-sas-sign-response.py`). OEM-APP_AUTH für C-SAS-006 bereits geschlossen; Golden-P7B nach prepare ergänzen.

## Feld — genau **ein** Golden-Wire

1. App **≥ 0.3.30** (`~/idrive-lab/dist/iDriveLab-debug.apk` / Update holen).
2. **BT:** F20, `linkProfile=vehicle-bmw`, ACL grün, Kanal **6** oder **10** ([F20-FIRST-DRIVE.md](F20-FIRST-DRIVE.md)).
3. **Kein** paralleler OEM-Anmelden-Test am selben Tag.

```bash
./scripts/deploy-sas-bundle.sh ~/idrive-lab/dist/sas-bundle-golden.p7b
```

4. **Einmal** Anmelden (`wire-one-shot.flag`). Inbox hochladen.
5. `events.jsonl`: `challenge_received` vs. `cert_wire_result` / Exception.

**Bei Challenge (optionaler Gate-B2-Snapshot für Golden-Pfad, nicht RHMI-Priorität):**

Golden-P7B SHA → Challenge SHA → `signChallenge` → Signatur SHA → RSA VERIFY → `sas_login` → `_result_sas_login`.

**Nach Test:** `sas-bundle.p7b` entfernen, wenn wieder OEM-Pfad dokumentiert werden soll:

`adb shell run-as lab.idrive.console rm files/secrets/sas-bundle.p7b`

## Nach positivem Golden (Differentialanalyse, nicht Trial-and-Error)

```
        F20 (gleicher Socket/Pfad)
              │
    ┌─────────┴─────────┐
 B3 Golden P7B    iDriveLab OEM / Repack
    Challenge?         Reject
              │
              ▼
   PKCS#7-Differenzanalyse (Leaves, SPKI, CMS, Chain, Reihenfolge)
```

## Was dieser Test nicht leistet

- myBMW-`signChallenge` ohne vorherige HU-Challenge.
- iDriveSim als F20-Beweis.
- Beweis der Freigabe von `lab.idrive.console` ohne das deployte Bündel.