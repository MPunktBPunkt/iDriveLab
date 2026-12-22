# Basic RHMI — Umsetzungsplan 0.2.3–0.2.6

Stand: **2026-12-21** · Normative Architektur: [DEVELOPER-MENU-RHMI.md](DEVELOPER-MENU-RHMI.md) · Evidenz: [RHMI-EVIDENCE.md](RHMI-EVIDENCE.md)

## Leitentscheidungen (Review Mistral/GPT)

1. **`setResource failed.` ist kein Autorisierungsbeweis**, solange `rhmi_checkResource` nicht binär korrekt dekodiert ist und `rhmi_initialize` nicht als eigener Messpunkt geführt wurde.
2. **Force-Initialize** nur als explizites Diagnose-Experiment im Simulator — kein Standard-Fahrzeugpfad.
3. **W0 Digest-Matrix** parallel, lokal, ohne Zertifikats-Leaks ins Git.
4. **0.2.6 = Feldkalibrierung** mit Owner und Abnahmekriterium — kein stiller Blocker „BMW klären“.
5. **Ein Etch-Reader** (`EtchSession.incoming`) bleibt Pflicht.

## 0.2.3 — Protokollkorrektheit (aktuell)

| Arbeitspaket | Status |
|--------------|--------|
| Merge-/CI-Reparatur (keine doppelten `MenuRhmiSyncSection`, `withProfile`) | in Arbeit |
| Etch-`result`: BOOL + INT (`EtchResultField`) | in Arbeit |
| `RhmiResourceCacheFlag` inkl. `MALFORMED` | in Arbeit |
| `RhmiInstallation`: eine Message-ID pro Request | in Arbeit |
| RHMI-Schritt-Timeout (`AmMenuClient`) | in Arbeit |
| Version **0.2.3** / `versionCode` 45 | in Arbeit |
| CI: `:feature-rhmi:testDebugUnitTest` | in Arbeit |
| Menü-Tab: `resultKind` im Log-Export | in Arbeit |

### Feldabnahme 0.2.3

Nach AUTHENTICATED, Profil `basic-minimal`:

- Protokoll zeigt `resultKind=BOOL` oder `INT` bei `_result_rhmi_checkResource`.
- Klassifikation **CACHED** vs **MISS** vs **UNKNOWN** vs **MALFORMED** dokumentiert.
- Klar getrennt: Upload gesendet / übersprungen / abgelehnt / `initialize` versucht / `initialize` Ergebnis.
- Export unterscheidet **Upload abgelehnt** vs **Upload unnötig, Initialize erfolgreich**.

## 0.2.4 — Menüprofile & SFTP (umgesetzt)

- Profil-Dropdown (auch ohne Verbindung), Metadaten (Quelle/Version/SHA/Größe/`openBehavior`), Aktualisieren-Button.
- SFTP: `catalog.json` → Staging, SHA-256/`menu.json`-Validierung, geschützte Builtin-IDs, atomischer Austausch.
- RHMI-Schrittekarte + `menuHu`-Block im Diagnose-JSON-Upload.
- Beispiel: [`assets/basic-rhmi/`](assets/basic-rhmi/) mit `description.xml`.

## 0.2.5 — Eigenes Menü im Simulator

- [x] `scripts/sync-basic-rhmi-dist.sh` + `publishBasicDist` → `~/idrive-lab/dist/basic-rhmi/`
- [x] `scripts/lab-basic-idrivesim-rhmi-menu.sh` (UIAutomator + Scroll, Logcat `rhmi/ready` — [7T 22.12.](../lab-results/lab-results-20261222-basic-7t-idrivesim-rhmi-menu.md))
- [ ] DESCRIPTION-Layout mit CDS-Labels im Sim preview (ohne F20-Upload)
- [ ] Navigation / `rhmi_triggerEvent` nach `ready` am 7T dokumentieren

## 0.2.6 — Feldkalibrierung

| Lauf | Zweck |
|------|--------|
| A | Basic AM-only (Regression) |
| B | Basic Minimal (checkResource/initialize) |
| C | Simulator eigenes Layout |
| D | Referenz: autorisierte OEM-Session + OEM-Bytes (iDriveLab, eigener Kontext) |
| E | Basic + ausdrücklich freigegebenes Testpaket (wenn verfügbar) |

Keine fremden App-Identitäten in Basic-Produktcode.

## W0 — Digest-Matrix (parallel)

Tool: [`tools/rhmi-digest-matrix.py`](../../tools/rhmi-digest-matrix.py) — Ergebnis **MATCH / NO_MATCH / UNREADABLE / NOT_AVAILABLE**.