# iDrive Basic 0.6.2 / iDriveSim Phase 2 — Plan & Stand

**Basis:** iDriveLab `dffcd8c` · Prompt 2027-01-02  
**Lieferung:** 0.6.2a (`versionCode` **112**) vor 0.6.2b (**113**)

## Blocker

| Artefakt | Status |
|----------|--------|
| `fixtures/f20/f20-rhmi-contract.json` | **fehlt** im Workspace — ohne Datei keine Vertrags-Schleife (178 Fälle), S1/S3 Sim unvollständig |
| `fahrerprofil-grafik-vorschau.png` | **fehlt** — B7c Pixel-Vergleich ausstehend |

Bitte beide Dateien nach `fixtures/f20/` bzw. `docs/basic/screenshots/` kopieren und erneut anstoßen.

## Umsetzung (Agent-Lauf)

| ID | Thema | Status |
|----|--------|--------|
| V | Fixture-Pfad + SHA-Skript | angelegt |
| B5 (teil) | `MenuTrace`: `confirmId`, RX-Args, ACK-`success` im Export | **112** (Schema/Rohbytes offen) |
| B1 (teil) | `HuActionXmlParser`: alle `*Action`-Attribute | **112** (`b1_contractActionIdsKnown`; 178-Schleife wartet Vertrag) |
| B2 (teil) | 329 ohne Nav-`setData`, PiDrive 210/213 → 184/188 | **112** |
| B3 (teil) | Fokus Event **1**, Fokus-Stapel | **112** |
| B7a | Berichte #74/#75 korrigieren | **112** |
| B6 (teil) | `pull-basic-driver-trips.sh` → Inbox, `RHMI_DEBUG_HOST` Pflicht ohne ADB | **112** |
| B7b–d, B4, B6 rest, B7 Feld | nach Vertrag + 0.6.2a Feld | offen |
| S0–S6 (iDriveSim) | nach Vertrag in beiden Repos | offen |

## Nächster Commit (Ziel 112)

Desk-testbar ohne Auto: erweiterter Parser, Export-Felder, ACK/Nav-Fixes, G-Kraft-Einheit (G1), Berichtskorrekturen, Plan-Doku.