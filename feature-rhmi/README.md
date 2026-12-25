# :feature-rhmi

Android library — **HU-Menüeintrag (Application Manager) ohne UI**. Abhängig von `:idrive-runtime`
(`EtchSession`, `ConnectionDiagLog`) und darüber `:protocol` (`MenuCalls`, `AmAppSpec`).

Stufe 1 schreibt nur `am_create`, `am_addAppEventHandler` und `am_registerApp`. Optional (Stufe 2):
`menuProfile` oder legacy `rhmiDescription` startet `RhmiInstallation` mit `RhmiMeta.BASIC`; bei
`ready` sendet `openRhmiOnPress` `rhmi_triggerEvent`/`setData` (`RhmiOpenBehavior` /
`BasicRhmiMinimal`). Am F20 enden eigene Bytes weiter mit `setResource failed.`.
ID5 unter Spotify-SAS erreicht READY/View (#27, #33, #34); E22 ACK bleibt offen.

Siehe [DEVELOPER-MENU-RHMI.md](../docs/basic/DEVELOPER-MENU-RHMI.md) für Profile und SFTP-Katalog.

## Öffentliche Typen

| Typ | Zweck |
|-----|--------|
| `AmMenuClient` | Meldet einen `AmAppSpec` an, meldet Tipps (`am_onAppEvent`) und alle AM/RHMI-Nachrichten der HU; optional `onTrace` → `MenuTrace` / `BasicFieldEvent` ([Deep Logging](../docs/basic/DEVELOPER-MENU-RHMI.md#deep-logging-0264)) |
| `HuMenuEvent` | Ereignisse des Clients (gesendet, empfangen, Handle, angemeldet, Fehler, Tipp, getrennt) |
| `RhmiMenuProfile` | Installierbares Paket (AM-only oder Ressourcen-Map + Open-Verhalten) |
| `HuMenuState` + `withEvent` | Zustand für die UI: Phase, Handles, Profil, RHMI-Phase, Protokoll, Fehler |

`AmAppSpec.BASIC` (`lab.idrive.basic`, „iDrive Basic“) liegt in `:protocol`, neben `AmAppSpec.LAB`.

## Verwendung

```kotlin
val session = connection.session.filterNotNull().first()
AmMenuClient(session, AmAppSpec.BASIC, menuProfile = profile).register().collect { event ->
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
