# F20 — B3 Golden-Wire Diskriminator (Phase A)

**Zweck:** Einmalig prüfen, ob die HU das **feldbewährte AAIdrive/MyBMW-PKCS#7** (`FIELD_B3_GATEB`) für `lab.idrive.console` akzeptiert — unabhängig von OEM-`getCertificates` (3252 B, SHA `4b6ac182…`).

**Epistemik:**

| Ergebnis am Wire | Schlussfolgerung (nicht umgekehrt) |
| --- | --- |
| **Challenge** nach Golden-`sas_certificate` | Blocker liegt eher bei **OEM-Bundle/CMS/APP-Leaf**, nicht bei generellem HU-Trust für diese App-Socket. |
| **`invalid or expired`** wie bei `150536` | Allein **TouchCommand NotAfter 2015** ist **kein** ausreichender Erklärungshebel (B3: 18/18 RSA mit demselben Signer trotz Ablauf). Wahrscheinlicher: **Credential-Kontext** (Paket/Leaf-Merge), nicht „Expiry nur“. |
| Kein zweiter Versuch ohne Cooldown | Rate-Limit wie `142710` vermeiden. |

Referenz-Metadaten: [b3-gateb-sas-wire-reference.json](examples/b3-gateb-sas-wire-reference.json). Feldbefund OEM one-shot: [lab-results-20261212-150536.md](lab-results-20261212-150536.md).

## Offline (Research-Host)

```bash
cd ~/projects/idrivelab
chmod +x scripts/prepare-b3-golden-bundle.sh scripts/deploy-sas-bundle.sh
./scripts/prepare-b3-golden-bundle.sh
```

Erzeugt (wenn Evidence oder parsebare Capture vorliegt):

- `~/idrive-lab/dist/b3-gateb-reference.p7b` — Verify / Leaf-Inventar
- `~/idrive-lab/dist/sas-bundle-golden.p7b` — Deploy-Ziel

**Evidence fehlt auf dem Host:** `FIELD_B3_GATEB_20261121T112446Z/forensic/SAS_CERTIFICATE.{p7b,der}` nach  
`~/projects/bt-analyzer/docs/evidence/…/forensic/` spiegeln (siehe technology-audit `bmw-sas-auth-field-crypto-2026-11-21`).

Optional Offline-Verify (nach Desk-Lauf mit `responseHex`):

```bash
python3 scripts/inventory-sas-leaves.py --p7b ~/idrive-lab/dist/b3-gateb-reference.p7b
python3 scripts/verify-sas-sign-response.py \
  --challenge 0d92ddbdf2dca3b3bdfd1ba935c91af6 \
  --signature sig.hex \
  --p7b ~/idrive-lab/dist/b3-gateb-reference.p7b
```

Vergleich nur Referenz (ohne Wire): `DEST=reference ./scripts/deploy-sas-bundle.sh ~/idrive-lab/dist/b3-gateb-reference.p7b`

## Feld (Operator)

1. App **≥ 0.3.29** auf dem Lab-Telefon (Dist-Button / `~/idrive-lab/dist/iDriveLab-debug.apk`).
2. **BT:** F20 gekoppelt, **Kanal 6** (BCL) oder **10** (direkt RFCOMM) wie in [F20-FIRST-DRIVE.md](F20-FIRST-DRIVE.md); `linkProfile=vehicle-bmw`, ACL grün.
3. Golden deployen (überschreibt OEM-Sweep — `sas-bundle.p7b`):

```bash
./scripts/deploy-sas-bundle.sh ~/idrive-lab/dist/sas-bundle-golden.p7b
```

4. **Einmal** Anmelden ( `wire-one-shot.flag` wird gesetzt). Session-Inbox hochladen.
5. In `events.jsonl` suchen: `challenge_received` **oder** `cert_wire_result` / HU-Exception.
6. **Cooldown** (HU-Rate-Limit); Golden-Test nicht hintereinander mit OEM-Tests.

**Nach dem Test:** `sas-bundle.p7b` auf dem Gerät entfernen, wenn wieder OEM-`oem_getCertificates` getestet werden soll (`adb shell run-as lab.idrive.console rm files/secrets/sas-bundle.p7b`).

## Was nicht getestet wird

- myBMW-`signChallenge` für eine **neue** HU-Challenge (kommt erst nach PKCS#7-Akzeptanz).
- iDriveSim-Grün als Maßstab — nur **F20 OBSERVED** zählt.