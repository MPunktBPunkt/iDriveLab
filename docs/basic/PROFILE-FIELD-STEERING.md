# Menü-Profile · Feldsteuerung (iDrive Basic Debug)

**Stand:** 0.2.12 · #33 READY · [#34 FIELD](../lab-results/lab-results-20261224-f20-basic-0212-run34-ready.md)

## Debug-APK: vollständige Liste (Tab Menü → Profil)

Reihenfolge wie im Code (`BasicRhmiCatalog.builtinProfiles`), wenn ID5-Bundle lädt:

| # | Profil-ID | UI-Titel (Kern) | SAS (`sas-app.p7b`) | AM / RHMI-Identität | F20-Feld (`vehicleFieldRun`) |
|---|-----------|-----------------|---------------------|---------------------|------------------------------|
| 1 | `am-only` | AM nur (Stufe 1) | Smartthings (Default) | `lab.idrive.basic` | nein |
| 2 | `am-custom-icon` | AM · Basic-Symbol | Smartthings | Basic AM, anderes Icon | nein |
| 3 | `am-alternative-category` | AM · Fahrzeuginfo | Smartthings | Basic AM, Kategorie | nein |
| 4 | `basic-minimal` | Basic minimal (DESCRIPTION) | Smartthings | Basic | nein |
| 5 | `basic-static` | Basic · Statische Anzeige | Smartthings | Basic | nein |
| 6 | `basic-focus-only` | Basic · Nur Fokus | Smartthings | Basic | nein |
| 7 | `basic-vehicle` | Fahrzeugdaten | Smartthings | Basic | nein |
| 8 | `multimedia-reference` | **ID5 · Smartthings-SAS** + lab.idrive.basic.rhmi **(Kontrolle)** | **Smartthings** | Basic AM + ID5-Layout | **ja** |
| 9 | `id5-spotify-basic-rhmi` | **E16/E21 Basis · Spotify-SAS** + lab.idrive.basic | **Spotify P7B** | Basic AM + **`lab.idrive.basic.rhmi`** | **ja** → **#34** |
| 10 | `id5-spotify-music-am` | **E21 Variante · Spotify-SAS** + AAIdrive Musik-Id | **Spotify P7B** | **`me.hufman.androidautoidrive.music`** AM+RHMI | **ja** → **#33** |

Entfernt (geschützt, kein Menüeintrag): `id5-spotify`, `id5-smartthings-control`.

**Nicht verwechseln:** Zeile 8 ist die einzige ID5-Zeile mit „Smartthings“ im Titel. #33/#34 sind Zeilen 9–10 (**Spotify** im Titel).

## Pflicht im Auto (Feldprofile 8–10)

- Fahrzeug **steht**, Session **AUTHENTICATED**
- Bestätigung **„Fahrzeug steht – einmal anmelden“** (nur bei `vehicleFieldRun`)
- Optional: **F20-Feldtest starten** (Journal/Export `launch=F20`)

## Debugkanal

Profilwahl **nur am Telefon**. Kanal: Trace/RPC/Raw — **kein** `set_profile` RPC.

## Assets

ID5-Ressourcen: `app-basic/src/main/assets/rhmi/id5/` (inventory + SHA). JVM: `Id5BundleAssetsTest`.