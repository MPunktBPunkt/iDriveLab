# F20 · Basic Laufnummer 39 — Klärung (kein E22-ACK)

**Datum:** 25.12.2026 (Exports 17:30 und 21:09 Serverzeit)  
**Profil:** `id5-spotify-basic-rhmi` · **0.2.15** · `launch=NORMAL`

## Kernaussage

Die App-Laufnummer **39** ist **nicht** der normative **E22-#39-ACK**-Versuch aus [E22-ACTION-RESEARCH.md](../basic/E22-ACTION-RESEARCH.md). Es handelt sich um **einen weiteren Einzeldruck** auf Toolbar-Taste 1 (**`actionId=238`**) ohne **`rhmi_ackActionEvent`**.

## Artefakte

| Datei | `endReason` | Timeline-Länge |
|-------|-------------|----------------|
| `~/idrive-lab/inbox/basic-menu/run-1798216219086-39-45b3c4dd-cb86-4b40-af34-c06754560dc6.json` | `EXPORT_SNAPSHOT` | 52 |
| `~/idrive-lab/inbox/basic-menu/run-1798229376309-39-79e2a68d-9c13-4235-aa6d-3e6a4827a10f.json` | `EOF` | 1144 |

Gemeinsam: `startedAtMs=1798216199950`, `presses=1`, `comment=""`, `analysis.interaction.ackSent=false`.

## Abgrenzung

| | Dieser Lauf | E22 #39 (offen) |
|---|-------------|-----------------|
| ACK | nein | **ein** `rhmi_ack_action` mit **`confirmId=1`** |
| Provenance | nur `NORMAL` / Assistent | `DEBUG_RPC` / `DEBUG_HOST` |
| Zweck | versehentlich / Verifikation Taste 1 | Wire-Kette ACK schließen |

Desk-Korrelation: [lab-results-20261225-f20-e22-toolbar-aaidrive-basic-desk-correlation.md](lab-results-20261225-f20-e22-toolbar-aaidrive-basic-desk-correlation.md).