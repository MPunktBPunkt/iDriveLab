# iDrive Basic — Release- & Dist-Checkliste

Vor `publishBasicDist` und **iDrive Basic holen** auf dem Lab-Phone.

## Automatisiert (CI / lokal)

```bash
./scripts/check-basic-release.sh
```

Optional Grafik-Sync nach Asset-Änderung:

```bash
./scripts/sync-basic-drawable-sources.sh
./scripts/sync-basic-rhmi-dist.sh   # optional: auch Teil von publishBasicDist
```

## Manuell (7T + iDriveSim, Pfad B)

Voraussetzungen: `idrivesim-web` mit `IDRIVESIM_TCP_ETCH_TUNNEL=1`, `adb reverse` 4004–4008,
dist-APK aus demselben Commit.

```bash
./scripts/lab-basic-parity-m5.sh    # Desk-Tests + Verify + RHMI (mit adb: volles M5)
# oder einzeln:
./scripts/lab-basic-idrivesim-verify.sh
```

Erwartung: **Authentifiziert**, logcat `ConnectionDiag` mit SAS `accepted`, `cds/subscribed`,
`cds/first_event`.

RHMI Stufe 2 auf dem **Simulator** (F20: ID5-Upload, READY und View unter Spotify-SAS belegt; E22 ACK offen):

```bash
./scripts/lab-basic-idrivesim-rhmi-menu.sh   # DISPLAY an, PROMPT_SEC=75
```

Erwartung im **lab**-Profil: `ConnectionDiag` **`rhmi/ready`** nach `basic-minimal` anmelden.
Ab 0.2.6 zusätzlich [Abnahme E13/E14](DEVELOPER-MENU-RHMI.md#abnahme-026--zwei-getrennte-läufe):
Regression `basic-minimal`, dann `basic-vehicle` mit gezielter Wertänderung und Aktion 101.
`rhmi/ready` allein reicht nicht.

## F20 (feldrelevante 0.2.x)

Menü-Feldtest mit **0.2.6.4+**: nach Profilreihe mindestens einen Versuch per **Senden** oder
lokalen JSON-Export prüfen (`timeline`, `analysis`, `endReason`); optional
`python3 scripts/compare-basic-field-runs.py` gegen den iDriveSim-Peer (siehe
[Deep Logging](DEVELOPER-MENU-RHMI.md#deep-logging-0264)).

Nach merklicher CDS/UI-Änderung:

1. Neuer `versionName` in `app-basic/build.gradle.kts`
2. Kurze Fahrt oder Standtest, **Diagnose senden**
3. Lab-Resultat (siehe [Feldmessplan-Vorlage](../lab-results/lab-results-TEMPLATE-basic-f20-vehicle-codes.md))
4. Eintrag in [CHANGELOG](CHANGELOG.md)

## Dist

```bash
export JAVA_HOME=… ANDROID_HOME=…
./gradlew :app-basic:publishBasicDist
# Optional F20-8-Profil-Matrix bei NORMAL-Launch (Labor):
# ./gradlew :app-basic:publishBasicDist -PbasicFieldProfiles=true
```

Prüfen: `~/idrive-lab/dist/iDriveBasic-debug.version.txt` = **`0.2.16 (67)`**
und APK-Größe ~20 MiB (enthält `assets/secrets/*.p7b` und `assets/rhmi/id5/`).
Am 7T: **iDriveLab → Host → iDrive Basic holen** — Tab Menü:
[E22](E22-ACTION-RESEARCH.md), Profil `id5-spotify-basic-rhmi`; optional [id5-basic-lab](ID5-BASIC-LAB-PROFILE.md). Siehe [BUNDLED-LAB-ASSETS.md](BUNDLED-LAB-ASSETS.md).

`basicFieldProfiles=false` blendet nur den Hinweis `EXPOSE_FIELD_TEST_PROFILES` aus; ID5-Experiment-Profile
bleiben im Debug-Menü sichtbar.