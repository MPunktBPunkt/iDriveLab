# :feature-rhmi

Android library — **HU-Menüeintrag (Application Manager) ohne UI**. Abhängig von `:idrive-runtime`
(`EtchSession`, `ConnectionDiagLog`) und darüber `:protocol` (`MenuCalls`, `AmAppSpec`).

Stufe 1 schreibt nur `am_create`, `am_addAppEventHandler` und `am_registerApp`. Optional (Stufe 2):
Parameter `rhmiDescription` startet `RhmiInstallation` mit `RhmiMeta.BASIC` danach; bei `ready`
sendet `openRhmiOnPress` beim Tipp `rhmi_triggerEvent`/`setData` (`BasicRhmiMinimal`). Am F20 ohne
Whitelist endet DESCRIPTION weiterhin mit `setResource failed.` — AAIdrive-Bytes sind nicht portierbar.

## Öffentliche Typen

| Typ | Zweck |
|-----|--------|
| `AmMenuClient` | Meldet einen `AmAppSpec` an, meldet Tipps (`am_onAppEvent`) und alle AM/RHMI-Nachrichten der HU |
| `HuMenuEvent` | Ereignisse des Clients (gesendet, empfangen, Handle, angemeldet, Fehler, Tipp, getrennt) |
| `HuMenuState` + `withEvent` | Zustand für die UI: Phase, Schritt, Tipps, Protokoll (80 Zeilen), HU-Fehler (20) |

`AmAppSpec.BASIC` (`lab.idrive.basic`, „iDrive Basic“) liegt in `:protocol`, neben `AmAppSpec.LAB`.

## Verwendung

```kotlin
val session = connection.session.filterNotNull().first()
AmMenuClient(session, AmAppSpec.BASIC).register().collect { event ->
    state = state.withEvent(event)
}
```

Der Flow endet, wenn die Verbindung schließt (`HuMenuEvent.Closed`). Ein neuer Versuch auf derselben
Verbindung bricht den alten Collector ab und startet einen neuen.

Diagnose-Tags in `ConnectionDiagLog`: `am/create`, `am/handle`, `am/registered`, `am/app_event`,
`am/error`, `am/failed` — ohne Payloads.

## Tests

```bash
./gradlew :feature-rhmi:testDebugUnitTest
```
