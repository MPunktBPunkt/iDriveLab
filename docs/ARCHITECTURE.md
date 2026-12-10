# Architektur

Stand: Version 0.1.0. Annahmen sind markiert.

## Zwei Ebenen

Die lokale Forschungsfunktion ist vollständig. Die Debian-Ebene ist nur beschrieben.

```
Android
  Bluetooth
  RFCOMM
  BCL
  Etch
  Session-Verzeichnis
  Experimente später

Android
  |  SFTP, nur wenn der Benutzer es später ausdrücklich startet
  v
/srv/idrive-lab/inbox/<session-id>/
  |  SSH exec, ein Kommando, kein Terminal
  v
idrive-lab submit
  v
/srv/idrive-lab/jobs/<job-id>/
```

Die App spricht später mit diesem Verzeichnisvertrag, nicht mit Cursor. Cursor kann auf dem Debian-Rechner in `jobs/<job-id>/` arbeiten. Die App sieht nur `QUEUED`, `RUNNING`, `COMPLETED`, `FAILED` und danach `result.json`.

SSH, SFTP und die Bridge sind nicht implementiert. Fehlt der Server, ändert das an Bluetooth, BCL oder Etch nichts.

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

SAS über den myBMW-Weg, dann `rhmi_getCapabilities` und die Anzeige der gemeldeten Merkmale, dann CDS, dann RHMI-Beschreibungen, dann SSH/SFTP. Keine Schicht darf die lokale Aufnahme zur Voraussetzung machen.
