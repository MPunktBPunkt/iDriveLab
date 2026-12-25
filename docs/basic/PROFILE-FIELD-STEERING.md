# Menü-Profile · Feldsteuerung (iDrive Basic Debug)

**Stand:** 0.2.16 · E22-Phase · [#34 FIELD](../lab-results/lab-results-20261224-f20-basic-0212-run34-ready.md) ·
[Tagesauswertung 25.12.](../lab-results/lab-results-20261225-f20-basic-0215-dec25-tagesauswertung.md)

## Aktive Fahrzeug-Forschung (Tab Menü)

| Profil-ID | UI-Titel (Kern) | SAS | Identität | Feld (`vehicleFieldRun`) |
|-----------|-----------------|-----|-----------|---------------------------|
| **`id5-spotify-basic-rhmi`** | **E22 Referenz · Spotify-SAS** | Spotify P7B | `lab.idrive.basic` + **`lab.idrive.basic.rhmi`** | **ja** — einziges F20-Gate (#35+) |

**Standardwahl** nach Installation: **E22**-Profil (`vehicleFieldRun`).

**Paralleles Lab-Profil (kein Feldlauf-Gate):** **`id5-basic-lab`** — gleiche ID5-Bytes, `vehicleFieldRun=false`; Menü-UI [ID5-BASIC-LAB-PROFILE](ID5-BASIC-LAB-PROFILE.md), Desk [0.2.16](../lab-results/lab-results-20261225-f20-id5-basic-lab-profile-0216.md).

Weitere Einträge am **echten Fahrzeug** (ohne Simulator):

| Profil | Zweck |
|--------|--------|
| `am-only` | Nur AM, kein RHMI |
| `basic-minimal` | Kleines DESCRIPTION-Lab |
| `basic-vehicle` | Fahrzeugzeilen + ACK 101 (nicht ID5) |

## Nur iDriveSim (nicht am F20-Telefon)

AM-Experimente (`am-custom-icon`, `am-alternative-category`), `basic-static`, `basic-focus-only`, **`multimedia-reference`** (Smartthings-SAS + ID5-Kontrolle).

## Archiv (geschützte IDs, kein Menüeintrag)

| ID | Status |
|----|--------|
| `id5-spotify-music-am` | E21 #33 FIELD — Identitätshypothese erledigt |
| `id5-spotify`, `id5-smartthings-control` | ältere Retirements |
| `multimedia-reference` am Telefon | Desk/Sim W0; nicht mehr Feld-Matrix |

Historische Läufe und SFTP: IDs bleiben in `PROTECTED_BUILTIN_IDS`.

## Pflicht im Auto (E22-Profil)

- Fahrzeug **steht**, Session **AUTHENTICATED**
- **„Fahrzeug steht – einmal anmelden“** ( `vehicleFieldRun` )
- Run-Plan: [E22-ACTION-RESEARCH.md](E22-ACTION-RESEARCH.md)

## Debugkanal

Profil nur am Telefon. `#38` reproduziert #34 ohne Debug. Danach TRACE, dann ein einzelnes RPC-ACK
([E22](E22-ACTION-RESEARCH.md)). Kein `set_profile` RPC.

## Assets

ID5: `app-basic/src/main/assets/rhmi/id5/` · JVM: `Id5BundleAssetsTest`.