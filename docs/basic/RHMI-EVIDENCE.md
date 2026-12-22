# RHMI-Evidenztabelle (Basic)

Fortlaufende Aussagen — **nicht** normativ. Architektur: [DEVELOPER-MENU-RHMI.md](DEVELOPER-MENU-RHMI.md).
Bestehende IDs bleiben. Neue Messpunkte bekommen neue IDs.

| ID | Aussage | Status | Quelle | Nächster Messpunkt |
|----|---------|--------|--------|---------------------|
| E1 | Basic erreicht AUTHENTICATED am F20 | **FIELD** | lab-results-20261217, 0.2.1 | — |
| E2 | AM-Eintrag `lab.idrive.basic` sichtbar, Tipp → `am_onAppEvent` | **FIELD** | 0.2.1; Regression 0.2.3/0.2.4; **0.2.6.4** Läufe #1–#4, #7–#11 (`basic-menu` Senden) | [22.12. Tagesauswertung](../lab-results/lab-results-20261222-f20-basic-tagesauswertung.md) |
| E2c | Kategorie `VehicleInformation` (`am-alternative-category`) → **kein** HU-Eintrag | **FIELD** | 0.2.6.4 Läufe #5–#6, Operator-Kommentar | [22.12. Tagesauswertung](../lab-results/lab-results-20261222-f20-basic-tagesauswertung.md) |
| E2a | Tab-Kopieren: `_result_am_create` mit `resultKind=INT` | **FIELD** | 0.2.3/0.2.4 `am-only` | — |
| E2b | Basic-Diagnose-JSON deckt AM, kein Wire-Journal | **FIELD** | status-20261221-202155Z, 202446Z | — |
| E3 | `rhmi_create` liefert Handle (z. B. 21) | **FIELD** | 0.2.2 und 0.2.4 | — |
| E4 | `_result_rhmi_checkResource` mit dekodiertem `result` + `resultKind` | **FIELD** | F20 0.2.4: `result=false`, `resultKind=BOOL` | Pfad **CACHED** am F20 erst nach erfolgreichem Upload |
| E5 | Etch-Boolean für `checkResource`-`result` | **FIELD** | 0.2.4 F20 | — |
| E6 | Beobachteter Pfad: MISS → `setResource` → `setResource failed.` → kein `initialize` | **FIELD** | 0.2.4; **0.2.6.4** `basic-vehicle`, `basic-minimal`, `basic-static`, `basic-focus-only` | CACHED-Pfad ohne `setResource` |
| E6a | Antwort auf `rhmi_setResource` nach 56 ms | **MEASURED** | 08:20:40.488 → 08:20:40.544 | Weitere Läufe mit `elapsedMs` |
| E6b | Kurze Latenz spricht für eine frühe Policy-Entscheidung | **INFERENCE** | E6a | Nicht als Beweis werten |
| E6c | Ob CMS/ASN.1/Digest vollständig geprüft wurden | **UNKNOWN** | HU-Implementierung unbekannt | W0 + autorisiertes Referenzpaket |
| E6d | Ursache der Ablehnung ist eine fehlende oder unpassende Autorisierung | **HYPOTHESIS** | E6, W0 noch unlesbar | Digest ist nur eine Unterhypothese |
| E7 | Eigene DESCRIPTION-SHA in `SAS.Digests.*` | **UNREADABLE** | W0 fand im Roh-`sas-app.p7b` keine auswertbare Digest-Liste; das alte `NO` war kein `NO_MATCH` | Repariertes Tool, lokales Session-P7B |
| E8 | `basic-minimal` → `rhmi/ready` auf iDriveSim Lab-Profil | **SIM** | [7T 22.12.](../lab-results/lab-results-20261222-basic-7t-idrivesim-rhmi-menu.md) | — |
| E9 | Handle 21 ist eine Sequenz, keine fachliche Calendar-ID | **DESK** | Review | — |
| E10 | Menütipp nach `ready` löst `rhmi_triggerEvent` aus | **SIM** | [Abnahme 0.2.5 7T](../lab-results/lab-results-20261222-basic-7t-idrivesim-accept-025.md) | — |
| E11 | `rhmi_setData` ändert das HU-Modell | **SIM** | Abnahme 0.2.5, ConnectionDiag `rhmi/open` | — |
| E12 | Eigenes Layout wird sichtbar dargestellt | **SIM** | Abnahme 0.2.5, Operator + `/api/rhmi/preview-model` | E13 optional |
| E13 | Aktion auf der HU wird empfangen und bestätigt | **OPEN** | `AmMenuClientTest`: Aktion 101 und Ack im Fake-Link | 7T: „Aktualisieren“, beide Richtungen im Sim-Wire |
| E14 | Live-CDS-Wert erscheint im RHMI-Layout | **OPEN** | `VehicleRhmiTest` und `AmMenuClientTest`: Mapping und Versand | [7T: Modell 41 gezielt ändern](DEVELOPER-MENU-RHMI.md#abnahme-026--zwei-getrennte-läufe) |
| E15 | Wiederanmeldung und Cache-Hit reproduzierbar | **OPEN** | Sim-Paritätstest prüft den zweiten `checkResource` nur im Stub | 0.2.8 |

`resultKind=MALFORMED` auf `_result_rhmi_setResource` heißt: das Feld `result` war kein BOOL/INT. Die HU hat die Anfrage beantwortet. Die Ablehnung steht in `exceptionText`.

**Produkt/UI:** „Fahrzeugfreigabe: **ungeklärt**“ — SHA-256 allein ist keine Freigabe.
