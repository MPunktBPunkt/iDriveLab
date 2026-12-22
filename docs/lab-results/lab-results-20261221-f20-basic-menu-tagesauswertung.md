# F20 Tagesauswertung — iDrive Basic Tab „Menü“ (21.12.2026)

**Gerät:** OnePlus **CPH2581**, Tunnel myBMW, OEM `de.bmw.connected.mobile20.row`, SAS Kit-Merge **`b512116d5a65f0fc`** (wie frühere Basic-Läufe).  
**Regel:** nur ein Fahrzeugclient (iDriveLab Auto-HU-Menü aus).

## Übersicht Builds

| Build | Profil / Fokus | Ergebnis | Detail |
|-------|----------------|----------|--------|
| **0.2.1** (43) | Stufe 1 AM | **OK** | Eintrag sichtbar, 1× Tipp, Ladekreis | [lab-results-20261221-f20-basic-0.2.1-hu-menu.md](lab-results-20261221-f20-basic-0.2.1-hu-menu.md) |
| **0.2.2** (44) | Stufe 2 Minimal + Schalter | **RHMI reject** | `setResource failed.`, RHMI-Handle 21 | [lab-results-20261221-f20-basic-0.2.2-hu-menu-rhmi.md](lab-results-20261221-f20-basic-0.2.2-hu-menu-rhmi.md) |
| **0.2.3** (45) | `am-only` Regression | **OK** | `resultKind=INT` bei `am_create`, 1× `am_onAppEvent` | [lab-results-20261221-f20-basic-0.2.3-am-only.md](lab-results-20261221-f20-basic-0.2.3-am-only.md) |
| **0.2.3** (45) | `basic-minimal` + `checkResource` | **ersetzt durch 0.2.4** | Am 21.12. kein Kopier-Log | [Vorlage](lab-results-TEMPLATE-basic-f20-0.2.3-checkresource.md) |
| **0.2.4** (46) | `basic-minimal` + `checkResource` | **MISS → failed** | `resultKind=BOOL`, rhmi-steps, Handle **21** | [22.12. Auswertung](lab-results-20261222-f20-basic-0.2.4-checkresource.md) |
| **0.2.4** (46) | `am-only` Regression | **OK** | `am_onAppEvent`, `presses=1` | [22.12. Auswertung](lab-results-20261222-f20-basic-0.2.4-checkresource.md) |

## Diagnose-Uploads 0.2.3 (dieselbe Fahrzeug-Session)

Alle unter `~/idrive-lab/inbox/basic-status/` — Events **nicht** byte-genau wie Tab **Kopieren** (gekürzter `ConnectionDiagLog`, max. 80 Einträge).

| Datei | Lokal (≈) | AM in JSON | `app_event` |
|-------|-----------|------------|-------------|
| `status-20261221-202016Z.json` | 21:20:16 | nein (nur Verbindung/CDS) | nein |
| `status-20261221-202111Z.json` | 21:21:11 | create → handle → registered | nein |
| `status-20261221-202155Z.json` | 21:21:55 | wie oben | **ja** (20:21:36Z) |
| `status-20261221-202446Z.json` | 21:24:46 | **gleiche** AM-Zeiten wie 202155 | **ja** |

Die Wiederholung **202446Z** bestätigt die Session; sie fügt keine weiteren AM-/RHMI-Tags hinzu.  
Basic erzeugt **kein** iDriveLab-`session-*/events.jsonl` — für Wire-Vergleich Lab-Session nötig.

## Vollständigkeit Tab **Kopieren** (`am-only`)

Für Stufe 1 ist die AM-Kette **vollständig**, wenn enthält:

- `am_create` / `am_addAppEventHandler` / `am_registerApp` (→ und ←)
- optional `result` / `resultKind` auf `_result_am_*` (nur wenn HU Felder liefert)
- nach HU-Tipp: `am_onAppEvent`
- **kein** `rhmi_*` bei Profil `am-only`

Nicht im Kopier-Text (bewusst): SAS, Tunnel, CDS, fremde Apps, Payload-Bytes.  
Leere Detail-Zeilen bei erfolgreichen `_result_am_registerApp` sind **normal**.

## Schlussfolgerungen Menü-Roadmap

1. **AM unter `lab.idrive.basic`** — mehrfach belegt (0.2.1, 0.2.3-Regression).  
2. **Eigene RHMI-DESCRIPTION** ohne Whitelist — belegt 0.2.2 (und Lab-Historie).  
3. **0.2.4 Protokoll** — `checkResource` am F20 mit **BOOL** und Pfad **MISS** belegt; `setResource failed.` wie 0.2.2, aber ohne Decode-Unsicherheit.  
4. **Produktiv-Menü auf der HU** — weiter nur über `rhmi-authorized/` + P7B-Digests ([DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION.md](../DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION.md)).

**Evidenztabelle:** [RHMI-EVIDENCE.md](../basic/RHMI-EVIDENCE.md)  
**Architektur / Profile:** [DEVELOPER-MENU-RHMI.md](../basic/DEVELOPER-MENU-RHMI.md)

**Fortsetzung 22.12. (Nachmittag):** [0.2.6.4 Achtfach-Feld + AAIdrive](lab-results-20261222-f20-basic-tagesauswertung.md) — elf `basic-menu`-Senden, Diagnose **0.2.6.4**, AAIdrive labdbg Spotify-/Mirroring-Analyse.