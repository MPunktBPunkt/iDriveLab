# Gesamtbericht — AAIdrive Audio / Dual Plane (27.12.2026)

**Zweck:** Abschluss der Desk-Reviews zu AAIdrive-Musik nach durchgeführtem **technology-audit**, plus Folge-Untersuchung **Audio Source Selection / AV Context** für iDriveLab.

**Normative Audits (nicht ersetzt durch dieses Dokument):**

| ID | Tree | Git-Stand | Status |
|----|------|-----------|--------|
| **A-2026-192** | [aaidrive-audio-transport-forensics-2026-12](https://github.com/MPunktBPunkt/technology-audit/tree/47f1956/audits/aaidrive-audio-transport-forensics-2026-12) | **`47f1956`** | **closed** — Transport forensics |
| **A-2026-193** | [aaidrive-audio-source-av-context-2026-12](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/aaidrive-audio-source-av-context-2026-12) | `main` (27.12.) | **closed** — Source / AV caller graph |
| **bmw-av-session-control** | [bmw-av-session-control-vs-audio-2026-11-21](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/bmw-av-session-control-vs-audio-2026-11-21) | Nov 2025 | **closed** — F20 AV-Control vs. Audio OPEN |

**iDriveLab-Leitfaden:** [DEVELOPER-AUDIO-CONNECTED-A2DP.md](../DEVELOPER-AUDIO-CONNECTED-A2DP.md).

**Vorarbeit Feld:** [23.12. AAIdrive Musik Tiefenanalyse](lab-results-20261223-f20-aaidrive-music-deep-analysis.md) (`av_create` … `av_connectionGranted` am F20).

---

## 1. Kernergebnis A-2026-192 (verifiziert @ 47f1956)

> In den lokalen AAIdrive-Quellen gibt es **keinen nachweisbaren Audio-Datenstrom** über Connected/BCL/Etch.

Das ist stärker als „noch nicht gefunden“:

- Kein Encoder, keine PCM-/Codec-Pipeline in der App.
- Keine `av_write` / `av_read` / `av_stream`-API-Nutzung.
- Kein AudioTrack/MediaPlayer-Pfad, der Bytes in den Etch-Client schreibt.
- Claims: [C-AUDIO-001](https://github.com/MPunktBPunkt/technology-audit/blob/47f1956/audits/aaidrive-audio-transport-forensics-2026-12/claims.yaml) … **C-AUDIO-006**.

AAIdrive sitzt beim **eigentlichen Audiostream nicht dazwischen**. Media-Steuerung ist **FACT** mit Transfergrenze *control only, not audio frames*.

---

## 2. Was AAIdrive tatsächlich macht (Architektur)

```text
Spotify / Media-App
        │
        ├── MediaSession / MediaBrowser
        │       └── Play / Pause / Skip / Seek  (FACT)
        │
        ├── Android Audio Stack → Bluetooth A2DP
        │
        └── AAIdrive
                ├── RHMI → Titel / Artist / Queue / Cover (JPEG über RHMI)
                ├── AM / CDS
                └── av_* → AV-Session / Player-State → Etch → MyBMW → BCL → HU
```

**`av_*` ist kein Audiostream:** gefunden u. a. `av_create`, `av_requestConnection(ENTERTAINMENT)`, `av_playerStateChanged`, `av_connectionGranted|Denied|Deactivated`, `av_requestPlayerState`, `av_multimediaButtonEvent` — **ohne** Daten-APIs. ENTERTAINMENT = **Kontext / Session**, nicht „öffne Bytestream“ (**C-AUDIO-003**, **C-AUDIO-006** REJECTED).

---

## 3. Präzisierung unserer F20-Beobachtung

Bisherige Journal-Sequenz (23.12.):

```text
av_create → av_requestConnection → av_connectionGranted → av_playerStateChanged(PLAY)
```

Nach den Audits: das ist **Control Plane**, nicht Audio Data Plane. Passt zu [bmw-av-session-control-vs-audio-2026-11-21](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/bmw-av-session-control-vs-audio-2026-11-21) (B3): PLAY-Anker ohne Etch-PCM-Beweis.

---

## 4. A2DP — was FACT bleibt, was OPEN ist

| Aussage | Status |
|---------|--------|
| AAIdrive überwacht BMW/MINI **A2DP** und setzt bei A2DP-Ausgabe **STREAM_MUSIC**-Lautstärke | **FACT** (A-2026-192, C-AUDIO-004) |
| F20 als A2DP-Sink, SBC/AAC/MP3, SBC-Bitpool 2–35 (OnePlus-Feld) | **MEASURED** (esp32-bt-analyzer, nicht AAIdrive-spezifisch) |
| Genau der AAIdrive-**PLAY**-RPC startet **kausal** den A2DP-Mediastream | **INFERENCE** (C-AUDIO-007) — Dual-Plane **OPEN** |

AAIdrive-Doku/FAQ: USB-Steuerung + Bluetooth-Hören — konsistent mit Hybrid, aber kein Wire-Beweis allein aus Quellen.

---

## 5. Folge-Untersuchung A-2026-193 — Source Selection / AV Context

**Fragestellung (enger als 192):** Welcher Codepfad wählt die aktive **Android-MediaSession** und aktiviert den **BMW ENTERTAINMENT**-Kontext?

### 5.1 Zentrale Kette (FACT, Desk)

```text
UI / HU Event
  → AVContextHandler.av_requestContext(app)
       → MusicController.connectAppManually(app)
       → [wenn shouldRequestAudioContext]
            av_create → av_requestConnection(ENTERTAINMENT)
  ← av_connectionGranted → currentContext=true
  → av_requestPlayerState / enactPlayerState → MusicController.play()
  → av_playerStateChanged (Echo Richtung HU)
```

**Caller von `av_requestContext`:**

| Auslöser | Datei |
|----------|--------|
| App-Liste auf HU (RHMI) | `AppSwitcherView.onClick` |
| AM-Icon-Tap | `MusicApp.am_onAppEvent` |
| Media-Entry / Spotify-Dwell | `MusicApp.initWidgets` EntryButton |
| (indirekt) Session-Wechsel | `MusicAppDiscovery` → `getPlayingApp` → `connectAppAutomatically` — **ohne** automatisches `av_requestConnection` bis UI/AM/Entry |

### 5.2 Policy `shouldRequestAudioContext`

`MusicAppMode`: **true** bei localhost **BT-Apps-Tunnel Port 4007** oder konfiguriertem USB-AOAv2-Audio; sonst nur `play()` über MediaController (**C-AVCTX-003**).

### 5.3 AudioFocus vs. AV ENTERTAINMENT

**Getrennt:** `requestAudioFocus` nur Notification-TTS-Ducking (`notifications/AudioPlayer.kt`), **nicht** Musik/`AVContextHandler` (**C-AVCTX-010**).

### 5.4 Bluetooth-Callback

`MusicAppService`: `BtStatus` → verzögert `setMaxBluetoothVolume()` — **kein** `av_requestContext` (**C-AVCTX-011**).

### 5.5 ID5 Global Metadata

`MusicApp.redraw`: `globalMetadata` nur wenn **kein** Audio-Context nötig **oder** `avContext.currentContext` nach Grant — erklärt Feld-Fälle, in denen Metadaten im Controller sind, HU-Chrome aber noch wartet.

### 5.6 Produktsemantik

AAIdrive README: Integration in den **car's audio context** für Resume und Hardware-Tasten — deckt sich mit **AV = Session/Routing**, Samples über **A2DP**.

Entwickler-FAQ/connection.md: Drahtlos-ID6 — Auto soll auf den **App-Connection-Port** hören, Telefon nutzt weiter Android-BT-Wiedergabe (**INFERENCE**, nicht SOURCE FACT).

---

## 6. Explizit widerlegt / nicht mehr verfolgen

1. **av_* = Audiostream** — REJECTED.  
2. **Etch in AAIdrive = Audio** — REJECTED.  
3. **„Viel Traffic während Musik = Audio auf BCL“** — gefährlicher Fehlschluss; Bulk nach PLAY ≠ Audio default.

Weitere AAIdrive-Source-Suche nach PCM/`av_write` ist **Prio null** (192 abgeschlossen).

---

## 7. Drei Audio-Architekturen für iDriveLab

| ID | Modell | Stand |
|----|--------|--------|
| **A** | Connected Control + **A2DP** Audio | **Realistischster** Pfad; AAIdrive-Vorbild |
| **B** | Eigene Audio-Frames über Etch/BCL | **UNKNOWN** — HU-Protokoll nicht belegt |
| **C** | BMW-AV-Kanal als Datentransport | **REJECTED** für AAIdrive; AV = Control |

---

## 8. Nächster Schritt: P0 Dual-Plane-Feldtest

**Nicht** weiter blind Audio-Payloads in BCL suchen.

**Parallel:**

- `remoting-journal.jsonl` (AAIdrive labdbg oder iDriveLab-Session)
- **btmon** / **btsnoop**

**Sequenz:** Music Entry → `av_requestConnection` → Grant → PLAY → 20 s.

**Korrelation:**

```text
av_playerStateChanged(PLAY)  ≈?  AVDTP START + Media packets
Etch: nur RHMI/AV/AM/CDS ohne neuen „Audio-Bulk“
```

| Fall | Bedeutung |
|------|-----------|
| **A** — PLAY ≈ A2DP START, Etch normal | Hybrid-Architektur **feldstark** |
| **B** — PLAY, kein A2DP, großer neuer Etch-Strom | H-B gezielt öffnen |

---

## 9. Ableitung iDriveLab

| Thema | Entscheidung |
|-------|----------------|
| Audio zum F20 | **Ja** — primär über **System-A2DP** |
| Audio als Etch-Nutzlast | **Nicht** nach AAIdrive-Muster; Experiment **später** |
| AV `ENTERTAINMENT` | **Priorität** — Audio-**Source-Routing**, nicht Transport |
| Transport-Schichtung | Connected (RHMI/AM/CDS/AV) + separater **AudioTransport → A2DP** |

Offene Messfrage (kleiner Suchraum):

> Was passiert auf dem Bluetooth-Air-Interface **genau** beim `av_playerStateChanged(PLAY)`?

---

## 10. Referenzen

- Claims 192: https://github.com/MPunktBPunkt/technology-audit/blob/47f1956/audits/aaidrive-audio-transport-forensics-2026-12/claims.yaml  
- Claims 193: `audits/aaidrive-audio-source-av-context-2026-12/claims.yaml`  
- AAIdrive Quellen (Lab-Host): `~/projects/AAIdrive` @ `7df1070`