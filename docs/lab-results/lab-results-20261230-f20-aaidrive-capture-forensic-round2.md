# F20 AAIdrive — Forensik Runde 2 (Desk, vor neuem Feldlauf)

**Stand:** 30.12.2026 · **Basis:** [`forensic-round2-deep.json`](../examples/f20-field-20261230-aaidrive-hu-captures/forensic-round2-deep.json) · **Skript:** [`scripts/forensic-aaidrive-capture-deep.py`](../../scripts/forensic-aaidrive-capture-deep.py)  
**Vorgänger:** [HU-Captures 30.12.](lab-results-20261230-f20-aaidrive-hu-captures.md) · [Screen Mirror HU](lab-results-20261230-f20-aaidrive-screen-mirror-hu.md) · [Cross-Capture-Forensik](lab-results-20261230-f20-aaidrive-cross-capture-forensics.md) · [Screen-Mirror Logging-Audit](lab-results-20261230-aaidrive-screen-mirror-logging-audit.md)

---

## 1. Leitfrage nach Runde 1

Die Musikpfade (Spotify / YouTube / Audible → gemeinsame **RHMI-Handle-24-Shell**) sind **F20-MEASURED** genug für Architekturarbeit.

**Screen Mirroring** ist **nicht** mehr die Frage „funktioniert der Mirror?“ (Operator: **HUMAN-OBSERVED** — Bild auf HU sichtbar). Offen ist:

> Wo verschwindet die **tatsächlich transportierte Frame-Payload** aus unserer Capture-Kette?

Zwei Hypothesen (nicht exklusiv):

| ID | Hypothese | Evidenz heute |
|----|-----------|---------------|
| **M-A** | **Capture-Fenster** — `CAP-20261230-143542` endete nach Permission/Ready, Frames kamen danach | 36 s, nur 512/513 auf Handle 26, kein großer IMAGEDATA-Burst |
| **M-B** | **Logger-Lücke** — Frames liefen auf HU, Research Capture erfasst den Remoting-Payload-Pfad nicht | HUMAN-OBSERVED + 0× Payload ≥8 KiB in Mirror-Capture |

**Methodik:** „Modell **531** nicht gesehen“ ist **kein** Gegenargument gegen funktionierenden Mirror (SOURCE-DOCUMENTATION ≠ F20-MEASURED). Nächste Suche: **jede große Binär-/IMAGEDATA-Payload** zeitlich zum sichtbaren, **sich ändernden** Mirror-Inhalt — erst danach Model-Zuordnung.

---

## 2. Evidenz-Matrix (Capability-relevant)

| Capability (Kurz) | Status | Beleg |
|-------------------|--------|--------|
| `music.shell.handle24` | **MEASURED** | 005 / 143741 / 143542 (Hintergrund) |
| `music.shell.models.445_446_447` | **MEASURED** | Lifecycle in allen Referenz-Captures |
| `music.shell.cover.model456` | **MEASURED** | large IMAGEDATA ≥5 KiB in 005/143741 |
| `music.shell.toolbar.model458` | **MEASURED** | 3×10 Toolbar-Tabellen |
| `music.app_list.model515` | **MEASURED** | Spotify/Audible/YouTube Zeilen |
| `music.source.spotify.mediasession` | **MEASURED** | `media_sessions` ohne AM in 005 |
| `music.spotify.av.entertainment` | **MEASURED** | `av_requestConnection` + PLAY in 005 |
| `music.source.youtube.am_register` | **MEASURED** | AM Handle 1 in 005 |
| `music.source.audible.am_register` | **MEASURED** | AM Handle 1 in 143741 |
| `mirror.handle26` | **MEASURED** | 512/513 + CDS 50062 in 143542; **auch** `triggerEvent` auf 26 in 005/143741 **ohne** Mirror-UI |
| `mirror.permission.models512_513` | **MEASURED** | Strings Grant / not ready |
| `mirror.cds.context50062` | **MEASURED** | graphicalContext |
| `mirror.hu.visible` | **HUMAN-OBSERVED** | Operator — nicht in JSONL |
| `mirror.frame.transport` | **UNKNOWN** | Kein korrelierter Frame-Payload |
| `mirror.model531` | **UNKNOWN** | Nicht bewiesen / nicht widerlegt |
| `mirror.imagedata.fullscreen` | **UNKNOWN** | — |

Einträge in [`capability-map.yaml`](../basic/capability-map.yaml) (`aaidrive.music.*`, `aaidrive.mirror.*`).

---

## 3. Quellenkonvergenz (Evidence Graph, Desk)

```text
                    MediaSession
                          │
           ┌──────────────┼──────────────┐
           │              │              │
      (optional)     CDS multimedia   (optional)
      AM register          │           AV ENTERTAINMENT
           │              │              │
           └──────┬───────┴──────┬───────┘
                  ▼              ▼
            RHMI Handle 24  (Music App)
                  │
     ┌────────────┼────────────┬─────────┐
     ▼            ▼            ▼         ▼
   445/446/447   456 Cover    458 Toolbar  515 App-Liste
   Artist/Album/Title

Mirror (separater Pfad):
  CDS 50062 ──► RHMI Handle 26 ──► 512/513 (+ Properties 521/563)
  HUMAN-OBSERVED: Bild sichtbar
  UNKNOWN: Frame bytes auf Wire
```

**Handle 26 — Differenzierung (MEASURED):**

| Capture | Handle 26 Aktivität | Mirror-Daten |
|---------|---------------------|--------------|
| **005** | viele `rhmi_triggerEvent` eventId 1 | **nein** |
| **143741** | `triggerEvent` analog | **nein** |
| **143542** | `rhmi_setData` 512/513, CDS **Screen Mirroring** | **kein** großer IMAGEDATA |

→ **RHMI Handle 26 ≠ automatisch „Screen Mirror“** — Kontext (setData-Strings + CDS 50062) trennt Mirror-UI von generischen Events.

---

## 4. Cross-Layer-Matrix (Forensik-JSON)

Auszug `cross_bundle.source_path_matrix` in [`forensic-round2-deep.json`](../examples/f20-field-20261230-aaidrive-hu-captures/forensic-round2-deep.json):

| Bundle | AM | MediaSession | AV | 445–447 | 456 | 458 | 515 | 512/513 | H26 setData | ≥5 KiB IMAGEDATA |
|--------|----|--------------|----|---------|-----|-----|-----|---------|-------------|------------------|
| **005** | YouTube | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | — | — | 7 |
| **143411** | — | — | — | — | — | — | — | — | — | 0 |
| **143542** | — | — | — | ✓* | — | ✓* | — | ✓ | ✓ | 0 |
| **143741** | Audible | ✓ | — | ✓ | ✓ | ✓ | ✓ | — | — | 6 |

\*Hintergrund-Spotify-Now-Playing während Mirror-Navigation.

**Kausalitäts-Hypothese (INFERENCE, zu verfeinern mit ±10 s Fenstern):**

1. **MediaSession**-Wechsel oft **vor** RHMI-445/447-Updates.  
2. **AM register** projiziert in **515** (YouTube/Audible), Spotify oft **ohne** AM.  
3. **AV** parallel für Spotify-Audio, nicht zwingend für RHMI-Text.

---

## 5. RHMI-Modell-Lebenszyklen (P0, erste Desk-Auswertung)

Aggregiert über Referenz-Captures — Details pro Bundle in JSON `model_lifecycle`.

| modelId | Rolle | Persistenz-Beobachtung |
|---------|--------|-------------------------|
| **458** | Toolbar 3×10 | Hochfrequente Updates (Fortschritt), gleiche Struktur |
| **445–447** | Metadaten | Überschreiben bei Titelwechsel ohne erkennbares Re-Init |
| **456** | Cover | Neue IMAGEDATA-Payloads bei Wechsel (SHA/size in JSON) |
| **454/455** | Kleine Covers 65×51 | Eigener Kanal vs. 456 |
| **515** | Quellenliste | 1–2 Zeilen Spotify+YouTube/Audible |
| **512/513** | Mirror Permission | Nur 143542 + Handle 26 |

**PiDrive-Relevanz:** Nicht drei separate UIs nachbauen — **eine Shell**, variable Quellenpfade (AM / MediaSession / AV).

---

## 6. Bildtransport-Matrix (P0)

| Kanal | Beispiel | 005 | 143542 Mirror |
|-------|----------|-----|----------------|
| **IMAGEID** in Tabellen | Toolbar 458 | ✓ | ✓ (Hintergrund) |
| **IMAGEDATA** klein | 48×48 Icons 515 | ✓ | — |
| **IMAGEDATA** groß | Cover **456** (~320×320) | 7 Events ≥5 KiB | **0** |
| **IMAGEDATA** ≥8 KiB (beliebiges Modell) | — | 7 | **0** |

Mirror-Capture: **kein** versteckter 100–300 KiB-Block in `RHMI_DATA`, `rpc_*`, oder referenzierten Artefakten — verstärkt **M-A** oder **M-B**, widerlegt „Frames nur auf 531“ allein nicht.

---

## 7. Capture-Integritätsaudit (P2, automatisch)

| Bundle | Tier | Artifact-Refs fehlend |
|--------|------|------------------------|
| 005 | referenz | 0 |
| 143411 | dünn | — |
| 143542 | referenz | 0 |
| 143741 | referenz | **3** (`97`–`99-bg-m458-r1-c1.bin`) → `CAPTURE_ARTIFACT_REFERENCE_BUG` Kandidat |

Qualitätsklassen (Ziel für CI): `CAPTURE_COMPLETE` · `CAPTURE_PARTIAL` · `CAPTURE_ARTIFACT_REFERENCE_BUG` · `CAPTURE_LOGGER_GAP`.

---

## 8. Nächster Feldlauf — nur wenn Desk P0 erschöpft

**Ein** Mirror-Capture, Protocol:

```text
CAPTURE_START
  → ConnectedDrive → Screen Mirroring
  → Permission erteilen
  → Warten bis Smartphonebild stabil sichtbar (HUMAN)
  → 10–20 s halten
  → Phone-Inhalt sichtbar ändern (App/Scroll)
  → 10 s
CAPTURE_STOP_SEND
```

Erfolgskriterium für **Logger-Lücke:**

`HU zeigt A→B→C` **und** `Phone zeigt A→B→C` **und** Capture: **keine** korrelierenden großen Binärpayloads.

---

## 9. AAIdrive Full Capture — Anforderung Mirror-Payload

Mindestens pro Binär-/Bild-`setData`:

`timestamp`, `sequence`, `direction`, `layer`, `method`, `handle`, `modelId`, `valueKind`, `byteLength`, `mime`, `sha256`, `width`, `height`, **`payloadRef`** → `resources/rhmi/<file>` wenn JSON zu groß.

---

## 10. Forensik-Backlog (priorisiert)

### P0 (aus vorhandenen Daten — teils erledigt in diesem Lauf)

1. ~~RHMI-Modell-Lifecycle~~ → `forensic-round2-deep.json`
2. ~~MediaSession ↔ AM ↔ CDS ↔ RHMI ↔ AV Matrix~~ → §4 + JSON
3. ~~Mirror-Binary-Forensik (≥5/8 KiB)~~ → §6
4. Resource-Plane / Artifact-Audit → JSON `artifact_files` + Integrität §7

### P1

5. AM ↔ 515 Korrelation (Zeitfenster)  
6. Cover 456 vs 454/455 Kanaltrennung  
7. Handle-Lifecycle (AM 1 / AV 1 / RHMI 24/26) inkl. **RHMI_CALL**  
8. Fehler-/Recovery (`result`, `spotify_connect_failed`, …)

### P2

9. CDS-Kontextmodell (50030 Media vs 50062 Mirror)  
10. Evidence-Graph-Export aus JSON  
11. Negativ-Korrelation („Event ohne Folge“)

### P3 Feldlauf

12. „Mirror visible + changing content“ Capture (§8)

---

## 11. Reproduktion

```bash
python3 scripts/forensic-aaidrive-capture-deep.py \
  docs/examples/f20-field-20261230-aaidrive-hu-captures/captures/005 \
  docs/examples/f20-field-20261230-aaidrive-hu-captures/captures/CAP-20261230-143542 \
  docs/examples/f20-field-20261230-aaidrive-hu-captures/captures/CAP-20261230-143741 \
  > docs/examples/f20-field-20261230-aaidrive-hu-captures/forensic-round2-deep.json
```