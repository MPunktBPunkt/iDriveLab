# Lab-Ergebnis 2026-12-15 — F20: iDriveLab **0.3.46** SAS **AUTHENTICATED** (Kit-Merge 6774 B)

**Kontext:** F20, OnePlus 12 (`CPH2581`, SDK 36), myBMW-Tunnel **`127.0.0.1:4007`**. Erster dokumentierter **vollständiger SAS-Erfolg** für iDriveLab am realen F20-Pfad (Phase A–C: PKCS#7 → 16-Byte-Challenge → `sas_login` accepted). Referenzlauf AAIdrive unmittelbar danach auf demselben Tunnel.

**Vorgänger (15.12. Vormittag):**

- [lab-results-20261215-f20-idrivelab-043-cert-reject.md](lab-results-20261215-f20-idrivelab-043-cert-reject.md) (0.3.43: **3244 B**, kein Kit-Merge)
- [lab-results-20261215-f20-idrivelab-039-field.md](lab-results-20261215-f20-idrivelab-039-field.md) (0.3.39–0.3.42: kein Wire)

**Inbox (Research-Host `192.168.178.187`):**

| Artefakt | Pfad | Hochgeladen (~lokal CET) |
|----------|------|-------------------------|
| iDriveLab Erfolg | `session-20261215-134131/` | 14:42 |
| AAIdrive Referenz | `aaidrive-lab-20261215-134300/` | 14:43 |
| App-Status | `status/status-20261215-134223Z.json` | 14:42 |
| Diff (Skript) | [examples/diff-f20-20261215-1341.md](examples/diff-f20-20261215-1341.md) (Kopie Inbox) |

**App:** iDriveLab **0.3.46** (`versionCode` 49), Commit **`fb71593`** (P0-Forensik: Pflicht-Kit-Merge, `SasLoginResult`, Inbox-Compare).

---

## Kurzfassung

| Komponente | Ergebnis |
|------------|----------|
| **iDriveLab** (13:41:31–13:42:10 UTC) | **OK:** `cert_wire_selection` → **`REQUIRED_MATCH`**, **`kit_merge_external_app_p7b`**, Wire **6774 B** (SHA `b512116d5a65f0fc`), Challenge **`10c3a8cd8e359dd0da4f00e94bfa630c`**, `_result_sas_login` **`accepted`**, UI/Status **`AUTHENTICATED`** |
| **OEM-Kontext (Wire)** | `appNameUsed=a4a_app_BMWTouchCommand_Connection_00.00.10`, `clientPackage=lab.idrive.console`, OEM `de.bmw.connected.mobile20.row` |
| **AAIdrive** (13:42:42 UTC, carprober) | **OK:** Merge **6774 B** (gleiche SHA-Klasse), Challenge **`6a2195f85633c83182c91acdc37dd9d5`**, Login **512 B**, **176** RHMI-Capabilities (`vehicle.type=F20`) |
| **Claim C-SAS-008-B** | **PARTIAL CLOSED** — Challenge + Login für iDriveLab **FACT**; Identität ist **Connection-appName + Kit-Merge**, nicht reiner `lab.idrive.console`-appName-Sweep |

```mermaid
sequenceDiagram
    participant HU as F20 HU
    participant IL as iDriveLab 0.3.46
    participant MB as myBMW (Signatur)

    Note over IL: Auto-Anmelden ~1.2s nach CONNECTED
    IL->>HU: sas_certificate 6774 B (kit_merge)
    HU-->>IL: Challenge 16 B
    IL->>MB: signChallenge
    MB-->>IL: 512 B
    IL->>HU: sas_login
    HU-->>IL: accepted → AUTHENTICATED
```

---

## 1. iDriveLab — Session `20261215-134131`

| Feld | Wert |
|------|------|
| `manifest.json` | `state: complete`, **`appVersion: 0.3.46`** |
| `metadata.json` | `linkProfile: vehicle-bmw`, Peer `myBMW-Tunnel 127.0.0.1:4007` |
| Events | **341** (`etch: SEEN`), `packets.bin` **32584 B** |
| Capabilities-Artefakt | `capabilities.json` leer (kein Capabilities-Tap in dieser Session) |

### SAS-Kette (`events.jsonl`, Attempt `sas-1797342094338`)

1. **`cert_wire_selection`:** `fieldKitMandatory=true`, `selectionStatus=REQUIRED_MATCH`, `selectedStrategy=kit_merge_external_app_p7b`
2. **`cert_sent`:** **6774 B**, `certSha256Prefix=b512116d5a65f0fc`
3. **`_result_sas_certificate`:** `authOutcome=challenge`, `challengeHex=10c3a8cd8e359dd0da4f00e94bfa630c`
4. **`login_sent`** → **`_result_sas_login`:** `authOutcome=accepted`, `loginResultKind=void_success`
5. **`hu_login_result`:** `loginOutcome=accepted`

### App-Status (`status-20261215-134223Z.json`)

- `link.phase`: **CONNECTED**, `bclHandshake: true`
- **`authPhase`: `AUTHENTICATED`**
- `authDetail`: „Head Unit hat sas_login angenommen.“
- `sasTrace`: `cert=kit_merge_external_app_p7b sha256=b512116d5a65f0fc 6774B … appName=a4a_app_BMWTouchCommand_Connection_00.00.10`

HU-Pakete tragen teils `evidence: SIMULATOR` im Decoder-Label; Transport-Metadaten und Status zeigen den **realen** myBMW-Tunnel **4007**.

---

## 2. AAIdrive — Referenz `aaidrive-lab-20261215-134300`

`remoting-journal.jsonl` (**2026-12-15T13:42:42Z**):

- `connection_open` → `127.0.0.1:4007`
- `sas_certificate` **6774 B** → `sas_login` **512 B** → `rhmi_getCapabilities` → **176** Keys
- Highlights: `vehicle.type=F20`, `hmi.type=BMW ID6L`

`sas-wire/sas-wire-journal.jsonl`: `mergedWire_bmw` **6774 B**, Challenge `6a2195f85633c83182c91acdc37dd9d5` (eigene Login-Sitzung, ~1 min nach iDriveLab).

---

## 3. Gegenüberstellung

Vollständige Tabelle: `~/idrive-lab/inbox/diff-f20-20261215-1341.md`:

```bash
./scripts/compare-aaidrive-idrivelab-inbox.sh \
  --aaidrive ~/idrive-lab/inbox/aaidrive-lab-20261215-134300 \
  --idrivelab ~/idrive-lab/inbox/session-20261215-134131 \
  -o ~/idrive-lab/inbox/diff-f20-20261215-1341.md
```

| Check | AAIdrive | iDriveLab 0.3.46 |
|-------|----------|------------------|
| Wire-Größe | **6774 B** | **6774 B** |
| SHA-Klasse | `b512116d5a65f0fc` | `b512116d5a65f0fc` |
| Strategie | carprober merge | **`kit_merge_external_app_p7b`** |
| Challenge | `6a2195f8…` | `10c3a8cd…` |
| Login | 512 B (Journal) | **`accepted`** in `events.jsonl` + Status |

---

## 4. Operator-Learnings (Feld, 15.12. Nachmittag)

### Auto-Anmelden vs. Button „Anmelden“

Ab **0.3.45** läuft **Auto-Anmelden (SAS)** am myBMW-Tunnel standardmäßig **an** ([LAB-ADB-IDRIVELAB.md](LAB-ADB-IDRIVELAB.md)). Der Erfolg oben erfolgte **ohne** manuellen Button-Tap.

**Ein zweites Anmelden** auf derselben HU-Session (Button nach bereits **AUTHENTICATED**) ist am F20 typischerweise **abgelehnt** (Rate-Limit / SecurityException) — die UI springt auf **REJECTED**, obwohl die erste Auto-Anmeldung gültig war. Ab **0.3.47** blockiert die App erneutes Anmelden im Status **AUTHENTICATED**.

**Empfehlung:** Nach Connect auf **AUTHENTICATED** warten → **nicht** nochmal **Anmelden**. Bei versehentlichem Tap: **Trennen → neu verbinden** (auth → IDLE), Auto-Anmeldung erneut abwarten.

### HU-Liste „iDriveLab“ + AAIdrive parallel

**SAS AUTHENTICATED** ≠ fertiges AAIdrive-Musik-RHMI. Der Medienlisten-Eintrag **iDriveLab** kommt von **`am_register`** nach **Menü senden** in der App. Beide Apps auf der HU auswählen ohne vorheriges Menü/RHMI in iDriveLab liefert **kein** sichtbares Zusatzverhalten — erwartbar für den aktuellen PoC-Stand ([AAIDRIVE-PARITY-BACKLOG.md](AAIDRIVE-PARITY-BACKLOG.md) P1/P3).

---

## 5. Nächste Schritte (nach diesem Meilenstein)

| Priorität | Ziel |
|-----------|------|
| P1 | Nach **AUTHENTICATED:** **Menü senden**, **Register abfragen**, Session **Senden** mit CDS-Events |
| P2 | **Capabilities**-Tap oder Auto-Capabilities nach SAS; `capabilities.json` nicht leer |
| P3 | RHMI-Shell / DESCRIPTION am F20 sichtbar machen |
| Forschung | Optional: ein Versuch mit **`appName=lab.idrive.console`** ohne Connection-Kontext (Claim-Schärfe) |
| Audit | technology-audit **C-SAS-008-B** auf **PARTIAL** aktualisieren (iDriveLab 0.3.46 + Inbox-IDs) |

---

## 6. Claim-Tabelle (Epistemik)

| Claim | Status |
|-------|--------|
| 0.3.43 sendet falsche PKCS#7-Klasse (3244 B) am F20 | **FACT** |
| 0.3.46 + Kit-Merge 6774 B am Tunnel 4007 | **FACT** (diese Session) |
| Voller SAS **AUTHENTICATED** iDriveLab F20 | **FACT** (Status + Etch-Kette) |
| Reiner `lab.idrive.console`-appName ohne Connection-Kontext | **OPEN** (nicht in dieser Session getestet) |
| Dual-App HU (AAIdrive + iDriveLab) produktreif | **OPEN** / nicht Ziel 0.3.46 |