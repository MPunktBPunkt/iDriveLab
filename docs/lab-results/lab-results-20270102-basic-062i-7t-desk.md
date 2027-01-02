# Lab 0.6.2i — 7T Desk (APK + Smoke)

**Zeit:** 2027-01-02 ~01:10 CET · **Gerät:** OnePlus 7T (`HD1900`), ADB **`192.168.178.43:5555`**

## APK bereit

| Artefakt | Wert |
|---|---|
| Pfad | `~/idrive-lab/dist/iDriveBasic-debug.apk` |
| Version | **0.6.2i (120)** (`iDriveBasic-debug.version.txt`) |
| Größe | **64 916 852** Bytes (~61,9 MiB) |
| SHA-256 | *(siehe Build-Host-Log unten)* |

**Installation auf dem Phone:** Einstellungen → **Update holen** (SFTP, gleiche Signatur wie Dist) **oder**  
`adb -s 192.168.178.43:5555 install -r ~/idrive-lab/dist/iDriveBasic-debug.apk`

Gradle auf dem Forschungshost: `./gradlew :app-basic:publishBasicDist`

## 7T Smoke (automatisch)

| Schritt | Ergebnis |
|---|---|
| `adb install -r` | **OK** (Streamed Install) |
| `versionName` / `versionCode` | **0.6.2i** / **120** |
| `am start` MainActivity | **OK**, Prozess läuft (`pidof`) |
| `geo:`-Intent `54.12,11.25?q=LabTest` | **OK**, kein `AndroidRuntime`-Crash in Logcat |
| Navi-UI (Karte, Route, GPS-Test) | **Nicht automatisiert** — Display beim Dump weiterhin **Sperrbildschirm** (PIN-Pad); manuell nach Entsperren Tab **Navi** |

## JVM-Tests (Host)

`:app-basic:testDebugUnitTest` und `:feature-rhmi:testDebugUnitTest` — **grün** (inkl. Valhalla-Fixture-Parser, GPS-Test-Analyzer, Export ohne Koordinaten).

## Manuelle Schritte (Martin, nach Entsperren)

1. Tab **Navi** → Zustimmung Karte+Routen → optional **Simulation** → Ziel setzen → **Route berechnen** (Netz + Valhalla).
2. **GPS-Test** starten; mit Auto oder Simulation 15 min Fahrt (Feldauftrag N3).
3. **Einstellungen** → Diagnose / Debug-Kanal → `naviGpsTestReport` prüfen.

## Hinweis zweites Navi-Experiment

Diese APK entspricht **Auftrag 6 (Telefon-Routing, Valhalla)** — nicht der kurzen **0.6.2h**-Linie mit HU-`linkAction`. Zum Vergleich beide Builds nur parallel installierbar nach Deinstall (gleiches `applicationId`).