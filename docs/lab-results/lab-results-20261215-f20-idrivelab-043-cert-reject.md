# Lab-Ergebnis 2026-12-15 — F20: iDriveLab 0.3.43 SAS-Wire vs AAIdrive (expired / falsche PKCS#7-Klasse)

**Kontext:** F20, OnePlus 12 (`CPH2581`, SDK 36), myBMW-Tunnel **`127.0.0.1:4007`**. iDriveLab durchlief erstmals den **kompletten SAS-Wire** (sas-app.p7b vorhanden, 0.3.43). Gleiche Fahrt: **AAIdrive labdbg** Lab-Diagnose unmittelbar danach.

**Inbox (Research-Host):**

| Artefakt | Pfad | Hochgeladen (~lokal CET) |
|----------|------|-------------------------|
| iDriveLab SAS-Versuch | `session-20261215-075301/` | 08:53 |
| AAIdrive Referenz | `aaidrive-lab-20261215-075511/` | 08:55 |
| App-Status | `status/status-20261215-075350Z.json` | 08:53 |
| Diff (Skript) | `diff-f20-20261215-0753.md` | Host |

**Vorgänger (Vormittag, ohne SAS-Wire):** [lab-results-20261215-f20-idrivelab-039-field.md](lab-results-20261215-f20-idrivelab-039-field.md) (0.3.39–0.3.41: Blocker Bluetooth-Adresse, fehlende P7B).

**Nachfolger (Nachmittag, SAS OK):** [lab-results-20261215-f20-idrivelab-046-authenticated.md](lab-results-20261215-f20-idrivelab-046-authenticated.md) (0.3.46: **6774 B** Kit-Merge, **`AUTHENTICATED`**).

---

## Kurzfassung

| Komponente | Ergebnis |
|------------|----------|
| **AAIdrive** (07:54:59 UTC, `carprober`) | **OK:** APP **6177 B**, OEM **3252 B**, Merge **6774 B** (SHA `b512116d5a65f0fc`), Challenge **`cf14f02b2d31a860812efa7c8a3bdfed`**, Login **512 B**. |
| **iDriveLab 0.3.43** (07:53:20 UTC) | **HU-Reject:** `_result_sas_certificate` → *„Certificate is invalid or expired.“* — **keine** 16-Byte-Challenge. |
| **Material auf dem Telefon** | `sas-app.p7b` **6177 B**, SHA `a8fc76170570fa4a` — **identisch** zu AAIdrive `appRaw_bmw` (smartthings). |
| **iDriveLab auf dem Wire** | Strategie **`oem_merge_split_get_cert`**, **3244 B**, SHA `0c476613c33d1683` — **nicht** die AAIdrive-6774-Klasse. |
| **`kit_merge_external_app_p7b`** | In Session **`kitMergeStrategy=false`** — Pflicht-Kit-Merge wurde **nicht** gebaut/gesendet. |
| **OEM-Diagnose offline** | TouchCommand-Leaf NotAfter **2015-07-30** (`anyLeafExpired=true`); HU-Text „expired“ ist **konsistent** mit der gesendeten OEM-repack-Klasse, **nicht** mit dem AAIdrive-erfolgreichen 6774-B-Merge. |
| **Fix (0.3.44)** | Kit-Merge: OEM-Seite = volles **`getCertificates` (3252 B)** wie CarProber; bei `sas-app.p7b` **kein** `fieldSingleContext`-Sweep-Shortcut mehr. |

```mermaid
sequenceDiagram
    participant HU as F20 HU
    participant IL as iDriveLab 0.3.43
    participant AA as AAIdrive

    Note over AA,HU: 07:54:59Z Referenz
    AA->>HU: sas_certificate 6774 B
    HU-->>AA: Challenge 16 B

    Note over IL,HU: 07:53:20Z iDriveLab
    IL->>HU: sas_certificate 3244 B (oem_merge_split)
    HU-->>IL: invalid or expired
    Note over IL: kein kit_merge 6774 B
```

---

## 1. AAIdrive — Referenz (`aaidrive-lab-20261215-075511`)

Journal `sas-wire/sas-wire-journal.jsonl`, Phase **`carprober`**, Timestamp **`2026-12-15T07:54:59Z`** (direkt nach iDriveLab-Versuch).

| Messpunkt | Wert |
|-----------|------|
| Transport | `127.0.0.1:4007` |
| `appRaw_bmw` | **6177 B**, SHA `a8fc76170570fa4a` |
| `bmwSide_bmw` | **3252 B** (`getCertificates`-Klasse) |
| `mergedWire_bmw` | **6774 B**, SHA `b512116d5a65f0fc` |
| Challenge | `cf14f02b2d31a860812efa7c8a3bdfed` |
| Signatur | **512 B** |
| RHMI | **176** Keys (Journal `remoting-journal.jsonl`, u. a. `vehicle.type=F20`) |

Früherer erfolgreicher Lauf am selben Tag (07:19 UTC): Challenge `6a868260de3d4b0e16dd9ec1e618e435` — gleiche Bundle-Größen **6177 / 3252 / 6774**.

---

## 2. iDriveLab — Session `20261215-075301`

| Feld | Wert |
|------|------|
| `appVersion` | **0.3.43** |
| `linkProfile` | `vehicle-bmw` |
| Transport | myBMW-Tunnel `127.0.0.1:4007`, `btAclUp=true` |
| State | `complete`, 19 Events, `packets.bin` 3379 B |

### SAS-Ablauf (`events.jsonl`)

1. **`cert_probe_external_app`:** `sasAppPath=…/sas-app.p7b`, **`kitMergeStrategy=false`**
2. **`cert_wire_one_shot`:** `strategyId=oem_merge_split_get_cert`, `reason=mybmw_tunnel_kit_one_shot`, `fieldKitMandatory=true`
3. **`cert_sent`:** **3244 B**, SHA `0c476613c33d1683`
4. **HU `_result_sas_certificate`:** `certificateError=Certificate is invalid or expired.`, `authOutcome=rejected`
5. **`cert_rejected`** / **`cert_wire_exhausted`** (Cooldown, kein zweiter Versuch)

### Offline-Zertifikatsdiagnose (iDriveLab)

| Probe | SHA (Prefix) | Größe | Anmerkung |
|-------|----------------|-------|-----------|
| `oem_getCertificates` | `4b6ac182355c923d` | 3252 B | PIA-Feature + TouchCommand Connection |
| `oem_merge_split_get_cert` | `0c476613c33d1683` | 3244 B | **an HU gesendet** |
| `kit_merge_external_app_p7b` | — | — | **fehlend** |

`cert_probe_validity`: Connection-Leaf `a4a_app_BMWTouchCommand_Connection_00.00.10` → **2014-10-31 .. 2015-07-30 | EXPIRED**.

---

## 3. Gegenüberstellung (Pflicht-Checks)

Vollständige Tabelle: Host `~/idrive-lab/inbox/diff-f20-20261215-0753.md` (Skript `./scripts/compare-aaidrive-idrivelab-inbox.sh`).

| Check | AAIdrive | iDriveLab 0.3.43 |
|-------|----------|------------------|
| APP-P7B smartthings 6177 B | ✓ | ✓ (gebündelt + `files/secrets`) |
| Wire-PKCS#7 **6774 B** | ✓ | ✗ (**3244 B**) |
| `kit_merge_external_app_p7b` | (intern Kit) | ✗ |
| HU-Challenge 16 B | ✓ | ✗ |
| SAS-Login 512 B | ✓ | — |

**Schlussfolgerung:** Die HU verhielt sich **erwartbar** für das gesendete **3244-B-OEM-Repack** (abgelaufenes Connection-Leaf sichtbar). AAIdrive zeigt, dass dieselbe HU **Minuten später** die **6774-B-Klasse** akzeptiert — der Feldblocker war **iDriveLab-Strategie/Wiring**, nicht „F20 grundsätzlich ohne SAS“.

---

## 4. Root Cause (Code, bis 0.3.43)

1. **`buildVehicleCertStrategies(fieldSingleContext=true)`** am F20-Feldpfad: nur `createSecurityContext(…, lab.idrive.console)` — Kit-Merge mit externer APP wurde oft **nicht** erzeugt (`kitMergeStrategy=false`).
2. **`externalAppKitStrategies`:** BMW-Seite aus **`extractConnectionBundle`** (nur Connection-Leafs) statt vollem **`getCertificates` (3252 B)** wie AAIdrive **`bmwSide_bmw`**.
3. **`planWireQueue`** wählte bei fehlendem Kit-Eintrag **`oem_merge_split_get_cert`** trotz `fieldKitMandatory=true` (Fallback über `carProberWire=true` + vorhandene Merge-Split-Strategie).

**0.3.44:** Kit-Merge mit **6177 + 3252 → ~6774 B**; Strategy-Build mit **vollem appName-Set**, sobald `sas-app.p7b` liegt.

---

## 5. Nächster Feldschritt

1. **0.3.44** installieren (dist / Update holen).
2. **Anmelden** — in `events.jsonl` erwarten: `kitMergeStrategy=true`, `cert_wire_probe` mit **`kit_merge_external_app_p7b`**, Wire **~6774 B**, SHA in der Nähe von `b512116d5a65f0fc` (OEM-Leaf-Timestamps können weiter „expired“ in Probes zeigen).
3. **AAIdrive Lab-Diagnose** im selben Zyklus → `./scripts/compare-aaidrive-idrivelab-inbox.sh --latest-pair`.
4. Claim **C-SAS-008-B:** erst bei **Challenge + Login** schließen.

---

*Erzeugt 2026-12-15. Inbox-Artefakte nicht im Git.*