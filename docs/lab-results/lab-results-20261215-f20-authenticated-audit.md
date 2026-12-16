# F20 Audit — nach erfolgreicher SAS-Authentifizierung (Dez 2026)

**Zweck:** Nachvollziehbarer Stand, **wie** iDriveLab am realen F20 nach `AUTHENTICATED` arbeitet: Transport, SAS-Kette, CDS-Rücklesen, AM/RHMI. Basis sind Inbox-Sessions und Status-Snapshots auf dem Research-Host (`~/idrive-lab/inbox/`), nicht die App-UI allein.

**Technology-audit (normativ):**

- **[A-2026-186](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/f20-sas-wire-dec-2026-idrivelab-gap)** — SAS wire **C-SAS-008-B/C** (Kit-Merge Challenge + Login, Dec 2026)
- **[A-2026-189](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/f20-idfrivelab-post-sas-cds-2026-12)** — Post-SAS CDS + HU RHMI Claims
- Siehe auch **A-2026-187** (myBMW-Tunnel vs RFCOMM)

**App-Stand der Sessions:** **0.3.46** (erster dokumentierter SAS-Erfolg) bis **0.4.1** (Auto-HU-Menü + Lab-UI). SAS/CDS-Pfad ist über diese Versionen **stabil gleich**; RHMI-HU-Oberfläche ist ab **0.4.2** (gestaffelter Bootstrap) neu zu verifizieren.

**Referenz-Sessions (alle `linkProfile=vehicle-bmw`, Peer `myBMW-Tunnel 127.0.0.1:4007`):**

| Session | App | Dauer (ca.) | Schwerpunkt |
|---------|-----|-------------|-------------|
| `session-20261215-134131` | 0.3.46 | ~40 s | Erster SAS-Erfolg, Kurz-CDS |
| `session-20261215-153319` | 0.3.48 | ~11 min | Langer CDS-Live-Lauf |
| `session-20261215-174135` | 0.4.1 | ~1 min | SAS + Auto-HU-Menü (RHMI noch fehlerhaft) |

**Status-Snapshot (Register-UI):** `status/status-20261215-153338Z.json` — `authPhase: AUTHENTICATED`, `app 0.3.48`.

---

## 1. Kurzfassung (Executive)

| Bereich | Status | Beleg |
|---------|--------|--------|
| **TCP myBMW-Tunnel** | **OK** | `TCP_TUNNEL_OPEN` → `127.0.0.1:4007`, kein BCL-INIT in iDriveLab |
| **SAS PKCS#7 + Login** | **OK** (wiederholbar) | `kit_merge_external_app_p7b`, **6774 B**, SHA `b512116d5a65f0fc`, Challenge 16 B, `_result_sas_login` `accepted` |
| **CDS Live (Subscribe)** | **Teilweise → breit (16.12.)** | Dieser Audit: **4** RESPONSE + PLACEHOLDER (`153319`). **Fortschreibung:** [lab-results-20261216-f20-idrivelab-044-hu-menu-cds.md](lab-results-20261216-f20-idrivelab-044-hu-menu-cds.md) — **0.4.5** / `080626`: **179× RESPONSE** (264 Subscribe) |
| **rhmi_getCapabilities** | **In Auto-Pfad oft leer** | `capabilities.json` in Feld-Sessions meist ohne Dekodierung (kein großer Capabilities-Pull nach SAS) |
| **HU-Menü (AM + RHMI)** | **AM OK**, **RHMI offen** | `am_registerApp` ok; in `174135` weiterhin `_result_rhmi_setResource` → „setResource failed“, `rhmi_initialize` → Error **204** (Stand **0.4.1**) |

---

## 2. Transport: myBMW-Tunnel (kein RFCOMM am F20-Lab)

```mermaid
sequenceDiagram
    participant MB as myBMW / Connected
    participant PH as OnePlus (iDriveLab)
    participant HU as F20 Head Unit

    MB->>PH: Broadcast CAR_ACCESSORY (127.0.0.1:4007)
    PH->>MB: TCP connect :4007
    Note over PH,HU: Etch-Framing (deadbeef), kein BCL-Handshake in iDriveLab
    PH->>HU: Etch-RPC (SAS, CDS, RHMI, …)
    HU-->>PH: Etch-Antworten / Events
```

- **Profil:** `vehicle-bmw` in `metadata.json`.
- **Erkennung:** Peer-Name/-Adresse `127.0.0.1:4007` (Tunnel-Port variiert 4004–4008; F20-Lab typisch **4007**).
- **Wichtig:** Grün bei AAIdrive bedeutet nur, dass **myBMW** den Tunnel hat — **SAS-Identität** ist pro App (`lab.idrive.console`). Siehe [../LAB-TRANSPORT-TUNNEL.md](../../LAB-TRANSPORT-TUNNEL.md).
- **iDriveSim / Desk:** weiterhin RFCOMM Kanal 6/10 — anderes `linkProfile` (`idrivesim`).

---

## 3. SAS — wie es jetzt funktioniert

### 3.1 Ablauf (Phase A → C)

1. **Socket CONNECTED** (Tunnel offen).
2. **Optional (Auto-Anmelden):** Nach ~1–2 s startet SAS ohne zweiten „Anmelden“-Tap (wenn aktiviert).
3. **Material:** OEM `SecurityModule` über `de.bmw.connected.mobile20.row`; **cert_probe** vergleicht Strategien (6774 / 3252 / 3244 B).
4. **Wire-Auswahl:** `cert_wire_selection` → **`REQUIRED_MATCH`** / **`kit_merge_external_app_p7b`** (Pflicht seit 0.3.46+).
5. **sas_certificate:** PKCS#7 **6774 B**, `appNameUsed=a4a_app_BMWTouchCommand_Connection_00.00.10`, `clientPackage=lab.idrive.console`.
6. **HU:** `_result_sas_certificate` mit `authOutcome=challenge`, **16 Byte** Challenge (hex pro Login unterschiedlich).
7. **Signatur:** myBMW/OEM `signChallenge` → **512 B**.
8. **sas_login** → `_result_sas_login` **`authOutcome=accepted`** (`loginResultKind=void_success`).
9. **App:** `authPhase=AUTHENTICATED`.

### 3.2 Stabile Wire-Kennzahlen (F20, Dez 2026)

| Merkmal | Wert |
|---------|------|
| Strategie | `kit_merge_external_app_p7b` |
| Zertifikat | **6774 B**, SHA256-Präfix **`b512116d5a65f0fc`** |
| APP+APP_AUTH | SmartThings-Mobile-Leaf + Connection-App (3 Zertifikate in Probe) |
| OEM-App-Name (Wire) | `a4a_app_BMWTouchCommand_Connection_00.00.10` |
| Login-Antwort | 512 B Signatur, void_success |

**Beispiel-Challenges (nur Illustration — pro Run neu):**

- `134131` / 0.3.46: `10c3a8cd8e359dd0da4f00e94bfa630c`
- `153319` / 0.3.48: `d8877edd1ff0be56c80101a875c69722`
- `174135` / 0.4.1: `2e4cd4030ff76ab1ed9cfd347be77659`

### 3.3 Was **nicht** mehr der Erfolgspfad ist

- Reines OEM-`getCertificates` (**3252 B** / **3244 B**) ohne Kit-Merge → frühere **`cert_rejected`** / kein Challenge (siehe [lab-results-20261215-f20-idrivelab-043-cert-reject.md](lab-results-20261215-f20-idrivelab-043-cert-reject.md)).
- SAS über RFCOMM ohne myBMW am **gleichen** F20-Lab-Phone (AAIdrive-Parity: Tunnel).

Detailbericht erster Erfolg: [lab-results-20261215-f20-idrivelab-046-authenticated.md](lab-results-20261215-f20-idrivelab-046-authenticated.md) (Session `134131`).

---

## 4. CDS — welche Daten wir zurücklesen

### 4.1 Mechanismus

Nach `AUTHENTICATED` (mit **Auto-Daten / CDS** an, ab 0.3.48):

1. `cds_create` → Handle (z. B. 3 oder 7).
2. Pro Property aus `probe-f20-lab.json`: `cds_addPropertyChangedEventHandler` + `cds_getPropertyAsync` mit **`ident`** (numerisch).
3. HU pushed `cds_onPropertyChangedEvent` im Intervall **`cdsSubscribeIntervalMs`** (Standard **1000 ms**).
4. Spiegel in App-UI (Tab **DATA** / Register) und **`cds.jsonl`** in der Session.

Probe (Server `~/idrive-lab/dist/`): **31** CDS-Namen in [examples/probe-f20-lab.json](../examples/probe-f20-lab.json); explizite Idents nur für vier Kernfelder.

### 4.2 Outcome-Matrix (F20-Feld, konsistent über Sessions)

Aus `status-20261215-153338Z.json` (**31** Register-Zeilen):

| Outcome | Anzahl | Bedeutung |
|---------|--------|-----------|
| **RESPONSE** | **4** | HU liefert verlässliche JSON-Werte (richtiger `ident`) |
| **PLACEHOLDER** | **25** | Meist `ident 0` — oft kommt trotzdem JSON, wird aber nicht als „verifiziert“ gewertet |
| **UNKNOWN** | **2** | z. B. `driving.speedDisplayed` ohne Lesung |

**Properties mit RESPONSE (verifiziert):**

| Property | Beispielwert (Session `153319`, Fahrt) |
|----------|--------------------------------------|
| `vehicle.language` | `{"language":1}` |
| `vehicle.country` | `{"country":3}` |
| `driving.speedActual` | `{"speedActual":51}` (Stillstand: `0` in `174135`) |
| `sensors.temperatureExterior` | `{"temperatureExterior":8.0}` (Winter: `1.5` in `174135`) |

**Typische PLACEHOLDER mit sichtbarem JSON (ident 0 — noch nicht „freigeschaltet“):**

- `vehicle.type` → z. B. `{"type":36}` (F20-Klasse, aber ohne korrekten ident)
- `vehicle.units`, `vehicle.systemTime`, `engine.RPMSpeed`, `sensors.fuel`, Navigation, …
- Teilweise `{"error":401}` bei geschützten Feldern (`vehicle.statePWF`, `vehicle.powerStateHeadUnit`)

### 4.3 Live-Zahlen in der Session

| Session | `cds_onPropertyChangedEvent` | RESPONSE | PLACEHOLDER |
|---------|------------------------------|----------|-------------|
| `153319` (~11 min) | sehr viele | **363** | **2224** |
| `174135` (~1 min) | 142 | **12** | **130** |

→ **Zyklisches Lesen funktioniert** (HU pusht im Sekundentakt); **Semantik-Tiefe** hängt an **ident**-Recherche, nicht an der Verbindung.

Operator-Anleitung: [../FIELD-F20-DATA.md](../../FIELD-F20-DATA.md).

---

## 5. Nach AUTHENTICATED — App-Verhalten (0.3.48 → 0.4.x)

| Schritt | Trigger | Wire |
|---------|---------|------|
| Auto-Anmelden | CONNECTED + Einstellung | SAS (§3) |
| Auto-Daten | AUTHENTICATED | CDS + optional Capabilities |
| Auto-HU-Menü (0.4+) | AUTHENTICATED | `am_create` / `am_registerApp` + `rhmi_create` / DESCRIPTION / `rhmi_initialize` |

**AM (Connected Drive Menüeintrag):** In `174135` erfolgreich — Icon + Multimedia-Registrierung; Nutzer sieht **iDriveLab** in der Liste.

**RHMI (Oberfläche öffnen):** In `174135` (**0.4.1**) weiterhin:

- `_result_rhmi_setResource` → **„setResource failed.“**
- `_result_rhmi_initialize` → **„Could not initialize application. Error: 204“**

→ Menüpunkt sichtbar, **Inhalt öffnet nicht** — Fix **0.4.2** (gestaffelter Bootstrap, DESCRIPTION/entryButton, kein Musik-Handle-`setLine`) ist **am Fahrzeug noch mit Session zu bestätigen**.

**AAIdrive-Referenz** (gleicher Tunnel): nach SAS `rhmi_getCapabilities` mit **176** Einträgen, `vehicle.type=F20` — siehe `aaidrive-lab-20261215-134300`.

---

## 6. Artefakte für Re-Audit

| Was | Wo |
|-----|-----|
| Vollständige Wire-Timeline | `events.jsonl`, `packets.bin` |
| Nur CDS | `cds.jsonl` |
| RHMI | `rhmi/events.jsonl`, `rhmi/resources.json` |
| Capabilities-Map | `capabilities.json` (wenn `rhmi_getCapabilities` dekodiert) |
| UI-Snapshot | `~/idrive-lab/inbox/status/status-*.json` |

**Checkliste nach Feldfahrt:**

1. `metadata.json` → `vehicle-bmw`, Tunnel-Port.
2. `events.jsonl` → `cert_wire_selection` + `challenge_received` + `_result_sas_login accepted`.
3. `cds.jsonl` → RESPONSE-Zähler für die vier Kern-Properties.
4. `rhmi/events.jsonl` → kein `exceptionText` / kein „setResource failed“ / kein Error 204 (ab 0.4.2).

---

## 7. Offene Punkte (bewusst)

1. **RHMI HU-Lab-Menü** mit **0.4.2+** erneut messen (eine komplette Session mit `rhmi/events.jsonl`).
2. **`rhmi_getCapabilities`** wieder in Auto-Daten oder festen Post-SAS-Schritt (176 Keys, Display-Metriken).
3. **CDS-Ident-Erweiterung** für mehr als vier RESPONSE-Felder (`registerIdents` in Probe, AAIdrive-Journal).
4. **VIN** bleibt ausgeschlossen.

---

*Erstellt: 2026-12-15 (Audit auf Basis Inbox-Sessions 134131, 153319, 174135 und Status 153338Z).*