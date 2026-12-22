# F20 Feldtest — iDrive Basic Tab „Menü“ (AM/RHMI, Vorlage)

**Build:** `lab.idrive.basic` **0.2.x** (versionName)  
**Gerät:** (Modell)  
**Datum / Zeitzone:**  
**Tunnel-Port:**  
**Diagnose:** `idrive-lab/inbox/basic-status/status-*.json`  
**Parallel aktiv:** iDriveLab Auto-HU-Menü **aus**, nur ein Fahrzeugclient

## Ausgangslage

Nur geparkt, je Profil eine frische Verbindung. [Ablauf 0.2.6.3](../basic/DEVELOPER-MENU-RHMI.md#f20-feldtest).
Nicht erreichte Schritte als „–“ markieren. Versuch bewerten, kommentieren und ggf. über
**Senden** als Einzelbericht nach `idrive-lab/inbox/basic-menu/` übertragen.

| Lauf / Uhrzeit | Profil | AM / RHMI Handle | check / set je Ressource | initialize / ready | Tipp / sichtbares Ergebnis | Export / Foto |
|---|---|---|---|---|---|---|
| A | am-only | | – | – | | |
| B | am-custom-icon | | – | – | | |
| C | am-alternative-category | | – | – | | |
| D | basic-minimal | | | | | |
| E | basic-static | | | | | |
| F (nur bei D ready) | basic-focus-only | | | | | |
| G | basic-vehicle | | | | | |
| H | multimedia-reference | | | | | |

Ab hier pro Lauf kopieren. **Profil / Lauf:** …

## Ablauf

| Schritt | Uhrzeit (lokal) | Erwartung | Beobachtung |
|---------|-----------------|-----------|-------------|
| Basic **AUTHENTICATED**, Tab „Menü“ | | Button aktiv | |
| **Menüeintrag anmelden** | | Chips create → addAppEventHandler → registerApp grün, Handle angezeigt | Handle: |
| HU: Eintrag suchen | | „iDrive Basic“ unter Multimedia bzw. bei C Fahrzeuginfo prüfen | sichtbar? Position/Icon: |
| Eintrag antippen | | Zähler +1, `am_onAppEvent` im Protokoll | Verzögerung: |
| Reaktion HU nach dem Tipp | | Ladekreis / sichtbare Ansicht, ggf. Vergleich der fünf Werte | |
| Nur `basic-vehicle` bei sichtbarer Ansicht | | Aktualisieren | |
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
