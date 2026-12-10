# SSH Research Bridge

Status: Vertrag, kein Client, kein Serverprogramm. Die Android-App hat keine `INTERNET`-Berechtigung.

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

Host, Port und Benutzername sind normale Einstellungen. Das Passwort wird mit einem nicht exportierbaren AES-Schlüssel im Android Keystore verschlüsselt und in `files/secrets/research-server.bin` abgelegt. Diese Version liest es nicht zurück. Der Knopf „Test“ sagt nur, dass kein SSH-Client vorhanden ist.

Schlüsselauthentifizierung ist nicht gebaut. Wenn sie kommt, bleibt der private Schlüssel nicht exportierbar und liegt nicht im Git.

Upload bleibt eine ausdrückliche Handlung. Nichts wird von selbst veröffentlicht.
