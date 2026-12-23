# F20 Feldtest — iDrive Basic Tab „Menü“ (AM/RHMI, Vorlage)

**Build:** `lab.idrive.basic` **0.2.6.4** (52) oder neuer (versionName / versionCode); Referenz-Shell ab **0.2.6.7** nur Sim — siehe [Multimedia-Shell](../basic/DEVELOPER-MENU-RHMI.md#multimedia-shell-0267)  
**Gerät:** (Modell)  
**Datum / Zeitzone:**  
**Tunnel-Port:**  
**Diagnose:** `idrive-lab/inbox/basic-status/status-*.json`  
**Menü-Export:** `idrive-lab/inbox/basic-menu/run-*.json` (enthält ab 0.2.6.4 `timeline` + `analysis`)  
**Parallel aktiv:** iDriveLab Auto-HU-Menü **aus**, nur ein Fahrzeugclient

## Ausgangslage

Nur geparkt, je Profil eine frische Verbindung. [Ablauf 0.2.6.4](../basic/DEVELOPER-MENU-RHMI.md#f20-feldtest),
[Deep Logging](../basic/DEVELOPER-MENU-RHMI.md#deep-logging-0264). Nicht erreichte Schritte als „–“
markieren. Versuch bewerten, kommentieren und über **Senden · Versuch #…** als Einzelbericht nach
`idrive-lab/inbox/basic-menu/` übertragen (oder lokal **Alle Versuche als JSON speichern**).

| Lauf / Uhrzeit | Profil | `endReason` (App) | `analysis` (Kurz) | AM / RHMI Handle | check / set je Ressource | initialize / ready | Tipp / sichtbares Ergebnis | Export / Foto |
|---|---|---|---|---|---|---|---|---|
| A | am-only | | | | – | – | | |
| B | am-custom-icon | | | | – | – | | |
| C | am-alternative-category | | | | – | – | | |
| D | basic-minimal | | | | | | | |
| E | basic-static | | | | | | | |
| F (nur bei D ready) | basic-focus-only | | | | | | | |
| G | basic-vehicle | | | | | | | |
| H | multimedia-reference | | | | | | | |

**`analysis` (Beispiele):** `missingReplies`, `pendingReplies`, `unconfirmedWrites` — aus dem
Feldtest-Assistenten oder aus der JSON-Datei; nicht mit Sichtbarkeit auf der HU verwechseln.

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

## Deep Logging (optional, ab 0.2.6.4)

Aus dem Export `timeline` oder Vergleichstool:

```bash
python3 scripts/compare-basic-field-runs.py ~/idrive-lab/inbox/basic-menu/run-*.json
```

| Prüfpunkt | Notiz |
|-----------|--------|
| AM-Roundtrips in `steps` (`am_*`, nicht `sendOnly`) | |
| Fehlende Antworten (`analysis.missingReplies`) | |
| Nur gesendet (`unconfirmedWrites` bei Fokus/`setData`) | |
| Transportende (`endReason`, z. B. `MANUAL_RECONNECT`) | |

## Protokoll (Kurzlog im Tab)

**Kopieren** im Tab, Text hier einfügen (enthält keine Payload-Bytes):

```text

```

Diagnose-Tags in der JSON: `am/create`, `am/handle`, `am/registered`, `am/app_event`, `am/failed`, `am/error`.

## Ergebnis / Follow-up

- [ ] Lab-Resultat final benennen: `lab-results-YYYYMMDD-basic-f20-hu-menu.md`
- [ ] Belegstand in `docs/basic/DEVELOPER-BASIC.md` (Tab „Menü“) nachtragen
- [ ] Nächste Stufe festlegen (RHMI nur mit freigegebenem Paket, siehe `DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION.md`)