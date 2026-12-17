# RHMI-Feldexperimente (W0–W2)

Stand: **17.12.2026**. Epistemik: [DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION.md](DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION.md). App-UI: Tab **RHMI**.

## Evidenzstufen (verbindlich)

| Aussage | Stufe |
|---------|--------|
| `checkResource` ≠ `verifyResource` ≠ `setResource` | **Desk FACT** (Audit checkresource-2026-11-17) |
| `checkResource(true)` → kein `setResource` für diesen Typ | **Desk + Feld** (B3 / AAIdrive Music) |
| Ressourcen über `SAS.Digests.*` (SHA-256) autorisiert | **Desk STRONG** (Doku + Code) |
| iDriveLab DESCRIPTION `setResource failed` (0.4.4–0.4.5) | **FIELD FACT** (C-POST-RHMI-005) |
| Abgelehnt weil Digest ∉ Zertifikat der SAS-Session | **HYPOTHESIS** — erst nach W0+W1 schließen |
| `smartthings.p7b` erklärt allein die Lab-Ablehnung | **HYPOTHESIS** — SAS-Slot und RHMI-Slot sind zu trennen |
| Runtime-UI ohne eigene XML (OEM-Hülle + `setData`) | **STRONG** (AAIdrive-Code + Feldmuster), eigener F20-iDriveLab-Lauf **OPEN** |

## W0 — Desk (vor F20)

Tool im Repo:

```bash
python3 tools/rhmi-digest-matrix.py \
  --cert ~/idrive-lab/dist/sas-app-multimedia-bmw.p7b \
  --description ~/projects/AAIdrive/app/src/main/assets/carapplications/multimedia/rhmi/ui_description.xml \
  --imagedb ~/projects/AAIdrive/app/src/main/assets/carapplications/multimedia/rhmi/bmw/images.zip \
  --textdb ~/projects/AAIdrive/app/src/main/assets/carapplications/multimedia/rhmi/bmw/texts.zip

python3 tools/rhmi-digest-matrix.py \
  --cert ~/idrive-lab/dist/sas-app.p7b \
  --description app/src/main/assets/lab/rhmi_minimal_description.xml
```

Ergebnis interpretieren:

- `in SAS.Digests.RHMIDescriptions: YES` → Digest-Konsistenz für dieses **Cert+Ressource**-Paar am Schreibtisch.
- `NO` → Upload würde bei durchgesetzter `verifyResource` scheitern (unabhängig von Cache).
- **Kein PKCS#7 ins Git.**

## W1 — Feld (eine Session, RHMI-Tab)

Voraussetzung: **AUTHENTICATED**, Aufnahme an.

| Schritt | A (Referenz-Bytes) | B (eigene Bytes) |
|---------|-------------------|------------------|
| Bündel | ggf. später: multimedia-Bytes + passendes SAS (separates Etch — **noch nicht** in App) | Tab: **Minimal** / **Import** / **Lab XML** |
| Aktion | **Bootstrap starten** | gleich |
| Log | `LAB_DIAG` `rhmi_check_result`, `rhmi_set_result`, `rhmi_initialize_result` | gleich |

**Diskriminator:**

- A ok, B fail → **Digest-/Autorisierung** wahrscheinlich.
- beide fail → Slot, Metadata, Session, Timing.
- beide ok → Hypothese überarbeiten.

Aktuell (0.4.9): Haupt-SAS bleibt Lab-`sas-app.p7b`; W1-B mit Minimal/Import ist **ohne multimedia-SAS** — testet weiterhin „eigene XML unter Lab-SAS“ (Hypothese schärfen, nicht volles A-Paar).

## W2 — Runtime-OEM-Hülle (nach W1)

Wenn Cache-Hit auf OEM-DESCRIPTION möglich ist (wie AAIdrive Musik):

1. `rhmi_initialize` + Handler
2. Fokus/State wie [DEVELOPER-RHMI-GRAPHICS.md](DEVELOPER-RHMI-GRAPHICS.md)
3. Eigenes Menü nur über **`rhmi_setData` / Actions** — keine zweite DESCRIPTION.

## App: Tab RHMI

| Funktion | Zweck |
|----------|--------|
| Bündel **Authorized / Lab / Minimal / Import** | DESCRIPTION-Quelle wählen |
| **XML importieren** | `files/rhmi/imported/description.xml` |
| **Bootstrap starten** | Volle Kette check → set → initialize |
| **Menüeintrag** | `am_create` / `am_registerApp` (wenn RHMI schon ready; sonst voller Pfad) |
| Schalter **AM+Menü** | AM automatisch im selben Lauf wie Bootstrap |
| Log-Zeilen | Spiegel der letzten `LAB_DIAG`-Schritte |

Auto-HU-Menü (Lab-Tab) nutzt weiter **Authorized** am Fahrzeug bzw. **Lab XML** am Sim — unabhängig vom RHMI-Tab.

## Session-Triage

```bash
rg 'rhmi_experiment_bundle|rhmi_check_result|rhmi_set_result|rhmi_initialize_result' session-*/events.jsonl
```

Neue `LAB_DIAG`-Steps: siehe [DEVELOPER-SESSION-FORMAT.md](DEVELOPER-SESSION-FORMAT.md).