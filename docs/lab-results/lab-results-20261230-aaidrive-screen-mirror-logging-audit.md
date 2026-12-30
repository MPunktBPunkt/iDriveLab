# AAIdrive labdbg — Logging Architecture Audit: Screen Mirroring

**Stand:** 30.12.2026  
**Codebasis:** AAIdrive `labdbg` (lokal `/home/martin/projects/AAIdrive`, Feldbezug git `01e11e7`)  
**Feld-Evidenz:** [Screen Mirror HU](lab-results-20261230-f20-aaidrive-screen-mirror-hu.md) · [Forensik R2](lab-results-20261230-f20-aaidrive-capture-forensic-round2.md) · [Cross-Capture](lab-results-20261230-f20-aaidrive-cross-capture-forensics.md)  
**Schema:** [`screen-mirror-capture-schema.json`](../examples/screen-mirror-capture-schema.json)  
**Implementierung (gleiche Session):** `ResearchCaptureBinaryClassifier`, `BINARY_PAYLOAD`, `MIRROR_CAPTURE`, `integrity.json`, `frame-stats.json`

---

## Executive Summary

**Ziel des Audits:** Wenn der F20 tatsächlich Mirror-Frames über AAIdrive/RHMI/Etch sendet, muss der Research Capture **transportzentriert** rekonstruieren können — **ohne** die Annahme Modell 531 / `resources/rhmi` allein.

**Klassifikation unverändert bis zum nächsten korrelierten Feldlauf:**

| Claim | Stufe |
|-------|--------|
| Mirror auf HU sichtbar | **HUMAN-OBSERVED** |
| Handle 26, CDS 50062, Modelle 512/513 | **F20-MEASURED** |
| Frame-Transport im Capture | **UNKNOWN** |
| Logging-Vollständigkeit | **UNKNOWN** (dieses Audit → konkrete Lücken + Fixes) |

**Kernbefund:** Es gibt **zwei verschiedene „Screen Mirror“-Pipelines** im Ökosystem:

1. **Karten-VirtualDisplay** (`FrameUpdater` → `RaImageModel` → `setModel` → Etch) — nur **gmap/mapbox**-Flavor; auf F20-Feld **nomapNonalyticsFull** typischerweise **inaktiv**.
2. **Connected Drive „Screen Mirroring“-Menü** (CDS 50062, RHMI Handle 26, Permission-UI 512/513) — im Capture **143542** sichtbar, **ohne** große Bildpayload in `capture.jsonl`.

Das erklärt, warum „531 nicht gesehen“ **kein** Gegenbeweis ist, und warum der Logger **nicht** nur nach Modell 531 suchen darf.

---

## 1. Ausgangslage (F20 CAP-20261230-143542)

Gemessen: RHMI Handle **26**, CDS **visibleContext=50062**, Property-Modelle **512/513**, kleine Assets unter `resources/rhmi`.  
Nicht gemessen: große `IMAGEDATA`-Serie, Modell **531**, wiederholte JPEG-Frames.

**Schlussfolgerung:** Offene Frage ist **Capture-Fenster vs. Logger-Lücke**, nicht „Mirror tot“.

---

## 2. Vorgabe: transportzentriert, nicht Modell-531-zentriert

Der Logger muss jeden relevanten Binary-/RHMI-Pfad erfassen — `setData` sync/async, `RHMIResourceData`, `byte[]`, `dataTable`-Zellen, VirtualDisplay-JPEG, Proxy sync, `_begin_rhmi_setData` auf `RemoteBMWRemotingServer`.

---

## 3–4. Rekonstruierter Frame-Lifecycle (Code, Stand Audit)

### Pfad A — Map / VirtualDisplay (nur gmap/mapbox)

| Station | Klasse / Methode | Thread | In → Out | Logging heute |
|---------|------------------|--------|----------|----------------|
| VirtualDisplay | `MapAppService` / `VirtualDisplayScreenCapture.createVirtualDisplay` | Main / Map thread | Display → `ImageReader` | `LabScreenMirrorLog.pipeline` → Legacy-Journal |
| Frame loop | `FrameUpdater.run` → `sendImage` | Car thread `Handler` | `Bitmap` → JPEG `ByteArray` | `LabScreenMirrorLog.frameSent` → `MIRROR_FRAME` + `BINARY_PAYLOAD` (neu) |
| RHMI Modell | `RHMIModelLive.RaImageModel.value =` | Car thread | `ByteArray` → `RHMIResourceData(IMAGEDATA)` | über `setModel` → siehe Pfad B |
| RHMI App | `RHMIApplicationEtch` oder `RHMIApplicationEtchBackground` | App | `setModel` | **sync:** `LabRemotingServerProxy` **PROXY_SYNC**; **async:** `ASYNC_BG` in Background-Klasse |

**nomap:** `MapAppService` (gmap/mapbox) fehlt → **Pfad A läuft auf F20-labdbg nicht.**

### Pfad B — Generisch RHMI Bildtransport (Musik-Cover, ggf. Mirror)

| Station | Klasse | Mechanismus | Logging bei `ResearchCapture` RUNNING |
|---------|--------|-------------|----------------------------------------|
| Modell-API | `RHMIModelLive.RaImageModel` (Kit) | `setModel(id, RHMIResourceData(IMAGEDATA, bytes))` | |
| Sync Etch | `RHMIApplicationEtch.setModel` | `remoteServer.rhmi_setData` (wrapped) | `RHMI_DATA` layer **PROXY_SYNC**, Wert in `detail.value` + Artefakt |
| Async Etch | `RHMIApplicationEtchBackground.setModel` | `_async._begin_rhmi_setData` auf **unwrapped** `RemoteBMWRemotingServer` | `RHMI_DATA` layer **ASYNC_BG** (+ **kein** zweiter Proxy-RPC) |
| Value encoding | `ResearchCaptureValueCodec` | SHA, MIME, Abmessungen, `resources/rhmi/*.bin` | Zusätzlich **`BINARY_PAYLOAD`** (neu, transportzentriert) |

**Musik Positivkontrolle:** Cover **Modell 456** (320×320) → `ASYNC_BG` / `PROXY_SYNC` mit `resourceData` + Artefakt — **F20-MEASURED** in Spotify-Captures.

### Pfad C — F20 „Screen Mirroring“-Menü (Handle 26)

| Beobachtung | Interpretation |
|-------------|----------------|
| Handle **26** auch in Captures **005** / **143741** mit `triggerEvent`, **ohne** Mirror-Payload | Handle 26 ≠ automatisch „Mirror-Frames“ |
| **143542:** `setProperty` / `setData` 512, 513, 521, 563 + CDS 50062 | Steuer-/Permission-Shell |
| Keine großen Binaries im Fenster | Frames **nach** CAPTURE_STOP, **oder** anderer Transport, **oder** Pfad außerhalb A+B |

**Addon-Hinweis:** `io.bimmergestalt.idriveconnectaddons.screenmirror` ist ein **separates APK** (VirtualDisplay); war auf 7T-Captures oft **nicht** installiert. F20-Mirror kann **HU-Menü über AAIdrive-RHMI** sein **ohne** dass `FrameUpdater` je läuft.

**Offen (Source außerhalb dieses Repos):** exakte Mirror-App-Klassen für CDS 50062 — Audit verlangt Clone/Decompile des Addons oder nächsten Feld-Capture mit **MIRROR_CAPTURE** + **sichtbar wechselndem** Phone-Inhalt.

---

## 5. Zentraler Capture-Punkt (Soll)

```
Music / Mirror / Notification / Map …
        → RHMIApplication* / FrameUpdater
        → BMWRemotingServer (Proxy sync + async remote)
        → ResearchCapture (capture.jsonl + artifacts)
```

**Ist:** `LabEtch.open` → `LabRemotingServerProxy.wrapServer`; RHMI-Apps über `LabRhmiEtch.createApplication` (unwrap für async).

---

## 6. Zwei Ebenen (implementiert / geplant)

| Ebene | Event-Typ | Inhalt |
|-------|-----------|--------|
| A — semantisch | `RHMI_DATA` | handle, modelId, valueKind, encoded value |
| B — transport | `BINARY_PAYLOAD` | payloadKind, byteLength, sha256, mime, dimensions, artifactPath, frameId |

Korrelation: `sequenceId`, `ts`, `correlationId`, `frameId` (Mirror).

---

## 7. Payload-Trennung

JSONL: Metadaten + `artifactPath`.  
Dateien: `resources/rhmi/*.bin`, `mirror/frames/*.jpg`.  
Hash/Länge/Dimensionen **immer** auch ohne Speicherung.

---

## 8. Binary-Klassifikation

Implementiert: `ResearchCaptureBinaryKind` / `ResearchCaptureBinaryClassifier` (JPEG/PNG Magic, TEXT-Heuristik, IMAGE_DATA über valueKind).

---

## 9–10. Async vs. Sync

| Pfad | Sichtbar im Capture? |
|------|----------------------|
| `rhmi_sync` / Proxy | `layer=PROXY_SYNC` |
| `rhmi_bg` / `_begin_rhmi_setData` | `layer=ASYNC_BG` (**nicht** nochmals als PROXY_SYNC) |

**LabRhmiEtch-Fix:** `unwrapServer` stellt async wieder auf `RemoteBMWRemotingServer` — sonst wäre async kaputt; Background-Klasse loggt **vor** async-Aufruf.

**Lücke (verbleibend):** Rohe Etch-Bytes auf dem Wire **nach** async begin ohne Modell-Kontext — nur indirekt über ASYNC_BG. Optional später: Async-Completion-Handler mit Ergebnis/Exception (Mailbox) → Journal.

---

## 11. Proxy-/Wrapper-Matrix (Kurz)

| Methode | Sync (Proxy) | Async (BG) | Payload in Capture | Exception in Capture |
|---------|--------------|------------|--------------------|--------------------|
| `rhmi_setData` | ✓ wenn `ResearchCapture` | ✓ ASYNC_BG | ✓ ValueCodec + BINARY_PAYLOAD | Proxy ✓; BG Completion **teilweise** (neu: `recordError` bei async setData-Fail) |
| `rhmi_setProperty` | ✓ | ✓ | ✓ | BG: println → **nachgerüstet Error** nur setData |
| `rhmi_triggerEvent` | ✓ | ✓ | Args | BG: println |
| `rhmi_ackActionEvent` | ✓ | — | Meta | ✓ |
| VirtualDisplay | — | — | `MIRROR_FRAME` (nur wenn Map aktiv) | — |

`LabRemotingLog` / `screen-mirror-journal.jsonl`: Legacy parallel, **nicht** der kanonische Research-Bundle-Pfad.

---

## 12–13. Exceptions & Correlation

- Async `setData`-Exception: jetzt zusätzlich `ResearchCapture.recordError` + `RHMI_DATA` mit `exception` (Background Mailbox).
- `ResearchCaptureCorrelation`: ThreadLocal für sync; Mirror `frameId` = `MIRROR-<n>`.

---

## 14–15. Mirror-Metadaten & Statistik

Bei Capture-STOP: `frame-stats.json` aus `MIRROR_FRAME` + `BINARY_PAYLOAD` (JPEG/PNG/IMAGE_DATA).  
Keine erfundenen FPS — nur aus gemessenen Events.

---

## 16–17. Capture-Modi & Grenzen

| Modus | ID | Verhalten |
|-------|-----|-----------|
| Standard | `RESEARCH_CAPTURE` | Voller Wire-Capture |
| Alias | `FULL_CAPTURE` | Gleiche Engine |
| Mirror-Fokus | `MIRROR_CAPTURE` | `mirrorPolicy=ALL`, Frame-Stats + Integrity |

ADB: `EXTRA_CAPTURE_MODE=MIRROR_CAPTURE` auf `CAPTURE_START`.

**Protokoll:** START **vor** Mirror, Permission, **sichtbares wechselndes** Bild, 20–30 s, STOP — siehe [Forensik R2](lab-results-20261230-f20-aaidrive-capture-forensic-round2.md).

---

## 18–20. Testplan (nach neuem labdbg-APK)

1. **Positivkontrolle Musik:** Spotify Cover **456** → `BINARY_PAYLOAD` + Dimensionen + Artefakt — **erfüllt** in [`CAP-20261230-161554`](lab-results-20261230-f20-spotify-capture-161554.md) (`16` unique hashes, 320×320 JPEG).  
2. **Negativkontrolle:** `setData` Text 445/447 → TEXT, kein JPEG.  
3. **Mirror:** HU sichtbar + Phone-Inhalt A/B → zwei unterscheidbare `sha256` in `BINARY_PAYLOAD` oder `MIRROR_FRAME`.  
4. Wenn HU wechselt, Capture nicht → **Logger-Lücke** (reproduzierbar), nicht „Mirror broken“.

---

## 21. Artifact Integrity

Bei STOP: `integrity.json` — `CAPTURE_COMPLETE` / `CAPTURE_ARTIFACT_REFERENCE_BUG` / Warnungen bei Duplikat-SHA.

---

## 22. Security

Keine PKCS#7-Private-Keys, Tokens, SAS-Secrets. Forschung: Metadaten bevorzugt; Artefakte optional.

---

## 23. Akzeptanzkriterien (Mapping)

| Kriterium | Status Audit |
|-----------|----------------|
| A Music 456 | Bereits F20-MEASURED; mit neuem Build zusätzlich `BINARY_PAYLOAD` |
| B Async sichtbar | **Ja** (ASYNC_BG) |
| C Sync sichtbar | **Ja** (PROXY_SYNC) |
| D–E Mirror Frame + Wechsel | **Offen** — Feldtest nötig |
| F Kein 531-Zwang | **Design umgesetzt** |
| G Exceptions | **Teilweise verbessert** (async setData) |
| H Correlation | `frameId` / `correlationId` für VD-Pfad |
| I Integrity | **integrity.json** |

**Keine Capability-Map-Hochstufung** für `mirror.frame.transport` bis Feldnachweis. Nach **A-2026-198** optional `aaidrive.research.logger.binary_payload.f20` → **MEASURED** (Musik **456** in **161554**); Mirror-Transport weiter **UNKNOWN**.

**Deep Audit:** [A-2026-198](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/f20-rhmi-deep-audit-2026-12) · [f20-rhmi-deep-audit-20261230.md](https://github.com/MPunktBPunkt/technology-audit/blob/main/docs/lab-results/f20-rhmi-deep-audit-20261230.md) · Developer-Zusammenfassung [RHMI-SCREEN-MIRROR-F20.md](../basic/RHMI-SCREEN-MIRROR-F20.md).

---

## 24. Deliverables

| Artefakt | Ort |
|----------|-----|
| Dieser Audit | `docs/lab-results/lab-results-20261230-aaidrive-screen-mirror-logging-audit.md` |
| JSON-Schema | `docs/examples/screen-mirror-capture-schema.json` |
| Code + Tests | AAIdrive `lab/` (Classifier-Tests JVM; Integrity auf Gerät bei STOP) |

---

## 25–26. Abschlussfragen

1. **Wo entsteht der Mirror-Frame?** Auf nomap-F20: **nicht** über Map-`FrameUpdater`. Kandidaten: addon VirtualDisplay **oder** RHMI `RaImageModel`/dataTable auf Handle 26 — **offen bis Source/Field**.
2. **Kompression?** Map-Pfad: `VirtualDisplayScreenCapture.compressBitmap` (JPEG). Mirror-Menü: **unbekannt**.
3. **RHMI-Umwandlung?** Kit: `RHMIResourceData(IMAGEDATA, bytes)` via `RaImageModel`.
4. **AAIdrive-Transport?** `RHMIApplicationEtch(Background).setModel` → Etch `rhmi_setData` / `_begin_rhmi_setData`.
5. **Welche Logging-Schicht sieht ihn?** Semantisch: `ResearchCapture` ASYNC_BG/SYNC; VirtualDisplay: `MIRROR_FRAME`; Legacy: `screen-mirror-journal.jsonl`.
6. **Wo geht er vorbei?** Wenn Mirror **weder** `setModel` **noch** Proxy-RPC während Capture aufruft (anderer Prozess/APK, oder Frames außerhalb Zeitfenster). Wenn nur `IMAGEID` ohne Bytes → kleine Payload, trotzdem erfasst.
7. **Minimale Änderung?** Dieses Paket: `BINARY_PAYLOAD`, `MIRROR_CAPTURE`, Integrity, Frame-Stats; nächster Schritt: **Addon-/Handle-26-Source** instrumentieren gleiche API `recordBinaryPayload`.
8. **Speichern vs. Metadaten?** Frames > Schwellwert: `mirror/frames/`; immer sha256/length/dimensions in JSONL.
9. **F20-Beweis?** Ein **MIRROR_CAPTURE** mit dokumentiertem A→B Phone-Wechsel + `HUMAN_OBSERVATION`.

### Antwort auf die Leitfrage

> **Wenn der F20 einen Mirror-Frame über den AAIdrive-RHMI/Etch-Pfad sendet, an welcher Stelle erfassen wir ihn mit reproduzierbarer Evidence?**

**100 % reproduzierbar (nach neuem labdbg-Build):** sobald der Frame als `setModel` mit `ByteArray` oder `RHMIResourceData` durch **irgendein** `RHMIApplication` auf dem instrumentierten Etch-Stack läuft — Ereignisse **`RHMI_DATA` (ASYNC_BG oder PROXY_SYNC)** und **`BINARY_PAYLOAD`** in `capture.jsonl`, Payload unter `resources/rhmi/` oder referenziert.

**Zusätzlich für Map-VirtualDisplay:** `MIRROR_FRAME` + `mirror/frames/`.

**Nicht abgedeckt:** Frames die **diesen Stack nie durchlaufen** (separates Addon-Binary ohne Hooks, oder reines `IMAGEID` ohne Begleit-IMAGEDATA — dann nur ID-Evidenz bis zum nächsten Hook).

**Nächster Schritt:** labdbg bauen/installieren → Positivkontrolle 456 → **ein** F20 `MIRROR_CAPTURE` mit Inhaltswechsel → Auswertung `frame-stats.json` + Mirror-Binary-Forensik (R2-Skript).

---

## Arbeitsprinzip (bestätigt)

> Den tatsächlichen Datenfluss instrumentieren und Model-Annahmen aus dem Logger entfernen.

Der Logger „errät“ den Mirror nicht — er protokolliert jeden gemessenen Binary-Transport.