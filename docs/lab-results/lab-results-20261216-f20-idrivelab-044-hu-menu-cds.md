# F20 Feldlauf 16.12.2026 — HU-Menü (RHMI), CDS, 0.4.4 LAB_DIAG

**Zweck:** Auswertung der Sessions nach **0.4.4** (HU-Menü-Diagnose, `focusEvent`, `rhmi_triggerEvent`). Evidence: `~/idrive-lab/inbox/session-20261216-*`, Status `status-20261216-075623Z.json`.

**Technology-audit:** [A-2026-189](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/f20-idfrivelab-post-sas-cds-2026-12) (Post-SAS CDS/RHMI). Vorgänger: [lab-results-20261215-f20-authenticated-audit.md](lab-results-20261215-f20-authenticated-audit.md).

**App-Stand Sessions:** **0.4.2** (`074522`) und **0.4.4** (`075256`, `075640`). Transport: `vehicle-bmw`, Peer `myBMW-Tunnel 127.0.0.1:4007`, SAS **AUTHENTICATED** (Kit-Merge **6774 B**, SHA `b512116d5a65f0fc`).

| Session | Schwerpunkt |
|---------|-------------|
| `session-20261216-073950` | 0.4.2, Cert-Probes, RHMI `setResource failed` |
| `session-20261216-074522` | 0.4.2, SAS + CDS (4 Register), Menü-Tap ohne RHMI-Reply |
| `session-20261216-075256` | **0.4.4**, CDS-Live, Auto-HU-Menü, **`LAB_DIAG` `hu_menu_blocked`** nach `am_onAppEvent` |
| `session-20261216-075640` | **0.4.4**, erneuter Lauf, gleicher RHMI-Fehler |

---

## 1. Kurzfassung

| Bereich | Status | Beleg |
|---------|--------|--------|
| **SAS** | **OK** | Wiederholbar wie 15.12.; `sas_login` accepted |
| **CDS Live** | **OK, schmal** | Nur **4** Properties abonniert; **4× RESPONSE** (keine neuen Felder vs. Audit) |
| **Probe auf dem Phone** | **Sim-4er** | Status/Probe: `label: iDriveSim Dez 2026` — nicht F20-Labor-Katalog |
| **rhmi_getCapabilities** | **Fehlt in Session** | `capabilities.json` leer; kein Wire-Eintrag — siehe §4 |
| **HU-Menü / RHMI** | **Blockiert** | `_result_rhmi_setResource` → **`setResource failed.`** (DESCRIPTION **~4135 B**); `labRhmiReady=false` → **0.4.4** loggt `hu_menu_blocked` |

**Fahrzeugdaten:** Kein CDS-Breitenfortschritt gegenüber dem bekannten **4er-Kern** (`vehicle.language`, `vehicle.country`, `driving.speedActual`, `sensors.temperatureExterior`). Live-Werte (z. B. Speed ~84 km/h in Status 075623Z) bestätigen den Stream, nicht neue Property-Namen.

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

- Gleicher Fehler in **0.4.2** und **0.4.4** (mit und ohne `<focusEvent>` in DESCRIPTION).
- **AM** (`am_registerApp`) erfolgreich — HU listet **iDriveLab**; Klick löst `am_onAppEvent` aus.
- Ohne akzeptierte DESCRIPTION folgt kein `rhmi_initialize` → kein `rhmi_triggerEvent` / `rhmi_ackActionEvent` → gelber Kreis bleibt erklärbar.
- Referenz AAIdrive: zusätzlich **IMAGEDB/TEXTDB** und oft `rhmi_setResourceCached`; Lab-XML referenziert `raImageModel` am `entryButton` ohne IMAGEDB — Verdacht für Parser/Ablehnung (siehe Maßnahmen **0.4.5**).

---

## 3. CDS — Liste und Vergleich 15.12.

| Lauf | Abonniert (`cds_getPropertyAsync`) | RESPONSE | PLACEHOLDER / sonst |
|------|-------------------------------------|----------|---------------------|
| **16.12.** 075256 / 075640 | **4** (Sim-Probe) | **4** | — |
| **15.12.** `session-20261215-153319` | **31** | **4** | **25× PLACEHOLDER** |

Ursache schmaler Liste: `probe.json` entspricht **`docs/examples/probe.example.json`** (explizit 4 Register), nicht **`probe-f20-lab.json`** (`cdsUseFullCatalog: true`, ~264 Kit-Namen).

---

## 4. Capabilities — warum leer

Auto-Daten ruft `requestCapabilitiesInternal()` auf, aber in `075256` steht unmittelbar nach SAS:

- `LINK_FAULT` / **„Schreiben fehlgeschlagen“** (~1 s nach Login)
- danach erst `cds_create` — **kein** `rhmi_getCapabilities` in `events.jsonl`

Folge: `capabilities.json` bleibt „Awaiting _result_rhmi_getCapabilities“. Das ist ein **App-/Socket-Timing**-Thema, kein HU-Verweigerer.

---

## 5. Abgeleitete Maßnahmen (Umsetzung **0.4.5**)

| Prio | Maßnahme | Ziel |
|------|----------|------|
| **P0** | RHMI: `imageModel` am `entryButton` entfernen; bei `setResource failed` **Fallback** auf `rhmi_minimal_description.xml` + `LAB_DIAG rhmi_description_fallback` | Erstes HU-akzeptiertes DESCRIPTION auf dem F20 |
| **P0** | Nach AUTH: **Capabilities** mit Retry (Backoff), `LAB_DIAG` bei Write-Fail | `capabilities.json` mit ~176 Keys wie AAIdrive |
| **P1** | `vehicle-bmw` + Sim-Probe: **CDS-Overlay** aus gebündeltem `probe-f20-lab.json` (voller Katalog) ohne lokale `probe.json` zu überschreiben | Feldmessung PLACEHOLDER/RESPONSE über ~264 Namen |
| **P1** | UI-Hinweis: **F20-Labor-Probe holen** wenn Sim-Label auf F20 erkannt | Operator-Fehler vermeiden |
| **P2** | AAIdrive-Car-App XML/IMAGEDB gegen Lab-DESCRIPTION diffen; optional `rhmi_setResourceCached` | Strukturelle RHMI-Parität (**A-2026-189** / **C-POST-RHMI-002**) |

---

## 6. Repro / Triage (Host)

```bash
rg 'LAB_DIAG|am_onAppEvent|setResource failed|rhmi_getCapabilities|LINK_FAULT' \
  ~/idrive-lab/inbox/session-20261216-075256/events.jsonl

python3 - <<'PY'
import json
from collections import Counter
p="~/idrive-lab/inbox/session-20261216-075256/cds.jsonl".replace("~","/home/martin")
props=Counter()
with open(p) as f:
    for line in f:
        o=json.loads(line)
        if o.get("name")!="cds_onPropertyChangedEvent": continue
        sem=o.get("semantic") or {}
        props[(sem.get("propertyName"), sem.get("outcome"))]+=1
print(props)
PY
```

**Nächster Feldschritt:** **0.4.5** installieren → eine Session mit Auto-Daten + HU-Menü-Tap → **Senden**; prüfen: `rhmi_getCapabilities` im Wire, CDS-Subscribe-Zahl ≫ 4, ggf. `_result_rhmi_setResource` ohne Exception oder Fallback-Minimalpfad.