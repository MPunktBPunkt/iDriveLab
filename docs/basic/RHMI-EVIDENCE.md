# RHMI-Evidenztabelle (Basic)

Fortlaufende Aussagen — **nicht** normativ. Architektur: [DEVELOPER-MENU-RHMI.md](DEVELOPER-MENU-RHMI.md).

| ID | Aussage | Status | Quelle | Nächster Messpunkt |
|----|---------|--------|--------|---------------------|
| E1 | Basic erreicht AUTHENTICATED am F20 | **FIELD** | lab-results-20261217, 0.2.1 | Regression AM-only |
| E2 | AM-Eintrag `lab.idrive.basic` sichtbar, Tipp → `am_onAppEvent` | **FIELD** | lab-results-20261221 0.2.1 | Regression |
| E3 | `rhmi_create` liefert Handle (z. B. 21) | **FIELD** | lab-results-20261221 0.2.2 | 0.2.3 Log |
| E4 | `_result_rhmi_checkResource` war im Feldlog ohne dekodiertes `result` | **FIELD** | 0.2.2 Tab-Kopie | 0.2.3 mit `resultKind` |
| E5 | Etch-Boolean `0x83`/`0x82` als `result` wurde generisch nicht dekodiert | **DESK** | `EtchFieldReader` vor 0.2.3 | Unit + Feld |
| E6 | `setResource failed.` nach Cache-Miss-Hypothese | **FIELD** | 0.2.2 | Erst nach E4/E5 geschlossen |
| E7 | Eigene DESCRIPTION SHA ∈ SAS.Digests.* für Basic | **OPEN** | W0 | `rhmi-digest-matrix.py` |
| E8 | Handle 21 = zufällige Sequenz, nicht semantisch Calendar-B3 | **DESK** | Review | — |

**Formulierung für Produkt/UI:** „Fahrzeugfreigabe: **ungeklärt**“ — SHA-256 ≠ Freigabe.