# RHMI

Status: Framing erkennt den Methodennamen. **Menü senden** schreibt `am_registerApp` und vier `rhmi_setData` in die Musik-Modelle 444 bis 447. Eine Beschreibung wird nicht zerlegt, nicht hochgeladen und nicht gezeichnet. Die Oberfläche sagt, was gesendet wurde. Sie sagt nicht, dass das Fahrzeug die Zeile zeigt.

## Belege, die diese App noch nicht wiederholt hat

iDriveSim und der Forschungsauftrag nennen 176 RHMI-Merkmale und eine große Capabilities-Antwort. Die Zahl 176 ist hier `SIMULATOR`. `capabilities.json` enthält sie nicht als Liste, damit ein leeres Feld nicht wie eine Messung aussieht.

`false` an einem Merkmal heißt später nur: die Head Unit hat dieses Merkmal so gemeldet. Es heißt nicht, dass die Funktion technisch unmöglich ist. Dafür sind die Zustände `OBSERVED`, `EXPECTED` und `UNKNOWN` vorgesehen. `EXPECTED` ist noch an keinen Katalog gebunden.

## Ereignisse

`rhmi_onHmiEvent` und `rhmi_onActionEvent` stehen in der Erkennungsliste. Kommt ein Hash an, der zu dem Namen passt, heißt das Ereignis so und liegt in `rhmi/events.jsonl`. Kommt ein unbekannter Hash, bleibt er mit `knownMethod=false` in `events.jsonl`.

Felder, die ein späteres Replay brauchen würde (`state`, `model`, `event`, Argumente), werden noch nicht aus dem Körper gelesen. Die Rohbytes bleiben.

## Darstellung

Ein Renderer ist erwünscht und nicht gebaut. Wenn er kommt, muss die Oberfläche sagen: so liest die Research Console diese Beschreibung. Nicht: so sieht es im Fahrzeug aus.

`rhmi/resources.json` ist in 0.1.0 leer.
