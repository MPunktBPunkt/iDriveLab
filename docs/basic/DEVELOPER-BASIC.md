# iDrive Basic 0.1.17 – Entwicklerhandbuch

Basic ist eine zweite Android-Anwendung im selben Gradle-Projekt. Die Paket-ID
`lab.idrive.basic` unterscheidet sich von `lab.idrive.console`. Das ermöglicht
eine parallele Installation, überträgt aber weder Daten noch Freigaben von Lab.
Zum Testen immer nur einen Fahrzeugclient gleichzeitig betreiben.

**Funktionsgrenze:** Basic erkennt die installierte myBMW-App und prüft den lokalen
Tunnel. Eine grüne Anzeige verlangt eine bestätigte Anmeldung. Für die neue App-ID
liegt kein freigegebener Anmeldeclient im Quellbaum. Die App versucht trotzdem dieselbe
**TCP-Etch-SAS-Kette** wie iDriveLab (`MyBmwTunnelSas`: `sas_certificate` → Challenge →
`signChallenge` über myBMW → `sas_login` auf dem bereits geöffneten Tunnel-Socket).
Dafür braucht Basic dieselbe **sas-app.p7b**-Materialien (Build kopiert aus
`~/idrive-lab/dist/sas-app.p7b` in Assets). **F20-Feldnachweis (2026-12-17):** `lab.idrive.basic` **0.1.10** erreichte **AUTHENTICATED** am myBMW-Tunnel (**4007**), SAS **`kit_merge_external_app_p7b`** / **`b512116d5a65f0fc`** — Inbox `basic-status/status-20261217-161849Z.json` und `…162252Z.json`; siehe [lab-results-20261217-f20-idrive-basic-authenticated.md](../lab-results/lab-results-20261217-f20-idrive-basic-authenticated.md). Es gibt keine Fahrtaufzeichnung
keine direkte Bluetooth-Verbindung und kein Fahrzeugmenü. Nach **AUTHENTICATED**
abonniert Basic **sechs** CDS-Properties (kein Vollkatalog): `engine.RPMSpeed`,
`driving.speedActual`, `driving.odometer`, `sensors.fuel`, `driving.averageConsumption`,
`navigation.GPSPosition`. Messwerte leben im `Dashboard`/`CarTelemetry`; der
Streckenzähler seit Verbindung wird aus `driving.speedActual` integriert
(`BasicTripMeter`) und ist per Reset zurücksetzbar — keine dauerhafte Historie.

## Einstieg und Build

Aus dem Verzeichnis mit [settings.gradle.kts](../../settings.gradle.kts) arbeiten.
Maßgeblich sind der [Versionskatalog](../../gradle/libs.versions.toml) und der
[Modulbuild](../../app-basic/build.gradle.kts). Die Build-Pipeline verwendet Java 21;
der erzeugte JVM-Code zielt auf Java 17. Basic verwendet Kotlin, das Android-Gradle-Plugin,
Jetpack Compose, Material 3 und Coroutines. Minimum ist Android API 26, Ziel-API 36,
Compile-SDK 37.2. Vor Veröffentlichung die dann geltenden Play-Anforderungen prüfen.

1. Java Development Kit und Android SDK mit der passenden Plattform bereitstellen.
   `JAVA_HOME` sowie `ANDROID_HOME` oder `ANDROID_SDK_ROOT` setzen. Alternativ
   `sdk.dir` in der lokalen `local.properties` des Projekts verwenden.
2. `gradlew.bat projects` muss die Module `:app-basic`, `:idrive-runtime` und `:app`
   nennen. Ohne erkannten SDK-Pfad werden die Android-Module bewusst übersprungen.
3. `gradlew.bat :app-basic:assembleDebug` baut die Entwicklungsvariante.
   Die APK liegt unter `app-basic/build/outputs/apk/debug/`. Installation und
   Freigabe auf dem Gerät liegen beim Betreiber.
4. `gradlew.bat :app-basic:assembleRelease` prüft die verkleinerte Release-Variante.
   Für die Auslieferung ein signiertes App Bundle über den eigenen Freigabeprozess
   erzeugen. Das Projekt enthält keine Veröffentlichungsschlüssel.

Unter Linux oder macOS `./gradlew` statt `gradlew.bat` verwenden. Lab-Dist:
`./gradlew :app-basic:publishBasicDist` → `~/idrive-lab/dist/iDriveBasic-debug.apk`.
Am Handy **iDriveLab → Host → iDrive Basic holen** (wie AAIdrive Lab).

## Zuständigkeiten

- [app-basic](../../app-basic/src/main/kotlin/lab/idrive/basic/) besitzt Oberfläche,
  Berechtigungen und den Lebenszyklus. `MainActivity` bindet den Dienst,
  `BasicViewModel` kombiniert dessen Zustände zum unveränderlichen `Dashboard`.
  `BasicScreen` zeigt ausschließlich diesen Zustand und leitet Bedienaktionen weiter.
- [idrive-runtime](../../idrive-runtime/src/main/kotlin/lab/idrive/runtime/) hat keine
  Compose-Abhängigkeit. `BasicConnection` kapselt Android-Paketerkennung und den
  Anmeldevertrag. `TunnelLoop` steuert genau eine Verbindung. Lab und Basic teilen
  die Portliste `MyBmwTunnelPorts` und die Paketsichtbarkeit; das Lab-ViewModel
  mit seinen Diagnosefunktionen ist nicht Teil von Basic.
- `:capture` stellt transitiv `:protocol`, `:session` und `:domain` bereit.
  Das sind Bausteine, keine automatisch laufenden Dienste. Basic legt keine
  `RecordingSession` an. Keine zweite Socket-Leseschleife aus einer UI starten.
- [Debug](../../app-basic/src/debug/kotlin/lab/idrive/basic/) enthält den SFTP-Client
  und die lokale Konfiguration. [Release](../../app-basic/src/release/kotlin/lab/idrive/basic/)
  bietet dieselbe UI-Schnittstelle mit einem Play-Store-Link. Beide Source-Sets
  liefern `UpdatePanel` und `initialAccent`; nur eines wird pro Variante kompiliert.
- **Lab (7T + iDriveSim):** `scripts/lab-basic-idrivesim-verify.sh` — `adb reverse`
  auf Host-Listener `IDRIVESIM_TCP_ETCH_TUNNEL=1`, erwartet **Authentifiziert** und
  `ConnectionDiag`-Zeilen in logcat. Siehe
  `docs/lab-results/lab-results-20261217-basic-7t-idrivesim-tunnel.md`.
- Debug **Einstellungen → Diagnose senden:** Ringpuffer (`ConnectionDiagLog` in
  `idrive-runtime`) für Zustandswechsel, Tunnel-Port, SAS-Phasen und CDS
  (`cds/handle`, `cds/first_event`, `cds/handle_timeout`, … — ohne Payloads).
  Upload per SFTP nach `idrive-lab/inbox/basic-status/status-<UTC>.json`
  (Schema `idrive-basic-connection-status`, Version 1). Hilft bei „Tunnel verbunden,
  nicht angemeldet“ auf dem F20.

## Verbindung und Anmeldung

Der Besitzer ruft `BasicConnection.run()` in einer Coroutine auf und beobachtet
`state: StateFlow<ConnectionState>`. Ein zweiter gleichzeitiger Aufruf ist unzulässig.
Der Aufrufer beendet die Verbindung durch Abbruch und Abwarten der Coroutine.

1. `WAITING_MYBMW`: Kein aktiviertes myBMW-Paket in den unterstützten Regionen
   sichtbar. Installation und Aktivierung prüfen. Die App liest keinen Kontostatus aus.
2. `CONNECTING`: `127.0.0.1`, Ports 4004 bis 4008, maximal 750 ms pro Versuch.
   Kein Netzwerkscan und kein Proxy. Der erste erfolgreiche Socket wird weiterverwendet.
3. `WAITING_CAR`: Kein Tunnel gefunden oder Verbindung verloren. Erneute Prüfung
   nach drei Sekunden. Das ist keine Aussage über Zündung oder Bluetooth-Kopplung.
4. `CONNECTED`: Nur die TCP-Verbindung steht. Dieser Zustand ist nicht grün.
5. `AUTHENTICATED`: Erst nach expliziter Bestätigung des Anmeldeclients. Der Reader
   erkennt das Verbindungsende und verwirft die empfangenen Daten. Kein Payload-Log.
6. `ERROR`: Anmeldeclient fehlt, Anmeldung abgelehnt, Zeitlimit überschritten oder
   unerwarteter Fehler. Keine automatische Anmeldeschleife nach Ablehnung.
   Mit eingebundenem Client startet „Erneut versuchen“ einen neuen Lauf.

### Anmeldeclient

[BasicConnection.kt](../../idrive-runtime/src/main/kotlin/lab/idrive/runtime/BasicConnection.kt)
definiert `MyBmwLogin.authenticate(tunnel: Socket): Boolean`. Im Debug- und
Entwicklungsstand erfüllt [BasicApplication.kt](../../app-basic/src/main/kotlin/lab/idrive/basic/BasicApplication.kt)
das Interface über delegiertes `MyBmwTunnelSas` (Etch-SAS wie Lab, Material
`sas-app.p7b` in den Assets). `BasicScreen` prüft `applicationContext is MyBmwLogin`;
ohne Implementierung erscheint „Client fehlt“.

Für einen **Play-freigegebenen** OEM-Client gilt weiterhin:

1. Den für `lab.idrive.basic` zugelassenen myBMW-Client als Build-Abhängigkeit
   integrieren und dessen Anforderungen an Paket, Signierung und Einwilligung prüfen.
2. Dieselbe `Application`-Registrierung beibehalten; `authenticate` an den
   freigegebenen Client delegieren (Socket bleibt bei `TunnelLoop`).
3. Nur bei bestätigtem Erfolg `true` melden. Pro Verbindung ein Versuch;
   Zeitbudget 15 Sekunden. Keine fremden Anwendungsidentitäten oder Rohpaket-Logs.
4. Nach Abbruch Client-Ressourcen freigeben.

Der Anmeldeweg läuft über die offizielle myBMW-Anwendung (`signChallenge`).
Weitere F20-Fahrten mit neueren **versionName**-Builds sollten erneut per **Diagnose senden** dokumentiert werden (siehe Lab-Resultat F20 + Sim unten).

## Lebenszyklus und Bedienung

`MainActivity.onStart` fordert beim `BasicViewModel` die Bindung an `CarService`
mit `BIND_AUTO_CREATE` an. Das ViewModel verwendet nur den Application-Kontext.
Bei Rotation bleibt die Bindung bestehen. Ohne Hintergrundbetrieb endet der
Dienst nach der letzten Entbindung in `onStop` bzw. `onCleared`.
`collectLatest` beendet beim manuellen Neustart den alten Lauf vor dem neuen.
`onDestroy` bricht den Dienst-Scope ab. Der Dienst ist nicht exportiert.

Erst nach Anmeldung kann der Nutzer den Vordergrunddienst `connectedDevice` aktivieren.
Je nach Android-Version fragt Basic nach Gerätezugriff (ab API 31) und Benachrichtigungen
(ab API 33). Ablehnung verhindert nicht den Betrieb bei sichtbarer App.
Die laufende Benachrichtigung bietet „Hintergrundbetrieb beenden“. Bei Linkverlust
endet der Hintergrundbetrieb; solange die Activity gebunden bleibt, darf sie weiter
auf den Tunnel warten. Kein automatischer Neustart nach einem Prozessabbruch.
Vor einer Play-Freigabe Berechtigungsbedarf und Eignung des Diensttyps für die
tatsächlich angebundene Fahrzeugverbindung nachweisen.

`BasicScreen` nutzt ein **Burger-Menü** (`ModalNavigationDrawer`) mit zwei
Bereichen: **Fahrt** (Hauptbildschirm, Drawer-Eintrag `R.string.connection`) und **Einstellungen**. Die Kopfzeile
zeigt App-Name und einen **Status-Chip** (Live-Region für Barrierefreiheit).
`ConnectionBody` kombiniert `CarIllustration`, `DriveGauges` (zwei `RoundGauge`:
Drehzahl **0–6000** U/min, Geschwindigkeit **0–260** km/h, 270°-Skala, quadratische
Zifferblätter, lila Nadeln), `FuelAndEnergyCard` (Tank **Liter** aus CDS `tanklevel`, Reichweite, Verbrauch) und
bei Live-Daten `GpsPositionCard`. Ausgegraut, solange nicht `AUTHENTICATED`.
Mockup: [1797535851072.jpg](1797535851072.jpg). UI-Hilfsdateien:
`BasicUi.kt`, `RoundGauge.kt`, `DriveGauges.kt`. Hell/Dunkel folgt dem System;
Akzent ICE/IRIS/AMBER wie zuvor. Texte in `res/values/strings.xml` und
`res/values-en/strings.xml`, keine neuen Benutzertexte direkt in Kotlin.

### CDS-Telemetrie

Nach erfolgreicher Anmeldung startet `TunnelLoop` [BasicCdsTelemetry.kt](../../idrive-runtime/src/main/kotlin/lab/idrive/runtime/BasicCdsTelemetry.kt):
CDS-Handle anlegen, die sechs Properties subscriben (u. a. `driving.odometer`), Events in `StateFlow<CarTelemetry>`
schreiben. Decoder und Toleranz für HU-JSON liegen in
[BasicCdsValues.kt](../../domain/src/main/kotlin/lab/idrive/domain/BasicCdsValues.kt).
Bei Linkverlust werden Abonnements beendet und Anzeigen zurückgesetzt.
Cadence: [CdsSubscribeCadence.kt](../../domain/src/main/kotlin/lab/idrive/domain/CdsSubscribeCadence.kt).
Fehlerobjekte sind keine Messwerte — [CDS-Referenz](../DEVELOPER-CDS-PROPERTY-REFERENCE.md).

## Update-Kanäle

**Release:** „In Google Play nach Updates suchen“ öffnet die Store-Seite der eigenen
Paket-ID. Ohne Veröffentlichung existiert dort noch kein verfügbares Update.
Kein APK-Installer, keine SSH-Abhängigkeit, kein Nachladen ausführbaren Codes.

**Debug:** „Update laden“ liest genau eine Datendatei über das SSH File Transfer
Protocol (SFTP). Es ersetzt keine App-Version. Der Server benötigt nur Lesezugriff.

1. Hostname oder IPv4-Adresse, Port (Standard 22), Benutzer, geprüften öffentlichen
   Hostschlüssel als `Typ Base64` ohne Kommentar und Dateipfad eintragen.
   Standardpfad relativ zum SSH-Home: `idrive-lab/dist/basic.theme`.
   Unterstützte Schlüsseltypen im Eingabeformat: `ssh-ed25519`, `ssh-rsa`,
   `ecdsa-sha2-nistp256`. Unterstützung durch den installierten Provider prüfen.
2. „SSH-Einstellungen speichern“ persistiert nur diese fünf Felder.
   `ServerStore` isoliert die im Plan vorgesehene, inzwischen veraltete AndroidX-API
   `EncryptedSharedPreferences` mit Android Keystore im Debug-Code. Bei
   Speicherfehlern gibt es keinen Klartext-Fallback. Vor längerfristiger Nutzung
   eine Migration auf eine gepflegte Keystore-basierte Lösung vorsehen.
3. Passwort pro Abruf eingeben. Es wird nicht gespeichert und beim Start aus dem
   Eingabefeld entfernt. JSch verlangt den bekannten Hostschlüssel; Änderungen
   außerhalb der App bestätigen lassen. Kein automatisches Vertrauen beim Erstkontakt.
4. Die Datei enthält genau einen ASCII-Eintrag, zum Beispiel `basic-theme-v1:IRIS`.
   Erlaubt sind `ICE`, `IRIS`, `AMBER`, optional abschließende Zeilenumbrüche,
   insgesamt unter 64 Bytes. `readAccent` akzeptiert keine Befehle, URL oder APK.
   Nur der akzeptierte Akzentname wird lokal gespeichert. Bei Fehler bleibt der
   vorige Akzent erhalten. Nach 30 Sekunden oder beim Verlassen des Tabs wird der
   Transfer abgebrochen und die Sitzung geschlossen. Die Fahrzeuganmeldung bleibt
   davon unabhängig.

Neue App-Logik benötigt einen regulären Build. Für zusätzliche Datenformate Schema,
Größenlimit, erlaubte Felder und Verhalten bei unbekannter Version zuerst testen.

## Erweiterungen

1. **Neue Telefonansicht:** Funktionalität als eigenständige Composable mit eigenem
   Zustandsmodell. Neuen `BasicSection`-Eintrag und Drawer-Zeile in `BasicScreen`
   ergänzen. Keine Socket-, Speicher- oder Netzwerkarbeit beim Zeichnen.
2. **Weitere Fahrzeugwerte:** Basis-Pfad ist `BasicCdsTelemetry` plus
   `BasicCdsValues`. Property in Abonnementliste und Decoder ergänzen, UI in
   `DriveGauges` oder eigener Karte. Erst bei `AUTHENTICATED` starten; bei
   Linkverlust Werte leeren. Kein zweiter Reader am Tunnel-Socket.
   [CDS-Referenz](../DEVELOPER-CDS-PROPERTY-REFERENCE.md) für ID und Antwortklasse.
3. **Fahrzeugoberfläche:** Erst im Lab mit [freigegebenem Layout](../DEVELOPER-RHMI.md)
   und [statischer Grafik](../DEVELOPER-RHMI-GRAPHICS.md) abnehmen. Modell- und
   State-IDs gehören zur jeweiligen DESCRIPTION. Erst danach als optionales
   Feature übernehmen. Keine Lab-Handles oder Registrierungen nach Basic kopieren.
4. **Aufzeichnung:** eigene bewusste Produktentscheidung. Einwilligung, Speicherort,
   Löschung, Pseudonymisierung und Aufbewahrungszeit vor dem ersten Mitschnitt klären.

## Tests und Freigabe

- Ohne SDK: `python scripts/test_basic_contract.py` prüft XML, Sprachschlüssel,
  Platzhalter und Varianten-Grenzen. `python scripts/test_cds_reference.py` prüft
  Kataloge und Quellzuordnung. Beide verwenden nur die Python-Standardbibliothek.
- Mit SDK: `gradlew.bat :idrive-runtime:testDebugUnitTest :app-basic:testDebugUnitTest`
  prüft Fake-Sockets, Fehler und Abbruch sowie Statuszuordnung und Updateformat.
  `gradlew.bat :app-basic:ktlintCheck :app-basic:detekt :app-basic:lint` prüft
  Stil, Komplexität und Android-Regeln. Konfiguration: `.editorconfig` und
  `detekt.yml` in `app-basic/`. Die [Build-Pipeline](../../.github/workflows/android.yml)
  prüft beide Varianten und den Lab-Build. Nicht mit einem bestandenen Lauf verwechseln.
- Gerätetest im Stand: ohne myBMW starten, mit myBMW ohne Fahrzeug, mit Tunnel
  ohne Client und schließlich mit freigegebenem Client. Kontrollieren, dass
  ausschließlich die bestätigte Anmeldung grün wird. Verbindung trennen, erneut
  herstellen, App wechseln, Hintergrundbetrieb beenden, Berechtigungen ablehnen.
- Debug-Update mit falschem Hostschlüssel, zu großer Datei, falscher Version und
  gültigem Akzent prüfen. Im Release dürfen keine SSH-Felder erscheinen.
- Vor Veröffentlichung: App-Name und Markenrechte, SDK-/Ressourcenlizenzen,
  Signierung, Ziel-API, Barrierefreiheit, [Datenschutzerklärung](DATENSCHUTZ.md) samt Kontakt,
  Play-Datensicherheitsformular und Vordergrunddienst-Deklaration prüfen.
  Das Grundgerüst ist keine Play-Store-Freigabe.
