# F20 field inbox export (22.–23.12.2026)

Kopie der Research-Host-Inbox-Artefakte für Offline-Auswertung ohne SFTP.

| Pfad | Inhalt |
|------|--------|
| `basic-menu/` | Alle **14** `idrive.basic.field-runs.v1` Senden-Exporte (Läufe #1–#14) |
| `basic-status-redacted/` | Diagnose-Snapshots Dez 22–23 (`server` redigiert) |
| `basic-runs-index.json` | Kompaktindex inkl. RHMI-Kette und `analysis` |
| `basic-compare-f20-only.json` | `compare-basic-field-runs.py` (nur `launch=F20`/`SIMULATOR`) |
| `basic-compare-all.json` | Vergleich inkl. `launch=NORMAL` |
| `aaidrive/summaries.json` | RPC-/Musik-Zähler je Bundle und Tag |
| `aaidrive/*-timeline-*.json` | Ausgewählte TX/RX-Kernereignisse (kein Volljournal) |
| `aaidrive-analyze-host.txt` | Ausgabe `analyze-lab-music-journal.py` |

**Quelle:** `/home/martin/idrive-lab/inbox` — erzeugt mit `python3 scripts/export-f20-field-inbox-to-repo.py`.

**Hinweis:** Vollständige `remoting-journal.jsonl` (kumulativ, teils >1 MB) bleiben nur auf dem Host unter `aaidrive-lab-*`.
