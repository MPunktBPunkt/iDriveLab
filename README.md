# iDriveLab

Private Android-Forschungsconsole für einen BMW F20 LCI mit NBT Evo. Die App ist ein Messinstrument: Bluetooth, Rohdaten, Protokollschichten, Sessions. Sie ist kein iDrive-Ersatz und keine Themen-App.

## Abweichungen vom Arbeitsauftrag

| Auftrag | Dieses Repository |
| --- | --- |
| Name `iDriveResearch` | **iDriveLab**, so vorgegeben |
| Organisation `MPunktBPunkt` | GitHub-Benutzer `MPunktBPunkt`. `gh` listet keine Organisation |
| Pfade `/srv/idrive-research`, CLI `idrive-research`, Protokoll `idrive-research-job` | `/srv/idrive-lab`, CLI `idrive-lab`, Protokoll `idrive-lab-job` |
| Modulordner `ssh/`, `ui/`, `tests/` | SSH ist noch kein Modul. UI liegt in `:app`. Tests liegen in `src/test` der Module |
| Room | Die Session ist ein Verzeichnis im App-Speicher. Rohbytes bleiben dort, auch wenn ein Parser später besser wird |
| APK `iDriveResearch-debug.apk` | Artifact `iDriveLab-debug.apk` |

## Was 0.1.0 kann

- Gekoppelte und gefundene Bluetooth-Geräte anzeigen
- RFCOMM auf Kanal 6 oder über die SPP-UUID öffnen
- Danach nur das INIT-Magic `12 34 56 78` senden
- BCL-Rahmen und Etch-Umschläge aus fragmentierten Lesungen zusammensetzen
- Jede Lesung in `packets.bin` schreiben, dazu eine dreistufige Ereignisliste
- Die Session später wieder öffnen
- Host, Benutzer und ein Keystore-Passwort für einen späteren Debian-Server merken, ohne sie zu benutzen

## Was 0.1.0 nicht kann

SAS, Capabilities-Katalog, CDS, RHMI-Renderer, Experimente, SSH, SFTP. Die Aufnahme braucht davon nichts. Es gibt keine `INTERNET`-Berechtigung.

## Bauen

JVM-Tests, ohne Android-SDK:

```bash
./gradlew :protocol:test :domain:test :session:test :capture:test
```

Stack: Kotlin 2.5, AGP 9.5, `compileSdk` 37.2, `targetSdk` 36, `minSdk` 26. `compileSdk` liegt über `targetSdk`, weil die AndroidX-Bibliotheken von Dezember 2026 API 37.2 zum Kompilieren verlangen. Das Laufzeitziel bleibt 36.

Debug-APK, mit Android-SDK:

```bash
./gradlew :app:assembleDebug
```

Das APK liegt unter `app/build/outputs/apk/debug/`. GitHub Actions baut es nicht bei jedem Push. Push und Pull Request führen nur die JVM-Tests aus, ohne Android-SDK. Eine Debug-APK entsteht nur, wenn der Workflow manuell gestartet wird, und liegt dann als Artifact `iDriveLab-debug` (`iDriveLab-debug.apk`).

```bash
gh workflow run Android --repo MPunktBPunkt/iDriveLab --ref main
```

Der Debug-Schlüssel des Runners ist flüchtig. Eine neuere Actions-APK installiert sich nur nach dem Deinstallieren der vorherigen.

Sideload. Kein Play Store.

## Sicherheit

Keine Schlüssel, Zertifikate, SAS-Signaturen oder Passwörter ins Git. Session-Bündel bleiben auf dem Telefon. VIN wird nicht in Metadaten geschrieben. Das Server-Passwort liegt nur im Android Keystore, verschlüsselt, und wird von dieser Version nicht wieder gelesen. Backup und Geräteübertragung sind aus.

## Belege

`OBSERVED` hat diese App selbst getan oder empfangen. `SIMULATOR` steht in iDriveSim und ist hier nicht noch einmal am Fahrzeug gemessen. `UNVERIFIED` ist benannt, aber nicht belegt. `UNKNOWN` heißt: der Wert ist nicht bekannt. Ein gemeldetes `false` ist keine Aussage, dass eine Funktion unmöglich ist.

Details: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md), [docs/PROTOCOL.md](docs/PROTOCOL.md), [docs/SESSION-FORMAT.md](docs/SESSION-FORMAT.md).
