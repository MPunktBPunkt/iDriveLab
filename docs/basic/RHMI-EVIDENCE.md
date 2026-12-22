# RHMI-Evidenztabelle (Basic)

Fortlaufende Aussagen — **nicht** normativ. Architektur: [DEVELOPER-MENU-RHMI.md](DEVELOPER-MENU-RHMI.md).

| ID | Aussage | Status | Quelle | Nächster Messpunkt |
|----|---------|--------|--------|---------------------|
| E1 | Basic erreicht AUTHENTICATED am F20 | **FIELD** | lab-results-20261217, 0.2.1 | — |
| E2 | AM-Eintrag `lab.idrive.basic` sichtbar, Tipp → `am_onAppEvent` | **FIELD** | 0.2.1, **Regression 0.2.3** `am-only` | [lab-results-20261221-f20-basic-0.2.3-am-only.md](../lab-results/lab-results-20261221-f20-basic-0.2.3-am-only.md) |
| E2a | Tab-Kopieren: `_result_am_create` mit `resultKind=INT` | **FIELD** | 0.2.3/0.2.4 `am-only` | — |
| E2b | Basic-Diagnose-JSON deckt AM (`create`/`handle`/`registered`/`app_event`), kein Wire-Journal | **FIELD** | status-20261221-202155Z, 202446Z | Tagesauswertung 21.12. |
| E3 | `rhmi_create` liefert Handle (z. B. 21) | **FIELD** | lab-results-20261221 0.2.2 | 0.2.3 Log |
| E4 | `_result_rhmi_checkResource` mit dekodiertem `result` + `resultKind` im Tab-Kopieren | **FIELD** | F20 **0.2.4** `basic-minimal` — [lab-results-20261222-f20-basic-0.2.4-checkresource.md](../lab-results/lab-results-20261222-f20-basic-0.2.4-checkresource.md) | Pfad **CACHED** am F20 (nach Whitelist) |
| E5 | Etch-Boolean/INT für `checkResource`-`result` dekodierbar | **FIELD** | 0.2.4 F20 `resultKind=BOOL` + Unit-Tests | — |
| E6 | `setResource failed.` nur bei Cache-**MISS** + fehlendem Digest (nicht wegen blindem `checkResource`) | **FIELD** (MISS-Pfad) | 0.2.4: MISS → `setResource` failed; kein `initialize` | CACHED-Pfad ohne `setResource` nach erfolgreichem Upload |
| E7 | Eigene DESCRIPTION SHA ∈ SAS.Digests.* für Basic | **DESK NO** | W0: Minimal-SHA **7a68e6b…** ∉ Roh-`sas-app.p7b` | Freigegebenes P7B + `rhmi-authorized/` |
| E8 | Basic `basic-minimal` → `rhmi/ready` auf iDriveSim (lab), nicht F20 | **FIELD (7T)** | [lab-results-20261222-basic-7t-idrivesim-rhmi-menu.md](../lab-results/lab-results-20261222-basic-7t-idrivesim-rhmi-menu.md) | Menütipp → `rhmi_triggerEvent` am Sim |
| E9 | Handle 21 = zufällige Sequenz, nicht semantisch Calendar-B3 | **DESK** | Review | — |

**Formulierung für Produkt/UI:** „Fahrzeugfreigabe: **ungeklärt**“ — SHA-256 ≠ Freigabe.