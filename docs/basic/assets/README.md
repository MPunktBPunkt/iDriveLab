# Drawable-Quellen (iDrive Basic)

Kanoniche PNG-Meister unter `docs/basic/assets/`. Dateiname = Drawable in
`app-basic/src/main/res/drawable-nodpi/` plus Suffix `_source`.

| Quelle (`assets/`) | Drawable (`res/drawable-nodpi/`) | Verwendung |
|--------------------|-----------------------------------|------------|
| `gauge_rpm_dial_source.png` | `gauge_rpm_dial.png` | `RoundGauge` Drehzahl |
| `gauge_speed_dial_source.png` | `gauge_speed_dial.png` | `RoundGauge` Geschwindigkeit |
| `vehicle_hero_source.png` | `vehicle_hero.png` | Tab Fahrzeug, Top-Down |
| `drive_car_front_source.png` | `drive_car_front.png` | Tab Fahrt, Front-Neon |
| `seat_occupant_belt_open_source.png` | `seat_occupant_belt_open.png` | Belegung ohne angelegten Gurt |
| `seat_occupant_belt_fastened_source.png` | `seat_occupant_belt_fastened.png` | Gurt angelegt |

Nach Änderung an einer Quelle ins App-Modul kopieren:

```bash
./scripts/sync-basic-drawable-sources.sh
```

Nadeln, Live-Ziffern und Titel bleiben in Compose bzw. `strings.xml`, nicht in den PNGs.