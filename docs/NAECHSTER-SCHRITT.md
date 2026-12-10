# Nächster Schritt

Stand beim Herunterfahren am 2026-12-10, etwa 20:50 Uhr. Es gibt noch kein GitHub-Repository. Die Debug-APK ist lokal gebaut.

## Was schon auf der Platte liegt

Arbeitskopie: `/home/martin/projects/idrivelab`, Branch `main`, lokale Commits. Nicht gepusht.

Enthalten sind die Module `:protocol`, `:domain`, `:session`, `:capture` und `:app`, die Doku unter `docs/`, und `.github/workflows/android.yml`.

Vor dem APK-Build waren 22 JVM-Tests grün: protocol 13, domain 6, session 2, capture 1. Ein erster `:app:assembleDebug` scheiterte an `compileSdk` 36, ein zweiter verlor den Gradle-Daemon bei Speichermangel. `compileSdk` ist danach auf 37.2 gestellt, die Heaps sind verkleinert. Der dritte Lauf endete mit `BUILD SUCCESSFUL` und hat `app/build/outputs/apk/debug/app-debug.apk` erzeugt, etwa 13 MiB, Zeitstempel 2026-12-10 20:50. Die APK ist gitignored und übersteht das Herunterfahren nur, wenn `/home/martin` erhalten bleibt. Dieser letzte Lauf hat die Tests nicht noch einmal ausgeführt. Kotlin meldet vier ungenutzte `runCatching`-Rückgaben und zwei Deprecated-APIs in der UI. Das sind Warnungen, kein Buildfehler.

`compileSdk` ist 37 mit `compileSdkMinor` 2. `targetSdk` bleibt 36, `minSdk` 26. Der Workflow installiert `platforms;android-37.2` und `build-tools;36.0.0`.

## Was die Maschine zum Bauen braucht

Diese Pfade liegen außerhalb des Repositories und müssen nach dem Neustart noch da sein:

- JDK mit `javac`: `/home/martin/jdks/jdk-21`
- Android-SDK: `/home/martin/android-sdk`
- Plattform: `/home/martin/android-sdk/platforms/android-37.2/android.jar`
- `local.properties` im Projekt, Inhalt `sdk.dir=/home/martin/android-sdk`. Die Datei ist in `.gitignore` und wird nicht mitcommitted.

Das System-Java unter `/usr/lib/jvm/java-21-openjdk-amd64` ist nur eine JRE. Damit schlägt der Android-Build fehl. Immer `JAVA_HOME` auf das Temurin-JDK setzen.

Der Rechner hat 4 GiB RAM. In `gradle.properties` stehen deshalb `-Xmx1g` für Gradle und `-Xmx768m` für den Kotlin-Daemon. Diese Werte nicht wieder auf 2g setzen. Ein früherer Daemon mit `-Xmx2g` ist verschwunden, während `:app:compileDebugKotlin` lief.

## Erster Blick nach dem Start

```bash
cd /home/martin/projects/idrivelab
export JAVA_HOME=/home/martin/jdks/jdk-21
export PATH="$JAVA_HOME/bin:$PATH"
test -f local.properties || echo 'sdk.dir=/home/martin/android-sdk' > local.properties
ls -lh app/build/outputs/apk/debug/app-debug.apk
```

Wenn diese Datei noch da ist, nicht neu bauen. Direkt das private Repository anlegen.

Fehlt die APK, denselben Build wiederholen. `clean` nur, wenn Gradle sich über einen kaputten inkrementellen Stand beschwert:

```bash
./gradlew --stop
./gradlew :protocol:test :domain:test :session:test :capture:test :app:assembleDebug
```

Wenn der Daemon verschwindet, ist es Speicher, nicht das Protokoll. `free -h` prüfen, keine zweiten Gradle-Daemons laufen lassen, die Heap-Werte so lassen.

## Danach, noch in diesem ersten Arbeitsschritt

1. Privates Repository anlegen. `MPunktBPunkt` ist ein Benutzerkonto, keine Organisation. Nicht `--org` verwenden.

   ```bash
   gh repo create iDriveLab --private --source=. --remote=origin --description "Private Android-Forschungsconsole für BMW F20 NBT Evo" --push
   ```

2. GitHub Actions auf `main` beobachten, bis das Artifact `iDriveLab-debug` existiert. Der Workflow lädt `iDriveLab-debug.apk` hoch. Der Debug-Schlüssel des Runners ist flüchtig. Eine neuere Actions-APK lässt sich nur nach dem Deinstallieren der vorherigen installieren.

3. Diese Datei löschen, sobald der Build und der Push erledigt sind. Sie ist nur die Übergabe.

## Nicht anfassen, bevor die APK auf Actions liegt

Kein SAS, kein Capabilities-Katalog, kein CDS, kein RHMI-Renderer, kein SSH, kein SFTP. Die App hat keine `INTERNET`-Berechtigung. Nach dem Verbinden sendet sie nur das INIT-Magic `12 34 56 78`.

## Danach als Nächstes im Produkt

SAS über den myBMW-Weg, dann `rhmi_getCapabilities` und die Anzeige der gemeldeten Merkmale. SSH bleibt später.

Am Fahrzeug nicht geprüft: Bluetooth, RFCOMM-Kanal 6, BCL, Etch, SAS, Capabilities, CDS, RHMI, die Oberfläche auf dem Telefon, SFTP. Die sechs Etch-Hashes und das BCL-Framing sind `SIMULATOR`-Belege aus iDriveSim, nachgebaut und mit Tests geprüft, nicht vom F20 empfangen.
