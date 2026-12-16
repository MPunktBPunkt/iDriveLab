# Feld — F20 Daten & HU nach SAS

Stand: **16. Dezember 2026** · App **0.4.4**

Nach **AUTHENTICATED** am myBMW-Tunnel liest iDriveLab **CDS** und optional **RHMI Capabilities**; optional erscheint ein **HU-Lab-Menü**.

## Was am F20 belegt ist

| Mechanismus | Inhalt | Zyklisch? |
|-------------|--------|-----------|
| **`rhmi_getCapabilities`** | ~176 RHMI-Merkmale → `capabilities.json` | Einmal pro Anfrage (Auto-Daten kann anstoßen) |
| **CDS Subscribe** | JSON-Werte (`vehicle.language`, `driving.speedActual`, …) | Ja — `cds_onPropertyChangedEvent`, Intervall aus `probe.json` |
| **AM + RHMI** | Eintrag „iDriveLab“, Screens per DESCRIPTION | Kein Tacho-Widget in der Medienleiste |

Viele CDS-Slots liefern **PLACEHOLDER**, bis `ident` in der Probe stimmt — siehe Audit **A-2026-189**.

## CDS-`ident`

HU erwartet numerischen **`ident`** pro Property — vollständige Liste wie **AAIdrive** aus `IDriveConnectKit/CDSProperty.kt`: `docs/examples/cds-property-catalog.json` (in App + `~/idrive-lab/dist/`). Labor-Probe **`probe-f20-lab.json`** setzt `cdsUseFullCatalog: true` (264 Keys, ohne **VIN**). Matrix: [DEVELOPER-CDS-PROPERTY-REFERENCE.md](DEVELOPER-CDS-PROPERTY-REFERENCE.md).

## Operator-Ablauf

1. Tab **Lab**: **myBMW-Tunnel**, **Auto verbinden** + **Auto-Anmelden** + **Auto-Daten** (Defaults meist an).
2. Optional: **Host** → F20-Labor-Probe holen.
3. Nach grünem **AUTHENTICATED**: Werte unter Tab **Daten**; optional **Auto-HU-Menü** für HU-Eintrag.
4. Session **Senden** → `cds.jsonl`, `events.jsonl`, `rhmi/events.jsonl` auf dem Research-Host.

**Nicht** erneut **Anmelden** tippen nach erfolgreichem Auto-SAS (HU **rejected**). Siehe [LAB-ADB.md](LAB-ADB.md).

Manuell: Tab **Daten** → Register abfragen; Capabilities-Button dort.

## Grenzen

- Kein vollständiger Sensor-Dump ohne `ident`-Recherche.
- Capabilities vor SAS: *param handle invalid* normal.
- HU-Menü öffnen: auf **0.4.1** blockiert (setResource/204); mit **0.4.2** erneut im Feld prüfen.

## Verweise

- [lab-results/lab-results-20261216-f20-idrivelab-044-hu-menu-cds.md](lab-results/lab-results-20261216-f20-idrivelab-044-hu-menu-cds.md) (**0.4.4** HU-Menü / CDS 16.12.2026)
- [lab-results/lab-results-20261215-f20-authenticated-audit.md](lab-results/lab-results-20261215-f20-authenticated-audit.md)
- [lab-results/lab-results-20261215-f20-idrivelab-046-authenticated.md](lab-results/lab-results-20261215-f20-idrivelab-046-authenticated.md) (erster SAS-Erfolg)
- Transport: [LAB-TRANSPORT-TUNNEL.md](LAB-TRANSPORT-TUNNEL.md)
- [archive/F20-FIRST-DRIVE.md](archive/F20-FIRST-DRIVE.md) (historische Checkliste)