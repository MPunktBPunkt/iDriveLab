# Capability Discovery

Langfristiges Ziel: eine **belastbare Capability Map** der realen F20-ID5-HU als Grundlage für **eigenständige Apps** (nicht in iDrive Basic eingebaut).

## Datenfluss

```text
F20 Beobachtung + Wire-Evidenz
        ↓
Classification (WIRE_OK + HU_JA → MEASURED; WIRE_OK + HU_NEIN → REJECTED)
        ↓
capability-update-proposed.json
        ↓
Review → --apply-capability-map (optional)
        ↓
capability-map.yaml
        ↓
Planner → nächste Mission
```

## Granularität

Nicht „images work“, sondern z. B.:

- `rendering.model_616.imageid_154.runtime_visible`
- `states.rhmi.state_23.reachable`

Scope (F20, ID5, Profil, State, Lauf) bleibt am Eintrag erhalten.

## Klassifikation

`tools/rhmi_lab/classification.py` — Outcomes: `BOTH_CONFIRMED`, `HU_REJECTED`, `WIRE_FAILED`, `INCONCLUSIVE`, `ABORTED`.

**Keine Überdehnung:** ein REJECTED für `imageid_154` rechtfertigt kein globales „Bilder gehen nicht“.

## Audio / A2DP

`av_requestConnection` belegen **nicht** End-to-End-A2DP ohne separate Audio-Mission. Bestehende Evidenz (z. B. A-2026-192) bleibt UNKNOWN bis korrelierte Wire+Android+HU-Ausgabe.

## Session Engine Anbindung

`SessionEngine._finalize_mission` erzeugt `propose_capability_updates()`; die Map wird **nur** mit `--apply-capability-map` geschrieben.

Siehe auch [RESEARCH-SESSION-ENGINE.md](RESEARCH-SESSION-ENGINE.md) und [capability-map.yaml](capability-map.yaml).

**Review-Paket F20 (30.12.2026):** [A-2026-198](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/f20-rhmi-deep-audit-2026-12) — `capability-update-proposed.json` **nicht** blind übernehmen; `mirror.frame.transport` bleibt **UNKNOWN** trotz Logger-MEASURED für Musik-Binaries.