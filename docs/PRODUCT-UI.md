# Produkt — Lab-UI

Stand: **0.4.5** · **16. Dezember 2026**

## Navigation

| Tab | Zweck |
|-----|--------|
| **Lab** | Verbindung (myBMW-Tunnel / RFCOMM), SAS-Zeile, grüner Status bei `CONNECTED` + `AUTHENTICATED`, Schalter Auto-Anmelden / Auto-Daten / Auto-HU-Menü |
| **Daten** | CDS-Sparklines (pinnbar), RHMI-/CDS-Aktionen, optionales SAS-Debug |
| **Aufnahmen** | Sessions, Export, Senden |
| **Host** | SSH, **Update holen**, **AAIdrive Lab holen**, **iDrive Basic holen**, Probe, Status senden |

## Live-Kurven

- Nach **Auto-Daten** oder manuellem CDS-Subscribe: Sparklines für numerische JSON-Werte.
- Standard-Pins: `driving.speedActual`, `sensors.temperatureExterior`.
- Weitere Properties im Tab **Daten** antippen zum Pinnen/Entpinnen.

## Auto-HU-Menü (0.4.1+, Bootstrap 0.4.2)

Nach AUTHENTICATED (**Auto-HU-Menü**, Standard an):

1. **AM** — Medien-/App-Liste: **iDriveLab**
2. **RHMI** — Logo, Live Values (CDS), Festwerte, Control (Rückmeldung zur App)

Schalter: Tab **Lab** → myBMW-Tunnel → **Auto-HU-Menü**.

Tab **RHMI** (ab **0.4.10**): Feld-Bootstrap, DESCRIPTION-Import, `LAB_DIAG` für check/set/initialize — siehe [DEVELOPER-RHMI-EXPERIMENTS.md](DEVELOPER-RHMI-EXPERIMENTS.md).

Ab **0.4.2:** `rhmi_setResource` (DESCRIPTION) → Warte auf `_result_rhmi_setResource` → `rhmi_initialize` → Content. **0.4.5:** Fallback auf minimales DESCRIPTION bei Ablehnung; F20 lehnt derzeit Lab **und** Minimal ab (`setResource failed.`). Tab **Daten** kann **179+** CDS-RESPONSE-Zeilen nach vollem Katalog-Overlay anzeigen — siehe [FIELD-F20-DATA.md](FIELD-F20-DATA.md).

## Unverändert im Workflow

SFTP/SSH, `./gradlew :app:publishLabDist`, `probe-f20-lab.json`, Auto-Anmelden, Auto-Daten nach SAS.

Felddaten und Grenzen: [FIELD-F20-DATA.md](FIELD-F20-DATA.md).