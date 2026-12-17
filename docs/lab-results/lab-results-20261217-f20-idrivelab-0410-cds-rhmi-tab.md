# F20 Feldlauf 17.12.2026 — iDriveLab 0.4.10 (CDS einmalig, RHMI-Tab)

**Zweck:** Erste Fahrt mit **0.4.10 (62)**: CDS-**Einmallese** (kein Dauer-Subscribe) und RHMI-Feldexperimente über den neuen Tab. Evidence auf dem Research-Host; Kurzfassung hier.

**Technology-audit:** [A-2026-189](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/f20-idfrivelab-post-sas-cds-2026-12) (ergänzt 17.12.). Vorgänger: [lab-results-20261216-f20-idrivelab-044-hu-menu-cds.md](lab-results-20261216-f20-idrivelab-044-hu-menu-cds.md).

**Gerät:** OnePlus **CPH2581** (7T), **myBMW**-Tunnel **`127.0.0.1:4007`**, `linkProfile` **vehicle-bmw**. SAS **6774 B**, SHA **`b512116d5a65f0fc`** — wie 15./16.12.

| Session | Dauer (UTC) | Schwerpunkt |
|---------|-------------|-------------|
| **`session-20261217-074424`** | 07:44:24 → 07:49:32 (~5 min) | CDS **sequentiell** 264 Properties, **167× RESPONSE** |
| **`session-20261217-075232`** | ab 07:52:33 (kurz) | RHMI-Tab: **4× `rhmi_blocked`**, **kein** Etch-RHMI |
| **`session-20261217-080345`** | ab 08:03:54 | RHMI-Tab **Minimal**: volle Kette → **`setResource failed.`** |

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
| **RHMI Minimal (W1-B)** | **HU lehnt Upload ab** | `080345`: `checkResource` Miss → `setResource failed.` (**930 B**, sha256 `b7224f4f…`) |
| **Digest / Autorisierung** | **FIELD STRONG** (nicht FORMAL) | Gleicher HU-Text wie 16.12.; jetzt mit `rhmi_experiment_bundle` + `rhmi_check_result cached=false` — noch **kein** OEM-multimedia-A-Paar |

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

## 4. RHMI Minimal — W1-B (`080345`)

Auslöser: RHMI-Tab, Bündel **LAB_MINIMAL**, `trigger` `rhmi_tab` / `rhmi_tab_menu`.

| Schritt | Ergebnis |
|---------|----------|
| `LAB_DIAG` `rhmi_experiment_bundle` | `mode=LAB_MINIMAL`, **930 B**, `descriptionSha256=b7224f4f962565b9…` |
| `rhmi_create` | Handle **21** |
| `rhmi_checkResource` (DESCRIPTION) | **`cached=false`** (`rhmi_check_result`) |
| `rhmi_setResource` | HU: **`setResource failed.`** → `rhmi_bootstrap_failed` |
| Folge-Versuche (~08:04) | `rhmi_create` → Exception **„RHMI application was already connected.“** (Handle noch belegt) |

Damit ist **Experiment B** (eigene DESCRIPTION unter Lab-SAS) auf dem F20 **durchgelaufen**; Ergebnis **scheitert am Upload**, nicht an fehlendem `rhmi_create`. Das bestätigt den 16.12.-Befund für Minimal-XML und stützt die **Ressourcen-Autorisierung** (kein Digest in Lab-`sas-app.p7b` für diese Bytes). **Experiment A** (multimedia-P7B + OEM-Bytes, ggf. separater Etch) bleibt offen.

```bash
rg 'rhmi_experiment_bundle|rhmi_check_result|rhmi_set_result|setResource failed|already connected' \
  ~/idrive-lab/inbox/session-20261217-080345/events.jsonl
```

---

## 5. Epistemik (RHMI)

| Aussage | Nach diesem Tag |
|---------|-----------------|
| Lab-/Minimal-XML `setResource` abgelehnt | **FIELD FACT** (16.12. + **17.12.** `080345` mit Check-Miss) |
| Digest ∉ Lab-Zertifikat erklärt Ablehnung | **FIELD STRONG** — formaler SHA∈Cert-Beweis weiter **W0 Desk** |
| `rhmi_blocked` ohne Wire | **FIELD FACT** (`075232`) |

---

## 6. Nächste Schritte (operator)

1. Nach fehlgeschlagenem RHMI **neue Verbindung** oder App-Neustart vor Retry (sonst `already connected`).
2. **W0/W1-A:** Desk-Matrix + ggf. kontrolliertes OEM-Resource-Paar (multimedia) — separates Konzept.
3. Session senden; Triage:
   ```bash
   rg 'rhmi_experiment_bundle|rhmi_check_result|rhmi_set_result|rhmi_initialize_result|setResource failed' \
     ~/idrive-lab/inbox/session-*/events.jsonl
   ```
3. **W0 Desk:** `python3 tools/rhmi-digest-matrix.py` mit lokalen `.p7b` + XML (siehe [DEVELOPER-RHMI-EXPERIMENTS.md](../DEVELOPER-RHMI-EXPERIMENTS.md)).

---

## 7. Repro (Host)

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

---

## 6. Property-Referenz (Repo)

`session-20261217-074424/cds.jsonl` liegt unter **`docs/examples/reference-sessions/`** (mit `metadata.json`). Regenerieren:

```bash
python3 scripts/sync-cds-catalog-from-kit.py
python3 scripts/test_cds_reference.py
```

Ergebnis in [DEVELOPER-CDS-PROPERTY-REFERENCE.md](../DEVELOPER-CDS-PROPERTY-REFERENCE.md): **181** Properties mit **RESPONSE** (vorher **179** nur aus `080626`); neu belegt **`vehicle.fasStatus`** (ident **746**, VALUE, Beispiel redigiert). Einmal-Lesen liefert **13** Namen weniger als der Subscribe-Lauf `080626` (u. a. `communication.*`, `sensors.doors` nur dort).
```