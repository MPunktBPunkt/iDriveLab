# Audio — Connected-Steuerung vs. Bluetooth A2DP (Dual Plane)

Stand: **27. Dezember 2026**.

**Normative Audits (technology-audit, Git `47f1956` + Nachzug A-2026-193):**

| Audit | Frage | Ergebnis |
|-------|--------|----------|
| [**A-2026-192**](https://github.com/MPunktBPunkt/technology-audit/blob/47f1956/audits/aaidrive-audio-transport-forensics-2026-12/README.md) | Transportiert AAIdrive Audio-Bytes über Etch/BCL? | **Nein** (REJECTED) — Control + RHMI-Metadaten only |
| [**A-2026-193**](https://github.com/MPunktBPunkt/technology-audit/blob/main/audits/aaidrive-audio-source-av-context-2026-12/README.md) | Wie wählt AAIdrive Quelle + BMW-AV-Kontext? | Caller-Graph **FACT** (Desk) |
| [**bmw-av-session-control** (Nov 2025)](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/bmw-av-session-control-vs-audio-2026-11-21) | Ist `av_*` = Audiostream am F20? | Control **FACT**, Audio auf Etch **nicht bewiesen** |

Operator-Gesamtbericht: [lab-results-20261227-aaidrive-audio-audit-gesamtbericht.md](lab-results/lab-results-20261227-aaidrive-audio-audit-gesamtbericht.md).

Siehe auch: [DEVELOPER-BLUETOOTH-MYBMW-AAIDRIVE.md](DEVELOPER-BLUETOOTH-MYBMW-AAIDRIVE.md), [lab-results-20261223-f20-aaidrive-music-deep-analysis.md](lab-results/lab-results-20261223-f20-aaidrive-music-deep-analysis.md).

---

## Kurzantwort für iDriveLab

| Ziel | Realistischer Weg | Stand |
|------|-------------------|--------|
| Ton vom Telefon auf F20-Lautsprecher | **Android Audio → A2DP** (System-Stack), Connected für UI/Steuerung | F20 A2DP-Sink **gemessen** (Prior-Audits); Kausalität zu `av_*` **OPEN** |
| PCM/Codec über eigene Etch-Payload | Eigener experimenteller Kanal | **UNKNOWN** — AAIdrive implementiert das **nicht** |
| HU behandelt unsere App als „aktive“ Musikquelle | **`av_requestConnection(ENTERTAINMENT)`** + MediaSession | AAIdrive-Vorbild **FACT** ([A-2026-193](https://github.com/MPunktBPunkt/technology-audit/blob/main/audits/aaidrive-audio-source-av-context-2026-12/claims.yaml)) |

Audio-fähig heißt **nicht**, dass Audio über Etch laufen muss. AAIdrive ist das Gegenbeispiel: **Connected steuert den Player; der Stream bleibt auf A2DP.**

---

## Zwei Ebenen (Dual Plane)

```text
CONTROL PLANE                          AUDIO PLANE
┌─────────────────────────┐            ┌─────────────────────────┐
│ MediaSession / Browser   │            │ Media-App Decoder        │
│ MusicController (AAI/Lab)│            │ Android AudioFlinger     │
│ RHMI / AM / CDS          │            │ Bluetooth A2DP Encoder   │
│ av_* ENTERTAINMENT       │            │ F20 A2DP Sink (SBC/…)    │
│ Etch ← myBMW :4007 BT    │            │ (nicht in Car-App-APK)   │
└─────────────────────────┘            └─────────────────────────┘
```

**Wichtig:** `av_create` → `av_requestConnection` → `av_connectionGranted` → `av_playerStateChanged(PLAY)` ist **Control Plane** ([C-AUDIO-003](https://github.com/MPunktBPunkt/technology-audit/blob/47f1956/audits/aaidrive-audio-transport-forensics-2026-12/claims.yaml)). Kein `av_write` / `av_read` in AAIdrive-Quellen.

---

## AAIdrive-Referenzkette (nach A-2026-193)

| Schritt | Code / RPC | Rolle |
|---------|------------|--------|
| Quelle wählen | `AppSwitcherView`, `am_onAppEvent`, Media-Entry | `av_requestContext(app)` |
| MediaSession | `MusicController.connectAppManually` | `MediaControllerCompat` / Spotify Remote |
| BMW-Kontext | `av_requestConnection(ENTERTAINMENT)` | Nur wenn `MusicAppMode.shouldRequestAudioContext()` (BT-Tunnel **:4007** oder USB-Audio-Heuristik) |
| HU gewährt | `av_connectionGranted` | `currentContext=true`; ggf. `connectAppAutomatically` |
| PLAY | `av_requestPlayerState` oder lokal | `controller.play()` → `transportControls.play()` |
| Auto-Follow | `MusicSessions.getPlayingApp()` | `STATE_PLAYING` → `connectAppAutomatically` |
| A2DP | `MusicAppService` + `BtStatus` | **Nur** `STREAM_MUSIC`-Lautstärke — **kein** `av_*` aus BT-Callback |

**Android AudioFocus** koppelt AAIdrive **nicht** an den Musik-Etch-Pfad (nur Notification-TTS-Ducking).

**ID5-Global-Metadata** (`globalMetadata.redraw`): auf BT erst nach `av_connectionGranted`, sonst keine HU-Chrome-Aktualisierung trotz Metadaten im Controller.

---

## Was widerlegt ist (A-2026-192)

1. **`av_*` = Audiostream** — REJECTED.  
2. **Etch in AAIdrive = Audio-Frames** — REJECTED.  
3. **Großer BCL-Traffic nach PLAY = automatisch Audio** — nicht akzeptieren ([C-AV-003](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/bmw-av-session-control-vs-audio-2026-11-21) / RHMI-Inferenz).

---

## Architektur-Empfehlung iDriveLab (Transport-Schichten)

```text
ITransport / Link (bestehend)
 ├── ConnectedTransport — RHMI, AM, CDS, AV-Control (keine Audio-Bytes)
 └── AudioTransport (neu, konzeptionell)
        ├── BluetoothA2dpRoute   ← Standardpfad zum F20
        └── BmwConnectedAudio    ← UNKNOWN / nur Forschung
```

Jetzt **keinen** eigenen Audio-Encoder über Etch bauen, solange Dual-Plane-Feld **OPEN** ist.

---

## P0-Feldtest: Dual-Plane-Korrelation

Gleichzeitig erfassen:

1. **AAIdrive oder iDriveLab** — `remoting-journal.jsonl` / Session-Inbox.  
2. **Bluetooth** — `btmon` oder **btsnoop** (OnePlus-Profil siehe Lab-Doku).

**Skript (eine Sequenz):**

```text
Music-Entry → av_requestConnection → av_connectionGranted → PLAY → 20 s Wiedergabe
```

**Korrelation:**

| Beobachtung | Schlussfolgerung |
|-------------|------------------|
| `av_playerStateChanged(PLAY)` ≈ AVDTP START + Media-Pakete; Etch ohne neuen Audio-Bulk | Hybrid **stark** (Control + A2DP) |
| PLAY, **kein** A2DP, aber neuer großer Etch/BCL-Strom | H-B wieder öffnen — gezielt diesen Strom analysieren |

Protokoll-Referenz: [bmw-av-session-control-vs-audio-2026-11-21](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/bmw-av-session-control-vs-audio-2026-11-21/).

---

## Claims-Matrix (Kurz)

| Ebene | Stand |
|-------|--------|
| MediaSession / MediaController | **FACT** (A-2026-192) |
| RHMI Metadaten / Cover | **FACT** |
| `av_*` Control Plane | **FACT** |
| AV ENTERTAINMENT Semantik | **FACT** (Session, nicht Bytestream) |
| Audio-Frames in AAIdrive | **REJECTED** |
| Audio über AAIdrive-Etch | **REJECTED** |
| F20 A2DP vorhanden | **MEASURED** (Prior) |
| AAIdrive PLAY → A2DP kausal | **INFERENCE** / **OPEN** (Feld) |
| Dual-Plane Korrelation | **P0 OPEN** |