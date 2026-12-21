# iDrive Basic – Datenschutzhinweise zum Entwicklungsstand 0.1.34

Dieser Entwurf beschreibt Basic, nicht die separate Laboranwendung iDriveLab.
Vor einer Veröffentlichung müssen Betreiber, Kontakt, Rechtsgrundlagen,
Betroffenenrechte, gegebenenfalls Empfänger und die tatsächlichen Datenflüsse
des freigegebenen Anmeldeclients ergänzt und geprüft werden.

## Fahrzeugverbindung

Basic prüft, ob eine unterstützte myBMW-Variante auf dem Telefon aktiviert ist.
Die App versucht ausschließlich lokale Verbindungen zum Telefon selbst und zeigt
deren Status an. Sie legt keine Fahrtaufzeichnung, Standortchronik oder
Fahrzeugprofile an. Der aktuelle Verbindungszustand besteht nur im Arbeitsspeicher.
Das Verhalten der separaten myBMW-App unterliegt deren eigenen Datenschutzhinweisen.

## Fahrzeugdaten auf dem Bildschirm

Nach bestätigter Anmeldung kann Basic ausgewählte Fahrzeugsignale **nur zur
unmittelbaren Anzeige** aus dem lokalen myBMW-Tunnel beziehen (u. a. Drehzahl,
Geschwindigkeit, Gang-Code, Tankstand und Reichweite, Verbrauch, GPS vom Headunit;
im Tab Fahrzeug zusätzlich Türen/Kofferraum, Sitzbelegung und Gurte, PDC-Rohwerte,
Innen-/Außentemperatur — jeweils als Rohcodes oder dekodierte Anzeigewerte ohne
dauerhafte Historie außer einem kurzen Temperaturverlauf im Arbeitsspeicher).
Die Werte werden nicht als Fahrtprotokoll gespeichert und nicht an einen App-Betreiber
übermittelt. Beim Verbindungsabbruch oder Schließen der App entfallen sie aus dem
Arbeitsspeicher.

Bei aktivierter Hintergrundverbindung wird eine laufende Benachrichtigung angezeigt.
Die Funktion ist freiwillig. Sie kann in der App oder über die Benachrichtigung
beendet werden. Ohne Hintergrundbetrieb wird die Verbindung beim Verlassen der
App beendet. Bluetooth-Gerätezugriff und Benachrichtigungen lassen sich in den
Android-Einstellungen entziehen.

## Updates und lokale Daten

Die Release-Variante öffnet auf Wunsch die Produktseite bei Google Play. Ab diesem
Zeitpunkt gelten die Bedingungen des aufgerufenen Dienstes. Basic sendet dabei
keine Fahrzeugmesswerte. Es enthält keinen eigenen Dienst für Nutzungsanalysen.

Nur der Debug-Build kann auf ausdrückliche Anforderung Daten von einem selbst
gewählten SFTP-Server **lesen und schreiben** (Akzent-Theme-Datei; optional
**Verbindungsdiagnose** als JSON in einen vom Nutzer konfigurierten Inbox-Pfad).
Der Server sieht insbesondere IP-Adresse, Benutzername und angeforderten Pfad.
Diagnose-Uploads enthalten Verbindungszustände, Tunnel-Port, SAS-/CDS-Phasen und
Zeitstempel — **keine** Roh-Fahrzeugpayloads oder Anmeldedaten. Zugangsdaten zur
Anmeldung werden im geschützten Transport übertragen. Der Betreiber des Servers
entscheidet über seine Zugriffsprotokolle. Im Debug-Build kann das SSH-Passwort
optional verschlüsselt lokal gespeichert werden (gleicher geschützter Speicher
wie Host und Pfade; nicht im Diagnose-JSON). Die Verbindungseinstellungen sind
verschlüsselt; die ausgewählte
Akzentfarbe wird getrennt in den lokalen App-Einstellungen abgelegt.

Gespeicherte Einstellungen bleiben bis zum Überschreiben, Löschen der App-Daten
oder Deinstallieren erhalten. Android-Backups sind im App-Manifest deaktiviert.
