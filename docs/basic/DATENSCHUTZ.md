# iDrive Basic – Datenschutzhinweise zum Entwicklungsstand 0.1.0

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
gewählten SFTP-Server abrufen. Der Server sieht insbesondere IP-Adresse,
Benutzername und angeforderten Pfad. Zugangsdaten zur Anmeldung werden im
geschützten Transport übertragen. Der Betreiber des Servers entscheidet über
seine Zugriffsprotokolle. Basic speichert das Passwort nicht. Die gespeicherten
Verbindungseinstellungen sind verschlüsselt; die ausgewählte Akzentfarbe wird
getrennt in den lokalen App-Einstellungen abgelegt.

Gespeicherte Einstellungen bleiben bis zum Überschreiben, Löschen der App-Daten
oder Deinstallieren erhalten. Android-Backups sind im App-Manifest deaktiviert.
