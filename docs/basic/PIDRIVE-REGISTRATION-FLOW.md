# PiDrive (`id5-pidrive-basic-rhmi`) — Registrierung vs. AAIdrive

**Stand:** 30.12.2026 · Evidenz: [A-2026-198](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/f20-rhmi-deep-audit-2026-12) (labdbg) vs. [PIDRIVE-CAPABILITY-LAB.md](PIDRIVE-CAPABILITY-LAB.md) (Basic). Beobachteter labdbg-End-to-End-Ablauf (kein Basic-Wire): [`f20-end-to-end-protocol-flow-20261230.md`](../lab-results/f20-end-to-end-protocol-flow-20261230.md).

## Ablauf Basic (0.4.4+)

1. **AM + RHMI** — gleiche ID5-Ressourcen wie E22 (`focus.json` → State **24**).
2. **READY** → `openRhmiOnPress`: `rhmi_triggerEvent(6 → 24)` ([Id5MenuBundle](../app-basic/src/main/kotlin/lab/idrive/basic/Id5MenuBundle.kt)).
3. **`startMultimediaShell`** — vollständiger Snapshot: **447/445/446**, Cover **456**, Playlist **458**, Toolbar-**IMAGEID**, alle PiDrive-**dataTables** (515/554/570/…).
4. **`rhmi_onActionEvent`** — Toolbar: `navigationTarget` → `setData(targetModel, stateId)` **vor** `rhmi_ackActionEvent` (AAIdrive-Parität).
5. **PiDrive** — `confirmId=1` auf **allen** tracked Actions (inkl. Entry **100**) zum Wegnehmen des HU-Ladekreises.
6. **Listen** — Wire über `PidriveListEncoder` (App-Switcher / CustomActions-Layouts); gültige JPEG-Placeholder statt 3-Byte-Fakes.

## AAIdrive labdbg (Referenz, kein Basic-Beweis)

| Thema | labdbg F20 | Basic PiDrive |
|--------|------------|----------------|
| Musik-Shell | Handle **24**, Spotify MediaSession | Eigener Publisher, gleiche Modell-IDs |
| Quellenliste **515** | Dynamisch aus AM/MediaSession | Demo-Zeilen (FM/DAB/…) |
| ACK | `confirmId=1` typisch | Ab 0.4.4 ebenfalls PiDrive-weit |
| Cover **456** | Große JPEG aus Session | `RhmiJpegPlaceholders` + Demo-Katalog |

## Bekannte HU-Symptome (vor 0.4.4)

| Symptom | Ursache (Code-Review) | Fix |
|---------|------------------------|-----|
| Ladekreis bleibt | Entry/toolbar ACK ohne `confirmId=1` | PiDrive `confirmId=1` |
| Leere „Seiten“ | Ungültige IMAGEDATA-Bytes; Listen nur für `activeScreen` im falschen Pfad | Valide JPEG; voller `allListCatalog` im Snapshot |
| Suche tot | `searchEventIds`=[298] (Action-ID) | HMI-Event-Pfad + Action **298** |

## Demo-Inhalte (grafisch)

| Quelle | Medien-Tab | Wire |
|--------|------------|------|
| **MP3** | Cover-JPEG Zeilen | CustomActions-Encoder |
| **Webradio** | Cover-JPEG + Genre | IMAGEDATA-Spalte 0 |
| **FM/DAB** | IMAGEID-Icons | App-Switcher-Encoder |

Feldbeweis „sichtbare PiDrive-UI“ bleibt **UNKNOWN** — siehe Capability Map `pidrive.state24.ui`.