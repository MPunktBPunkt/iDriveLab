# F20 Feldtest — iDrive Basic Tab „Menü“ (AM-Eintrag, Vorlage)

**Build:** `lab.idrive.basic` **0.2.x** (versionName)  
**Gerät:** (Modell)  
**Datum / Zeitzone:**  
**Tunnel-Port:**  
**Diagnose:** `idrive-lab/inbox/basic-status/status-*.json`  
**Parallel aktiv:** iDriveLab Auto-HU-Menü **aus**, nur ein Fahrzeugclient

## Ausgangslage

Belegt (Lab 0.4.4, `lab.idrive.console`, Session `075256`): AM-Eintrag sichtbar, Tipp → `am_onAppEvent`,
danach gelber Ladekreis. Offen: Annahme unter `lab.idrive.basic`.

## Ablauf

| Schritt | Uhrzeit (lokal) | Erwartung | Beobachtung |
|---------|-----------------|-----------|-------------|
| Basic **AUTHENTICATED**, Tab „Menü“ | | Button aktiv | |
| **Menüeintrag anmelden** | | Chips create → addAppEventHandler → registerApp grün, Handle angezeigt | Handle: |
| HU: Medienliste öffnen | | Eintrag „iDrive Basic“ (Kategorie Multimedia) | sichtbar? Position/Icon: |
| Eintrag antippen | | Zähler +1, `am_onAppEvent` im Protokoll | Verzögerung: |
| Reaktion HU nach dem Tipp | | Ladekreis (erwartet) | |
| Zweiter Tipp | | Zähler +1 | |
| Verbindung trennen / neu verbinden | | Hinweis „neu anmelden“; Eintrag auf der HU? | |

## HU-Fehler (wörtlich aus Karte „HU-Fehler“)

| Uhrzeit | Nachricht | `exceptionText` |
|---------|-----------|-----------------|
| | | |

## Protokoll

**Kopieren** im Tab, Text hier einfügen (enthält keine Payload-Bytes):

```text

```

Diagnose-Tags in der JSON: `am/create`, `am/handle`, `am/registered`, `am/app_event`, `am/failed`, `am/error`.

## Ergebnis / Follow-up

- [ ] Lab-Resultat final benennen: `lab-results-YYYYMMDD-basic-f20-hu-menu.md`
- [ ] Belegstand in `docs/basic/DEVELOPER-BASIC.md` (Tab „Menü“) nachtragen
- [ ] Nächste Stufe festlegen (RHMI nur mit freigegebenem Paket, siehe `DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION.md`)
