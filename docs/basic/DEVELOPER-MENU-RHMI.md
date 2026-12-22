# Basic — HU-Menü & RHMI-Profile

Normative Übersicht zum Tab **Menü** in iDrive Basic. Ergänzt
[DEVELOPER-BASIC](DEVELOPER-BASIC.md) (Tab-Beschreibung) und
[DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION.md](../DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION.md)
(SAS-Whitelist).

## Stufen

| Stufe | Verhalten | F20 ohne `rhmi-authorized/` |
|-------|-----------|-------------------------------|
| **1** | Nur AM (`am_create` → Handler → `am_registerApp`) | Eintrag sichtbar, Tipp → `am_onAppEvent`, Ladekreis |
| **2** | AM + RHMI-Bootstrap (`rhmi_setResourceCached`-Kette) | `setResource failed.` üblich; Log zeigt `checkResource` und Handle |

Code: `:feature-rhmi` (`AmMenuClient`, `RhmiMenuProfile`), UI `MenuBody.kt`, Session `CarService.registerHuMenu()`.

## Menü-Profile (ab 0.2.3)

Vor **Menüeintrag anmelden** wählt die App ein **Profil**:

| Profil-ID | Quelle | RHMI |
|-----------|--------|------|
| `am-only` | eingebaut | nein |
| `basic-minimal` | Asset `rhmi/rhmi_basic_minimal_description.xml` | ja (nur DESCRIPTION) |
| `basic-vehicle` | Asset `rhmi/rhmi_basic_vehicle_description.xml` | eigene DESCRIPTION mit fünf Live-Werten, Ziel iDriveSim |
| weitere | SFTP-Sync (Debug) | laut `menu.json` |

Persistenz: `BasicPrefs.menu_profile_id`. Nach Verbindungsabbruch erneut anmelden; bei
`RHMI application was already connected` Verbindung trennen und neu starten.

### RHMI-Öffnen nach Tipp

Wenn RHMI **ready** ist, sendet `AmMenuClient` `rhmi_triggerEvent` und `rhmi_setData`
als eigene Log-Schritte gemäß `RhmiOpenBehavior` (für `basic-minimal`: IDs aus
`BasicRhmiMinimal` / Asset-XML). Bei `rhmi_onActionEvent` muss der Handle oder der registrierte
Ident passen; widersprüchliche oder fehlende Zuordnungen werden ignoriert. Basic bestätigt
den Einstieg (100) und bei laufender Live-Anzeige die Aktualisierung (101) mit `success=true`,
andere zugeordnete Aktionen mit `false`. Ein Fehler danach beendet die AM-Anmeldung nicht.

### Basic · Fahrzeugdaten (0.2.6)

`CarService` verwendet den `CarTelemetry`-Stand der Fahrt-Ansicht, ohne weitere CDS-Abos.
`VehicleRhmi.kt` formatiert ausschließlich Geschwindigkeit (41), Drehzahl (42), Gang (43),
Tankinhalt (44) und Reichweite (45). `—` bedeutet fehlender Wert, `0` bleibt sichtbar.
Nur Gang-Code 2 wird als R angezeigt. Bei neuer Authentifizierung wird die Telemetrie geleert.

Erst nach `ready` und dem AM-Tipp setzt Basic den Fokus und den Text der Schaltfläche
„Aktualisieren“ (Modell 444). `RhmiLiveModels` sendet alle fünf Zeilen, danach Änderungen
in Abständen von mindestens 500 ms. Ein erneuter Tipp oder Aktion 101 ersetzt den laufenden
Versand und sendet den gesamten aktuellen Stand erneut. Das liest keine Properties neu aus.
Der Versand endet bei Linkverlust oder lokalem Sendefehler. Ein Wechsel des HU-Bildschirms
stoppt ihn noch nicht; dafür fehlt der Nachweis des Fokusverlust-Events.

### Abnahme 0.2.6 — zwei getrennte Läufe

**7T + iDriveSim, keine Fahrzeugverbindung.** Voraussetzungen wie bei der
[0.2.5-Abnahme](../lab-results/lab-results-20261222-basic-7t-idrivesim-accept-025.md),
deutsche Android-Oberfläche, Debug-APK aus diesem Stand. Mit `ADB_SERIAL` das Lab-Gerät wählen.

```bash
./gradlew :app-basic:assembleDebug
export BASIC_APK="$PWD/app-basic/build/outputs/apk/debug/app-basic-debug.apk"
./scripts/lab-basic-idrivesim-accept-025.sh  # Regression basic-minimal
BASIC_RHMI_PROFILE=basic-vehicle ./scripts/lab-basic-idrivesim-rhmi-menu.sh
```

1. `rhmi/bootstrap` mit `profile=basic-vehicle` und `rhmi/ready` prüfen. Unter Media/Radio
   „iDrive Basic“ wählen und OK drücken. `rhmi/snapshot_sent` allein beweist keine Anzeige.
2. **E14:** `driving.speedActual` im Simulator z. B. von 0 auf 37 km/h ändern, ohne zu tippen.
   Für beide Werte Fahrt-Tab, sichtbare HU und Modell 41 aus `/api/rhmi/preview-model`
   mit Zeitstempel vergleichen. Unveränderte Modelle sollen keine erneuten Sends auslösen.
3. **E13:** Auf der HU „Aktualisieren“ drücken. Sim-Wire für `rhmi_onActionEvent`
   (`actionId=101`, Handle oder Ident) und eingehendes `rhmi_ackActionEvent` für denselben
   Handle und Aktion mit `success=true` sichern. Der Telefon-Log `rhmi/ack_sent` allein reicht
   nicht. Ohne HU-Aktion oder Rückkanal bleibt E13 offen. Der neue Snapshot enthält fünf Modelle.
4. Verbindung trennen und ohne Geschwindigkeitswert neu anmelden: Modell 41 zeigt `—`,
   nicht 37. Separat `am-only` prüfen: kein RHMI-Bootstrap. Nur redigierte Belege ins Git.

**F20 im Stand, nur AAIdrive.** Basic getrennt lassen, bekannte AAIdrive-Musikkonfiguration
verbinden und die Musikquelle im iDrive öffnen. Foto und Zeitstempel mit dem AAIdrive-Protokoll
korrelieren. Referenz aus Audit A-2026-190: `ui_description_multimedia_v3.xml`, 92 085 B,
MD5 `e9e31c31110680e13b7a112a7d77eb55`. `checkResource` je Ressource, eventuellen Upload,
`initialize` und sichtbare Ansicht separat festhalten. Ohne Paketnachweis nur die sichtbare
Musikansicht dokumentieren. Der B3-Cache-Treffer belegt keine Upload-Freigabe für Basic.

### Protokoll & Diagnose

- Eingehende Frames werden **vor** dem nächsten ausgehenden Schritt geloggt.
- `_result_rhmi_checkResource`: `result=0/1` oder bool — fehlendes `result` bricht mit
  „unklares result“ ab (kein stilles `setResource`).
- Handles: AM und RHMI erscheinen in der UI und im Kopier-Export (`menuLogText`).
- Tags: `rhmi/bootstrap`, `rhmi/handle`, `rhmi/ready`, `rhmi/failed`.

## SFTP-Katalog (Debug)

Gleiche Zugangsdaten wie Theme-Update (`ServerStore`). Standardpfad:

`idrive-lab/dist/basic-rhmi/`

Struktur:

```text
basic-rhmi/
  catalog.json
  <dir>/
    menu.json
    description.xml
    …
```

**catalog.json** (Beispiel):

```json
{
  "profiles": [
    { "dir": "basic-minimal", "title": "Basic minimal" }
  ]
}
```

**menu.json** (Beispiel):

```json
{
  "id": "lab-menu",
  "title": "Lab Menü",
  "version": "0.1",
  "mode": "rhmi_minimal",
  "resources": {
    "DESCRIPTION": "description.xml"
  },
  "sha256": {
    "DESCRIPTION": "abcdef…"
  }
}
```

Modus `am_only` / `am-only` lädt keine RHMI-Ressourcen. Keys unter `resources` sind
`RhmiResourceType`-Namen (`DESCRIPTION`, `TEXTDB`, …).

Nach Sync liegen Bundles unter `files/basic-rhmi/<dir>/`. Profil-Liste:
`BasicRhmiCatalog.allProfiles(context)`.

Host-Sync (auch automatisch mit `publishBasicDist`):

```bash
./scripts/sync-basic-rhmi-dist.sh
```

Ziel: `~/idrive-lab/dist/basic-rhmi/`. Nicht ins APK packen, bis SHA in SAS freigegeben ist.

Sim-Regression (lab-Profil, erwartet `rhmi/ready`):

```bash
./scripts/lab-basic-idrivesim-rhmi-menu.sh
```

## Autorisierte Bundles

Für erfolgreiches `setResource` auf dem F20 braucht die HU passende SHA-256-Einträge im
SAS-APP-Zertifikat für `lab.idrive.basic.rhmi` (bzw. konfigurierte `applicationId`).
Freigegebene XML/Assets gehören in `rhmi-authorized/` (siehe AAIdrive-Doku), nicht in den
öffentlichen SFTP-Katalog, bis die Whitelist passt.

## Tests

```bash
./gradlew :protocol:test :feature-rhmi:testDebugUnitTest
```

Relevante Unit-Tests: `RhmiInstallationTest` (Cache vs. setResource, unklares checkResource),
`HuMenuStateTest`.

## Feldmessungen

- Stufe 1: [lab-results-20261221-f20-basic-0.2.1-hu-menu.md](../lab-results/lab-results-20261221-f20-basic-0.2.1-hu-menu.md)
- Stufe 2 minimal: [lab-results-20261221-f20-basic-0.2.2-hu-menu-rhmi.md](../lab-results/lab-results-20261221-f20-basic-0.2.2-hu-menu-rhmi.md)

Vorlage weiterhin: [lab-results-TEMPLATE-basic-f20-hu-menu.md](../lab-results/lab-results-TEMPLATE-basic-f20-hu-menu.md).