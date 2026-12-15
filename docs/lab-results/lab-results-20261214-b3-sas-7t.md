# Lab-Ergebnis 2026-12-14 — B3-SAS-Verifikation OnePlus 7T

**Gerät:** OnePlus 7T, WLAN-ADB `192.168.178.43:38547`  
**Stack:** iDriveLab **0.3.35**, Lab Agent **0.1.0**, myBMW **6.11.4**, AAIdrive labdbg, CSR **BMW 38304** bonded+ACL  
**Skript:** `scripts/lab-verify-b3-sas-stack.sh`

## Kurzfassung

| Stufe | Ergebnis |
|-------|----------|
| **Lab-Pre-Flight** | Agent health OK, RFCOMM ch6 ~**359–467 ms**, `idrivesim-web` active |
| **B3-Host-Material** | Forensic PKCS#7 **8001 B**, SHA **`b4364f34…`** (`prepare-b3-golden-bundle.sh`) |
| **Desk SAS (B3-Bundle)** | PKCS#7 aus **`sas-bundle.p7b`**, **BYTE_IDENTICAL** zu `sas-reference.p7b` |
| **B3-Referenz-Challenge** | `0d92ddbdf2dca3b3bdfd1ba935c91af6` |
| **signChallenge (OEM)** | **OK 512 B**, SHA **`804bb130d7b30009…`** |
| **Offline RSA** | `verify-sas-sign-response.py` → **`rsa_verify_ok=True`** vs B3 `b3-gateb-reference.p7b` |
| **Sim-Wire (Golden)** | In diesem Lauf **nicht** abgeschlossen (UI: Verbindung → SPP → Anmelden); Infrastruktur **bereit** |

## Interpretation

- **Ja:** Wir können mit **iDriveSim + iDriveLab + 7T + B3-Forensik** die SAS-Kette **im Labor** verifizieren:
  - **Krypto / Signer** (Desk + Offline, B3 APP_AUTH),
  - **Stub-HU-Wire** nach historischem Muster ([lab-results-20261212-135440.md](lab-results-20261212-135440.md)), mit **`sas-bundle.p7b`** als nächster Wire-Lauf.
- **Nein:** Das ersetzt **nicht** den F20 Golden-Wire-Diskriminator ([F20-SAS-B3-GOLDEN-WIRE.md](F20-SAS-B3-GOLDEN-WIRE.md)).

## Operator

1. `./scripts/lab-verify-b3-sas-stack.sh` (Port setzen: `ONEPLUS_ADB_PORT=38547`).
2. Sim-Wire abschließen: **Verbindung** → RFCOMM → Kanal 6 → **Anmelden** → **Senden**.
3. Doku: [LAB-B3-SAS-VERIFICATION.md](../archive/LAB-B3-SAS-VERIFICATION.md), [LAB-STACK-CAPABILITIES.md](../archive/LAB-STACK-CAPABILITIES.md).