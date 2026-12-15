# APP-P7B für `sas-app.p7b` (Kit-Merge, Phase A)

iDriveLab nutzt **`files/secrets/sas-app.p7b`** nur als **APP-Seite** des Kit-Merges (`kit_merge_external_app_p7b`). Die **Connection / APP_AUTH**-Seite kommt weiter vom OEM (`getCertificates` / `loadAppCert`). Es sind **nur öffentliche Zertifikate** — **keine** privaten Schlüssel exportieren oder ins Git legen.

## Das ist **nicht** der iDriveLab-„App-Ordner“

| Was | Pfad |
| --- | --- |
| **Quelle** (lesen) | **Innerhalb** einer installierten **AAIdrive-** oder **MyBMW/Connected-APK**: `assets/carapplications/…/*.p7b` |
| **Ziel** (schreiben) | **Interner** Speicher von iDriveLab: `files/secrets/sas-app.p7b` (nicht sichtbar im normalen Dateimanager) |

Die Dokuform `Android/data/lab.idrive.console/files/…` gilt nur, wenn die App dort auf **externen** App-Speicher schreibt — aktuell verwendet der Code `context.filesDir` → **`adb run-as`** (siehe unten).

## Wo die Datei in offiziellen Apps steckt

Laut [IDriveConnectKit `CarAppAssetResources`](https://github.com/BimmerGestalt/IDriveConnectKitAndroid/blob/master/src/main/java/io/bimmergestalt/idriveconnectkit/android/CarAppAssetResources.kt):

```text
carapplications/<AppName>/rhmi/<brand>/<AppName>.p7b
carapplications/<AppName>/<AppName>.p7b
```

AAIdrive bündelt viele dieser Dateien aus Connected/MyBMW-APKs beim **Build** (`external/README.md` im AAIdrive-Repo). In einer **Release-APK** von AAIdrive liegen z. B. `multimedia`, `basecoreOnlineServices`, … — **nicht** zwingend `BMWTouchCommand` (der TouchCommand-Connection-Leaf kommt oft aus **MyBMW**, nicht aus AAIdrive-Release).

## Bereitstellung auf dem Research-Host

Extrahierte Kandidaten (aus AAIdrive 1.4.4 nomap, **nicht** im Git):

```text
~/idrive-lab/dist/sas-app-smartthings.p7b     → **Default F20/AAIdrive wire** (smartthings APP)
~/idrive-lab/dist/sas-app.p7b                 → Kopie von smartthings (nach `prepare-sas-app-smartthings.sh`)
~/idrive-lab/dist/sas-app-multimedia-bmw.p7b
~/idrive-lab/dist/sas-app-basecore-bmw.p7b
```

Extraktion selbst:

```bash
# F20/AAIdrive-Parität (smartthings APP-P7B):
./scripts/prepare-sas-app-smartthings.sh ~/idrive-lab/dist/AAIdrive-labdbg-debug.apk

./scripts/extract-sas-app-p7b.sh /pfad/zur.apk assets/carapplications/multimedia/rhmi/bmw/multimedia.p7b
```

## Auf das Lab-Telefon kopieren

```bash
./scripts/deploy-sas-app-p7b.sh
# optional andere Quelle:
./scripts/deploy-sas-app-p7b.sh ~/idrive-lab/dist/sas-app-basecore-bmw.p7b
```

Das Skript legt standardmäßig auch eine leere `wire-one-shot.flag` an (ein HU-Versuch pro Anmelden). Ohne Flag: `WIRE_ONE_SHOT=0 ./scripts/deploy-sas-app-p7b.sh`

Manuell:

```bash
adb push ~/idrive-lab/dist/sas-app.p7b /data/local/tmp/sas-app.p7b
adb shell run-as lab.idrive.console mkdir -p files/secrets
adb shell run-as lab.idrive.console cp /data/local/tmp/sas-app.p7b files/secrets/sas-app.p7b
```

Danach in der App **einmal Anmelden** (F20, nach Cooldown). In der Session: `cert_probe_external_app`, `kit_merge_external_app_p7b`, ggf. `cert_wire_one_shot`.

## Alternative: direkt vom Telefon (AAIdrive installiert)

```bash
PKG=me.hufman.androidautoidrive   # ggf. Paketname prüfen: adb shell pm list packages | rg -i aaidrive
adb shell pm path "$PKG"
adb pull /data/app/…/base.apk /tmp/aaidrive.apk
unzip -l /tmp/aaidrive.apk | rg '\.p7b'
```

Dann wie oben `extract-sas-app-p7b.sh` oder `unzip -p … > sas-app.p7b`.

## Rechtliches / Repo

Die `.p7b`-Dateien sind BMW-PKI-Material aus OEM-Apps. **Nicht** ins iDriveLab-Git committen; nur lokal/`~/idrive-lab/dist/` für Feldlab.