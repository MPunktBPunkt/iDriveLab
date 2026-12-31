# F20 Screen Mirroring — Developer-Evidenz (vier Ebenen)

**Stand:** 31.12.2026 · **Evidence:** [A-2026-198](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/f20-rhmi-deep-audit-2026-12) · **Add-on source:** [A-2026-199](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/idriveconnectaddons-screenmirror-desk-2026-12) (Upstream `IDriveConnectAddons` **`270032d`**, Klon `/home/martin/projects/IDriveConnectAddons`) · Desk-Review [lab-results-20261231-idriveconnectaddons-screenmirror-desk-review.md](../lab-results/lab-results-20261231-idriveconnectaddons-screenmirror-desk-review.md)

Dieses Dokument ist die **normative Developer-Zusammenfassung** für Connected-Drive-/Add-on-**Screen Mirroring** am F20. Es ersetzt keine historischen Lab-Reports (§19 Konsolidierungsauftrag).

## App-Trennung

| App | Package / Identität | Rolle |
|-----|---------------------|--------|
| **AAIdrive labdbg** | `me.hufman.androidautoidrive.labdbg` | F20 Wire-Captures 30.12. (`005`, `143542`, `161427`, `161554`, …) |
| **iDrive Basic** | `lab.idrive.basic` | Eigene RHMI-Forschung (`id5-mirror-lab`, Cover **456**, PiDrive) |
| **Add-on (Wire)** | `io.bimmergestalt.idriveconnectaddons.screenmirror` | CDS/Mirror-UI; nicht mit Basic vermischen |

Ein **labdbg-Capture** beweist **nicht** automatisch ein **Basic**-Produktverhalten.

---

## Vier Ebenen (nicht zusammenziehen)

| Ebene | Beispiel | Klasse (typisch) |
|-------|----------|------------------|
| **1 — F20-CDS** | `visibleContext=50062`, `menuTitle=Screen Mirroring`, `appType=4` | **F20-MEASURED** |
| **2 — RHMI Control-/Status-Shell** | Handle **26**, Modelle **511/512/513/563**, `triggerEvent` | **F20-MEASURED** (Kontextabhängig) |
| **3 — Frame-Transport** | `IMAGEDATA` / große Binary-Payload / Frame-Korrelation Telefon↔HU | **UNKNOWN** (`mirror.frame.transport`) |
| **4 — Sichtbares Ergebnis** | Operator sieht Live-Spiegelbild | **HUMAN-OBSERVED** (kein Wire-Proof) |

**Verbotene Kurzform:** „Screen Mirroring funktioniert“ als einzelner Claim — mindestens eine der Ebenen 3–4 bleibt offen oder ist nur Human-beobachtet.

---

## Bewiesen (F20-MEASURED, A-2026-198)

- CDS-Kontext **50062** / Menütitel *Screen Mirroring* in Mirror-Captures (**143542**, **161427**).
- RHMI-Handle **26** ist **real und aktiv** (auch in Musik-Captures als `triggerEvent` — **ohne** Mirror-`setData`).
- **161427:** einmalige Burst auf Handle 26 — Modelle **511**, **512**, **513**, **563** (+ `triggerEvent`); Permission-/Not-Ready-Texte analog **143542**.
- **REJECTED:** pauschale Aussage „Handle 26 fehlt“.
- Research-Logger (**252342d**) kann **binäre RHMI-Bildpayloads** erfassen (**161554:** 194× `BINARY_PAYLOAD`, 16 distinct Hashes, JPEG auf **456** bis ~16 700 B) — **Logger-Fähigkeit**, nicht „alle Mirror-Frames“.

## Nicht bewiesen / UNKNOWN

- Modell **531** als F20-Mirror-**Wire**-Modell (**SOURCE-DOCUMENTATION** Smartthings-Pfad; F20 **UNKNOWN**).
- Tatsächliche **Frame-Übertragung** über Handle 26 (keine korrelierten großen Mirror-JPEG-Serien in 143542/161427).
- **Frame-by-frame**-Korrelation Telefonbild ↔ HU-Bild.
- Vollständiger **End-to-End-Mirror-Transport** (`aaidrive.mirror.frame.transport` bleibt **UNKNOWN** in [capability-map.yaml](capability-map.yaml)).

---

## Fullscreen vs. Mirror vs. Basic Cover

| Begriff | Bedeutung |
|---------|-----------|
| **Screen Mirroring** | CDS + Handle-26-Shell (Ebenen 1–2); Transport Ebene 3 offen |
| **Model 531 / State 19 / FullImageView** | Aus Source/historischer Doku bekannt — **nicht** als F20-Mirror-Frame-Transport bewiesen |
| **Model 456** | ID5-**Cover** (Musik-Shell Handle 24) — **MEASURED**; ≠ Mirror-531 |
| **Basic Tab „Vollbild“ / `id5-mirror-lab`** | Eigenes Basic-Forschungsprofil — Plan [ID5-VOLLBILD-PLAN.md](ID5-VOLLBILD-PLAN.md), Konzept [ID5-MIRROR-LAB-PROFILE-CONCEPT.md](ID5-MIRROR-LAB-PROFILE-CONCEPT.md) |

---

## Model 515 / Spotify / AM (labdbg, Kurz)

- **MEASURED:** Spotify in **515** und `media_sessions` **ohne** `am_registerApp` (**005**, **161554**).
- **MEASURED:** `am_sync.registered` enthält in **161554** durchgehend **Audible**; `spotifyExcludedFromAm` wechselt in derselben Sekunde wie Spotify in **515** (**16:16:14Z**, `capture.jsonl` seq 114).
- **INFERENCE:** Model **515** = AM-App-Liste — **nicht** in MEASURED/FACT hochstufen.
- **AV:** **005** AV **MEASURED**; **161554** **0** AV-Events im Fenster — **kein** Schluss „Spotify nutzt nie AV“ (A-2026-192/193).

---

## Offene P0-Experimente

**MIRROR-PIPELINE-VERIFY** (A-2026-199): durchgängige Kausalkette **50062 → Handle 26 → MediaProjection → VirtualDisplay → JPEG → Modell 531 → Etch → Research Capture (`BINARY_PAYLOAD`, Hash/Frame-Stats) → HU sichtbar A→B→C** — nicht nur isolierte 531-Bytes.

- TA: [OPPORTUNITIES.md MIRROR-PIPELINE-VERIFY](https://github.com/MPunktBPunkt/technology-audit/blob/main/audits/idriveconnectaddons-screenmirror-desk-2026-12/OPPORTUNITIES.md)
- A-2026-198: [next-experiments.md § P0-1](https://github.com/MPunktBPunkt/technology-audit/blob/main/audits/f20-rhmi-deep-audit-2026-12/next-experiments.md)

**Add-on-Desk-Audit abgeschlossen;** F20-Transport bleibt **UNKNOWN** (Evidenztabelle in [lab-results-20261231-idriveconnectaddons-screenmirror-desk-review.md](../lab-results/lab-results-20261231-idriveconnectaddons-screenmirror-desk-review.md)).

## Querverweise

- Feldauswertungen: [lab-results-20261230-f20-aaidrive-screen-mirror-hu.md](../lab-results/lab-results-20261230-f20-aaidrive-screen-mirror-hu.md), […-screen-mirror-capture-161427.md](../lab-results/lab-results-20261230-f20-screen-mirror-capture-161427.md)
- Logger: [AAIDRIVE-RESEARCH-CAPTURE.md](AAIDRIVE-RESEARCH-CAPTURE.md), [lab-results-20261230-aaidrive-screen-mirror-logging-audit.md](../lab-results/lab-results-20261230-aaidrive-screen-mirror-logging-audit.md)
- Bundle-Index: [../examples/f20-field-20261230-aaidrive-hu-captures/README.md](../examples/f20-field-20261230-aaidrive-hu-captures/README.md)