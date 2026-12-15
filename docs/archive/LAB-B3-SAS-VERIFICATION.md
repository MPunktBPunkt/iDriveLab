# B3-SAS-Kette im Lab verifizieren

Stand **2026-12-14**. Ziel: mit **DebianCursor**, **iDriveSim** (CSR **BMW 38304**), **iDriveLab** auf dem **OnePlus 7T**, **myBMW** und **B3-Forensik** (`FIELD_B3_GATEB`) die SAS-Mechanik **im Labor** nachstellen und von der **Feldmessung B3** her ableiten — **ohne** zu behaupten, dass damit **F20 Gate B2** für `lab.idrive.console` geschlossen ist.

---

## Epistemik — was „verifizieren“ hier bedeutet

| Ebene | Frage | Lab mit 7T + Sim? |
|-------|--------|-------------------|
| **A — B3-Aufnahme (Hist.)** | War der Feldpfad AAIdrive/MyBMW kryptografisch korrekt? | **Referenz** in `bt-analyzer` … `SAS_CRYPTO_VERIFY.json` (**18/18** `rsa_verify_ok`) |
| **B — Desk (ohne HU)** | Liefert myBMW auf **diesem** Handy gültige PKCS#7 + `signChallenge` für die **B3-Referenz-Challenge**? | **Ja** — Kontext → **SAS testen (lokal)** |
| **C — Sim-Wire** | Akzeptiert der **Stub-HU** PKCS#7, gibt **16-Byte-Challenge**, `sas_login` OK? | **Ja** (historisch mit OEM-3252 B; mit **Golden** `sas-bundle.p7b` nach gleichem Ablauf) |
| **D — F20** | Akzeptiert die **echte HU** dasselbe Bündel? | **Nein** im Lab — nur im Auto |

**B3-Mitschnitt** = Forensic `SAS_CERTIFICATE.p7b` aus `FIELD_B3_GATEB_20261121T112446Z` (parsebar **8001 B**, SHA **`b4364f34…`**, APP Spotify + APP_AUTH TouchCommand). Nicht verwechseln mit der fehlerhaften Raw-Bin-PEM-Extraktion (`d4918fa…`, OpenSSL-fail).

---

## Voraussetzungen (Checkliste)

1. **Host:** `idrivesim-web` **active**, Bridge auf `.108`, `IDRIVESIM_PEER_ONEPLUS=48:01:C5:6A:4A:1C` — siehe [LAB-STACK-CAPABILITIES.md](LAB-STACK-CAPABILITIES.md).
2. **Handy:** WLAN-ADB (`adb-wlan-connect.sh`, Port dynamisch z. B. **38547**).
3. **APKs:** `lab.idrive.console`, `lab.mobile.agent`, `de.bmw.connected.mobile20.row`, optional `me.hufman.androidautoidrive.labdbg`.
4. **B3-Material:** `./scripts/prepare-b3-golden-bundle.sh` → `~/idrive-lab/dist/b3-gateb-reference.p7b` + `sas-bundle-golden.p7b`.
5. **Deploy Golden (Feld/Sim one-shot):** `./scripts/deploy-sas-bundle.sh ~/idrive-lab/dist/sas-bundle-golden.p7b`
6. **Referenzvergleich (Desk):** optional `DEST=reference` mit derselben Datei → `files/secrets/sas-reference.p7b`
7. **myBMW:** eingeloggt (ohne Login kein `signChallenge`).
8. **BT:** **BMW 38304** gekoppelt **und** verbunden; Lab Agent **RFCOMM ch6** OK.

Automatisierter **Pre-Flight** (Host + Agent + Inventar + RSA aus Inbox):

```bash
cd ~/projects/idrivelab
ONEPLUS_ADB_PORT=38547 ./scripts/lab-verify-b3-sas-stack.sh
```

---

## Schritt 1 — Desk: B3-PKCS#7 + Signatur (Phase B ohne HU)

1. Golden deployen (siehe oben).
2. iDriveLab → **Kontext** → **SAS testen (lokal)**.
3. Erwartung (Beispiel **2026-12-14**, 7T):

| Messgröße | Wert |
|-----------|------|
| Strategie | `sas-bundle.p7b` |
| PKCS#7 | **8001 B**, SHA **`b4364f34…`** |
| Referenz | `BYTE_IDENTICAL` zu `sas-reference.p7b` |
| B3-Challenge | `0d92ddbdf2dca3b3bdfd1ba935c91af6` |
| signChallenge | **OK 512 B**, SHA **`804bb130…`** (gleich wie früherer Desk-Lauf bei anderem Leaf-Repack) |

4. Offline:

```bash
python3 scripts/verify-sas-sign-response.py \
  --challenge 0d92ddbdf2dca3b3bdfd1ba935c91af6 \
  --p7b ~/idrive-lab/dist/b3-gateb-reference.p7b \
  --signature <responseHex aus events.jsonl oder /tmp/b3-desk-sig.hex>
```

→ **`rsa_verify_ok=True`** gegen **B3 APP_AUTH**-Leaf (**C-SAS-006**, Labor).

Session: `desk-sas-journal`; **Senden** nach `~/idrive-lab/inbox/` für Auswertung.

---

## Schritt 1b — A/B AAIdrive vs iDriveLab (7T + Sim, beobachten)

Gleiches Handy, gleiche **myBMW**-Version, gleiche CSR **BMW 38304** — **Apps unverändert**. AAIdrive nutzt typisch den **myBMW-Tunnel**; iDriveLab den **RFCOMM-direkt**-Pfad zum selben Sim. Messpunkt bleibt **`_result_sas_certificate` (16 B)**.

Skript: `./scripts/lab-ab-sas-sim-capture.sh` (`LAB_DEVICE_PIN`, `ONEPLUS_ADB_PORT`). Vor iDriveLab-RFCOMM: **myBMW force-stop** (SPP ch6). Ergebnisbericht: [lab-results-20261214-ab-sim-7t.md](../lab-results/lab-results-20261214-ab-sim-7t.md).

---

## Schritt 2 — Sim-Wire: volle SAS-Kette (Phase A+B am Stub)

1. **Verbindung** → Transport **RFCOMM direkt**, Profil **iDriveSim** (nicht `vehicle-bmw`).
2. Gegenstelle **BMW 38304** / Kanal **6** (oder SPP); vorher `connect_preflight`: **`btAclUp=true`**.
3. Lab Agent (optional): **RFCOMM ch6** grün.
4. **Anmelden** (ein Versuch bei `wire-one-shot.flag` + Golden-Bundle).

**Erfolg:** `events.jsonl` → `challenge_received` → `signed` / `responseHex` → `_result_sas_login` **accepted**.

**Referenz-Sim mit OEM-3252 B:** [lab-results-20261212-135440.md](../lab-results/lab-results-20261212-135440.md). **Golden-Bundle** am Sim ist der B3-Diskriminator gegenüber F20 (Sim akzeptiert oft Material, das F20 in Fall A ablehnt).

Operator bei `packets.bin` leer: [lab-results-20261212-222437.md](../lab-results/lab-results-20261212-222437.md), iDriveSim [RECOMMENDATION-IDRIVELAB-SIM-CONNECT.md](https://github.com/MPunktBPunkt/iDriveSim/blob/main/docs/RECOMMENDATION-IDRIVELAB-SIM-CONNECT.md).

---

## Schritt 3 — Abgleich mit B3-Feldmitschnitt

| Artefakt | Ort |
|----------|-----|
| Forensic PKCS#7 | `bt-analyzer` … `forensic/SAS_CERTIFICATE.p7b` |
| Krypto-Audit | `forensic/SAS_CRYPTO_VERIFY.json` |
| Referenz-Challenge (Desk) | [examples/b3-gateb-sas-wire-reference.json](examples/b3-gateb-sas-wire-reference.json) |
| AAIdrive labdbg | Vergleichspfad Car/MyBMW (nicht identische Paket-ID wie iDriveLab) |

**Schlussfolgerung im Lab (2026-12-14):** Mit aktuellem Stack könnt ihr **dieselbe B3-PKCS#7-Bytefolge** am Handy laden, **Referenzvergleich** und **B3-Challenge-Signatur** gegen **B3 APP_AUTH** prüfen und (nach SPP-Connect) die **komplette SAS-Sequenz am Sim** aufzeichnen. Das **schließt F20-Gate B2 nicht**; es **validiert Werkzeugkette + Krypto + Stub-HU**.

---

## Ergebnisbericht

- **2026-12-14 (7T):** [lab-results-20261214-b3-sas-7t.md](../lab-results/lab-results-20261214-b3-sas-7t.md)
- **Gesamtarchitektur:** [LAB-STACK-CAPABILITIES.md](LAB-STACK-CAPABILITIES.md)