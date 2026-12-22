# CDS Capability Corpus

Stand: **2026-12-22**. Arbeitsstand für 0.2.6. Keine Rohmitschnitte im Git.

`cds/subscribed {count=22}` zählt die angeforderten Properties aus [`CdsGroup`](../../domain/src/main/kotlin/lab/idrive/domain/CdsGroup.kt). Es bestätigt nicht, dass alle 22 einen gültigen Wert geliefert haben.

Historischer F20-Lauf vom 17.12.: 264 Properties abgefragt, **167** mit beobachteter Antwort. Die übrigen **97** sind in diesem Lauf nicht nachgewiesen. Das heißt nicht, dass sie nicht unterstützt werden.

## Status

| Status | Bedeutung |
|--------|-----------|
| `MEASURED` | In einer benannten Session beobachtet |
| `DERIVED` | Aus mehreren Messungen abgeleitet |
| `UNKNOWN` | Noch nicht ausreichend untersucht |

## Basic-Properties

Alle 22 Einträge starten als `UNKNOWN`, bis die Inbox-Sessions auf dem Lab-Host ausgewertet sind.

| Property | Gruppe | Status |
|----------|--------|--------|
| `engine.RPMSpeed` | Fahrt | UNKNOWN |
| `driving.speedActual` | Fahrt | UNKNOWN |
| `driving.gear` | Fahrt | UNKNOWN |
| `engine.torque` | Fahrt | UNKNOWN |
| `driving.acceleration` | Fahrt | UNKNOWN |
| `driving.odometer` | Kilometer | UNKNOWN |
| `sensors.fuel` | Kraftstoff | UNKNOWN |
| `driving.averageConsumption` | Kraftstoff | UNKNOWN |
| `engine.consumption` | Kraftstoff | UNKNOWN |
| `navigation.GPSPosition` | Position | UNKNOWN |
| `sensors.PDCStatus` | Parken | UNKNOWN |
| `sensors.PDCRangeFront` | Parken | UNKNOWN |
| `sensors.PDCRangeRear` | Parken | UNKNOWN |
| `sensors.doors` | Öffnungen | UNKNOWN |
| `sensors.trunk` | Öffnungen | UNKNOWN |
| `sensors.seatOccupiedDriver` | Sitze | UNKNOWN |
| `sensors.seatOccupiedPassenger` | Sitze | UNKNOWN |
| `sensors.seatOccupiedRearLeft` | Sitze | UNKNOWN |
| `sensors.seatOccupiedRearRight` | Sitze | UNKNOWN |
| `sensors.seatbelt` | Sitze | UNKNOWN |
| `sensors.temperatureInterior` | Klima | UNKNOWN |
| `sensors.temperatureExterior` | Klima | UNKNOWN |

Pro Property später ergänzen: Request gesendet, erster Wert, Typ, JSON-Form, Updates, beobachtetes Intervall, Fehler, Quelle.

Der 7T-Sim-Lauf vom 22.12. hat `cds/first_event` für `engine.RPMSpeed` gesehen. Das ist ein Simulatorbefund und setzt den F20-Status nicht auf `MEASURED`.
