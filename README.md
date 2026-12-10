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

## Was die App jetzt kann

Stand 0.1.0. Das ist der lokale Forschungsclient. Am F20 ist davon noch nichts geprüft: kein Bluetooth, kein RFCOMM, keine Oberfläche auf dem Telefon.

Die App hat drei Bereiche. **Verbindung**, **Sessions** und **Server**. Oben bleibt auf jedem Bildschirm eine Statuskarte.

### Verbindung zur Head Unit

Die Karte zeigt den Zustand, nicht nur einen Log:

| Zustand | Was zu sehen ist |
| --- | --- |
| Bereit | Keine Verbindung |
| Verbinde | Name des gewählten Geräts, Socket wird geöffnet |
| Live | **Mit der Head Unit verbunden**, Name, Adresse, Kanal 6 oder SPP-UUID, letztes Ereignis |
| Trenne | Die Verbindung wird geschlossen |
| Getrennt | Welche Gegenstelle beendet wurde |
| Fehler | RFCOMM ist nicht zustande gekommen |

**Trennen** liegt auf derselben Karte. Das gekoppelte oder gefundene Gerät, mit dem der Socket offen ist, ist in der Liste markiert.

Die Liste zeigt gekoppelte Geräte und das Ergebnis einer Suche, jeweils mit Name, Adresse und dem Vermerk gekoppelt oder gefunden. Verbinden geht über RFCOMM-Kanal 6 oder über die SPP-UUID. Kanal 10 wird nicht versucht. Nach dem Connect sendet die App einmal das INIT-Magic `12 34 56 78` und sonst nichts. Kein SAS, kein Knock.

Während der Socket offen ist, läuft eine Vordergrundbenachrichtigung. Wegwischen der App beendet die Aufnahme.

Darunter steht die laufende Ereignisliste: Uhrzeit, Richtung, Name, und ob die Nachricht unbekannt ist.

### Aufnahme

Jede Verbindung legt ein Session-Verzeichnis im App-Speicher an. Rohbytes bleiben in `packets.bin`, auch wenn ein Parser später besser wird. Daneben liegen `packets.jsonl`, `events.jsonl`, `manifest.json` und `metadata.json`. `capabilities.json`, `cds.jsonl` und `rhmi/` sind angelegt und in dieser Version leer.

Eine Nachricht hat drei Ebenen, soweit der Parser reicht: Rohbytes, Protokollfelder, Deutung. Unbekannte Nachrichten werden behalten. BCL-Rahmen und Etch-Umschläge werden aus fragmentierten Lesungen zusammengesetzt. Eine Bluetooth-Lesung ist nicht eine Etch-Nachricht.

Die Session wird beim Schließen der Verbindung abgeschlossen. Stirbt der Prozess vorher, markiert der nächste Start sie als `partial`.

### Sessions

Die Liste zeigt jede Session mit den Schichten Bluetooth, RFCOMM, BCL und Etch, jeweils gesehen, nicht gesehen oder Fehler, dazu Zustand, Ereigniszahl und Zahl der unbekannten Nachrichten. Öffnen zeigt die Chronologie. Capabilities stehen dort als nicht dekodiert.

### Server

Host, Port, Benutzer und ein Passwort lassen sich eintragen. Das Passwort liegt nur im Android Keystore und wird von dieser Version nicht wieder gelesen. Ein Verbindungstest sagt, dass SSH nicht implementiert ist. Die Aufnahme braucht den Server nicht. Die App hat keine `INTERNET`-Berechtigung.

## Was 0.1.0 nicht kann

SAS, Capabilities-Katalog, CDS-Abfragen, RHMI-Renderer, Experimente, Event-Replay, SSH, SFTP, Session-Vergleich, Evidence-Export. Die Debian-Brücke ist nur beschrieben, in [docs/SSH-RESEARCH-BRIDGE.md](docs/SSH-RESEARCH-BRIDGE.md).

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
