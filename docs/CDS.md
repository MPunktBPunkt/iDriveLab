# CDS

Status: vier benannte Leseaufrufe sind gebaut. Am Fahrzeug ist keiner beantwortet. Es gibt keinen Schreibaufruf.

## Was schon festliegt

Eine Beobachtung hat `ident`, `propertyName`, `outcome`, `evidence`, `timestamp`, optional `rawEventSeq`.

`ident` und `propertyName` sind Strings. Solange nichts gemessen ist, steht dort `UNKNOWN`. Die Beispielzahl 42 für `driving.speedActual` aus dem Auftrag ist hier nicht als Messung hinterlegt.

`outcome` ist einer von:

- `RESPONSE`
- `NO_RESPONSE`
- `REJECTED`
- `INVALID`
- `PLACEHOLDER`
- `UNKNOWN`

Das ist keine Pass/Fail-Skala.

Discovery-Gruppen (`vehicle`, `driving`, `engine`, …) sind noch nicht angelegt. Sie kommen erst mit einer Liste, deren Einträge eine Quelle haben.

Nachrichten, deren Etch-Name mit `cds_` beginnt, werden zusätzlich nach `cds.jsonl` geschrieben. Der Name ist die Erkennung, nicht der Fahrzeugwert.

**Register lesen** sendet `cds_create` und danach `cds_getPropertyAsync` für `vehicle.language`, `vehicle.country`, `driving.speedActual` und `sensors.temperatureExterior`. Die Namen stehen in iDriveSim. Die Werte stehen hier nicht. `vehicle.VIN` fehlt in der Liste. Kommt der Name trotzdem an, zeigt die Oberfläche den Wert nicht.

## Später

GET, SUBSCRIBE und UNSUBSCRIBE sind eigene Experimente. Jedes erzeugt eine Session, damit zwei Läufe verglichen werden können. Die App schreibt keine Fahrzeugwerte, um eine Funktion auszulösen, bevor ein Mitschnitt die Form gezeigt hat.
