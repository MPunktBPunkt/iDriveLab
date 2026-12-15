# Lab-Ergebnis 2026-12-14 — iDriveLab 0.3.38 P0–P2 (7T)

**Telefon:** OnePlus 7T (`192.168.178.43:38547`, `HD1900`)  
**Version:** **0.3.38** (`versionCode` 41)  
**AAIdrive labdbg:** nomap build mit Journal-Rotation (gmap-Build: Maps-API-Key fehlt auf Host)

## Umgesetzt

| Priorität | Inhalt |
| --- | --- |
| **P0** | Default `sas-app.p7b` = **smartthings** (6177 B) aus AAIdrive labdbg — `prepare-sas-app-smartthings.sh`, `deploy-sas-app-p7b.sh` |
| **P0** | myBMW-Tunnel **Preflight** (App installiert, TCP-Port offen); UI-Hinweise zu Etch-Ping / „param handle invalid“ vor **Anmelden** |
| **P1** | `PemCertMerge.mergeBmwCert` → **Kit CMS** (`CMSSignedData.replaceCertificatesAndCRLs`) mit PEM-Fallback; Unit-Test gegen `~/idrive-lab/dist/` |
| **P2 (AAIdrive)** | `rotateJournalsAfterUpload()` nach SFTP; `publish-lab-apk.sh` mit `FLAVOR=gmapNonalyticsFull` (Default) / `nomapNonalyticsFull` |

## 7T-Test (Desk)

| Schritt | Ergebnis |
| --- | --- |
| `uninstall` + install `iDriveLab-debug.apk` | OK — `versionName=0.3.38` (vorher 0.3.36, Signatur-Konflikt ohne Uninstall) |
| `deploy-sas-app-p7b.sh` | OK — `files/secrets/sas-app.p7b` **6177 B**, `wire-one-shot.flag` |
| `./gradlew :app:testDebugUnitTest` | **4/4** grün (Host-JDK: `JAVA_HOME=~/.gradle/jdks/eclipse_adoptium-17-amd64-linux.2`) |
| App-Start `ConsoleActivity` | OK (kein Crash in Logcat) |

**Nicht am 7T:** F20/myBMW-Tunnel-Open (kein Fahrzeug-Proxy im Desk); Sim-SAS erneut — siehe [lab-results-20261214-idrivelab-036-preflight.md](lab-results-20261214-idrivelab-036-preflight.md).

## Offen

- **gmap labdbg** für Screen-Mirror-Journal: `AndroidAutoIdrive_GmapsApiKey` in `~/.gradle/gradle.properties` setzen, dann `FLAVOR=gmapNonalyticsFull ./scripts/publish-lab-apk.sh`.
- CMS-Merge Größe am echten `getCertificates`-Leaf (F20) vs. AAIdrive-Wire **6774 B** — nächster Feldversuch mit deployter smartthings-APP.

## Dist

- `~/idrive-lab/dist/iDriveLab-debug.apk` (0.3.38)
- `~/idrive-lab/dist/sas-app-smartthings.p7b` / `sas-app.p7b`
- `~/idrive-lab/dist/AAIdrive-labdbg-debug.apk` (nomap, inkl. Journal-Rotation)