# iDriveLab 0.4.0 — Lab-UI

Stand: **15. Dezember 2026**

## Navigation

| Tab | Zweck |
|-----|--------|
| **Lab** | Verbindung (myBMW-Tunnel / RFCOMM), kompakte SAS-Zeile, grüner **Status-Bereich** bei `CONNECTED` + `AUTHENTICATED` |
| **Daten** | CDS-Sparklines (pinnbar), RHMI/CDS-Aktionen, optionales SAS-Debug |
| **Aufnahmen** | Sessions wie zuvor |
| **Host** | SSH + **Update holen**, Probes, Status, SAS-Material |

## Live-Kurven

- Nach Auto-Daten (CDS) füllen sich Sparklines für numerische JSON-Werte.
- Standard-Pins: `driving.speedActual`, `sensors.temperatureExterior`.
- Weitere Register unter **Daten** antippen zum Pinnen/Entpinnen.

## HU-Lab-Menü (0.4.1+)

Nach grüner Verbindung (**Auto-HU-Menü**, Standard an):

1. **AM-Register** — Eintrag **iDriveLab** in der Medien-/App-Liste.
2. **RHMI** — Vier Punkte: **Logo** (Vollbild-PNG), **Values** (Live CDS: Speed, RPM, Tank, Temp), **Festwerte**, **Control** (zwei Zeilen mit Rückmeldung zur App via `rhmi_ackActionEvent` + Text auf der HU).

Schalter: Tab **Lab** → myBMW-Tunnel → **Auto-HU-Menü**.

## Unverändert

- SFTP/SSH, `publishLabDist`, `probe-f20-lab.json`, Auto-Anmelden, Auto-Daten nach AUTHENTICATED.