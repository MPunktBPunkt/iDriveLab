# Feld — F20 Daten & HU nach SAS

Stand: **16. Dezember 2026** · App **0.4.5**

Nach **AUTHENTICATED** am myBMW-Tunnel liest iDriveLab **CDS** und optional **RHMI Capabilities**; optional erscheint ein **HU-Lab-Menü**.

## Was am F20 belegt ist

| Mechanismus | Inhalt | Stand Feld (`080626` / `074424`) |
|-------------|--------|------------------------|
| **`rhmi_getCapabilities`** | ~176 RHMI-Merkmale → `capabilities.json` | **offen** — 3× Schreibfehler nach SAS (`auto_capabilities_write_failed`) |
| **CDS Subscribe** | Kit-Katalog (**264** Namen mit Overlay) | **179× RESPONSE** (`080626`, Subscribe); **167×** Einmallese **17.12.** (`074424`); Matrix **181** merged — siehe [DEVELOPER-CDS-PROPERTY-REFERENCE.md](DEVELOPER-CDS-PROPERTY-REFERENCE.md) |
| **AM + RHMI** | Eintrag „iDriveLab“, Screens per DESCRIPTION | AM ok; **DESCRIPTION** (Lab + Minimal) **abgelehnt** |

Mit **`probe-f20-lab.json`** / **0.4.5 Overlay** und Kit-**`ident`**s liefert der F20 weit mehr als den früheren **4er-Kern** — PLACEHOLDER in `080626` **0**. Ältere Läufe ohne vollen Katalog: Audit **A-2026-189**.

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
- HU-Menü öffnen: **setResource failed** (0.4.1–**0.4.5**); RHMI-Parität zu AAIdrive offen.

## Verweise

- Verbindungsarchitektur (myBMW hält BT, App nutzt TCP): [DEVELOPER-BLUETOOTH-MYBMW-AAIDRIVE.md](DEVELOPER-BLUETOOTH-MYBMW-AAIDRIVE.md)
- [lab-results/lab-results-20261216-f20-idrivelab-044-hu-menu-cds.md](lab-results/lab-results-20261216-f20-idrivelab-044-hu-menu-cds.md) (**0.4.4** HU-Menü / CDS 16.12.2026)
- [lab-results/lab-results-20261215-f20-authenticated-audit.md](lab-results/lab-results-20261215-f20-authenticated-audit.md)
- [lab-results/lab-results-20261215-f20-idrivelab-046-authenticated.md](lab-results/lab-results-20261215-f20-idrivelab-046-authenticated.md) (erster SAS-Erfolg)
- Transport: [LAB-TRANSPORT-TUNNEL.md](LAB-TRANSPORT-TUNNEL.md)
- [archive/F20-FIRST-DRIVE.md](archive/F20-FIRST-DRIVE.md) (historische Checkliste)