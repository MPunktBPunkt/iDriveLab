# Basic RHMI — Umsetzungsplan 0.2.3–0.3.0

Stand des Plans: **2026-12-22**. Feldnachtrag **25.12.2026:** ID5-Upload/READY/View unter Spotify-SAS sind FIELD (#27, #33, #34); E22 bleibt offen. Normative Architektur: [DEVELOPER-MENU-RHMI.md](DEVELOPER-MENU-RHMI.md) · Evidenz: [RHMI-EVIDENCE.md](RHMI-EVIDENCE.md) · [E22](E22-ACTION-RESEARCH.md)

Drei Fragen bleiben getrennt:

1. **RHMI-Funktion:** Können wir eine sichtbare, bedienbare Anwendung bauen?
2. **Fahrzeugfreigabe:** Darf die F20-HU unsere DESCRIPTION installieren?
3. **Simulationsqualität:** Wie weit bildet iDriveSim das Fahrzeug ab?

Ein grüner Simulatorlauf beantwortet nur die erste Frage. Die Fahrzeugfreigabe blockiert 0.2.5 bis 0.2.8 nicht.

## Leitentscheidungen

1. **`setResource failed.` ist ein gemessener Ablehnungspunkt**, kein Beweis für eine bestimmte Ursache. `checkResource` ist am F20 als BOOL dekodiert.
2. **56 ms** Antwortlatenz ist ein Messwert. Ob die HU eine frühe Policy-Prüfung oder eine vollständige Digest-Prüfung gemacht hat, bleibt offen.
3. **`resultKind=MALFORMED`** bei einer Fehlerantwort beschreibt den Decoder, nicht die Ursache. Maßgeblich ist `exceptionText`.
4. **Force-Initialize** nur als explizites Diagnose-Experiment im Simulator.
5. **W0** liefert nur `MATCH` oder `NO_MATCH`, wenn die relevante Digest-Liste vollständig ausgewertet wurde. Sonst `UNREADABLE` oder `NOT_AVAILABLE`.
6. **Ein Etch-Reader** (`EtchSession.incoming`) bleibt Pflicht.
7. **Keine fremden App-Identitäten** in Basic-Produktcode.

## 0.2.3 — Protokollkorrektheit (umgesetzt)

Etch-`result` als BOOL und INT, `MALFORMED`, eine Message-ID pro RHMI-Request, Schritt-Timeout, `resultKind` im Menü-Export.

## 0.2.4 — Menüprofile, SFTP, Feldmessung (umgesetzt)

- Profilwahl, Metadaten, SHA-Prüfung, RHMI-Schrittekarte, `menuHu` im Diagnose-JSON.
- F20 **0.2.4** `basic-minimal`: `checkResource` → `result=false` / `resultKind=BOOL` → MISS → `setResource` → `setResource failed.` nach **56 ms**. Kein `initialize`.
- F20 **0.2.4** `am-only`: AM-Kette und `am_onAppEvent` erneut grün.
- 7T + iDriveSim Lab-Profil: `basic-minimal` erreicht `rhmi/ready`. Das ist Simulator-Initialisierung, noch keine sichtbare Menübedienung.

Quellen: [F20 22.12.](../lab-results/lab-results-20261222-f20-basic-0.2.4-checkresource.md), [7T RHMI 22.12.](../lab-results/lab-results-20261222-basic-7t-idrivesim-rhmi-menu.md).

## 0.2.5 — Bedienbare RHMI-Minimalanwendung im Simulator

Ziel: die kleinste vollständige Interaktionskette, nicht sofort ein großes Fahrzeug-Dashboard.

```text
AM registriert
  → rhmi_create → checkResource → setResource → initialize → Handler → READY
  → Menütipp → am_onAppEvent
  → rhmi_triggerEvent + rhmi_setData
  → sichtbare Änderung auf der simulierten HU
```

Basic initialisiert RHMI bereits nach der AM-Registrierung, vor dem Tipp. Diese Reihenfolge bleibt.

| Arbeitspaket | Status |
|--------------|--------|
| SFTP-Katalog und `lab-basic-idrivesim-rhmi-menu.sh` bis `rhmi/ready` | erledigt |
| `rhmi_triggerEvent` und `rhmi_setData` als eigene Schritte protokollieren | erledigt |
| `rhmi_onActionEvent` bestätigen (`rhmi_ackActionEvent`) und protokollieren | Client vorhanden, E13 offen |
| `rhmi_onHmiEvent` im Menü-Log sichtbar halten | implementiert |
| Simulator: AM-Tipp, Modelländerung, sichtbarer Text | [E10–E12 SIM](../lab-results/lab-results-20261222-basic-7t-idrivesim-accept-025.md) |
| 7T-Skript prüft Interaktion, nicht nur `rhmi/ready` | `lab-basic-idrivesim-accept-025.sh` |

**Abnahme 0.2.5:** E10–E13. Protokoll plus Screenshot der simulierten HU. `rhmi/ready` allein reicht nicht.

## 0.2.6 — Live-CDS auf der simulierten HU

- [CDS Capability Corpus](CDS-CORPUS.md): alle **22** Basic-Properties in zwei F20-Referenzfahrten belegt.
- `cds/subscribed {count=22}` zählt angeforderte Properties, nicht erfolgreiche Werte.
- Historische F20-Läufe: **167** beobachtete Antworten bei **264** Abfragen sind keine Aussage „167 unterstützt / 97 nicht unterstützt“.
- Android-Ansicht und RHMI lesen denselben Fahrzeugzustand. Keine zweite CDS-Schleife.
- `basic-vehicle`: fünf Live-Modelle und Aktualisierung per Aktion 101 implementiert.
  [Abnahme E13/E14](DEVELOPER-MENU-RHMI.md#abnahme-026--zwei-getrennte-läufe) am 7T offen.
  Original-Musikansicht separat über AAIdrive im F20 prüfen.
- 0.2.6.1: [Multimedia-Referenz](DEVELOPER-MENU-RHMI.md#multimedia-referenz-experiment)
  als isolierter Layout-Test in iDriveSim.
- 0.2.6.2: [F20-Feldtest](DEVELOPER-MENU-RHMI.md#f20-feldtest) mit manueller Profilwahl,
  einer Anmeldung pro Verbindung und separatem Protokoll. Fahrzeugergebnisse offen.
- 0.2.6.3: Acht Vergleichsprofile, lokaler Verlauf mit Bewertung und Kommentar, SFTP je Versuch
  und [Vergleich F20 ↔ iDriveSim](DEVELOPER-MENU-RHMI.md#vergleich-mit-idrivesim).
  Vergleichsläufe und Übernahme bestätigter Abweichungen in iDriveSim offen.
- 0.2.6.4: [Deep Logging](DEVELOPER-MENU-RHMI.md#deep-logging-0264) mit Richtungszeitleiste,
  Reply-Korrelation und Mehrfachvergleich. HU-Feldtestreihe und Simulator-Übernahme offen.

**Abnahme:** Jede der 22 Properties hat einen Status `MEASURED`, `DERIVED` oder `UNKNOWN` mit Quelle. Mindestens ein Live-Wert erscheint im RHMI-Layout.

## 0.2.7 — Navigation

Mehrere HMI-States, Aktionen, Rücknavigation. Erst nach E13.

## 0.2.8 — Stabilität und Simulatorparität

Simulatorberichte trennen:

```text
Protocol compatibility:   PASS / FAIL
Application end-to-end:   PASS / FAIL
F20 behavioral parity:    FULL / PARTIAL / UNKNOWN
```

Bekannte Abweichung: das F20-Simulationsprofil akzeptiert LAB_MINIMAL, die reale HU hat dieses Paket abgelehnt. Solche Tests tragen den Marker `known-divergent`.

## 0.3.0 — Fahrzeugkalibrierung

Nur mit neuer Information: reparierte W0-Matrix, ausdrücklich freigegebenes Testpaket, oder autorisierte Referenz im eigenen App-Kontext. Kein unveränderter Wiederholungslauf derselben DESCRIPTION.

| Lauf | Zweck |
|------|--------|
| A | Basic AM-only (Regression) |
| B | Basic Minimal, nur wenn W0 oder das Testpaket neu ist |
| C | Simulator eigenes Layout (0.2.5) |
| D | Autorisierte OEM-Session im eigenen iDriveLab-Kontext |
| E | Basic + ausdrücklich freigegebenes Testpaket |

## W0 — Digest-Matrix (parallel, P0)

Tool: [`tools/rhmi-digest-matrix.py`](../../tools/rhmi-digest-matrix.py).

| Ergebnis | Bedeutung |
|----------|-----------|
| `MATCH` | SHA-256 steht in der vollständig gelesenen Liste |
| `NO_MATCH` | Liste vollständig gelesen, SHA-256 fehlt |
| `UNREADABLE` | Zertifikat oder Liste nicht zuverlässig auswertbar |
| `NOT_AVAILABLE` | Datei fehlt |

Ein fehlender ASCII-Treffer im Roh-P7B ist **kein** `NO_MATCH`. W0 liest seit 24.12. die APP-Leaf-Listen; E7 ist `NO_MATCH`, E17/E18 sind Desk FACT.

Die F20-Ablehnung eigener Bytes ist **FIELD SUPPORTED** als fehlende oder unpassende Autorisierung (E6d). Digest-MATCH allein ist keine Freigabe; `checkResource=true` bleibt Cache (E20).

## CDS-Corpus (parallel zu 0.2.5)

Zuerst die 22 Basic-Properties. Arbeitsliste: [CDS-CORPUS.md](CDS-CORPUS.md). Pro Property: Request gesendet, erster Wert, Typ, Updates, Fehler, Konfidenz. Ablage und Auswertung der Inbox-Sessions bleiben auf dem Lab-Host; Rohmitschnitte gehören nicht ins Git.
