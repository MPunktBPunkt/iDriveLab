# F20 Feldtest — iDrive Basic Tab „Menü“ (AM/RHMI, Vorlage)

**Build:** `lab.idrive.basic` **0.2.x** (versionName)  
**Gerät:** (Modell)  
**Datum / Zeitzone:**  
**Tunnel-Port:**  
**Diagnose:** `idrive-lab/inbox/basic-status/status-*.json`  
**Parallel aktiv:** iDriveLab Auto-HU-Menü **aus**, nur ein Fahrzeugclient

## Ausgangslage

Nur geparkt, je Profil eine frische Verbindung. [Ablauf 0.2.6.2](../basic/DEVELOPER-MENU-RHMI.md#f20-feldtest).
Nicht erreichte Schritte als „–“ markieren. Vor dem Neuverbinden den Export sichern.

| Lauf / Uhrzeit | Profil | AM / RHMI Handle | check / set je Ressource | initialize / ready | Tipp / sichtbares Ergebnis | Export / Foto |
|---|---|---|---|---|---|---|
| A | am-only | | – | – | | |
| B | multimedia-reference | | | | | |
| C | basic-vehicle | | | | | |
| D (optional) | basic-minimal | | | | | |

Ab hier pro Lauf kopieren. **Profil / Lauf:** …

## Ablauf

| Schritt | Uhrzeit (lokal) | Erwartung | Beobachtung |
|---------|-----------------|-----------|-------------|
| Basic **AUTHENTICATED**, Tab „Menü“ | | Button aktiv | |
| **Menüeintrag anmelden** | | Chips create → addAppEventHandler → registerApp grün, Handle angezeigt | Handle: |
| HU: Medienliste öffnen | | Eintrag „iDrive Basic“ (Kategorie Multimedia) | sichtbar? Position/Icon: |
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
