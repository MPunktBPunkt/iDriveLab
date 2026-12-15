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

Stand **0.3.44** (F20 Kit-Merge: smartthings **6177 B** + OEM **3252 B** → ~**6774 B** wie AAIdrive — [lab-results-20261215-f20-idrivelab-043-cert-reject.md](docs/lab-results-20261215-f20-idrivelab-043-cert-reject.md)). **0.3.43** F20: erster SAS-Wire, HU *expired* wegen **3244-B**-Fallback (gleicher Bericht). **0.3.40–0.3.42** Tunnel/P7B — [lab-results-20261215-f20-idrivelab-039-field.md](docs/lab-results-20261215-f20-idrivelab-039-field.md). **0.3.38** (Desk — [lab-results-20261214-idrivelab-038-p0p2-7t.md](docs/lab-results-20261214-idrivelab-038-p0p2-7t.md)). **F20-Feld (14.12.2026):** [lab-results-20261214-f20-vehicle-aaidrive-idrivelab.md](docs/lab-results-20261214-f20-vehicle-aaidrive-idrivelab.md). Inbox-Diff: `./scripts/compare-aaidrive-idrivelab-inbox.sh`. **0.3.35** (F20 SAS: Tunnel + Kit-Merge — [F20-SAS-AAIDRIVE-WIRE-PLAN.md](docs/F20-SAS-AAIDRIVE-WIRE-PLAN.md)). **Nächste F20-Anmeldung:** [F20-IDRIVELAB-LOGIN-FIELD-PLAN.md](docs/F20-IDRIVELAB-LOGIN-FIELD-PLAN.md). **Labor-Stack (14.12.2026):** [docs/LAB-STACK-CAPABILITIES.md](docs/LAB-STACK-CAPABILITIES.md) · **B3-SAS-Verifikation:** [docs/LAB-B3-SAS-VERIFICATION.md](docs/LAB-B3-SAS-VERIFICATION.md) · Skript `./scripts/lab-verify-b3-sas-stack.sh`. **Labor-Standbericht (13.12.2026):** [docs/STAND-20261213-LAB.md](docs/STAND-20261213-LAB.md) (voll: [iDriveSim](https://github.com/MPunktBPunkt/iDriveSim/blob/main/docs/STAND-20261213-IDRIVELAB-SIM-LAB.md)). **ADB Lab-Handy (7T):** [docs/LAB-PHONE-ADB-CAPABILITIES.md](docs/LAB-PHONE-ADB-CAPABILITIES.md). **Lab Agent:** [docs/LAB-AGENT-IDRIVELAB.md](docs/LAB-AGENT-IDRIVELAB.md) · API `mobile/android-lab/AGENT-APK.md`. AAIdrive-Vergleich: [docs/AAIDRIVE-DEEP-ANALYSIS.md](docs/AAIDRIVE-DEEP-ANALYSIS.md), Backlog: [docs/AAIDRIVE-PARITY-BACKLOG.md](docs/AAIDRIVE-PARITY-BACKLOG.md). **RHMI-Grafik / Screen Mirroring (eigenständige App):** [docs/RHMI-GRAPHICS-AND-SCREEN-MIRROR-DEVELOPER-GUIDE.md](docs/RHMI-GRAPHICS-AND-SCREEN-MIRROR-DEVELOPER-GUIDE.md). **SAS + myBMW (Challenge/Login):** [docs/SAS-MYBMW-AUTHENTICATION-DEVELOPER-GUIDE.md](docs/SAS-MYBMW-AUTHENTICATION-DEVELOPER-GUIDE.md). Zwei Transports: **RFCOMM direkt** (Forschung, iDriveSim) und **myBMW-Tunnel** (TCP localhost, rohes Etch wie AAIdrive). Gegen iDriveSim sind Bluetooth, RFCOMM, BCL, Menü-Senden und Registerlesen gesehen. **Anmelden** (beide Wege) baut `sas_certificate` → myBMW-Signatur → `sas_login`; am F20 SAS noch `UNVERIFIED`. Fahrzeug-Checkliste: [docs/F20-FIRST-DRIVE.md](docs/F20-FIRST-DRIVE.md).

Die App hat drei Bereiche. **Verbindung**, **Sessions** und **Server**. Oben bleibt auf jedem Bildschirm eine Statuskarte.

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
- **Menü senden** schreibt `am_create`. Kommt `_result_am_create` mit einem Handle, folgen `am_registerApp` (Name `iDriveLab`, Paket `lab.idrive.console`, Kategorie `Multimedia`) und vier `rhmi_setData` auf die Musik-Modelle 444 bis 447. Eine RHMI-Beschreibung wird nicht hochgeladen.
- **Register lesen** schreibt `cds_create`. Kommt der Handle, fragt die App `vehicle.language`, `vehicle.country`, `driving.speedActual` und `sensors.temperatureExterior` über `cds_getPropertyAsync`. `vehicle.VIN` wird nicht abgefragt.

Am F20: zuerst **Anmelden**, dann Menü/Register. Im Simulator geht Menü oft auch ohne SAS.

Ob die Head Unit diese Bytes auf diesem Socket annimmt, ist `UNVERIFIED`, bis eine Session die Antwort zeigt. Die Form der Nachrichten ist `SIMULATOR`.

Während der Socket offen ist, läuft eine Vordergrundbenachrichtigung. Wegwischen der App beendet die Aufnahme.

Darunter steht die laufende Ereignisliste: Uhrzeit, Richtung, Name, und ob die Nachricht unbekannt ist.

### Aufnahme

Jede Verbindung legt ein Session-Verzeichnis im App-Speicher an. Rohbytes bleiben in `packets.bin`, auch wenn ein Parser später besser wird. Daneben liegen `packets.jsonl`, `events.jsonl`, `manifest.json` und `metadata.json`. `capabilities.json` und `rhmi/resources.json` bleiben in dieser Version leer. `cds.jsonl` nimmt `cds_`-Nachrichten auf.

Eine Nachricht hat drei Ebenen, soweit der Parser reicht: Rohbytes, Protokollfelder, Deutung. Unbekannte Nachrichten werden behalten. BCL-Rahmen und Etch-Umschläge werden aus fragmentierten Lesungen zusammengesetzt. Eine Bluetooth-Lesung ist nicht eine Etch-Nachricht. `cds_`-Nachrichten landen zusätzlich in `cds.jsonl`. `capabilities.json` und `rhmi/resources.json` bleiben leer.

Die Session wird beim Schließen der Verbindung abgeschlossen. Stirbt der Prozess vorher, markiert der nächste Start sie als `partial`.

### Sessions

Die Liste zeigt jede Session mit den Schichten Bluetooth, RFCOMM, BCL und Etch, jeweils gesehen, nicht gesehen oder Fehler, dazu Zustand, Ereigniszahl und Zahl der unbekannten Nachrichten. Öffnen zeigt die Chronologie. Capabilities stehen dort als nicht dekodiert.

### Server

Host, Port, Benutzer und ein Passwort lassen sich eintragen. Das Passwort liegt nur im Android Keystore und wird nur für den Verbindungsaufbau gelesen. **Test** öffnet SFTP und legt `idrive-lab/inbox` im Home des SSH-Kontos an. **Senden** kopiert eine Session dorthin. **Status senden** schreibt einen JSON-Schnappschuss der App nach `idrive-lab/inbox/status/` (Version, Link-Zustand, myBMW-Sichtbarkeit, Probe, letzte LIVE-Zeilen — kein Passwort). **Update holen** lädt `idrive-lab/dist/iDriveLab-debug.apk` und öffnet den Installer. **Ablauf holen** liest `probe.json`, damit Menüzeilen und Registernamen ohne neue APK wechseln. Die Aufnahme braucht den Server nicht. Die Job-Bridge bleibt beschrieben, in [docs/SSH-RESEARCH-BRIDGE.md](docs/SSH-RESEARCH-BRIDGE.md).

## Was 0.3.2 nicht kann

Capabilities-Katalog in der UI, RHMI-Beschreibung, RHMI-Renderer, Experimente, Event-Replay, Session-Vergleich und die Job-Befehle `submit`, `status`, `result`. SSH-Schlüssel statt Passwort sind nicht gebaut. myBMW muss die Signatur liefern — gibt es keine OEM-Freigabe für `lab.idrive.console`, bleibt das ein dokumentierter Blocker (siehe F20-FIRST-DRIVE).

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

Das APK liegt unter `app/build/outputs/apk/debug/`. Der Debug-Build signiert mit `~/.android/debug.keystore`, oder mit `~/.idrivelab/debug.keystore`, wenn die Datei vorhanden ist. Beide bleiben außerhalb des Git. GitHub Actions baut die APK nicht bei jedem Push und signiert mit einem flüchtigen Schlüssel. Push und Pull Request führen nur die JVM-Tests aus, ohne Android-SDK. Eine Actions-APK entsteht nur, wenn der Workflow manuell gestartet wird, und liegt dann als Artifact `iDriveLab-debug` (`iDriveLab-debug.apk`).

Der schnelle Weg nach der einmaligen Installation dieser Fassung: auf Debian bauen, die APK nach `~/idrive-lab/dist/iDriveLab-debug.apk` legen, auf dem Telefon **Update holen**. Eine Actions-APK lässt sich darüber nicht ersetzen, weil der Schlüssel ein anderer ist.

```bash
gh workflow run Android --repo MPunktBPunkt/iDriveLab --ref main
```

Der Debug-Schlüssel des Runners ist flüchtig. Eine neuere Actions-APK installiert sich nur nach dem Deinstallieren der vorherigen.

Sideload. Kein Play Store.

## Sicherheit

Keine Schlüssel, Zertifikate, SAS-Signaturen oder Passwörter ins Git. Session-Bündel bleiben auf dem Telefon, bis der Benutzer eine Session sendet. VIN wird nicht in Metadaten geschrieben und ist kein Ablauf-Register. Das Server-Passwort liegt nur im Android Keystore, verschlüsselt, und wird nur für den Verbindungsaufbau gelesen. Backup und Geräteübertragung sind aus.

## Belege

`OBSERVED` hat diese App selbst getan oder empfangen. `SIMULATOR` steht in iDriveSim und ist hier nicht noch einmal am Fahrzeug gemessen. `UNVERIFIED` ist benannt, aber nicht belegt. `UNKNOWN` heißt: der Wert ist nicht bekannt. Ein gemeldetes `false` ist keine Aussage, dass eine Funktion unmöglich ist.

Details: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md), [docs/PROTOCOL.md](docs/PROTOCOL.md), [docs/SESSION-FORMAT.md](docs/SESSION-FORMAT.md).
