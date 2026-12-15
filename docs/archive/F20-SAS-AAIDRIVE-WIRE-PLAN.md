# F20 SAS — AAIdrive/Kit-Wire-Plan (P0-4)

Stand: **15. Dezember 2026** · App ab **0.3.38** · F20-Erfolg **0.3.46** ([Lab-Bericht](../lab-results/lab-results-20261215-f20-idrivelab-046-authenticated.md))

**Operator-Checkliste F20:** [F20-IDRIVELAB-LOGIN-FIELD-PLAN.md](F20-IDRIVELAB-LOGIN-FIELD-PLAN.md) (schließt [C-SAS-008-B](https://github.com/MPunktBPunkt/technology-audit/blob/main/audits/f20-sas-wire-dec-2026-idrivelab-gap/claims.yaml)).

**These:** Der F20 lehnt nicht „fehlendes APP_AUTH“ ab, sondern ein **anders konstruiertes PKCS#7** als AAIdrive (`CertMangling.mergeBMWCert` auf Connected-APP-P7B + BMW-Connection). Transport (RFCOMM vs. myBMW-Tunnel) ist sekundär; **Tunnel + Kit-Merge** ist der vorgesehene Feldpfad.

---

## Zielkette (wie AAIdrive)

```
Connected/MyBMW APP-P7B (Assets)
        +
OEM BMW connection leaf
        ↓
CertMangling.mergeBMWCert()
        ↓
sas_certificate(PKCS#7)
        ↓
16-Byte-Challenge  →  signChallenge  →  sas_login  →  AUTHENTICATED
```

**Nicht:** `SecurityModule.getCertificates()` unverändert an den F20 (3252 B, SHA `4b6ac182…`, APP PIA_KML_VOICE).

---

## A. Offline (vor jedem F20-Versuch)

| Schritt | Aktion | Skript / Artefakt |
|---------|--------|-------------------|
| 1 | B3 Golden inventarisieren | `prepare-b3-golden-bundle.sh` → `~/idrive-lab/dist/b3-gateb-reference.p7b` |
| 2 | APP-Kandidaten inventarisieren | `sas-app.p7b`, `sas-app-multimedia-bmw.p7b`, `sas-app-basecore-bmw.p7b` |
| 3 | **SPKI-Matrix** APP / APP_AUTH vs. B3 | `python3 scripts/build-sas-credential-matrix.py --json docs/examples/sas-credential-matrix.json` |
| 4 | Kit-Merge offline (optional) | `--oem-connection <getCertificates-Snapshot.p7b>` → `kit-merge-*` Zeilen in Matrix |
| 5 | Signer-Korrelation | `verify-sas-sign-response.py` mit B3-Challenge + Candidate APP_AUTH |

**Forschungsfrage:** Welches **APP-SPki** hat B3 Golden = AAIdrive-APP = welches externes `sas-app.p7b`?

Referenzdaten: [examples/sas-leaf-inventory-20261212.json](examples/sas-leaf-inventory-20261212.json).

| Material | APP CN (Kurz) | APP SPKI-Präfix |
|----------|---------------|-----------------|
| OEM getCertificates | PIA_KML_VOICE | `c00b5bac…` |
| multimedia | bmwconnected usa | `93803aaf…` |
| basecore | bmw_one basecore | `5c65d571…` |
| B3 Golden | *(Matrix nach prepare)* | *(offen bis Inventar)* |

---

## B. App-Verhalten (0.3.35+)

| Regel | Umsetzung |
|-------|-----------|
| F20 ohne `sas-bundle.p7b` | **`sas-app.p7b` Pflicht** — sonst Anmelden abgelehnt |
| F20 SAS-Transport | **myBMW-Tunnel** (`TCP_ETCH`) — direktes RFCOMM für SAS gesperrt |
| Wire-Strategie | **Nur** `kit_merge_external_app_p7b` (ein Versuch; `wire-one-shot.flag` optional) |
| OEM-Kontext für Kit | Mit `sas-app.p7b`: voller `VEHICLE_APP_NAME_ORDER`-Sweep bis `kit_merge_external_app_p7b`; Wire nur **6177+3252→6774 B** |
| Kein Fallback | Kein `oem_getCertificates` am F20, wenn Kit-Merge fehlt |
| Sim / iDriveSim | Unverändert RFCOMM + `oem_getCertificates` (Sim akzeptiert 3252 B) |

Deploy Telefon:

```bash
# Default F20/AAIdrive-Parität: smartthings APP (6177 B) + wire-one-shot
./scripts/prepare-sas-app-smartthings.sh ~/idrive-lab/dist/AAIdrive-labdbg-debug.apk
./scripts/deploy-sas-app-p7b.sh
```

Golden-Ausnahme (Diskriminator, nicht Dauerbetrieb):

```bash
./scripts/deploy-sas-bundle.sh ~/idrive-lab/dist/sas-bundle-golden.p7b
```

---

## C. Ein F20-Versuch (nur nach Offline A)

1. Cooldown / frische Session (kein zweites Credential in einer Anmeldung).
2. MyBMW mit F20 **verbunden** (hält BT).
3. iDriveLab: **Tunnel** `127.0.0.1:400x`, Profil `vehicle-bmw`.
4. **Einmal** SAS — per **Auto-Anmelden (SAS)** (Default Tunnel) oder manuell **Anmelden**; erwartet `cert_wire_one_shot` + `kit_merge_external_app_p7b`. **Nicht** erneut **Anmelden**, wenn Status schon **AUTHENTICATED** (Doppel-SAS → HU **rejected**).
5. Ausgänge: **A** Challenge 16 B (Erfolg, **0.3.46** gemessen) · **B** invalid/expired · **C** rate-limit · **D** keine Antwort → BT/Session, nicht Zertifikat.

Session **Senden** → `analyze_idrivelab_session.py` / `status-*Z.json`.

---

## D. Bewusst nicht mehr tun

- appName-Sweeps
- blind weitere `getCertificates()`-Varianten am F20
- RFCOMM und Tunnel als gleichzeitige SAS-Variablen
- mehrere SAS-Credentials pro Session
- F20 ohne vorherige SPKI-Matrix

---

## Querverweise

- [F20-IDRIVELAB-LOGIN-FIELD-PLAN.md](F20-IDRIVELAB-LOGIN-FIELD-PLAN.md) — **nächste F20-Fahrt**
- [F20-SAS-CERT-STRATEGY.md](F20-SAS-CERT-STRATEGY.md)
- [F20-SAS-APP-P7B.md](F20-SAS-APP-P7B.md)
- [F20-SAS-B3-GOLDEN-WIRE.md](F20-SAS-B3-GOLDEN-WIRE.md)
- [AAIDRIVE-DEEP-ANALYSIS.md](AAIDRIVE-DEEP-ANALYSIS.md)