# iDriveLab

Private Android-Forschungsconsole für einen BMW F20 LCI mit NBT Evo. Die App ist ein Messinstrument: Bluetooth, Rohdaten, Protokollschichten, Sessions. Sie ist kein iDrive-Ersatz und keine Themen-App.

## Stand (Dezember 2026)

**App 0.4.13** (Gradle; Feldläufe teils mit **0.4.5** dokumentiert) — Lab-UI (Tabs Lab / Daten / Aufnahmen / Host), CDS-Sparklines, F20-Katalog-Overlay (**179** RESPONSE-Felder im Feldlauf 16.12.), **Auto-HU-Menü** (RHMI DESCRIPTION am F20 noch offen). F20 SAS/CDS: [docs/lab-results/lab-results-20261216-f20-idrivelab-044-hu-menu-cds.md](docs/lab-results/lab-results-20261216-f20-idrivelab-044-hu-menu-cds.md). **iDrive Basic 0.2.1** (eigenes Modul): [docs/basic/](docs/basic/).

Doku-Übersicht: **[docs/README.md](docs/README.md)** · UI: [docs/PRODUCT-UI.md](docs/PRODUCT-UI.md) · Feld F20: [docs/FIELD-F20-DATA.md](docs/FIELD-F20-DATA.md). Feldbefunde: [docs/lab-results/](docs/lab-results/). Archiv: [docs/archive/](docs/archive/).

Dist: `./gradlew :app:publishLabDist` → `~/idrive-lab/dist/`; am Handy **Host → Update holen**.

## Abweichungen vom Arbeitsauftrag

| Auftrag | Dieses Repository |
| --- | --- |
| Name `iDriveResearch` | **iDriveLab**, so vorgegeben |
| Organisation `MPunktBPunkt` | GitHub-Benutzer `MPunktBPunkt`. `gh` listet keine Organisation |
| Pfade `/srv/idrive-research`, CLI `idrive-research`, Protokoll `idrive-research-job` | `~/idrive-lab`, CLI `idrive-lab`, Protokoll `idrive-lab-job` |
| Modulordner `ssh/`, `ui/`, `tests/` | SSH ist noch kein Modul. UI liegt in `:app`. Tests liegen in `src/test` der Module |
| Room | Die Session ist ein Verzeichnis im App-Speicher. Rohbytes bleiben dort, auch wenn ein Parser später besser wird |
| APK `iDriveResearch-debug.apk` | Artifact `iDriveLab-debug.apk` |

## Was die App kann (Kurz)

- **Transports:** RFCOMM (Sim/Lab) und **myBMW-Tunnel** (F20, Etch über `127.0.0.1`).
- **SAS:** `sas_certificate` → myBMW `signChallenge` → `sas_login` (kein eigener Schlüssel in der App).
- **Nach AUTHENTICATED:** Auto-Daten (CDS-Subscribe), optional Auto-HU-Menü, manuell Menü/RHMI/Register.
- **Sessions** mit `packets.bin`, `events.jsonl`, `cds.jsonl`; **SFTP** Inbox/Dist auf dem Research-Host.

Ausführlicher (teilweise veraltete Tab-Namen): siehe ältere Abschnitte unten und [docs/archive/F20-FIRST-DRIVE.md](docs/archive/F20-FIRST-DRIVE.md).

### Verbindung zur Head Unit

Die Karte zeigt den Zustand, nicht nur einen Log:

| Zustand | Was zu sehen ist |
| --- | --- |
| Bereit | Keine Verbindung |
| Verbinde | Name des gewählten Geräts, Socket wird geöffnet |
| Live | **Mit der Head Unit verbunden** (erst nach BCL-`HANDSHAKE` von der Gegenstelle), Name, Adresse, Kanal 6 oder SPP-UUID, letztes Ereignis |
| Trenne | Die Verbindung wird geschlossen |
| Getrennt | Welche Gegenstelle beendet wurde |
| Fehler | RFCOMM ist nicht zustande gekommen |

**Trennen** liegt auf derselben Karte. Das gekoppelte oder gefundene Gerät, mit dem der Socket offen ist, ist in der Liste markiert.

Die Liste zeigt gekoppelte Geräte und das Ergebnis einer Suche, jeweils mit Name, Adresse und dem Vermerk gekoppelt oder gefunden. Verbinden geht über RFCOMM-Kanal 6 oder über die SPP-UUID. Kanal 10 wird nicht versucht. Nach dem Connect sendet die App einmal das INIT-Magic `12 34 56 78`. Kein Knock.

Auf der Verbindungskarte:

- **Anmelden** legt das Zertifikatsbündel vor (optional Datei `files/secrets/sas-bundle.p7b`, sonst myBMW-Modul), nimmt die 16-Byte-Challenge an und lässt **myBMW** signieren; danach geht `sas_login` an die Head Unit.
- **Capabilities** sendet `rhmi_getCapabilities` (sinnvoll nach angenommenem Login).
- **Menü senden** schreibt `am_create`. Kommt `_result_am_create` mit einem Handle, folgen `am_registerApp` und Medienzeilen; ab 0.4.1 optional volles RHMI-Lab-Menü auf der HU.
- **Register lesen** schreibt `cds_create` und CDS-Subscribe laut `probe.json`.

Am F20: zuerst **Anmelden**, dann Menü/Register. Im Simulator geht Menü oft auch ohne SAS.

Ob die Head Unit diese Bytes auf diesem Socket annimmt, ist `UNVERIFIED`, bis eine Session die Antwort zeigt. Die Form der Nachrichten ist `SIMULATOR`.

Während der Socket offen ist, läuft eine Vordergrundbenachrichtigung. Wegwischen der App beendet die Aufnahme.

Darunter steht die laufende Ereignisliste: Uhrzeit, Richtung, Name, und ob die Nachricht unbekannt ist.

### Aufnahme

Jede Verbindung legt ein Session-Verzeichnis im App-Speicher an. Rohbytes bleiben in `packets.bin`, auch wenn ein Parser später besser wird. Daneben liegen `packets.jsonl`, `events.jsonl`, `manifest.json` und `metadata.json`. `capabilities.json` und `rhmi/resources.json` können nach dekodierter `rhmi_getCapabilities` gefüllt sein. `cds.jsonl` nimmt `cds_`-Nachrichten auf.

Eine Nachricht hat drei Ebenen, soweit der Parser reicht: Rohbytes, Protokollfelder, Deutung. Unbekannte Nachrichten werden behalten. BCL-Rahmen und Etch-Umschläge werden aus fragmentierten Lesungen zusammengesetzt. Eine Bluetooth-Lesung ist nicht eine Etch-Nachricht. `cds_`-Nachrichten landen zusätzlich in `cds.jsonl`.

Die Session wird beim Schließen der Verbindung abgeschlossen. Stirbt der Prozess vorher, markiert der nächste Start sie als `partial`.

### Sessions

Die Liste zeigt jede Session mit den Schichten Bluetooth, RFCOMM, BCL und Etch, jeweils gesehen, nicht gesehen oder Fehler, dazu Zustand, Ereigniszahl und Zahl der unbekannten Nachrichten. Öffnen zeigt die Chronologie. Capabilities stehen dort als nicht dekodiert.

### Server

Host, Port, Benutzer und ein Passwort lassen sich eintragen. Das Passwort liegt nur im Android Keystore und wird nur für den Verbindungsaufbau gelesen. **Test** öffnet SFTP und legt `idrive-lab/inbox` im Home des SSH-Kontos an. **Senden** kopiert eine Session dorthin. **Status senden** schreibt einen JSON-Schnappschuss der App nach `idrive-lab/inbox/status/` (Version, Link-Zustand, myBMW-Sichtbarkeit, Probe, letzte LIVE-Zeilen — kein Passwort). **Update holen** lädt `idrive-lab/dist/iDriveLab-debug.apk` und öffnet den Installer. **Ablauf holen** liest `probe.json`, damit Menüzeilen und Registernamen ohne neue APK wechseln. Die Aufnahme braucht den Server nicht. Die Job-Bridge bleibt beschrieben, in [docs/INFRA-SSH-BRIDGE.md](docs/INFRA-SSH-BRIDGE.md).

## Bauen

JVM-Tests, ohne Android-SDK:

```bash
./gradlew :protocol:test :domain:test :session:test :capture:test
```

Stack: Kotlin 2.5, AGP 9.5, `compileSdk` 37.2, `targetSdk` 36, `minSdk` 26.

Debug-APK:

```bash
./gradlew :app:assembleDebug
# Labor:
./gradlew :app:publishLabDist
```

Das APK liegt unter `app/build/outputs/apk/debug/`. Push und Pull Request führen JVM-Tests aus. Eine Actions-APK nur per manuellem Workflow (`gh workflow run Android --repo MPunktBPunkt/iDriveLab --ref main`).

## Sicherheit

Keine Schlüssel, Zertifikate, SAS-Signaturen oder Passwörter ins Git. Session-Bündel bleiben auf dem Telefon, bis der Benutzer eine Session sendet. VIN wird nicht in Metadaten geschrieben und ist kein Ablauf-Register. Das Server-Passwort liegt nur im Android Keystore.

## Belege

`OBSERVED` hat diese App selbst getan oder empfangen. `SIMULATOR` steht in iDriveSim und ist hier nicht noch einmal am Fahrzeug gemessen. `UNVERIFIED` ist benannt, aber nicht belegt. `UNKNOWN` heißt: der Wert ist nicht bekannt.

Details: [docs/README.md](docs/README.md), [docs/DEVELOPER-ARCHITECTURE.md](docs/DEVELOPER-ARCHITECTURE.md), [docs/DEVELOPER-PROTOCOL.md](docs/DEVELOPER-PROTOCOL.md), [docs/DEVELOPER-SESSION-FORMAT.md](docs/DEVELOPER-SESSION-FORMAT.md).