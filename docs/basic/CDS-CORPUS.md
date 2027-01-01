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

Die [F20-Referenz](../DEVELOPER-CDS-PROPERTY-REFERENCE.md) belegt für alle 22 Namen mindestens
eine `RESPONSE` der Klasse `VALUE` in iDriveLab. Die Quellen sind die [Referenzfahrten](../examples/reference-sessions/README.md)
`session-20261216-080626` (A, Subscribe) und `session-20261217-074424` (B, Einzelabruf).
Das belegt weder die Aktualisierungsrate in Basic noch die Bedeutung jedes Rohcodes.
Beispiel: `driving.acceleration` enthält in B neben einem Messwert auch `65535` als ungültigen Teilwert.

| Property | Gruppe | Status | Quelle | RHMI-Modell 0.2.6 |
|----------|--------|--------|--------|-------------------|
| `engine.RPMSpeed` | Fahrt | MEASURED | B | 42 |
| `driving.speedActual` | Fahrt | MEASURED | B | 41 |
| `driving.gear` | Fahrt | MEASURED | B | 43 |
| `engine.torque` | Fahrt | MEASURED | B | — |
| `driving.acceleration` | Fahrt | MEASURED | B | — |
| `driving.odometer` | Kilometer | MEASURED | B | — |
| `sensors.fuel` | Kraftstoff | MEASURED | B | 44, 45 |
| `driving.averageConsumption` | Kraftstoff | MEASURED | B | — |
| `engine.consumption` | Kraftstoff | MEASURED | B | — |
| `navigation.GPSPosition` | Position | MEASURED | B | — |
| `sensors.PDCStatus` | Parken | MEASURED | B | — |
| `sensors.PDCRangeFront` | Parken | MEASURED | B | — |
| `sensors.PDCRangeRear` | Parken | MEASURED | B | — |
| `sensors.doors` | Öffnungen | MEASURED | A | — |
| `sensors.trunk` | Öffnungen | MEASURED | A | — |
| `sensors.seatOccupiedDriver` | Sitze | MEASURED | B | — |
| `sensors.seatOccupiedPassenger` | Sitze | MEASURED | B | — |
| `sensors.seatOccupiedRearLeft` | Sitze | MEASURED | B | — |
| `sensors.seatOccupiedRearRight` | Sitze | MEASURED | B | — |
| `sensors.seatbelt` | Sitze | MEASURED | B | — |
| `sensors.temperatureInterior` | Klima | MEASURED | B | — |
| `sensors.temperatureExterior` | Klima | MEASURED | B | — |
| `driving.speedDisplayed` | Fahrt | UNKNOWN | — | — |
| `driving.averageSpeed` | Fahrt | MEASURED | B | — |
| `driving.mode` | Fahrt | MEASURED | A | — |
| `driving.acceleratorPedal` | Fahrt | MEASURED | B | — |
| `driving.brakeContact` | Fahrt | MEASURED | B | — |
| `driving.clutchPedal` | Fahrt | MEASURED | B | — |
| `engine.temperature` | Fahrt | MEASURED | B | — |

Für Basic separat ergänzen: Request gesendet, erster Wert, Typ, JSON-Form, Updates, beobachtetes Intervall, Fehler und Session.

Der 7T-Sim-Lauf vom 22.12. hat `cds/first_event` für `engine.RPMSpeed` gesehen. Das ist ein Simulatorbefund und setzt den F20-Status nicht auf `MEASURED`.
