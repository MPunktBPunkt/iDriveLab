# F20 Feldlauf 17.12.2026 — iDriveLab 0.4.10 (CDS einmalig, RHMI-Tab)

**Zweck:** Erste Fahrt mit **0.4.10 (62)**: CDS-**Einmallese** (kein Dauer-Subscribe) und RHMI-Feldexperimente über den neuen Tab. Evidence auf dem Research-Host; Kurzfassung hier.

**Technology-audit:** [A-2026-189](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/f20-idfrivelab-post-sas-cds-2026-12) (ergänzt 17.12.). Vorgänger: [lab-results-20261216-f20-idrivelab-044-hu-menu-cds.md](lab-results-20261216-f20-idrivelab-044-hu-menu-cds.md).

**Gerät:** OnePlus **CPH2581** (7T), **myBMW**-Tunnel **`127.0.0.1:4007`**, `linkProfile` **vehicle-bmw**. SAS **6774 B**, SHA **`b512116d5a65f0fc`** — wie 15./16.12.

| Session | Dauer (UTC) | Schwerpunkt |
|---------|-------------|-------------|
| **`session-20261217-074424`** | 07:44:24 → 07:49:32 (~5 min) | CDS **sequentiell** 264 Properties, **167× RESPONSE** |
| **`session-20261217-075232`** | ab 07:52:33 (kurz) | RHMI-Tab: **4× `rhmi_blocked`**, **kein** Etch-RHMI |

Status-Snapshots (Upload): `status-20261217-075230Z.json`, `075246Z.json`, `075418Z.json`.

---

## 1. Kurzfassung

| Bereich | Ergebnis | Beleg |
|---------|----------|--------|
| **SAS** | **OK** | beide Sessions `_result_sas_login` accepted |
| **CDS einmalig (0.4.10)** | **OK, breit** | `074424`: `cds_probe_sequential_start` **264** Namen; **167** DISTINCT Properties mit **RESPONSE** in `cds.jsonl` |
| **CDS Subscribe (Dauer)** | **nicht in diesem Lauf** | Kein Massen-`cds_addPropertyChangedEventHandler` wie `080626` |
| **Capabilities** | **leer** | `capabilities.json` weiterhin `UNKNOWN`; **0×** `rhmi_getCapabilities` in `074424` |
| **RHMI Etch** | **kein Wire** am 17.12. | `rhmi/events.jsonl` leer; `075232` endet lokal mit **`rhmi_blocked`** |
| **Digest-Hypothese** | **unverändert OPEN** | Kein `rhmi_setResource` / `rhmi_check_result` in diesen Uploads — W1-B (Minimal/Import) noch nicht gefahren |

---

## 2. CDS — sequentielle Einmallese (`074424`)

Auslöser: `LAB_DIAG` `cds_probe_sequential_start` mit `propertyCount=264`, `staggerMs=150`, `waitMs=2500` (Probe **probe-f20-lab.json** / F20-Overlay).

| Metrik | Wert |
|--------|------|
| `cds_onPropertyChangedEvent` mit **RESPONSE** | **167** |
| Domänen (Auszug) | entertainment **40**, driving **36**, navigation **26**, sensors **15**, controls **14**, climate **9**, engine **6**, … |
| Beispiele | `rhmi.lumValues` (JSON-HU-State), entertainment-RHMI-Metadaten, driving/navigation wie 16.12. |

**Vergleich:**

| Lauf | Modus | RESPONSE (distinct) |
|------|--------|---------------------|
| **17.12.** `074424` | **Einmalig** 0.4.10 | **167** / 264 versucht |
| **16.12.** `080626` | Subscribe 0.4.5 | **179** |
| **16.12.** `075256` | Subscribe 0.4.4 (kurz) | **4** |

Die Einmallese liefert am selben F20 **vergleichbare Breite** wie der große Subscribe-Lauf vom Vortag, ohne dauerhafte Handler auf dem Phone — Ziel der 0.4.8/0.4.9-Änderung **im Feld bestätigt**.

**Status-JSON:** Während des langen CDS-Laufs zeigen hochgeladene Status-Snapshots oft **UNKNOWN** in `registerSummary` (UI nicht nachgezogen); maßgeblich ist **`cds.jsonl`** der Session.

---

## 3. RHMI-Tab (`075232`)

Nach SAS (**07:52:34**) vier Versuche innerhalb ~35 s:

```
LAB_DIAG  step=rhmi_blocked  reason=Ressourcen oder Statusbild ungültig
```

- **Kein** `rhmi_create`, **kein** `rhmi_checkResource`, **kein** `setResource failed` — Abbruch **vor** dem Etch-Pfad.
- Typisch für Modus **Authorized** ohne lokales **`assets/rhmi-authorized/`** im APK (0.4.10-Design) oder Fehler beim Vorbereiten des Bundles.
- **W1-Diskriminator** (Minimal/Lab-XML auf die HU) wurde in diesen Uploads **nicht** ausgeführt.

`liveTail` im Status **`075418Z`** spiegelt dieselben vier `rhmi_blocked`-Zeilen.

---

## 4. Epistemik (RHMI)

| Aussage | Nach diesem Tag |
|---------|-----------------|
| Lab-XML wird von F20 per `setResource` abgelehnt | weiter **FIELD FACT** (16.12.), hier **nicht retestiert** |
| Digest-Mismatch erklärt Ablehnung für `lab.idrive.console` | weiter **HYPOTHESIS** — bitte **RHMI-Tab → Minimal** + Bootstrap, dann `rhmi_check_result` / `rhmi_set_result` in Session prüfen |
| `rhmi_blocked` ohne Wire | **FIELD FACT** (17.12., Authorized-Pfad ohne Bundle) |

---

## 5. Nächste Schritte (operator)

1. **RHMI-Tab:** Bündel **Minimal** oder **Lab XML** wählen → **Bootstrap starten** (AM optional separat **Menüeintrag**).
2. Session senden; Triage:
   ```bash
   rg 'rhmi_experiment_bundle|rhmi_check_result|rhmi_set_result|rhmi_initialize_result|setResource failed' \
     ~/idrive-lab/inbox/session-*/events.jsonl
   ```
3. **W0 Desk:** `python3 tools/rhmi-digest-matrix.py` mit lokalen `.p7b` + XML (siehe [DEVELOPER-RHMI-EXPERIMENTS.md](../DEVELOPER-RHMI-EXPERIMENTS.md)).

---

## 6. Repro (Host)

```bash
# CDS
python3 - <<'PY'
import json
from collections import Counter
p="/home/martin/idrive-lab/inbox/session-20261217-074424/cds.jsonl"
oc=Counter()
for line in open(p):
    o=json.loads(line)
    if o.get("name")!="cds_onPropertyChangedEvent": continue
    oc[(o.get("semantic") or {}).get("outcome")]+=1
print("outcomes:", dict(oc))
PY

# RHMI lokal
rg 'rhmi_blocked|rhmi_' ~/idrive-lab/inbox/session-20261217-075232/events.jsonl
wc -l ~/idrive-lab/inbox/session-20261217-074424/rhmi/events.jsonl
```