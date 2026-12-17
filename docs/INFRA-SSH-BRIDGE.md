# SSH Research Bridge

Status: SFTP-Client in der App. Die Job-Bridge (`submit`, `status`, `result`) ist weiterhin nur ein Vertrag. Die App hat `INTERNET`, spricht aber nur, wenn der Benutzer Test, Senden, Status senden, Update oder Ablauf holen drückt.

## Warum kein Terminal

Die App parst keine interaktive Shell und keinen Cursor-Bildschirm. Sie legt ein Session-Verzeichnis ab und fragt einen Job über Dateien ab.

## Zielbild

```
Android
  | SFTP
  v
/srv/idrive-lab/inbox/<session-id>/
  | SSH, ein Kommando
  v
idrive-lab submit <session-id>
  v
/srv/idrive-lab/jobs/<job-id>/
    job.json
    status.json
    result.json
    input/
    output/
    logs/
```

Kommandos der Bridge, sobald sie existiert: `submit`, `status`, `result`, `list`.

Die App pollt. Es gibt keinen dauerhaften SSH-Kanal und kein Streaming.

## Job, Version 1

```json
{
  "protocol": "idrive-lab-job",
  "version": 1,
  "jobId": "job-1",
  "sessionId": "20261210-194102",
  "type": "analyze_session",
  "createdAt": "2026-12-10T18:41:02Z",
  "requestedBy": "android"
}
```

Typen: `analyze_session`, `compare_sessions`, `decode_unknown`, `inspect_rhmi`, `inspect_cds`, `generate_report`, `run_tests`.

Status: `QUEUED`, `RUNNING`, `COMPLETED`, `FAILED`. Protokollname `idrive-lab-status`.

Ergebnis, Protokollname `idrive-lab-result`: `status`, `summary`, `observations`, `differences`, `artifacts`.

Die Kotlin-Typen liegen in `:domain` und werden ohne Netz serialisiert. Ein anderer Analyzer darf dieselben Dateien schreiben. Die App muss nicht wissen, ob auf Debian Cursor oder etwas anderes läuft.

## Einstellungen auf dem Telefon

Host, Port und Benutzername sind normale Einstellungen. Das Passwort wird mit einem nicht exportierbaren AES-Schlüssel im Android Keystore verschlüsselt und in `files/secrets/research-server.bin` abgelegt. Die App liest es nur für den einen Verbindungsaufbau und hält es nicht in der Oberfläche. Der erste Host-Schlüssel wird in `files/secrets/known_hosts` gespeichert. Ein später anderer Schlüssel wird abgelehnt.

Schlüsselauthentifizierung ist nicht gebaut. Wenn sie kommt, bleibt der private Schlüssel nicht exportierbar und liegt nicht im Git.

## Ablage

Pfade sind relativ zum Home des SSH-Kontos.

```
idrive-lab/inbox/session-<id>/       das Session-Verzeichnis, unverändert
idrive-lab/inbox/status/status-*.json App-Schnappschuss (Schema idrive-lab-app-status)

idrive-lab/inbox/basic-status/status-*.json iDrive-Basic-Verbindungsdiagnose (Schema idrive-basic-connection-status)
idrive-lab/dist/iDriveLab-debug.apk
idrive-lab/dist/probe.json           optional, Plugin für Menü/Register
```

## App-Status

`Status senden` legt eine Datei `idrive-lab/inbox/status/status-<yyyyMMdd-HHmmssZ>.json` ab. Schema `idrive-lab-app-status`, Version 1. Enthalten sind App-Version, Telefonmodell, Link-Phase, Peer, ACL- und BCL-Hinweis, Auth-Phase, sichtbare myBMW-Pakete, Probe-Metadaten, Server-Host (ohne Passwort), Hinweistext, die letzten LIVE-Zeilen (Telefon-Lokalzeit) und eine Kurzliste der Sessions. Zeitstempel: `capturedAt` UTC plus `capturedAtLocal` und `timeZoneId`. Kein Passwort, kein VIN.

`Senden` kopiert die Session. Symbolische Links werden abgelehnt. Nichts wird von selbst hochgeladen.

`probe.json`, Schema `idrive-lab-probe`, Version 1:

```json
{
  "schema": "idrive-lab-probe",
  "version": 1,
  "label": "Lab F20 Dez",
  "minAppVersion": "0.3.0",
  "lines": [{"modelId": 444, "text": "Zeile"}],
  "registers": ["vehicle.language"]
}
```

`label` und `minAppVersion` sind optional. `minAppVersion` verweigert das Laden auf älteren Basis-APKs. Leere Listen lassen die eingebauten Zeilen und Register stehen. `vehicle.VIN` ist kein erlaubter Registername.

Die Basis-APK liefert Verbindung, SAS-Anbindung an myBMW, Aufnahme und UI. `probe.json` ist das Plugin für Menüzeilen und Registernamen: per **Ablauf holen**, ohne vollen APK-Neuaufbau.

## Update

`Update holen` lädt die APK und öffnet den Installer. Android verlangt eine Bestätigung und dieselbe Signatur wie die installierte App. Der Debug-Build auf diesem Debian-Konto signiert mit `~/.android/debug.keystore`. Liegt zusätzlich `~/.idrivelab/debug.keystore`, wird der verwendet. Beide bleiben außerhalb des Git. Eine Actions-APK ist mit einem anderen, flüchtigen Schlüssel signiert und lässt sich darüber nicht ersetzen.
