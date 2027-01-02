# Lab 0.6.2i — Navi Stufe 1 (Telefon)

**Build:** `0.6.2i` / **120** · `publishBasicDist`: **64 879 328** Bytes (~61,9 MiB; 0.6.2h identisch, +Routing-Logik im APK).

## Desk

- CDS `navigation.GPSExtendedInfo` (1 s), `CarPosition`, `PositionSource` **Auto** / **Simulation** (Ostsee-Strecke).
- Karte OpenFreeMap (Zustimmung Karte+Routen), hell/dunkel, Pfeil, Route via [Valhalla FOSSGIS](https://valhalla1.openstreetmap.de/) (`auto`, `de-DE`), Server-URL in Einstellungen.
- GPS-Test (≤30 min), Kennzahlen nur aggregiert in Diagnose (`naviGpsTestReport`) — **keine** Koordinaten/Zielnamen im Export.
- Gemerkte Ziele (≤10) nur in privater Pref, nicht in Diagnose.

## Lizenzen / Bedingungen

- Karte: [OpenFreeMap](https://openfreemap.org/) / [OpenStreetMap ODbL](https://www.openstreetmap.org/copyright).
- Routing: [FOSSGIS Valhalla-Testserver](https://valhalla1.openstreetmap.de/) — Fair-Use, ohne SLA (Nutzungsseite des Betreibers vor Produktionseinsatz lesen).

## Ferrostar (Auftrag 7 Vorbereitung)

Artefakte `com.stadiamaps.ferrostar:*` liegen auf Maven Central; Dokumentation unter [Ferrostar Android](https://stadiamaps.github.io/ferrostar/android-getting-started.html). **Einbindbar: ja** — erfordert zusätzlich OkHttp-BOM und MapLibre-UI-Module; Kotlin/AGP-Stand des Projekts (2.5 / aktueller Android-Gradle-Plugin) noch mit Staging-Test zu verifizieren, kein Blocker erwartet.

## Feld N1–N4

offen (Martin); parallel zum anderen Navi-Tab-Experiment vergleichen.