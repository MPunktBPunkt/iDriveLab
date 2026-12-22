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
| weitere | SFTP-Sync (Debug) | laut `menu.json` |

Persistenz: `BasicPrefs.menu_profile_id`. Nach Verbindungsabbruch erneut anmelden; bei
`RHMI application was already connected` Verbindung trennen und neu starten.

### RHMI-Öffnen nach Tipp

Wenn RHMI **ready** ist, sendet `AmMenuClient` `rhmi_triggerEvent` und `rhmi_setData`
als eigene Log-Schritte gemäß `RhmiOpenBehavior` (für `basic-minimal`: IDs aus
`BasicRhmiMinimal` / Asset-XML). `rhmi_onActionEvent` wird mit `rhmi_ackActionEvent`
bestätigt. Ein Fehler danach beendet die AM-Anmeldung nicht.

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