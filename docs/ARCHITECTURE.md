# Architektur

Stand: Version 0.3.8. Annahmen sind markiert.

**Simulator-Tuning vor F20:** Prioritäten für iDriveLab (BCL-Client, Auth-Gating, Probe) stehen in [SIMULATOR-TUNING-BACKLOG.md](archive/SIMULATOR-TUNING-BACKLOG.md). Gegenstelle und Inbox-Workflow: iDriveSim [IDRIVELAB-SESSION-INBOX.md](https://github.com/MPunktBPunkt/iDriveSim/blob/feature/bluetooth-capture/docs/IDRIVELAB-SESSION-INBOX.md).

## Zwei Ebenen

Die Aufnahme bleibt lokal. SFTP ist eine ausdrückliche Handlung danach.

```
Android
  Bluetooth
  RFCOMM
  BCL
  Etch
  Session-Verzeichnis

Android
  |  SFTP, nur wenn der Benutzer es ausdrücklich startet
  v
$HOME/idrive-lab/inbox/session-<id>/
$HOME/idrive-lab/inbox/status/status-*.json
```

Die Session liegt im Home des SSH-Kontos, weil dieser Benutzer sie lesen kann. `Status senden` legt dort einen JSON-Schnappschuss der laufenden App ab, damit der Debian-Host Link- und myBMW-Probleme ohne Logcat sieht. Der spätere Dienstvertrag unter `/srv/idrive-lab` und die Job-Bridge (`submit`, `status`, `result`) sind weiterhin nur beschrieben. Fehlt der Server, ändert das an Bluetooth, BCL oder Etch nichts.

Eine neue APK kommt aus `$HOME/idrive-lab/dist/iDriveLab-debug.apk`. Der Installer von Android fragt einmal. `probe.json` daneben tauscht Menüzeilen und Registernamen, ohne eine neue APK.

## Module

| Modul | Laufzeit | Rolle |
| --- | --- | --- |
| `:protocol` | JVM | BCL-Framing, Etch-Umschlag, String-Map, SDBM |
| `:domain` | JVM | Session-, Job-, Evidence- und CDS-Datenklassen |
| `:session` | JVM | Verzeichnis schreiben und lesen |
| `:capture` | JVM | Bytes einer Richtung in Ereignisse übersetzen |
| `:app` | Android | Compose, Bluetooth, Keystore, Anzeige |

Die Framing-Regeln sind aus der iDriveSim-Dokumentation nachgebaut. Es wurde kein C#-Quelltext übernommen.

`:app` wird nur konfiguriert, wenn ein Android-SDK vorhanden ist (`ANDROID_HOME`, `ANDROID_SDK_ROOT` oder `local.properties`).

## Was eine Verbindung in 0.1.0 tut

1. Der Benutzer wählt ein Gerät und entweder Kanal 6 oder die SPP-UUID.
2. Die App öffnet den Socket. Kanal 10 wird nicht automatisch versucht.
3. Sie sendet einmal `12 34 56 78`.
4. Alles, was zurückkommt, wird angehängt und dekodiert, soweit der Framing-Parser reicht.
5. Die Session wird beim Schließen der Verbindung abgeschlossen. Stirbt der Prozess vorher, markiert der nächste Start sie als `partial`.

Der Zeitpunkt „INIT direkt nach `connect`“ ist `UNVERIFIED`. iDriveSim beschreibt, dass das Telefon das INIT sendet, wenn die Gegenstelle es annimmt, und sonst einen 56-Byte-Knock. Diese App sendet den Knock nicht von selbst.

Eine Vordergrundbenachrichtigung soll das Beenden bei ausgeschaltetem Display erschweren. Wegwischen der App beendet die Aufnahme. Es gibt keinen Replay.

## Drei Informationsebenen

Jedes dekodierte Ereignis kann Rohbytes, Protokollfelder und eine Deutung tragen. `packets.bin` enthält die Socket-Bytes in Lesereihenfolge, unabhängig davon, ob der Parser sie versteht. Eine spätere Parserverbesserung darf diese Datei nicht umschreiben.

## Persistenz

Das Session-Verzeichnis ist die Persistenz. Room würde die Rohdaten nur doppelt halten. Metadaten, die der Parser erzeugt, stehen in JSON und JSONL daneben.

## Nächste Schichten

SAS über den myBMW-Weg ist in 0.3.0 verdrahtet (`Anmelden` in der App). Als Nächstes: Capabilities-Katalog auspacken und anzeigen, dann CDS vertiefen, dann RHMI-Beschreibungen. SFTP für Session, APK und `probe.json` ist da. Die Job-Bridge nicht. Keine Schicht darf die lokale Aufnahme zur Voraussetzung machen. Fahrzeugablauf: [archive/F20-FIRST-DRIVE.md](archive/F20-FIRST-DRIVE.md).
