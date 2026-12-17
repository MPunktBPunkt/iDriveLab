# F20 Feldlauf 16.12.2026 — CDS-Katalog, RHMI, 0.4.4–0.4.5

**Zweck:** Tagesauswertung F20-Lab: HU-Menü/RHMI, CDS-Breite, Capabilities. Evidence: `~/idrive-lab/inbox/session-20261216-*` (Host) bzw. im Repo `docs/examples/reference-sessions/session-20261216-{080626,075256}/`, Status `status-20261216-080920Z.json`.

**Technology-audit:** [A-2026-189](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/f20-idfrivelab-post-sas-cds-2026-12) (Post-SAS CDS/RHMI). Vorgänger: [lab-results-20261215-f20-authenticated-audit.md](lab-results-20261215-f20-authenticated-audit.md).

**Transport (alle Läufe):** `vehicle-bmw`, Peer `myBMW-Tunnel 127.0.0.1:4007`, SAS **AUTHENTICATED** (Kit-Merge **6774 B**, SHA `b512116d5a65f0fc`).

| Session | App | Schwerpunkt |
|---------|-----|-------------|
| `session-20261216-073950` | 0.4.2 | Cert-Probes, RHMI `setResource failed` |
| `session-20261216-074522` | 0.4.2 | CDS **4× RESPONSE**, Menü ohne RHMI-Reply |
| `session-20261216-075256` | 0.4.4 | CDS **4×**, **`LAB_DIAG` `hu_menu_blocked`** nach `am_onAppEvent` |
| `session-20261216-075640` | 0.4.4 | wie 075256 |
| **`session-20261216-080626`** | **0.4.5** | CDS **264** Subscribe, **179× RESPONSE**; RHMI Lab **und** Minimal abgelehnt; Capabilities-Write 3× fehlgeschlagen |

---

## 1. Kurzfassung

| Bereich | Status (Tagesende **0.4.5** / `080626`) | Beleg |
|---------|----------------------------------------|--------|
| **SAS** | **OK** | Wiederholbar; `sas_login` accepted |
| **CDS Live** | **OK, breit** | **264** abonniert; **179** Properties mit **RESPONSE** (kein PLACEHOLDER in Session) |
| **CDS-Overlay** | **OK** | `LAB_DIAG cds_probe_f20_lab_overlay`, `registerCount=264` trotz Sim-Probe auf dem Phone |
| **Probe auf dem Phone** | unverändert Sim | `label: iDriveSim Dez 2026` — Overlay nutzt gebündeltes `probe-f20-lab.json` (**0.4.5**) |
| **rhmi_getCapabilities** | **offen** | 3× `auto_capabilities_write_failed` + `LINK_FAULT`; `capabilities.json` weiterhin leer |
| **HU-Menü / RHMI** | **Blockiert** | Lab DESCRIPTION **~4119 B** **und** Minimal **~986 B** → jeweils **`setResource failed.`**; kein `rhmi_initialize` |

**Fahrzeugdaten:** Mit **0.4.5** deutlicher Sprung: statt **4** Kernfelder (Vormittag) liefert der F20 für **179** Kit-Property-Namen echte JSON-Lesungen — u. a. **Klima**, **Navigation/GPS**, **Motor**, **37× driving.*** (inkl. `driving.speedActual`), **17× sensors.***. **85** Katalog-Slots blieben in der UI **UNKNOWN** (kein erstes Event in der kurzen Session ~44 s).

Vormittag (**0.4.4**): nur **4× RESPONSE** — siehe §3.

---

## 2. RHMI — DESCRIPTION und HU-Spinner

```mermaid
sequenceDiagram
    participant PH as iDriveLab
    participant HU as F20 HU

    PH->>HU: am_create / am_registerApp
    PH->>HU: rhmi_create → Handle 21
    PH->>HU: rhmi_setResource (DESCRIPTION, ~4 KiB)
    HU-->>PH: _result_rhmi_setResource exceptionText=setResource failed.
    Note over PH: labRhmiReady=false
    HU->>PH: am_onAppEvent (App-Start)
    PH->>PH: LAB_DIAG hu_menu_blocked
```

- Gleicher Fehler über **0.4.2 → 0.4.5** (Lab mit/ohne `focusEvent`, ohne `imageModel` am `entryButton`).
- **0.4.5** (`080626`): nach Lab-Ablehnung **`LAB_DIAG rhmi_description_fallback`** → zweites `rhmi_setResource` (Minimal) → **ebenfalls** `setResource failed.` — Problem liegt nicht nur an der großen Lab-XML.
- **AM** (`am_registerApp`) in früheren Läufen ok; in `080626` kein `am_onAppEvent` (kein Menü-Tap in der Aufzeichnung).
- Referenz AAIdrive: **IMAGEDB/TEXTDB**, `rhmi_setResourceCached`, signierte Car-App-Pakete — analysiert in [DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION.md](../DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION.md); Feld-Erfolg iDriveLab offen (**A-2026-189** / **C-POST-RHMI-002**).

---

## 3. CDS — Liste und Vergleich 15.12.

| Lauf | App | Abonniert | DISTINCT `onPropertyChanged` | RESPONSE | PLACEHOLDER |
|------|-----|-----------|------------------------------|----------|-------------|
| **16.12.** `080626` | **0.4.5** | **264** | **179** | **179** | **0** |
| **16.12.** 075256 / 075640 | 0.4.4 | **4** | **4** | **4** | **0** |
| **15.12.** `153319` | 0.3.48 | **31** | **29** | **4** | **25** |

**0.4.5 Overlay:** Sim-Probe auf dem Gerät, aber `cds_probe_f20_lab_overlay` lädt Kit-Katalog aus Asset/Dist-Probe.

**RESPONSE nach Domäne (`080626`, Auszug):** entertainment **43**, driving **37**, navigation **27**, sensors **17**, controls **15**, climate **9**, engine **6**, hmi **6**, vehicle **2**, …

Beispiele mit Lesung (Status `080920Z`): `climate.driverSettings` (22 °C), `engine.RPMSpeed`, `navigation.GPSPosition`, `sensors.fuel`, `driving.speedActual`.

---

## 4. Capabilities — warum leer

**0.4.5** sendet `rhmi_getCapabilities` mit **3 Retries** (`auto_capabilities_write_failed`, Versuche 1–3). Jeder Versuch korreliert mit `LINK_FAULT` / **„Schreiben fehlgeschlagen“** unmittelbar nach SAS — **bevor** der große CDS-Subscribe startet.

In `080626` gibt es **keinen** Wire-Eintrag `rhmi_getCapabilities`; `capabilities.json` bleibt leer. CDS-Subscribe (**264** Frames) und RHMI laufen in derselben Session — der Socket ist prinzipiell nutzbar, aber der **frühe** Schreibslot nach Login ist instabil.

**Offen (P0):** Capabilities **nach** abgeschlossenem CDS-Batch oder eigenem Delay senden; ggf. nicht parallel zu `cds_create`.

---

## 5. Maßnahmen — Stand nach **0.4.5** / `080626`

| Prio | Maßnahme | Status |
|------|----------|--------|
| **P1** | **CDS-Overlay** (F20 + Sim-Probe) | **✅ Feld** — 264 Subscribe, 179 RESPONSE |
| **P0** | Capabilities Retry + `LAB_DIAG` | **Teil** — Retries loggen, HU-Antwort fehlt (Write-Fail) |
| **P0** | RHMI Lab → Minimal-Fallback | **Teil** — Fallback feuert, **beide** DESCRIPTION abgelehnt |
| **P0** | Capabilities **nach** CDS (Scheduling) | **offen** |
| **P0** | RHMI: AAIdrive-Car-App / IMAGEDB / `setResourceCached` | **offen** |
| **P2** | **F20-Labor-Probe holen** auf Gerät (optional) | Overlay reicht für CDS; sinnvoll für reproduzierbare Probe-Datei |

---

## 6. Repro / Triage (Host)

```bash
# 0.4.5 Referenz-Session
rg 'LAB_DIAG|setResource failed|rhmi_description_fallback|auto_capabilities' \
  ~/idrive-lab/inbox/session-20261216-080626/events.jsonl

wc -l ~/idrive-lab/inbox/session-20261216-080626/cds.jsonl
# → ~940 Zeilen, 1570 events.jsonl

python3 - <<'PY'
import json
from collections import Counter
p="/home/martin/idrive-lab/inbox/session-20261216-080626/cds.jsonl"
oc=Counter()
with open(p) as f:
    for line in f:
        o=json.loads(line)
        if o.get("name")!="cds_onPropertyChangedEvent": continue
        sem=o.get("semantic") or {}
        oc[sem.get("outcome")]+=1
print("outcomes:", dict(oc))
PY
```

**Nächster Feldschritt:** längere Session (85 UNKNOWN → RESPONSE?), **HU-Menü-Tap** mit RHMI-Fix-Build, Capabilities nach CDS-Scheduling; AAIdrive-Parallellauf zum XML-Vergleich.