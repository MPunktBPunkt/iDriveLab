# iDrive Basic 0.2.16 – Entwicklerhandbuch

Basic ist eine zweite Android-Anwendung im selben Gradle-Projekt. Die Paket-ID
`lab.idrive.basic` unterscheidet sich von `lab.idrive.console`. Das ermöglicht
eine parallele Installation, überträgt aber weder Daten noch Freigaben von Lab.
Zum Testen immer nur einen Fahrzeugclient gleichzeitig betreiben.

**Lab-Konsole (nicht Endprodukt):** iDrive Basic ersetzt iDriveLab als **mobile Field-/Lab-Konsole**
— Verbindung, Debug-Kanal, Operator-Instructions, Chat, thematisch gekapselte Tabs (Fahrt, Fahrzeug,
Menü/RHMI, LAB, …). Forschungsstand, Capability Map, Missions und Orchestrierung liegen **host-seitig**
([RESEARCH-MISSION.md](RESEARCH-MISSION.md)). Spätere Fahrzeug-Apps entstehen aus der Capability Map
und sind **eigenständig**, nicht als Monolith in Basic.

**Funktionsgrenze:** Basic erkennt die installierte myBMW-App und prüft den lokalen
Tunnel. Eine grüne Anzeige verlangt eine bestätigte Anmeldung. Für die neue App-ID
liegt kein freigegebener Anmeldeclient im Quellbaum. Die App versucht trotzdem dieselbe
**TCP-Etch-SAS-Kette** wie iDriveLab (`MyBmwTunnelSas`: `sas_certificate` → Challenge →
`signChallenge` über myBMW → `sas_login` auf dem bereits geöffneten Tunnel-Socket).
Ab **0.2.6.8** liegen mehrere **APP-P7B**-Varianten in
`app-basic/src/main/assets/secrets/` (im privaten Repo); Gradle kopiert von
`~/idrive-lab/dist/` nur noch, wenn dort **kein** gebündeltes `sas-app.p7b` existiert.
Details und W0-geprüfte Digests: [BUNDLED-LAB-ASSETS.md](BUNDLED-LAB-ASSETS.md).
**F20-Feldnachweis (2026-12-17):** `lab.idrive.basic` **0.1.10** erreichte **AUTHENTICATED** am myBMW-Tunnel (**4007**), SAS **`kit_merge_external_app_p7b`** / **`b512116d5a65f0fc`** — Inbox `basic-status/status-20261217-161849Z.json` und `…162252Z.json`; siehe [lab-results-20261217-f20-idrive-basic-authenticated.md](../lab-results/lab-results-20261217-f20-idrive-basic-authenticated.md). Es gibt keine Fahrtaufzeichnung und keine direkte Bluetooth-Verbindung. Der Tab **Menü**
meldet den AM-Eintrag und kann die akzeptierte ID5-DESCRIPTION unter Spotify-SAS öffnen
([Tab „Menü“](#tab-menü-am-eintrag), [ID5-Landkarte](ID5-DESCRIPTION-MAP.md)). Eigene
Basic-Layouts bleiben am F20 bei `setResource failed.`. Nach **AUTHENTICATED**
liest Basic nur die CDS-Gruppen, die ein Tab anzeigt (kein Vollkatalog, siehe
[CDS-Gruppen](#cds-gruppen-und-telemetrie)). Messwerte leben im `Dashboard`/`CarTelemetry`; der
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

Unter Linux oder macOS `./gradlew` statt `gradlew.bat` verwenden. PNG-Zifferblätter
und Fahrzeuggrafiken: Quellen in [`docs/basic/assets/`](assets/README.md), nach Änderung
`./scripts/sync-basic-drawable-sources.sh`, dann neu bauen. Lab-Dist:
`./gradlew :app-basic:publishBasicDist` → `~/idrive-lab/dist/iDriveBasic-debug.apk`.
Am Handy **iDriveLab → Host → iDrive Basic holen** (wie AAIdrive Lab).

**Debug-Menü-Profile:** Ab 0.2.6.8 sind alle Experiment-Profile im normalen App-Start sichtbar
(`EXPOSE_FIELD_TEST_PROFILES` standardmäßig an; abschalten: `-PbasicFieldProfiles=false`).
Dist-Name bleibt `iDriveBasic-debug.apk`. ID5-Experimente: [DEVELOPER-MENU-RHMI.md](DEVELOPER-MENU-RHMI.md#id5-spotify-profile-0268).

## Zuständigkeiten

- [app-basic](../../app-basic/src/main/kotlin/lab/idrive/basic/) besitzt Oberfläche,
  Berechtigungen und den Lebenszyklus. `MainActivity` bindet den Dienst,
  `BasicViewModel` kombiniert dessen Zustände zum unveränderlichen `Dashboard`.
  `BasicScreen` zeigt ausschließlich diesen Zustand und leitet Bedienaktionen weiter.
- [idrive-runtime](../../idrive-runtime/src/main/kotlin/lab/idrive/runtime/) hat keine
  Compose-Abhängigkeit. `IdriveConnection` kapselt Android-Paketerkennung, den
  Anmeldevertrag und die CDS-Abfrage. `TunnelLoop` steuert genau eine Verbindung,
  `EtchSession` besitzt den einzigen Reader am Tunnel-Socket und `CdsClient` liest
  darüber genau die angefragten Properties. Nichts davon kennt Basic-Anzeigen. Lab und Basic teilen
  die Portliste `MyBmwTunnelPorts` und die Paketsichtbarkeit; das Lab-ViewModel
  mit seinen Diagnosefunktionen ist nicht Teil von Basic.
- [idrive-auth-sas](../../idrive-auth-sas/src/main/kotlin/lab/idrive/security/) — OEM
  `OemSecurityBridge`, Zertifikatsstrategien; kein Tunnel.
- [feature-cds](../../feature-cds/src/main/kotlin/lab/idrive/feature/cds/) — CDS-Reducer
  (`CarTelemetry`, `VehicleState`, `CdsDashboard`) ohne Compose.
- Neue Apps: [BAUKASTEN.md](BAUKASTEN.md), Module: [MODULES-IST.md](MODULES-IST.md),
  API: [RUNTIME-API.md](RUNTIME-API.md).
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
- Debug **Einstellungen → Diagnose senden:** SFTP nutzt die **gespeicherten** SSH-Felder
  aus `ServerStore` (nach **SSH-Einstellungen speichern**), nicht ungespeicherte
  Formularänderungen; Passwort aus Eingabe oder verschlüsseltem Speicher. Bei Fehlern
  zeigt die UI die JSch-Meldung (z. B. Auth fail vs. Host-Key). Ringpuffer (`ConnectionDiagLog` in
  `idrive-runtime`) für Zustandswechsel, Tunnel-Port, SAS-Phasen und CDS
  (`cds/handle`, `cds/first_event`, `cds/handle_timeout`, … — ohne Payloads).
  Ausnahme ab 0.1.19 für die zwei unbelegten Werte: `cds/gear_code` (jeder neue Code)
  und `cds/consumption_sample` (Rohwert und Rate, höchstens alle 10 s). Keine Positionen
  oder Kennungen. Ab 0.1.20 zusätzlich `cds/vehicle_code` (Feld und Code, z. B.
  `door.driver`, `trunk`, `seat.seatOccupiedDriver`, `belt.centerRear`, `pdcStatus`),
  jeweils nur bei einem neuen Code; PDC-Abstände werden nicht protokolliert.
  Upload per SFTP nach `idrive-lab/inbox/basic-status/status-<UTC>.json`
  (Schema `idrive-basic-connection-status`, Version 1). Hilft bei „Tunnel verbunden,
  nicht angemeldet“ auf dem F20.

## Verbindung und Anmeldung

Der Besitzer erzeugt `IdriveConnection(context, cdsProperties)`, ruft `run()` in einer
Coroutine auf und beobachtet `state: StateFlow<ConnectionState>` sowie
`cdsEvents: SharedFlow<CdsEvent>`. Ein zweiter gleichzeitiger Aufruf ist unzulässig.
Der Aufrufer beendet die Verbindung durch Abbruch und Abwarten der Coroutine.

1. `WAITING_MYBMW`: Kein aktiviertes myBMW-Paket in den unterstützten Regionen
   sichtbar. Installation und Aktivierung prüfen. Die App liest keinen Kontostatus aus.
2. `CONNECTING`: Zuerst ggf. Host/Port aus myBMW **Car Accessory** (`CarAccessoryListener`
   in `:idrive-runtime`), sonst `127.0.0.1`, Ports 4004 bis 4008, bis **2,5 s** pro Versuch.
   Der erste erfolgreiche Socket wird weiterverwendet.
3. `WAITING_CAR`: Kein Tunnel gefunden oder Verbindung verloren. Erneute Prüfung
   nach drei Sekunden; `tunnel/no_port` nur beim Übergang CONNECTING→WAITING_CAR (Diagnose-Ring).
   `CarService` läuft als Foreground schon während CONNECTING (nicht erst nach Auth).
4. `CONNECTED`: Nur die TCP-Verbindung steht. Dieser Zustand ist nicht grün.
5. `AUTHENTICATED`: Erst nach expliziter Bestätigung des Anmeldeclients. Die
   `EtchSession` liest bis zum Verbindungsende; ohne angefragte Properties wird nur
   gelesen und verworfen. Kein Payload-Log.
6. `ERROR`: Anmeldeclient fehlt, Anmeldung abgelehnt, Zeitlimit überschritten oder
   unerwarteter Fehler. Keine automatische Anmeldeschleife nach Ablehnung.
   Mit eingebundenem Client startet „Erneut versuchen“ einen neuen Lauf.

### Anmeldeclient

[IdriveConnection.kt](../../idrive-runtime/src/main/kotlin/lab/idrive/runtime/IdriveConnection.kt)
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

Solange die Activity gebunden ist, läuft `CarService` als Vordergrunddienst mit
Status-Benachrichtigung (auch während `CONNECTING`). Der Schalter **Verbindung im
Hintergrund halten** in den Einstellungen erscheint erst nach **AUTHENTICATED** und
startet bei Bedarf erneut den Dienst mit den nötigen Berechtigungen.
Je nach Android-Version fragt Basic nach Gerätezugriff (ab API 31) und Benachrichtigungen
(ab API 33). Ablehnung verhindert nicht den Betrieb bei sichtbarer App.
Die laufende Benachrichtigung bietet „Hintergrundbetrieb beenden“. Bei Linkverlust
endet der Hintergrundbetrieb; solange die Activity gebunden bleibt, darf sie weiter
auf den Tunnel warten. Kein automatischer Neustart nach einem Prozessabbruch.
Vor einer Play-Freigabe Berechtigungsbedarf und Eignung des Diensttyps für die
tatsächlich angebundene Fahrzeugverbindung nachweisen.

`BasicScreen` nutzt ein **Burger-Menü** (`ModalNavigationDrawer`). Immer sichtbar:
**Fahrt** (`R.string.connection`), **Fahrzeug**, **Menü** (`ic_hu_menu`, vorletzter Eintrag),
**Einstellungen** (letzter Eintrag).
Optional **Experte** (`BasicSection.EXPERT`, `ic_expert`, vor **Menü**), wenn in **Einstellungen**
die Checkbox **Experte** aktiv ist (`BasicPrefs`, Standard aus).
Titel, Icon und CDS-Gruppen jedes Eintrags stehen in `BasicSection`. Die Kopfzeile
zeigt App-Name, darunter den Namen des Tabs, und einen **Status-Chip** (Live-Region für Barrierefreiheit).
Drawable-Quellen liegen unter [`docs/basic/assets/`](assets/README.md); nach Bearbeitung
`./scripts/sync-basic-drawable-sources.sh` ausführen.

`ConnectionBody` kombiniert `CarIllustration` (Front-Neon `drive_car_front.png`, Quelle
`docs/basic/assets/drive_car_front_source.png`, `ColorFilter.tint`: Accent sonst, **`BasicLiveGreen`** bei
`AUTHENTICATED`), `DriveGauges` (zwei `RoundGauge`:
Drehzahl **0–6000** U/min, Geschwindigkeit **0–260** km/h, 270°-Skala, quadratische
PNG-Zifferblätter `gauge_rpm_dial` / `gauge_speed_dial` (Quelle `docs/basic/assets/gauge_*_dial_source.png`),
lila Nadel in Compose), darunter den **Gang-Code** (`driving.gear` roh, „Code,
Zuordnung unbelegt“), `FuelAndEnergyCard` (Tank **Liter** aus CDS `tanklevel`, Reichweite, Verbrauch),
die Karte **Verbrauchszähler** (`engine.consumption` roh, Momentanwert in ml/100 km aus ΔZähler/s)
und bei Live-Daten `GpsPositionCard`. „Verbrauch (geschätzt)“
in der Kilometerkarte ist Strecke × Ø-Verbrauch, kein Fahrzeugwert. Ausgegraut, solange nicht `AUTHENTICATED`.
Mockup: [mockup-drive-ui.jpg](screenshots/mockup-drive-ui.jpg). UI-Hilfsdateien:
`BasicUi.kt`, `RoundGauge.kt`, `DriveGauges.kt`. Hell/Dunkel folgt dem System;
Akzent ICE/IRIS/AMBER wie zuvor. Texte in `res/values/strings.xml` und
`res/values-en/strings.xml`, keine neuen Benutzertexte direkt in Kotlin.

### CDS-Gruppen und Telemetrie

Gruppen stehen in [CdsGroup.kt](../../domain/src/main/kotlin/lab/idrive/domain/CdsGroup.kt):

| Gruppe | Properties |
|--------|------------|
| `DRIVE` | `engine.RPMSpeed`, `driving.speedActual`, `driving.gear`, `engine.torque`, `driving.acceleration` |
| `MILEAGE` | `driving.odometer` |
| `FUEL` | `sensors.fuel`, `driving.averageConsumption`, `engine.consumption` |
| `POSITION` | `navigation.GPSPosition` |
| `PARKING` | `sensors.PDCStatus`, `sensors.PDCRangeFront`, `sensors.PDCRangeRear` |
| `OPENINGS` | `sensors.doors`, `sensors.trunk` |
| `OCCUPANCY` | `sensors.seatOccupiedDriver`, `…Passenger`, `…RearLeft`, `…RearRight`, `sensors.seatbelt` |
| `CLIMATE` | `sensors.temperatureInterior`, `sensors.temperatureExterior` |

Jeder `BasicSection`-Eintrag in `BasicScreen` nennt seine Gruppen (`cds`). **Fahrt** zeigt
die ersten vier, **Fahrzeug** die letzten vier, **Einstellungen** keine (zusammen 22 Properties).
Die drei `PARKING`-Register laufen mit 300 ms: `CarService` übergibt
`CdsPolicy.F20.copy(fastProperties = …)`; alle anderen folgen `CdsSubscribeCadence`. `CarService` übergibt die Vereinigung
(`BasicSection.cdsProperties`) einmal pro Anmeldung an `IdriveConnection`. Ein Abbestellen
beim Tabwechsel gibt es nicht: das HU-Protokoll hat dafür keinen gemessenen Aufruf.

Ablauf nach der Anmeldung ([CdsClient.kt](../../idrive-runtime/src/main/kotlin/lab/idrive/runtime/CdsClient.kt)):
400 ms warten, `cds_create`, bis 8 s auf das Handle warten, dann je Property Abo (wenn die
[Cadence](../../domain/src/main/kotlin/lab/idrive/domain/CdsSubscribeCadence.kt) es erlaubt)
und einmal `cds_getPropertyAsync`, 60 ms Abstand. Diese F20-Werte stehen in `CdsPolicy.F20`.
Namen ohne Katalog-Ident werden übersprungen (`cds/unknown_property`). Ohne Handle wird bis
zum Verbindungsende nur gelesen; ein neuer Versuch kommt erst mit der nächsten Verbindung.

`CarTelemetry.withCdsEvent` in `:feature-cds` übernimmt nur Ereignisse der Klasse `VALUE`.
Fehlerobjekte, leere Werte und Sentinels (-1/255) ändern nichts; ein nicht lesbares Feld
behält seinen letzten Wert. Bei Linkverlust bleiben die letzten Werte sichtbar, nur die
Zählerrate wird gelöscht. Bei neuer Authentifizierung beginnt `CarTelemetry` ab 0.2.6 leer. Decoder liegen in
[BasicCdsValues.kt](../../domain/src/main/kotlin/lab/idrive/domain/BasicCdsValues.kt),
Antwortklassen in der [CDS-Referenz](../DEVELOPER-CDS-PROPERTY-REFERENCE.md).

**Gang-Code:** Am F20 (Feld Dez 2026, CPH2581) meldet `driving.gear` in Rückwärts **2**, sonst
durchgehend **0** (Vorwärtsgänge/Neutral/P nicht getrennt). Basic zeigt für **2**
„Rückwärts“, sonst den Rohcode. `engine.consumption` stieg in Feldsitzungen stetig
(z. B. 39612 → 39769 in etwa 1,1 s) und ist damit vermutlich ein Zähler, **nicht** l/100 km.
Einheit und Bedeutung des Rohzählers sind offen. `CounterRate` berechnet weiterhin ΔZähler/s;
Feldvergleich mit dem Kombi-Momentanzeiger (Dez 2026) legt nahe, dass diese Ableitung
numerisch **ml/100 km** entspricht — Basic zeigt daraus **l/100 km** (÷ 1000) plus den
rohen Anstieg/s zum Weiterbeobachten.

### Tab „Fahrzeug“ (Rohcode-Modus)

`VehicleBody` zeigt oben die Top-Down-Grafik `VehicleHero`: Bitmap
`res/drawable-nodpi/vehicle_hero.png` (Quelle `docs/basic/assets/vehicle_hero_source.png`,
1086×1448 RGBA ohne PDC/Text), darüber live PDC-Bögen, Tür-Amber bei abweichendem Code und
Compose-Badges (`VehicleCanvas.kt`; Beschriftungen aus den Ressourcen)
und darunter vier Karten: Klima & Temperatur (mit Verlauf der letzten 60 Werte seit App-Start),
Türen & Klappen, Sitzbelegung & Gurte, Parksensoren. Zustand und Reducer:
`VehicleState.withCdsEvent` (nur `VALUE`), Decoder: `VehicleCdsValues` in `:domain`.

Am F20 sind nur Ruhewerte gemessen, nicht die Bedeutung anderer Codes. Deshalb gilt:

- Türen und Kofferraum: `0` ist der in allen Fahrten gemessene Ruhewert. Jeder andere Code
  wird in Amber hervorgehoben und als „Code N“ angezeigt — das heißt **nicht** „offen“.
- Sitze und Gurte: PNG-Figuren `seat_occupant_belt_open` / `seat_occupant_belt_fastened`
  (Quellen in `docs/basic/assets/`, Logik `VehicleOccupancy` in `:domain`):
  Icon nur bei vorläufiger Belegung (F20: Code `0` leer, `4` belegt); Gurt Code `1` = angelegt.
  Mitte hinten nur über `centerRear`. Rohcodes weiterhin in der Karte „Sitzbelegung & Gurte“.
  Feldmessplan: [Vorlage](../lab-results/lab-results-TEMPLATE-basic-f20-vehicle-codes.md).
- `PDCStatus` (gemessen `1`, `2`) und übrige Sensoren wie zuvor.
- PDC: sechs Segmente je Seite; `254` wurde ohne Hindernis gemeldet und gilt als frei.
  Kleinere Rohwerte erleuchten mehr Ringe (`ringsFor`); angezeigt wird der kleinste Rohwert
  mit „(roh)“, ohne Einheit.
- Die Türzuordnung links/rechts in der Grafik folgt den Schlüsselnamen (`driver` links,
  Linkslenker). Gurt-Schlüssel `driverRear`/`passengerRear` stehen bei hinten links/rechts.
- Temperaturen in °C (gemessen 1,5 bis 10,0).

**Messplan zur Belegung der Codes** (am stehenden Fahrzeug, Basic verbunden, danach
„Diagnose senden“; Auswertung über `cds/vehicle_code`):

1. Jede Tür einzeln öffnen und schließen, dann den Kofferraum; Reihenfolge und Uhrzeit notieren.
2. Beifahrersitz und die hinteren Sitze nacheinander belegen und wieder freigeben.
3. Gurte einzeln anlegen und lösen, auch Mitte hinten.
4. PDC einschalten (Rückwärtsgang bzw. Taste); vorne und hinten ein Hindernis in bekanntem
   Abstand (z. B. 50 cm, 100 cm) vor das mittlere Segment stellen und die Abstände notieren.
   Für PDC-Abstände braucht es zusätzlich eine Lab-Session, weil `cds/vehicle_code` nur den Status loggt.
5. Ergebnisse als Lab-Resultat ablegen; erst danach Klartexte („offen“, „belegt“, „cm“) einführen.

### Tab „Menü“ (AM-Eintrag)

Stufe 1 des eigenen HU-Menüpunkts. Der Tab abonniert keine CDS-Properties (`BasicSection.MENU`
hat leeres `cds`, die Vereinigung bleibt bei 22). Logik in [`:feature-rhmi`](../../feature-rhmi/README.md),
UI in `MenuBody.kt`.

**Belegstand:**

| Aussage | Stand | Quelle |
|---------|-------|--------|
| `am_create` → `am_addAppEventHandler` → `am_registerApp` (Kategorie Multimedia) ohne Exception, Eintrag in der Liste sichtbar | F20-Feld, Lab 0.4.4 (`lab.idrive.console`) | [lab-results-20261216-f20-idrivelab-044-hu-menu-cds.md](../lab-results/lab-results-20261216-f20-idrivelab-044-hu-menu-cds.md), Session `075256` |
| Tipp auf den Eintrag → `am_onAppEvent` (`amAppId`, Ident) ca. 10 s nach Registrierung | F20-Feld, Lab 0.4.4 | dieselbe Session |
| Nach dem Tipp dreht die HU einen gelben Ladekreis | F20-Feld | dieselbe Session |
| Eigene RHMI-DESCRIPTION → `setResource failed.`, danach `Error: 204` / `RHMI application was already connected` | F20-Feld, Lab 0.4.1–0.4.13 | [DEVELOPER-RHMI.md](../DEVELOPER-RHMI.md) |
| `am_create` → … → `am_registerApp` unter `lab.idrive.basic`, Eintrag sichtbar | F20-Feld, Basic **0.2.1** | [lab-results-20261221-f20-basic-0.2.1-hu-menu.md](../lab-results/lab-results-20261221-f20-basic-0.2.1-hu-menu.md) |
| Tipp → `am_onAppEvent`, HU-Ladekreis (ohne freigegebenes RHMI) | F20-Feld, Basic **0.2.1** | dieselbe Quelle |
| ID5 + Spotify-SAS + `lab.idrive.basic.rhmi`: Upload, READY, View | F20-Feld **#27 / #33 / #34**; Shell-Wire **#36/#37** | [#34](../lab-results/lab-results-20261224-f20-basic-0212-run34-ready.md), [25.12.](../lab-results/lab-results-20261225-f20-basic-0215-dec25-tagesauswertung.md) |
| Multimedia-Referenz unter Smartthings-SAS | Upload reject (E18) | [F20-Feldtest](DEVELOPER-MENU-RHMI.md#f20-feldtest) |
| Eigenes RHMI-Minimal (Asset) unter `lab.idrive.basic.rhmi` → `setResource failed.` | F20-Feld, Basic **0.2.2**, RHMI-Handle **21** | [lab-results-20261221-f20-basic-0.2.2-hu-menu-rhmi.md](../lab-results/lab-results-20261221-f20-basic-0.2.2-hu-menu-rhmi.md) |
| Nach RHMI-Ablehnung: Menü-Tipp → `am_onAppEvent`, kein `rhmi_triggerEvent` | F20-Feld, Basic **0.2.2** | dieselbe Quelle |
| E22: Einzeldruck → `actionId` und ACK/`confirmId` | **offen** | [E22](E22-ACTION-RESEARCH.md) |

**Ablauf** (`AmMenuClient`, Spec `AmAppSpec.BASIC` = `lab.idrive.basic`, Name „iDrive Basic“,
Ident `lab.idrive.basic.am`): Button **Menüeintrag anmelden** (nur bei **AUTHENTICATED** und
Phase *nicht angemeldet*/*fehlgeschlagen*) → `am_create` (Handle aus `result`) →
`am_addAppEventHandler` → `am_registerApp`, je bis 8 s auf `_result_*`. Ohne Handle, bei
Zeitlimit oder `exceptionText` endet der Versuch mit *fehlgeschlagen*; ein neuer Versuch ersetzt
den alten. Ohne Stufe-2-Schalter wird **kein** RHMI hochgeladen und nach dem Tipp nichts
gesendet — der Ladekreis ist erwartet. Bei Linkverlust ist der Eintrag weg (Hinweis „neu
anmelden“), die Zahl der Tipps bleibt bis zum App-Ende stehen.

**Stufe 2 (Experiment):** Ab 0.2.6 zeigt `basic-vehicle` („Basic · Fahrzeugdaten“) im
Simulator fünf Live-Werte aus `CarTelemetry` und einen Aktualisieren-Button (Abnahme offen).
Das Vergleichsprofil `basic-minimal` startet nach AM-Registrierung
`rhmi_create` und die `rhmi_setResourceCached`-Kette (DESCRIPTION ~1 KiB aus
`app-basic/src/main/assets/rhmi/rhmi_basic_minimal_description.xml`, Metadaten
`lab.idrive.basic.rhmi`). Profil `am-only` = nur Stufe 1. Ab **0.2.13** ist am Fahrzeug
das ID5-Feldprofil **`id5-spotify-basic-rhmi`**; die volle Matrix bleibt auf iDriveSim.
Bei `ready` sendet die App beim Tipp `rhmi_triggerEvent`, bei Minimal, Static und Fahrzeugdaten
auch `rhmi_setData`. Die Multimedia-Referenz ist ein Layout-Test; ab **0.2.6.7** kann sie auf
iDriveSim zusätzlich eine [Demo-Shell](DEVELOPER-MENU-RHMI.md#multimedia-shell-0267) mit
lokaler Playlist bedienen — weiterhin ohne Spotify-/AV-Anbindung.
Ab **0.2.6.3** führt der Debug-Tab **Menü** den lokalen Versuchsverlauf mit Bewertung und
Kommentar. Ab **0.2.6.4** ergänzt [Deep Logging](DEVELOPER-MENU-RHMI.md#deep-logging-0264)
eine Richtungszeitleiste (`TX`/`RX`/`LOCAL`), Etch-Antwort-Korrelation, AM-Roundtrip-Messung,
`endReason` und automatische `analysis` (fehlende/offene Antworten, nur gesendete Schritte).
Die Zeilen liegen lokal in `files/field-runs/*.jsonl`; die volle `timeline` steckt erst im
JSON-Export. [Senden](DEVELOPER-MENU-RHMI.md#senden-im-menü) überträgt ausschließlich den
ausgewählten Versuch; die vollständige Verbindungsdiagnose bleibt unter Einstellungen.
**Nächster Versuch – neu verbinden** gibt die Auswahl ohne App-Neustart wieder frei.
Ab **0.2.6.5** startet der [F20-Feldtest am OnePlus 12](DEVELOPER-MENU-RHMI.md#f20-feldtest)
direkt im Debug-Tab. Ab **0.2.13** ist am F20-Feldtest nur `id5-spotify-basic-rhmi` das ID5-Gate (`vehicleFieldRun`).
Ab **0.2.16** gibt es zusätzlich **`id5-basic-lab`** (gleiche ID5-Bytes, kein Feldlauf-Gate):
Metadaten/Cover/Playlist/Monitor im Menü-Tab — [ID5-BASIC-LAB-PROFILE](ID5-BASIC-LAB-PROFILE.md).
`basic-vehicle` bindet „Aktualisieren“ an Aktion 101. Die sichtbare ID5-Shell ist
`audioHmiState` 24 ([Landkarte](ID5-DESCRIPTION-MAP.md)). `analysis.interaction`
trennt Aktion, lokalen Versand und HU-Rückmeldung. Ein lokaler Versand ist keine
bestätigte Fahrzeugbedienung.
Ab **0.2.6.6** schließt **Senden** einen offenen Feld-Lauf mit `endReason=EXPORT_SNAPSHOT`.
Ab **0.2.6.7** ergänzt die Referenz-Shell `analysis.interaction` um transportnahe Aktionen
(272/334/…), sofern sie im Export vorkommen — kein Nachweis echter Medienwiedergabe.

#### DESCRIPTION ohne neue APK? (Hintergrund + geplanter Debug-Weg)

Die HU prüft beim Upload **nicht**, ob die XML aus der APK kam. Ablauf auf dem Wire:

1. `rhmi_checkResource` — MD5 + Größe: hat die HU diese Bytes schon im Cache?
2. Bei Cache-Miss: `rhmi_setResource` — HU **`verifyResource`**: SHA-256 der Payload in
   `SAS.Digests.RHMIDescriptions` (und ggf. TEXTDB/IMAGEDB) des **aktuellen** SAS-APP-Zertifikats?

| Ziel | Hilft Sync/Dropdown statt APK? |
|------|--------------------------------|
| **XML-Layout iterieren** (IDs, `hmiState`, Texte) — Ergebnis am F20 oft weiterhin `setResource failed.` | **Ja** für den **Entwicklerzyklus** (kein `./gradlew` + `adb install` pro Tweaking), **nein** für das **Whitelist-Ergebnis**, solange der Digest nicht im P7B steht |
| **Freigegebenes Paket** exakt aus `rhmi-authorized/` testen | **Ja** — Dateien vom Research-Host nachziehen, SHA in der UI anzeigen, erneut anmelden |
| **ID5-Spotify-XML** unter `lab.idrive.basic` senden | Unter Smartthings-SAS: `setResource failed.` (E18). Unter Spotify-SAS: Upload/READY/View **FIELD** (#27, #33, #34) |
| **AM-Eintrag** (`am_registerApp`) | Unabhängig von DESCRIPTION — Asset in APK ist egal |

**iDriveLab-Vorbild:** Tab RHMI mit **Bundle-Dropdown** (`LAB_MINIMAL`, `LAB_MENU`, `AUTHORIZED`,
`IMPORTED` aus `files/rhmi/imported/`) — siehe [`RhmiExperiment.kt`](../../app/src/main/kotlin/lab/idrive/console/lab/RhmiExperiment.kt),
[DEVELOPER-RHMI-EXPERIMENTS.md](../DEVELOPER-RHMI-EXPERIMENTS.md).

**Ab 0.2.3 (Debug):** Profil-Buttons (eingebaut + nach SFTP-Sync) und **RHMI-Profile
synchronisieren** (`idrive-lab/dist/basic-rhmi/`, gleiche Zugangsdaten wie Theme-Update).
Auswahl gilt für den **nächsten** Klick **Menüeintrag anmelden** (nach Trennung neu, falls RHMI
„already connected“). **SHA-256 (Kurz)** pro Profil — Digest-Abgleich ohne APK-Build.
Beispiel-Layout: `docs/basic/assets/basic-rhmi/`.

Die Sitzung teilt `IdriveConnection.session` mit dem `CdsClient` (ein Reader). Antworten werden
nach Namen zugeordnet; `_result_am_*` und `_result_cds_*` kollidieren nicht.

**Anzeige:** stilisierte HU-Liste mit der Zeile „iDrive Basic“ (grau / Akzent / rot, kurzes
Aufleuchten bei jedem Tipp), Zähler und Zeit des letzten Tipps; Schritt-Chips
create/addAppEventHandler/registerApp; Karte **HU-Fehler** mit wörtlichem `exceptionText`
(max. 20); Karte **Protokoll AM/RHMI** (max. 80 Zeilen) mit allen `am_*`, `rhmi_*`,
`_result_am_*`, `_result_rhmi_*`, `ServiceException`, `SecurityException` samt dekodierten
Feldern (`result`, `handle`, `ident`, `amAppId`, `amEventDetail`, `actionId`, `eventId`, …), nie
Payload-Bytes. **Kopieren** legt Protokoll und Fehler als Text in die Zwischenablage.

`ResearchStreamDecoder` setzt `exceptionText` jetzt auch für `_result_am_*` und
`ServiceException` und erkennt zusätzlich „invalid“ und „already connected“.

**Diagnose-Tags** (`ConnectionDiagLog`, in der Debug-Diagnose-JSON): `am/create`, `am/handle`,
`am/registered`, `am/app_event`, `am/failed`, `am/error`; bei Stufe 2 zusätzlich `rhmi/bootstrap`,
`rhmi/ready`, `rhmi/failed` — ohne Payloads.

**Messplan F20** ([Vorlage](../lab-results/lab-results-TEMPLATE-basic-f20-hu-menu.md)): Basic
verbunden, **Menüeintrag anmelden**, auf der HU in der Medienliste nach „iDrive Basic“ suchen,
den Eintrag antippen, Reaktion der HU notieren, **Kopieren** und **Diagnose senden**. Nur ein
Fahrzeugclient gleichzeitig (iDriveLab mit Auto-HU-Menü aus).

### Tab „Experte“ (optional, Labor)

Nur bei aktivierter Checkbox in **Einstellungen**. Der Tab abonniert **keine** zusätzlichen
CDS-Properties (`BasicSection.EXPERT` hat leeres `cds`); die Standard-Abos der Tabs Fahrt/Fahrzeug
bleiben unverändert. Messungen laufen als **Ad-hoc**-Lesungen über
`CarService.readExpertProperty` → `IdriveConnection.readCdsProperty` (ein `getPropertyAsync`
pro Aufruf, gleiche Timeouts wie der Runtime-Client).

**Auswahl:** Zwei Dropdowns füllt `CdsCatalogIndex` aus der gebündelten
`cds-property-catalog.json` (Classpath über `:domain`, gleiche Namen wie am Etch-Draht).
**Bereich** = Gruppenpräfix vor dem ersten Punkt (`controls`, `driving`, …).
**Register** listet die Blätter der Gruppe; **oberster Eintrag immer „alle“**.
Bei **alle** liest **Lesen** nacheinander jedes Register des Bereichs und zeigt die
Antworten untereinander (Fehler pro Property einzeln).

**Modi (Chips):**

| Modus | Verhalten |
|-------|-----------|
| **Einzel** | Ein Register (oder **alle** des Bereichs) per **Lesen** |
| **Intervall** | Nur für **ein** konkretes Register (nicht bei **alle**); Intervall 200–60 000 ms; Schleife in `BasicViewModel.startExpertWatch` bis **Beobachtung stoppen** oder Fehler. Bis **180** Punkte (`EXPERT_MAX_SAMPLES`); Kurve in `ExpertIntervalChart` mit Auto-Skala auf extrahierte Zahlen (`ExpertCdsScalar`). |

**Kopieren:** Button **Kopieren** legt Plain-Text in die Zwischenablage (`ExpertClipboardText`):
`# idrive-basic-expert`, `selection=…`, dann `kind=single` | `batch` | `interval`.
Einzel/Batch enthalten `property`, `quality`, optional `scalar`, `raw=` (HU-JSON).
Intervall liefert tabgetrennte `elapsed_ms`/`scalar`-Zeilen plus Block `last_read` (kein
vollständiges JSON pro Zwischenpunkt). Für Auswertung in Editor, Tabellenkalkulation oder
Notizen gedacht.

**UI-Code:** `ExpertPanel.kt`, `ExpertChart.kt`, `ExpertClipboardText.kt`;
Zustand `ExpertCdsReadState` in `BasicViewModel`. Qualitätslabels wie
`CdsPropertyClassification` (`VALUE`, `ERROR`, `EMPTY`, `SENTINEL`).

## Update-Kanäle

**Release:** „In Google Play nach Updates suchen“ öffnet die Store-Seite der eigenen
Paket-ID. Ohne Veröffentlichung existiert dort noch kein verfügbares Update.
Kein APK-Installer, keine SSH-Abhängigkeit, kein Nachladen ausführbaren Codes.

**Debug/Lab:** „Update laden“ holt `basic.theme` per SFTP (Akzent). **„Update holen“**
lädt `idrive-lab/dist/iDriveBasic-debug.apk` (wie iDriveLab Host) und startet den
Android-Installationsdialog — gleiche SSH-Zugangsdaten, Signatur muss passen
(`publishBasicDist` am Forschungshost).

1. Hostname oder IPv4-Adresse, Port (Standard 22), Benutzer und Pfad eintragen.
   Standardpfad relativ zum SSH-Home: `idrive-lab/dist/basic.theme`.
   **Kein Hostschlüssel-Feld** — Debug-SFTP nutzt Passwort-Auth im vertrauten
   Lab-WLAN ohne Pinning (Release hat kein SFTP).
2. „SSH-Einstellungen speichern“ persistiert die vier Verbindungsfelder; ein
   nicht leeres Passwortfeld wird dabei mit in `ServerStore` übernommen. Nach
   erfolgreichem „Update laden“ oder „Diagnose senden“ wird ein neu eingegebenes
   Passwort ebenfalls verschlüsselt gespeichert. Ein leeres Feld nutzt das
   gespeicherte Passwort (wird nicht angezeigt).
   `ServerStore` isoliert die im Plan vorgesehene, inzwischen veraltete AndroidX-API
   `EncryptedSharedPreferences` mit Android Keystore im Debug-Code. Bei
   Speicherfehlern gibt es keinen Klartext-Fallback. Vor längerfristiger Nutzung
   eine Migration auf eine gepflegte Keystore-basierte Lösung vorsehen.
3. Die Datei enthält genau einen ASCII-Eintrag, zum Beispiel `basic-theme-v1:IRIS`.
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
2. **Weitere Fahrzeugwerte:** Property in der passenden `CdsGroup` ergänzen (sie muss im
   `CdsPropertyCatalog` stehen, sonst schlägt `CdsGroupTest` fehl), Decoder in
   `BasicCdsValues`, Feld und Zweig in `CarTelemetry.withCdsEvent`, Anzeige in
   `DriveGauges` oder eigener Karte. Ein neuer Tab nennt seine Gruppen im
   `BasicSection`-Eintrag. Kein zweiter Reader am Tunnel-Socket.
   [CDS-Referenz](../DEVELOPER-CDS-PROPERTY-REFERENCE.md) für ID und Antwortklasse;
   Einheit nur angeben, wenn sie belegt ist.
   Andere Apps nutzen dieselbe Schnittstelle: `IdriveConnection(context, properties)`
   plus eigener Reducer auf `cdsEvents`.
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
- Mit SDK: `./gradlew :domain:test :protocol:test :idrive-runtime:testDebugUnitTest :feature-rhmi:testDebugUnitTest :app-basic:testDebugUnitTest :app-basic:check`
  (`AmMenuClientTest`/`HuMenuStateTest`: Ablauf, Zeitlimit, HU-Fehlertext, fremde `amAppId`)
  prüft Gruppen, Decoder und Zählerrate, Fake-Sockets und Fake-`EtchSession`
  (`CdsClientTest`: nur angefragte Namen werden geschrieben, Ende bei Linkverlust),
  Reducer, Fehler und Abbruch sowie Statuszuordnung und Updateformat.
- Abnahme mit iDriveSim: `scripts/lab-basic-idrivesim-verify.sh` (siehe oben). In logcat
  `cds/subscribed count=22` und `cds/first_event` erwarten; Fahrt-Tab zeigt Drehzahl,
  Geschwindigkeit, Gang-Code und Zählerkarte, Fahrzeug-Tab Temperaturen, Codes und PDC-Bögen.
  Der iDriveSim-Feldprofil-Replay schwärzt Kilometerstand und GPS; dort leer bleibende
  Felder sind kein Fehler.
- Feldrisiko: Mit 22 Abos dauert die Abo-Schleife etwa 1,4 s. Wie das F20 auf diese Last
  reagiert, ist ungemessen; bei der nächsten Fahrt `cds/subscribed`, `cds/first_event` und
  fehlende Werte in der Diagnose prüfen.
  `gradlew.bat :app-basic:ktlintCheck :app-basic:detekt :app-basic:lint` prüft
  Stil, Komplexität und Android-Regeln. Konfiguration: `.editorconfig` und
  `detekt.yml` in `app-basic/`. Die [Build-Pipeline](../../.github/workflows/android.yml)
  prüft beide Varianten und den Lab-Build. Nicht mit einem bestandenen Lauf verwechseln.
- Gerätetest im Stand: ohne myBMW starten, mit myBMW ohne Fahrzeug, mit Tunnel
  ohne Client und schließlich mit freigegebenem Client. Kontrollieren, dass
  ausschließlich die bestätigte Anmeldung grün wird. Verbindung trennen, erneut
  herstellen, App wechseln, Hintergrundbetrieb beenden, Berechtigungen ablehnen.
- Debug-Update mit falschen Zugangsdaten, zu großer Datei, falscher Version und
  gültigem Akzent prüfen. Im Release dürfen keine SSH-Felder erscheinen.
- Vor Veröffentlichung: App-Name und Markenrechte, SDK-/Ressourcenlizenzen,
  Signierung, Ziel-API, Barrierefreiheit, [Datenschutzerklärung](DATENSCHUTZ.md) samt Kontakt,
  Play-Datensicherheitsformular und Vordergrunddienst-Deklaration prüfen.
  Das Grundgerüst ist keine Play-Store-Freigabe.
