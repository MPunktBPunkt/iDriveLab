# iDrive Basic — Release- & Dist-Checkliste

Vor `publishBasicDist` und **iDrive Basic holen** auf dem Lab-Phone.

## Automatisiert (CI / lokal)

```bash
python3 scripts/test_basic_contract.py
python3 scripts/test_cds_reference.py
./gradlew :domain:test :idrive-runtime:test :feature-cds:test :app-basic:testDebugUnitTest
```

Optional Grafik-Sync nach Asset-Änderung:

```bash
./scripts/sync-basic-drawable-sources.sh
```

## Manuell (7T + iDriveSim, Pfad B)

Voraussetzungen: `idrivesim-web` mit `IDRIVESIM_TCP_ETCH_TUNNEL=1`, `adb reverse` 4004–4008,
dist-APK aus demselben Commit.

```bash
./scripts/lab-basic-idrivesim-verify.sh
```

Erwartung: **Authentifiziert**, logcat `ConnectionDiag` mit SAS `accepted`, `cds/subscribed`,
`cds/first_event`.

## F20 (feldrelevante 0.1.x)

Nach merklicher CDS/UI-Änderung:

1. Neuer `versionName` in `app-basic/build.gradle.kts`
2. Kurze Fahrt oder Standtest, **Diagnose senden**
3. Lab-Resultat (siehe [Feldmessplan-Vorlage](../lab-results/lab-results-TEMPLATE-basic-f20-vehicle-codes.md))
4. Eintrag in [CHANGELOG](CHANGELOG.md)

## Dist

```bash
export JAVA_HOME=… ANDROID_HOME=…
./gradlew :app-basic:publishBasicDist
```

Prüfen: `~/idrive-lab/dist/iDriveBasic-debug.version.txt` passt zu `versionName`/`versionCode`.