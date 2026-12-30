# F20 End-to-End Protocol Flow — 30.12.2026

**Stand:** 30.12.2026  
**Fahrzeug:** BMW F20, NBT Evo ID5  
**Primärquelle:** Roh-`capture.jsonl` der AAIdrive-labdbg-Bundles  
**Audit:** [A-2026-198](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/f20-rhmi-deep-audit-2026-12)  
**Rohdaten:** [`docs/examples/f20-field-20261230-aaidrive-hu-captures/`](../examples/f20-field-20261230-aaidrive-hu-captures/)

Diese Datei ist die technische Referenz für den **beobachteten** F20-Ablauf. Sie rekonstruiert, was in den Aufnahmen wann auf welchem Layer mit welchem Handle, Modell und Ergebnis vorkommt. Sie ist keine BMW-RHMI-Spezifikation und kein Produktnachweis für iDrive Basic.

**Vorrang:** Rohdaten vor Berichten. Weicht ein früherer Bericht von `capture.jsonl` ab, gilt die Rohzeile. Solche Abweichungen stehen in Abschnitt 21.

---

## 1. Ziel

Ein Entwickler soll mit dieser Karte beantworten können:

1. Was passiert nach einer F20-Aktion auf CDS, RHMI, AM, AV und Etch, und welche Daten gehen wann über den Draht?
2. Welche Kommandos muss ein Simulator nachbilden, um den beobachteten Ablauf realistisch zu treffen?
3. Welche Stelle ist zu prüfen, wenn ein UI-Element fehlt?
4. Liegt das Problem bei Transport, RHMI-Wire, Modell, State, HU-Semantik oder fehlender Logger-Evidenz?

Die Antwort ist immer an eine Evidenzklasse gebunden.

---

## 2. Quellen

### 2.1 F20-Rohcaptures (Primärquelle)

Alle Bundles tragen `applicationId=me.hufman.androidautoidrive.labdbg`.

| Capture | UTC | Build | Events | Rolle in dieser Karte |
|---------|-----|-------|--------|------------------------|
| `005` | 14:27:53–14:31:21 | `01e11e7` | 5037 | Musik, AV, YouTube-AM, Spotify ohne `am_registerApp` |
| `CAP-20261230-143411` | 14:34:11–14:35:04 | `01e11e7` | 2 | leer: nur `CAPTURE_START`/`STOP` |
| `CAP-20261230-143542` | 14:35:42–14:36:18 | `01e11e7` | 598 | Mirror-Shell Handle 26 plus Musik-Handle 24 |
| `CAP-20261230-143741` | 14:37:41–14:39:38 | `01e11e7` | 2387 | Audible-Register, Musik-Shell |
| `CAP-20261230-161427` | 16:14:27–16:15:05 | `252342d` | 54 | isolierte Mirror-Permission-Shell |
| `CAP-20261230-161554` | 16:15:54–16:18:16 | `252342d` | 4013 | Spotify, `BINARY_PAYLOAD`, ACK 329 |

Pfade:

- `captures/005/capture.jsonl`
- `captures/CAP-20261230-143411/capture.jsonl`
- `captures/CAP-20261230-143542/capture.jsonl`
- `captures/CAP-20261230-143741/capture.jsonl`
- `captures/CAP-20261230-161554/capture.jsonl`
- `screen-mirror-captures/CAP-20261230-161427/capture.jsonl`

### 2.2 Nicht-F20, nur Abgrenzung

| Bundle | Warum getrennt |
|--------|----------------|
| `screen-mirror-captures/CAP-20261230-7T-MIRROR-V3` | Kommentar `spotify_mirror_sim_v3`; `connection_open` auf `127.0.0.1:4004`; `ver_getVersion` major **4**. Das ist Desk/Sim, kein F20-Feldbeweis. |
| `CAP-20261230-7T-SCREEN-MIRROR-TEST` / `TEST2` | nur `ver_getVersion` major 4 |
| `sim-reference/CAP-20261230-7T-SPOTIFY` | Sim-Referenz |

7T zeigt den Lifecycle (`rhmi_create` → Handle **10**). Diese Handle-Nummer und dieser Lifecycle dürfen nicht auf die F20-Fenster übertragen werden.

### 2.3 Dokumentation und Audit

Prioritätsdoku in diesem Repo: `docs/basic/README.md`, `RHMI-FIELD-PRIORITIES.md`, `RHMI-PROTOCOL-REFERENCES.md`, `RHMI-LIST-MECHANICS.md`, `RHMI-OBSERVED-STATE-MACHINE.md`, `E22-ACTION-RESEARCH.md`, `DEVELOPER-RHMI-DEBUG-CHANNEL.md`, `RHMI-SCREEN-MIRROR-F20.md`, `AAIDRIVE-RESEARCH-CAPTURE.md`, `PIDRIVE-CAPABILITY-LAB.md`, `PIDRIVE-RHMI-PROFILE.md`, `CAPABILITY-DISCOVERY.md`, `ID5-VOLLBILD-PLAN.md`, `ID5-DESCRIPTION-MAP.md`, `capability-map.yaml`.

Feldberichte: Spotify 161554, Mirror 161427, Logging-Audit, HU-Captures, Forensik Runde 2.

Transport/SAS: `docs/DEVELOPER-BLUETOOTH-MYBMW-AAIDRIVE.md`, `docs/LAB-TRANSPORT-TUNNEL.md`, `docs/DEVELOPER-SAS-MYBMW.md`, `docs/DEVELOPER-PROTOCOL.md`. Die Datei `technologies/bmw-rhmi/DEVELOPER-SAS-MYBMW.md` liegt im technology-audit-Klon nicht; die SAS-Beschreibung steht in `docs/DEVELOPER-SAS-MYBMW.md`. `docs/lab-results/f20-rhmi-deep-audit-20261230.md` liegt nicht in iDriveLab; der Audit-Text liegt im technology-audit-Repo.

### 2.4 App-Trennung

| Identität | Package | Rolle |
|-----------|---------|--------|
| iDrive Basic | `lab.idrive.basic` | Feld-/Produkt-App. Diese Captures belegen Basic-Verhalten nicht. |
| iDrive Lab / Console | `lab.idrive.console` | Research-Instrument. In diesen Bundles nicht der Capture-Autor. |
| AAIdrive labdbg | `me.hufman.androidautoidrive.labdbg` | Autor aller hier ausgewerteten F20-Rohcaptures. |
| Screen-Mirror-Add-on | `io.bimmergestalt.idriveconnectaddons.screenmirror` | Wire-Identität der Mirror-UI laut Developer-Doku; die Captures selbst sind labdbg. |

**iDrive Basic (0.4.4+, kein Wire aus Tabelle 2.1):** Zielparität für PiDrive/Multimedia und ACK-Verhalten steht in [`PIDRIVE-REGISTRATION-FLOW.md`](../basic/PIDRIVE-REGISTRATION-FLOW.md) (`confirmId=1`, State **24**, `setData` vor ACK, Listen **515**/**570**, Cover **456**). Vollbild-/Mirror-Lab auf Modell **456** (`Id5LabTestPattern`, UNKNOWN Frame-Transport hier) ist Basic-intern und ersetzt keinen F20-Mirror-Nachweis aus Abschnitt 12.

---

## 3. Evidence Rules

| Klasse | Bedeutung |
|--------|-----------|
| **FACT** | Source Code oder Repo-Dokumentation belegt den Satz eindeutig. |
| **MEASURED** | In einer realen F20-Aufnahme dieser Liste gemessen. |
| **HUMAN-OBSERVED** | Am Fahrzeug vom Benutzer beobachtet, ohne Wire-Nachweis in diesen Captures. |
| **INFERENCE** | Plausible Lesart, nicht direkt bewiesen. |
| **UNKNOWN** | Derzeit nicht geklärt. |
| **REJECTED** | Frühere Behauptung durch bessere Evidenz widerlegt. |
| **SOURCE-DOCUMENTATION** | Externe oder Desk-Dokumentation. Kein automatischer F20-Beweis. |
| **NOT CAPTURED** | Im Fenster nicht gesehen. Das heißt nicht, dass der Schritt unterblieben ist. |

Zusatzregeln dieser Karte:

- Ein Kommando im Code beweist nicht, dass es am F20 wirkt.
- `result=ok` ist Etch-/Wire-Akzeptanz. Es beweist keine semantische HU-Wirkung.
- Desk- oder Simulatorbeobachtung ist kein F20-Feldbeweis.
- Model 531, State 19, State 18 und Instrument Cluster bleiben SOURCE-DOCUMENTATION, solange keine passende F20-Aufnahme die Wirkung zeigt.
- `spotifyExcludedFromAm` in 161554 wechselt bei **16:16:14Z**, seq 114.
- Music-`BINARY_PAYLOAD` = MEASURED. Mirror-Frame-Transport = UNKNOWN.
- Handle-Nummern sind domain- und sessionlokal. AM-Handle 1 ist nicht AV-Handle 1.

---

## 4. System Architecture

### Diagramm A — Layer-Übersicht

Die Transporte sind getrennt. Die F20-Captures dieses Tages zeigen Etch-RPC-Zeilen. BCL, RFCOMM und der localhost-Port stehen in diesen `capture.jsonl` nicht.

```mermaid
flowchart TB
  subgraph phone [Telefon]
    MS[Android MediaSession]
    AAI[AAIdrive labdbg]
    MS --> AAI
    AAI --> AM[AM client]
    AAI --> AV[AV client]
    AAI --> RH[RHMI client]
    AAI --> CDS[CDS client]
  end

  subgraph tunnel [Transport — in diesen Captures nicht mitgeschnitten]
    TCP["myBMW localhost TCP 4004-4008<br/>SOURCE-DOCUMENTATION"]
    BCL["BCL / RFCOMM<br/>SOURCE-DOCUMENTATION<br/>in 30.12-Captures NOT CAPTURED"]
  end

  subgraph etch [Etch — MEASURED als RPC-Journal]
    E[Etch PROXY_SYNC / ASYNC_BG]
  end

  subgraph hu [F20 HU]
    HUR[RHMI]
    HUC[CDS]
    HUA[AM]
    HUV[AV]
  end

  AM --> E
  AV --> E
  RH --> E
  CDS --> E
  E -.-> TCP
  TCP -.-> BCL
  BCL -.-> HUR
  BCL -.-> HUC
  BCL -.-> HUA
  BCL -.-> HUV
```

Gestrichelte Kanten sind die dokumentierte Tunnelkette. Die durchgezogenen Etch-Kanten sind das, was der labdbg-Logger in den F20-Fenstern tatsächlich schreibt: `source=etch|rhmi_sync|rhmi_bg`, Layer `PROXY_SYNC` oder `ASYNC_BG`.

**MEASURED in den F20-Captures:** Etch-Methoden `ver_getVersion`, `rhmi_*`, `cds_onPropertyChangedEvent`, `am_*`, und in `005` `av_*`.  
**NOT CAPTURED in diesen Fenstern:** RFCOMM-Kanal, BCL-`HANDSHAKE`, `instanceId`, `bufferSize`, Watchdog 5001, SAS-Login, `rhmi_create`.

---

## 5. Transport

### 5.1 Was die 30.12.-F20-Captures zeigen

| Beobachtung | Capture | Klasse |
|-------------|---------|--------|
| `ver_getVersion` liefert `VersionInfo(major=5; minor=3; revision=0)` | 005, 143542, 161427, 161554 | MEASURED |
| RHMI-Aufrufe laufen als `PROXY_SYNC` oder `ASYNC_BG` | 161554, 161427 | MEASURED |
| `rhmi_setData` der Musik-Shell: `source=rhmi_bg`, Layer `ASYNC_BG`, kein `result`-Feld | 161554: 1535 Zeilen | MEASURED |
| Mirror-`setData` in 161427: `source=rhmi_sync`, `result=ok` | 4 Zeilen | MEASURED |
| `rhmi_ackActionEvent` und Handle-26-`triggerEvent`: `result=ok` | 161554, 161427 | MEASURED |
| Token `bcl`, `rfcomm`, `handshake`, `watchdog`, `instanceId`, `bufferSize` | 0 Treffer in 005/143542/161427/161554 | NOT CAPTURED |
| Exception- oder Watchdog-Events | in diesen Fenstern nicht vorhanden | NOT CAPTURED |

`result=ok` steht in 161427 auf allen 4 Mirror-`setData` und allen 14 `triggerEvent`. In 161554 steht `result=ok` auf 45 ACK und 118 Handle-26-`triggerEvent`. Async-`setData` und async-`setProperty` tragen kein `result`.

### 5.2 Bestehende Transport-Baseline

Diese Werte sind **nicht** in den 30.12.-AAIdrive-Fenstern gemessen. Sie bleiben Kontext.

| Parameter | Wert | Klasse für diese Karte |
|-----------|------|------------------------|
| Physischer Pfad AAIdrive am F20 | myBMW hält BCL; App spricht Etch über localhost | SOURCE-DOCUMENTATION (`DEVELOPER-BLUETOOTH-MYBMW-AAIDRIVE.md`) |
| RFCOMM SPP Kanal 6, Fallback 10 | Labor-/Direktpfad | SOURCE-DOCUMENTATION (`LAB-TRANSPORT-TUNNEL.md`) |
| BCL HANDSHAKE v5, instanceId 14, bufferSize 16384 | ältere F20-/Lab-Läufe, z. B. 12.12. und 14.12. | MEASURED nur in jenen älteren Sessions, nicht in den 30.12.-Captures |
| Etch DATA 4004, Watchdog 5001 | BCL-Open-Ziele | SOURCE-DOCUMENTATION / ältere MEASURED-Sessions |
| MTU ca. 667/666 | historische Transportnotiz | SOURCE-DOCUMENTATION, hier nicht nachgemessen |

7T-MIRROR-V3 misst `connection_open` `127.0.0.1:4004`. Das ist Desk-Evidenz für den Sim-Pfad, kein F20-Portnachweis dieses Abends.

SAS (`sas_certificate`, `sas_login`) ist in den F20-Fenstern **NOT CAPTURED**. Die Sessions beginnen nach bereits laufender Verbindung. SAS-Ablauf: SOURCE-DOCUMENTATION in `docs/DEVELOPER-SAS-MYBMW.md`.

---

## 6. RHMI Lifecycle

```text
rhmi_create
    → rhmi_checkResource
    → rhmi_setResource
    → rhmi_initialize
    → rhmi_addActionEventHandler / rhmi_addHmiEventHandler
    → setData / setProperty / triggerEvent
    → onActionEvent / onHmiEvent
    → rhmi_ackActionEvent
```

| Schritt | F20 30.12. Fenster | Klasse |
|---------|--------------------|--------|
| `rhmi_create` | in 005, 143542, 143741, 161427, 161554 nicht vorhanden | NOT CAPTURED |
| `rhmi_checkResource` | dito | NOT CAPTURED |
| `rhmi_setResource` | dito | NOT CAPTURED |
| `rhmi_initialize` | dito | NOT CAPTURED |
| `rhmi_setState` | in keinem Bundle dieser Ordner | NOT CAPTURED |
| laufende `setData`/`setProperty`/`triggerEvent`/ACK | vorhanden | MEASURED |

Die F20-Captures starten in einer bereits bestehenden Session. Handle 24 und Handle 26 sind schon vergeben. Aus dem Fehlen des Lifecycle darf nicht geschlossen werden, dass Create/Resource/Initialize unterblieben sind.

7T-MIRROR-V3 zeigt den Lifecycle auf dem Simulator: `rhmi_create` → Handle 10, `checkResource` false dann true, `setResource`, `initialize`. Klasse: Desk, nicht F20.

`rhmi_setState` ist in diesen Rohdaten nicht enthalten. Ein angeforderter State ist deshalb in diesen Fenstern nicht als Wire-Kommando belegt. Beobachteter HU-State bleibt eine eigene Ebene (Abschnitt 14).

---

## 7. CDS

CDS kommt als `cds_onPropertyChangedEvent`. Der erste Integer-Parameter ist in den ausgewerteten Zeilen **6** oder **7**, bei `entertainment.multimedia` in 005 der Wert **3**. Das sind CDS-Handles, nicht RHMI-Handle 24/26.

Beobachtete Properties:

| Property | Captures | Klasse |
|----------|----------|--------|
| `hmi.graphicalContext` | alle inhaltlichen F20-Captures | MEASURED |
| `entertainment.multimedia` | 005, 2 Events | MEASURED |
| `vehicle.units` | 143542, 1 Event am Capture-Start | MEASURED |

`hmi.graphicalContext` trägt `visibleContext`, `focusIndex`, `listIndex`, `widgetType`, `enabled`, `selected`, `menuTitle`, `appType`, `shiftDirections`, `scrollDirection`.

### 7.1 Gemessene Kontextwechsel

**161427**

| UTC | seq | visibleContext | menuTitle | appType | weitere Felder |
|-----|-----|----------------|-----------|---------|----------------|
| 16:14:33 | 3 | 20 | Media/Radio | 1 | listIndex 2, widget `LT_Button_1Row_1CheckLeft_1IconLeft`, enabled 1 |
| 16:14:37 | 15 | 50062 | Screen Mirroring | 4 | focusIndex 0, listIndex 0, widget `GFXIDENTIFIER_INVALID`, enabled 0 |
| 16:14:37 | 19 | 50062 | Screen Mirroring | 4 | focusIndex 110001, listIndex 1, widget `LT_Button_A4A_7Col`, enabled 1 |

**143542:** 14:35:45 Context 20 Media/Radio; 14:35:47 Context **50062** Screen Mirroring appType 4; später 50 ConnectedDrive, 1013 `Bluetooth: OnePlus 12`, erneut 50062.

**161554:** Start 50017 Apps; 16:16:12 Context 20 Media/Radio; 16:16:14 wieder 50017; danach 50013 Spotify, 50012, 50018 Play Queue, 50025 Aktionen, 50023 Durchsuchen, 50021. Context 50062 kommt in 161554 nicht vor.

**005:** 1246, 20 Media/Radio, 50034 Apps, 50030 Spotify, 50035 Play Queue, 50040 Durchsuchen, 50042 Aktionen, später 50030 YouTube. Context 50062 kommt in 005 nicht vor.

**143741:** ab 14:38:05 Context 50030 Spotify, dann Audible, Kapitel, Apps, Play Queue.

CDS zeigt den sichtbaren HU-Kontext. CDS beweist nicht den Inhalt eines RHMI-Modells und nicht den Mirror-Frame.

`entertainment.multimedia` in 005, 14:28:35: Titel `They Don't Care About Us`. 14:29:07, parallel zum AV-Fenster: Titel und Artist leer (`" "`). Klasse: MEASURED. Die Kausalität zur AV-Anforderung ist INFERENCE.

---

## 8. AM

AM-Handle ist sessionlokal. In 005 ist das Register-Handle **1**; nach `am_dispose` liefert `am_create` den Rückgabewert **2**.

| Capture | `am_registerApp` | `am_sync.registered` | Spotify |
|---------|------------------|----------------------|---------|
| 005 | 14:30:40 YouTube, appId `androidautoidrive.com.google.android.youtube`, Handle 1, Icon-PNG 48×48 | zuerst leer; 14:30:40 YouTube; 14:31:13 wieder leer | MediaSession Spotify ohne Spotify-`am_registerApp` |
| 143542 | keines | leer, `spotifyExcludedFromAm=true` | nicht Gegenstand dieses Fensters |
| 143741 | 14:37:54 Audible, Handle 1 | ab 14:37:54 Audible | MediaSession enthält Spotify und Audible |
| 161427 | keines | Audible, `spotifyExcludedFromAm=false` | — |
| 161554 | keines im Fenster | durchgehend nur Audible, `amRegisterCount=1` | Spotify erscheint in MediaSession und Modell 515 ohne `am_registerApp` |

**161554 `spotifyExcludedFromAm`:** seq 2 um 16:15:54 = `false`; seq 114 um **16:16:14Z** = `true`. Dieselbe Sekunde wie `media_sessions` = Spotify+Audible (seq 110) und Modell 515 mit zweiter Zeile Spotify (seq 107).

**MEASURED:** Spotify ohne beobachtetes `am_registerApp`.  
**INFERENCE:** Modell 515 sei die AM-App-Liste. 515 zeigt Labels, `am_sync.registered` bleibt Audible.

`am_onAppEvent` kommt in diesen Fenstern nicht vor. NOT CAPTURED.

---

## 9. AV

AV ist nur in `005` gemessen. Handle-Argument der AV-Aufrufe ist **1**. Dieses Handle ist nicht AM-Handle 1 und nicht RHMI-Handle 24.

| UTC | seq | Kommando | Parameter |
|-----|-----|----------|-----------|
| 14:29:06 | 773 | `av_requestConnection` | handle 1, `AV_CONNECTION_TYPE_ENTERTAINMENT` |
| 14:29:07 | 829, 831 | `av_requestPlayerState` | `AV_PLAYERSTATE_PLAY` |
| 14:29:07 | 832, 834 | `av_connectionGranted` | ENTERTAINMENT |
| 14:29:07 | 864 | `av_playerStateChanged` | PLAY |

Unmittelbar davor: 14:29:04 CDS Context 20; 14:29:06 `rhmi_onActionEvent`; 14:29:06 CDS wechselt auf 50030. MediaSession Spotify ist seit 14:28:24 aktiv.

161554 enthält **0** AV-Events, obwohl MediaSession Spotify ab 16:16:14 gesetzt ist. 143542, 143741 und 161427 enthalten ebenfalls 0 AV-Calls.

**MEASURED:** AV-Handshake in 005. **MEASURED:** kein AV-Event im 161554-Fenster.  
Daraus folgt weder „Spotify nutzt AV immer“ noch „Spotify nutzt AV nie“. Beide Kurzformen sind REJECTED als Überverallgemeinerung.

`av_requestContext` kommt in diesen Fenstern nicht vor. NOT CAPTURED.

---

## 10. MediaSession

| Capture | UTC | seq | packages |
|---------|-----|-----|----------|
| 005 | 14:28:24 | 60 | `com.spotify.music` |
| 005 | 14:30:35 | 3623 | Spotify + `com.google.android.youtube` |
| 143741 | 14:37:53 | 186 | Audible + Spotify |
| 161554 | 16:15:58 | 25 | nur `com.audible.application` |
| 161554 | 16:16:14 | 110 | `com.spotify.music` + Audible |

161554 trägt danach Titel/Artist/Album auf den RHMI-Modellen 445/446/447 und Cover auf 456. Die zeitliche Nähe ist MEASURED. Die Kausalität „MediaSession Spotify schreibt Modell 447“ ist **INFERENCE**, weil der Logger keinen direkten MediaSession→RHMI-Link speichert.

Playback-State der MediaSession (playing/paused) steht in diesen `media_sessions`-Zeilen nicht als eigenes Feld. UNKNOWN für diese Captures.

---

## 11. Music Flow

Handle **24** ist die gemessene Musik-RHMI der labdbg-Sessions 005, 143542, 143741 und 161554.

### 11.1 161554, Spotify-Eintritt

```text
16:15:54  am_sync registered=[Audible] spotifyExcludedFromAm=false
16:15:58  action 336 → ACK success → CDS Apps 50017
16:15:58  setData 24/515  eine Zeile "Audible"
16:16:12  CDS Media/Radio 20; HMI-Param 23=false, Param 4=false
16:16:14  action 336, action 272 index 0
16:16:14  media_sessions Spotify+Audible
16:16:14  am_sync spotifyExcludedFromAm=true, registered bleibt Audible
16:16:14  setData 515 zwei Zeilen Audible / Spotify
16:16:14  spotify_connect_failed
16:16:14  setData 445=DIAMANTE 446=Like a Prayer
16:16:15  setData 447=Like a Prayer
16:16:15  BINARY_PAYLOAD + setData 456 JPEG 320×320 11758 B sha256 53bfc9c1…
16:16:16  CDS 50013; setData 444=Spotify; 535 Playlist-Tabelle; 536="EntICPlaylist"
```

`spotify_connect_failed` ist ein App-/Web-API-Ereignis im Capture, kein Etch-Audiofehler. Klasse des Ereignisses: MEASURED. Die Ursache `UserNotAuthorizedException` steht im Spotify-Bericht; die Rohzeile wurde für diese Karte als Event-Typ bestätigt.

### 11.2 Cover und Binärdaten, 161554

| modelId | BINARY_PAYLOAD | Format | Klasse |
|---------|----------------|--------|--------|
| 456 | 7 | JPEG 320×320, 11758–16700 B | MEASURED |
| 458 | 167 | PNG 65×51 | MEASURED |
| 515 | 12 | PNG 48×48 | MEASURED |
| 570 | 6 | PNG 48×48 | MEASURED als Payload; Sichtbarkeit UNKNOWN |
| 454 | 1 | PNG 65×51 | MEASURED |
| 455 | 1 | PNG 65×51 | MEASURED |

Summe 194, unique hashes 16, max 16700 B. Das belegt: der Logger `252342d` kann RHMI-Binärdaten erfassen. Es belegt nicht, dass jeder Mirror-Frame im Logger erscheinen würde.

Der Bildinhalt der JPEGs wurde für diese Karte nicht visuell rekonstruiert. Belegt sind Maße, MIME, Länge und Hash. Die Zuordnung „Cover“ folgt aus Modell 456 plus zeitgleicher Titelzeile und ist als Zweck **INFERENCE** zur DESCRIPTION-Rolle, während die Bytes selbst MEASURED sind.

### 11.3 Handle 24, gemessene Modelle

In 161554 und weitgehend in 005 geschrieben:

172, 302, 338, 444, 445, 446, 447, 451, 452, 454, 455, 456, 458, 459, 462, 464, 466, 468, 470, 471, 472, 473, 474, 475, 515, 524, 525, 526, 530, 535, 536, 540, 546, 549, 551, 554, 556, 570, 653, 654, 655.

143542 schreibt auf Handle 24 nur 445, 446, 447, 451, 452, 458, 462.  
143741 schreibt die Musikmenge ohne 570.

Jedes Modell einzeln: siehe Abschnitt 19. Schreiben auf dem Draht ist MEASURED. Die DESCRIPTION-Rolle ist SOURCE-DOCUMENTATION bzw. DESCRIPTION-FACT. HU-Sichtbarkeit ist nur dort MEASURED, wo zusätzlich CDS oder eine Feldbeobachtung existiert; für die meisten Modelle dieser Captures ist die Sichtbarkeit nicht separat fotografiert.

### 11.4 Trigger auf Handle 24

161554: Event **660** ×7, **659** ×3, **661** ×1.  
005: 660 ×7, 659 ×5, 661 ×3.  
143741: 660 ×5, 659 ×4, 661 ×2.

DESCRIPTION der zweiten pluginApp nennt Events 659–661 als Focus, multimediaInfo und statusbar. Diese Namenszuordnung ist SOURCE-DOCUMENTATION. Die Event-IDs auf dem Draht sind MEASURED. Die HU-Wirkung von 659/660/661 in diesen Fenstern ist UNKNOWN.

---

## 12. Screen Mirror Flow

Vier Ebenen, nicht zusammenziehen:

1. HU-Kontext CDS `visibleContext=50062`
2. Mirror-Control-Shell Handle 26
3. Mirror-Session / Permission / State
4. Tatsächlicher Frame-Transport

### 12.1 161427, isoliertes Fenster

| UTC | seq | Layer | Beobachtung | Klasse |
|-----|-----|-------|-------------|--------|
| 16:14:33 | 3 | CDS | Context 20 Media/Radio | MEASURED |
| 16:14:34 | 13 | AM | `am_sync` Audible, exclusion false | MEASURED |
| 16:14:37 | 15 | CDS | 50062, Screen Mirroring, appType 4 | MEASURED |
| 16:14:37 | 21 | RHMI | `triggerEvent` handle 26, event 1, arg `{0:false}`, `result=ok` | MEASURED |
| 16:14:37 | 22 | RHMI | `setData` 26/511 int 0, `result=ok` | MEASURED |
| 16:14:37 | 24 | RHMI | `setData` 26/513 `Screen mirroring not ready`, `result=ok` | MEASURED |
| 16:14:38 | 26 | RHMI | `setData` 26/512 `Grant mirroring permission`, `result=ok` | MEASURED |
| 16:14:38 | 28 | RHMI | `setData` 26/563 resourceId/imageId 122, `result=ok` | MEASURED |
| 16:14:38 | 30 | RHMI | `triggerEvent` 26 event 3 | MEASURED |
| 16:14:39–16:15:05 | | RHMI | weitere `triggerEvent` 26 event 1; kein weiteres `setData` | MEASURED |
| ganzes Fenster | | Binary | `frameStats.frames=0`, kein `BINARY_PAYLOAD`, kein Modell 531 | MEASURED negativ im Fenster |

161427 enthält kein `setProperty`.

### 12.2 143542, Mirror plus Musik

Capture beginnt 14:35:42 mit `setProperty` auf Handle 26, Property 3:

| seq | component | Wert | result |
|-----|-----------|------|--------|
| 2 | 81 | false | ok |
| 3 | 82 | false | ok |
| 4 | 83 | false | ok |
| 5 | 84 | false | ok |
| 6 | 77 | true | ok |
| 8 | 79 | true | ok |

Danach Musik-`setData` auf Handle 24 und 14:35:42 seq 23 `setData` 26/521 resourceId 122. CDS 50062 folgt 14:35:47. Dann dieselbe Textfolge 511=0, 513, 512, 563=122. Handle 26 `triggerEvent` event 1 ×12 und event 3 ×2.

Property 3 heißt in der Protokolldoku VISIBLE. Dass das Kommando gesendet und mit `ok` beantwortet wurde, ist MEASURED. Dass die HU-Komponente dadurch sichtbar oder unsichtbar wurde, ist UNKNOWN.

### 12.3 161554 und 005

Handle 26 ist aktiv, aber nur als `triggerEvent` event 1: 161554 ×118, 005 ×105, 143741 ×49. Kein Handle-26-`setData` in diesen Musikfenstern. Handle 26 „fehlt“ ist REJECTED.

### 12.4 Strings und result

`Screen mirroring not ready` und `Grant mirroring permission` sind Nutzdaten von `rhmi_setData`. Sie sind **APP-GENERATED UI**. Sie sind keine HU-Fehlermeldung. Die App-Herkunft ist INFERENCE aus dem Schreibpfad; der String selbst ist MEASURED.

`result=ok` heißt: der synchrone Etch-Aufruf wurde angenommen. Es heißt nicht, dass die HU den Permission-Dialog oder ein Spiegelbild gezeigt hat.

### 12.5 Frame-Transport

Gezielt gesucht: große Binärpayloads, JPEG, PNG, IMAGEDATA, Modell 531, wiederholte Frames, Hashwechsel, hohe Payload-Frequenz.

| Prüfung | Ergebnis | Klasse |
|---------|----------|--------|
| Modell 531 in allen F20-Captures dieses Tages | 0 | MEASURED negativ im Fenster; F20-Rolle UNKNOWN |
| Großes Mirror-JPEG auf Handle 26 | nicht vorhanden | NOT OBSERVED |
| 161427 `frameStats.frames` | 0 | MEASURED |
| 161554 Binary | nur Musikmodelle 454/455/456/458/515/570 | MEASURED |
| ACTUAL MIRROR FRAME TRANSPORT | nicht beobachtet | UNKNOWN |
| LOGGER-COVERAGE GAP / TRANSPORT OUTSIDE OBSERVED RHMI PATH | mögliche Erklärung | INFERENCE, nicht bewiesen |

HUMAN-OBSERVED Sichtbarkeit eines Spiegelbilds an anderen Tagen bleibt von dieser Wire-Lücke unberührt. Fehlende Frames beweisen nicht, dass Mirror nicht funktioniert.

---

## 13. E22 Action Flow

```text
HU rhmi_onActionEvent
    → actionId + optionale Args
    → App-Behandlung
    → optional setData
    → rhmi_ackActionEvent(handle, actionId, confirmId, success)
    → HU-State danach: in diesen Captures nicht als State-Readback vorhanden
```

ACK-Aufruf, MEASURED-Beispiel 161554 seq 9:

`rhmi_ackActionEvent(24, 336, confirmId=1, success=true)` → `result=ok`.

`RHMI_ACK_PHASE` speichert `phase=ACK_SENT`. ACK_SENT ist nicht ACK_ACCEPTED und nicht State-Wechsel.

### 13.1 actionId 329 in 161554

| UTC | seq | arg key 1 | ACK success |
|-----|-----|-----------|-------------|
| 16:17:06 | 1789/1791 | 5 | false |
| 16:17:08 | | 4 | false |
| 16:17:09 | | 3 | false |
| 16:17:10 | | 2 | false |
| 16:17:12/13 | 2162 | 1 | true |

**MEASURED:** 4× `success=false`, 1× `success=true`.  
Key 1 entspricht in der Protokolldoku `ACTION_PARAM_LISTINDEX` (SOURCE-DOCUMENTATION). Dass die Werte 5→1 ein Listenindex sind, ist INFERENCE.  
`targetModel` und `targetState` fehlen im Log. **E22 ACK target-state semantics = UNKNOWN.**  
`success=true` belegt keinen State-Wechsel.

005 enthält 329 einmal mit `success=false`.

### 13.2 Weitere gemessene actionIds

161554, jeweils ACK `success=true` außer 329: 336, 272, 257, 238, 234, 239, 240, 204, 278, 277, 241, 207, 334, 201, 315, 300, 298.

Beispiel 16:16:14: action 272 mit key 1 = 0, danach 515-Update. 16:16:15: action 272 mit key 1 = 1. Die Zuordnung 272 → App-Liste ist DESCRIPTION/INFERENCE. Der Index auf dem Draht ist MEASURED.

Action 334 kommt in 161554 10× mit ACK true vor. DESCRIPTION bindet `selectAction` 334 an Liste 570 / State 18. Ob 334 in diesem Fenster State 18 geöffnet hat, ist UNKNOWN. CDS zeigt um 16:17:02 den Kontext Aktionen 50025; das ist ein Kontextwechsel, kein State-18-Beweis.

---

## 14. State Machine

Referenz: [`RHMI-OBSERVED-STATE-MACHINE.md`](../basic/RHMI-OBSERVED-STATE-MACHINE.md).

| Ebene | Stand in diesen Captures |
|-------|--------------------------|
| requestedState | `rhmi_setState` NOT CAPTURED. `triggerEvent` ist MEASURED, die State-ID im Trigger-Payload ist nicht als eigener observedState geloggt. |
| observedState | kein HU-Readback. UNKNOWN als durchgängiger State. |
| visibility | HMI-Map key 23 true/false MEASURED. Name VISIBLE ist SOURCE-DOCUMENTATION. Korrelation zu einem State-Wechsel UNKNOWN. |
| interaction | Action, LISTINDEX-ähnliches Arg, ACK MEASURED. |

Nach Capture-Ende und nach Disconnect: observedState = UNKNOWN. Ein gesendetes Kommando ist kein aktueller HU-State.

### State 18 / Model 570

| Aussage | Klasse |
|---------|--------|
| DESCRIPTION bindet Modell 570 an hmiState 18 | SOURCE-DOCUMENTATION / DESCRIPTION-FACT |
| 570 auf Handle 24 geschrieben | MEASURED in 005 und 161554 |
| 161554 16:17:02 seq 1678: 570 dataTable 6×3, Texte u. a. `Zu Sammlung hinzufügen`, `Erstelle Radiostation`, Spul-Texte; dazu 6 PNG 48×48 | MEASURED als Wire-Inhalt |
| 570 auf dem F20 sichtbar | UNKNOWN |
| 570 funktional / Selektion wirkt | UNKNOWN |
| 570 in State 24 sichtbar, abgeleitet aus älteren State-24-Läufen | REJECTED / CONTAMINATED |

570-Schreiben während eines Musikfensters beweist nicht, dass State 18 aktiv war, und nicht, dass State 24 die Liste gezeigt hat.

---

## 15. List / Selection

MEASURED Tabellen:

| Modell | Capture | Form | Inhalt |
|--------|---------|------|--------|
| 515 | 161554 | 3 Spalten | Spalte 0 leer oder resourceId, Spalte 1 resourceData, Spalte 2 `Audible` dann zusätzlich `Spotify` |
| 458 | 161554 | dataTable plus PNG | Toolbar-/Playlist-Zellen; Spaltensemantik am F20 nicht einzeln verifiziert |
| 530 | 161554 | dataTable | Queue-Zeilen |
| 535 | 161554 | dataTable | Playlist-Tabelle |
| 570 | 161554 | 6×3 | Icon-Bytes, Text, Aktionstexte |

Spaltenreihenfolge ist view-spezifisch. CustomActions-Referenz laut List-Doku: Spalte 0 IMAGEDATA, Spalte 1 leer, Spalte 2 Text. AppSwitcher 515 in 161554 zeigt eine andere Belegung: Spalte 0 leer/resourceId, Spalte 1 Bild, Spalte 2 Name. Diese Belegung nicht auf 570 oder 530 übertragen.

`LIST_COLUMNWIDTH`: 161554 16:16:43 seq 1140, Handle 24, component 70, property 6, Wert `57,0,10,*`. 143741 sendet denselben Wert. Kommando MEASURED. HU-Layoutwirkung UNKNOWN.

HMI-Events 161554: key 23 bool, key 4 bool, key 5 = 0, key 6 wechselt 3 / 30 / 40 / 1. Key 23 = VISIBLE ist SOURCE-DOCUMENTATION. Die Namen von key 4, 5 und 6 sind in dieser Karte UNKNOWN. focusEvent und LISTINDEX als HU-Semantik bleiben P1.

CDS `listIndex` und `focusIndex` sind MEASURED als CDS-Felder. Sie sind nicht automatisch RHMI-LISTINDEX.

---

## 16. Property Flow

`rhmi_setProperty(handle, componentId, propertyId, value)`.

| ID | Name | Klasse des Namens |
|----|------|-------------------|
| 1 | ENABLED | SOURCE-DOCUMENTATION |
| 2 | SELECTABLE | SOURCE-DOCUMENTATION |
| 3 | VISIBLE | SOURCE-DOCUMENTATION |
| 6 | LIST_COLUMNWIDTH | SOURCE-DOCUMENTATION |
| 8 | unbenannt in `RhmiPropertyId` | UNKNOWN |
| 22 | unbenannt in `RhmiPropertyId` | UNKNOWN |

MEASURED Übertragungen:

| Capture | Handle | Properties | result |
|---------|--------|------------|--------|
| 143542 | 26 | 3 auf Komponenten 81/82/83/84 false, 77/79 true | ok |
| 161554 | 24 | 1, 2, 3, 6, 8, 22 | async, kein result-Feld |
| 005 | 24 | u. a. 1, 2, 3, 22 | async |
| 143741 | 24 | 1, 2, 3, 6 | async |
| 161427 | — | kein setProperty | — |

161554 property 22: 16:16:14 Komponenten 646 und 647 = true. Property 8: 16:17:18 und 16:17:24 Komponente 79 true/false.

**RPC existiert und wurde gesendet:** MEASURED. **F20-HU-Wirkung, insbesondere VISIBLE:** UNKNOWN. Ein gesendetes VISIBLE=true ist kein Sichtbarkeitsbeweis.

---

## 17. Command Matrix

| Layer | Command/Event | Direction | Handle | Model | Parameters | Payload | Capture | Timestamp range | Wire result | F20 semantic effect | Evidence class | Source | Next experiment |
|-------|---------------|-----------|--------|-------|------------|---------|---------|-----------------|-------------|---------------------|----------------|--------|----------------|
| Etch | `ver_getVersion` | Phone→HU | — | — | — | VersionInfo 5.3.0 | 005, 143542, 161427, 161554 | Fenster | return VersionInfo | Session antwortet | MEASURED | capture.jsonl | — |
| RHMI | `rhmi_create` | Phone→HU | — | — | — | — | F20-Fenster | — | — | — | NOT CAPTURED | capture.jsonl | Capture vor Connect starten |
| RHMI | `rhmi_setData` | Phone→HU | 24 | 456 | resourceData | JPEG 320×320 | 161554 | ab 16:16:15 | async, kein result | Cover-Bytes übertragen | MEASURED | 161554 BINARY_PAYLOAD | Foto der HU-Coverfläche |
| RHMI | `rhmi_setData` | Phone→HU | 24 | 445/446/447 | string | DIAMANTE / Like a Prayer | 161554 | 16:16:14–16 | async | Text auf Draht | MEASURED | capture.jsonl | HU-Foto Now Playing |
| RHMI | `rhmi_setData` | Phone→HU | 24 | 515 | dataTable | Audible, dann Spotify | 161554 | 16:15:58 / 16:16:14 | async | Tabelle auf Draht | MEASURED | capture.jsonl | MODEL-515-REMOVE |
| RHMI | `rhmi_setData` | Phone→HU | 26 | 511 | int 0 | — | 161427, 143542 | 16:14:37 / 14:35:47 | ok in 161427 | UNKNOWN | MEASURED | capture.jsonl | MIRROR-FRAME-CAPTURE |
| RHMI | `rhmi_setData` | Phone→HU | 26 | 513 | string | Screen mirroring not ready | 161427, 143542 | 16:14:37 | ok | APP-GENERATED UI | MEASURED | capture.jsonl | Permission-Fenster mit Foto |
| RHMI | `rhmi_setData` | Phone→HU | 26 | 512 | string | Grant mirroring permission | 161427, 143542 | 16:14:38 | ok | APP-GENERATED UI | MEASURED | capture.jsonl | dito |
| RHMI | `rhmi_setData` | Phone→HU | 26 | 563 | resourceId | imageId 122 | 161427, 143542 | 16:14:38 | ok | UNKNOWN | MEASURED | capture.jsonl | dito |
| RHMI | `rhmi_setData` | Phone→HU | 26 | 521 | resourceId | 122 | 143542 | 14:35:42 | sync | UNKNOWN | MEASURED | capture.jsonl | Modellrolle klären |
| RHMI | `rhmi_setData` | Phone→HU | 24 | 570 | dataTable | 6 Aktionszeilen | 161554 | 16:17:02 | async | Sichtbarkeit UNKNOWN | MEASURED | capture.jsonl | STATE18-570-VERIFY |
| RHMI | `rhmi_setProperty` | Phone→HU | 26 | component 77–84 | property 3 | bool | 143542 | 14:35:42 | ok | UNKNOWN | MEASURED | capture.jsonl | VISIBLE-PROPERTY |
| RHMI | `rhmi_setProperty` | Phone→HU | 24 | component 70 | property 6 | `57,0,10,*` | 161554 | 16:16:43 | async | UNKNOWN | MEASURED | capture.jsonl | Listenlayout-Foto |
| RHMI | `rhmi_triggerEvent` | Phone→HU | 26 | — | event 1 und 3 | `{0:false}` bei event 1 | 161427, 143542, 161554 | Fenster | ok | UNKNOWN | MEASURED | capture.jsonl | Event-Bedeutung korrelieren |
| RHMI | `rhmi_triggerEvent` | Phone→HU | 24 | — | 659/660/661 | — | 005, 143741, 161554 | Fenster | teils ok, teils async | UNKNOWN | MEASURED | capture.jsonl | IC/Status-Test |
| RHMI | `rhmi_onActionEvent` | HU→Phone | 24 | — | actionId, args | z. B. 329 key1=5..1 | 161554 | 16:17:06–12 | inbound | Interaktion MEASURED | MEASURED | capture.jsonl | E22-ACK-TARGET |
| RHMI | `rhmi_ackActionEvent` | Phone→HU | 24 | — | confirmId 1, success | 329 gemischt | 161554 | 16:17:06–13 | ok | State-Wirkung UNKNOWN | MEASURED | capture.jsonl | E22-ACK-TARGET |
| RHMI | `rhmi_onHmiEvent` | HU→Phone | 24 | — | map 23/4/5/6 | bool und int | 005, 161554 | Fenster | inbound | Param-23-Name nur Doku | MEASURED | capture.jsonl | VISIBLE mit State korrelieren |
| CDS | `hmi.graphicalContext` | HU→Phone | 6 und 7 | — | visibleContext | 50062 Screen Mirroring appType 4 | 161427, 143542 | 16:14:37 / 14:35:47 | event | Kontext beobachtet | MEASURED | capture.jsonl | — |
| CDS | `entertainment.multimedia` | HU→Phone | 3 | — | title/artist | Spotify-Titel, später leer | 005 | 14:28:35 / 14:29:07 | event | CDS-Metadaten | MEASURED | capture.jsonl | AV-Korrelation |
| AM | `am_sync` | App intern | — | — | registered, exclusion | Audible; exclusion true ab 16:16:14 | 161554 | 16:15:54–16:18:16 | — | Discovery-Snapshot | MEASURED | capture.jsonl | MODEL-515-REMOVE |
| AM | `am_registerApp` | Phone→HU | 1 | — | YouTube / Audible | Name + Icon | 005, 143741 | 14:30:40 / 14:37:54 | — | Register auf Draht | MEASURED | capture.jsonl | Spotify-Register provozieren |
| AM | `am_create` | Phone→HU | return 2 | — | nach dispose | — | 005 | 14:31:13 | return 2 | neues AM-Handle | MEASURED | capture.jsonl | — |
| AV | `av_requestConnection` | Phone→HU | 1 | — | ENTERTAINMENT | — | 005 | 14:29:06 | kein result-Feld | UNKNOWN über Draht allein | MEASURED | capture.jsonl | AV-Fenster wiederholen |
| AV | `av_connectionGranted` | HU→Phone | 1 | — | ENTERTAINMENT | — | 005 | 14:29:07 | — | Grant MEASURED | MEASURED | capture.jsonl | — |
| AV | `av_playerStateChanged` | HU→Phone | 1 | — | PLAY | — | 005 | 14:29:07 | — | PLAY MEASURED | MEASURED | capture.jsonl | — |
| MediaSession | `media_sessions` | Android | — | — | packages | Spotify ab 16:16:14 | 161554 | 16:16:14 | — | Sessionliste | MEASURED | capture.jsonl | Playback-State mitloggen |
| App | `spotify_connect_failed` | App | — | — | — | — | 161554 | 16:16:14 | — | Web-API, nicht Etch-Audio | MEASURED | capture.jsonl | OAuth getrennt prüfen |
| RHMI | Modell 531 | — | — | 531 | — | — | alle F20 | — | — | nicht gesehen | UNKNOWN | capture.jsonl | MIRROR-FRAME-CAPTURE |

---

## 18. Handle Matrix

Handle-Nummern gelten nur innerhalb ihrer Domäne und Session.

| Handle | Domäne | Funktion in diesen Captures | Capture | Modelle | Commands | F20 Status |
|--------|--------|-----------------------------|---------|---------|----------|------------|
| 24 | RHMI | Musik-Shell | 005, 143542, 143741, 161554 | 445–447, 456, 458, 515, 530, 535, 570, … | setData, setProperty, trigger 659–661, ACK | MEASURED |
| 26 | RHMI | Screen-Mirroring-Shell | 143542, 161427; in Musikfenstern nur trigger | 511, 512, 513, 563; 143542 zusätzlich 521 | setData, trigger 1/3, setProperty in 143542 | MEASURED |
| 1 | AM | register/dispose | 005, 143741 | — | am_registerApp, am_dispose | MEASURED |
| 2 | AM | nach am_create | 005 | — | am_addAppEventHandler | MEASURED |
| 1 | AV | Entertainment | 005 | — | av_requestConnection, PLAY, granted | MEASURED |
| 6 | CDS | Property-Events | 005, 161427, 161554 | — | cds_onPropertyChangedEvent | MEASURED |
| 7 | CDS | Property-Events, paarweise mit 6 | dieselben | — | cds_onPropertyChangedEvent | MEASURED |
| 3 | CDS | entertainment.multimedia | 005 | — | cds_onPropertyChangedEvent | MEASURED |
| 10 | RHMI | Sim-Lifecycle | nur 7T | Sim-Modelle | create/initialize | Desk, nicht F20 |

---

## 19. Model Matrix

`hmiState` ist DESCRIPTION, sofern nicht anders markiert. F20-Schreiben ist MEASURED. Sichtbarkeit und Interaktion bleiben UNKNOWN, wenn kein Foto und kein State-Readback vorliegt.

| modelId | hmiState DESCRIPTION | handle | data type MEASURED | known purpose | F20 evidence | source documentation | payload examples | visibility | interaction | status |
|---------|----------------------|--------|--------------------|---------------|--------------|----------------------|------------------|------------|-------------|--------|
| 445 | 24 | 24 | string | Artist | MEASURED 161554 `DIAMANTE` | DESCRIPTION | DIAMANTE | UNKNOWN ohne Foto dieses Laufs | — | MEASURED write |
| 446 | 24 | 24 | string | Album | MEASURED `Like a Prayer` | DESCRIPTION | Like a Prayer | UNKNOWN | — | MEASURED write |
| 447 | 24 | 24 | string | Titel | MEASURED `Like a Prayer` | DESCRIPTION | Like a Prayer | UNKNOWN | — | MEASURED write |
| 456 | 24 | 24 | resourceData | Cover | MEASURED JPEG 320×320 | DESCRIPTION | 11758–16700 B | UNKNOWN ohne Foto | — | MEASURED bytes |
| 458 | 24 | 24 | dataTable + PNG | Playlist/Toolbar-Zeile | MEASURED | DESCRIPTION | PNG 65×51 | UNKNOWN | — | MEASURED write |
| 515 | 11 | 24 | dataTable | App-Zeilen | MEASURED Audible/Spotify | DESCRIPTION AppSwitcher | 3 Spalten | UNKNOWN | action 272 INFERENCE | MEASURED write; AM-Identität INFERENCE |
| 530 | 12 | 24 | dataTable | Queue | MEASURED 161554 | DESCRIPTION | Queue-Texte im Spotify-Bericht | UNKNOWN | — | MEASURED write |
| 535 | IC playlist | 24 | dataTable | EntICPlaylist-Daten | MEASURED write | DESCRIPTION IC | Tabelle 16:16:16 | IC-Wirkung UNKNOWN | — | MEASURED write, IC UNKNOWN |
| 536 | IC use case | 24 | string | useCase | MEASURED `EntICPlaylist` | DESCRIPTION | EntICPlaylist | UNKNOWN | — | MEASURED write |
| 540 | IC text | 24 | string | IC-Text | MEASURED `Like a Prayer` | DESCRIPTION | Like a Prayer | Kombi UNKNOWN | — | MEASURED write |
| 570 | 18 | 24 | dataTable + PNG | Custom Actions | MEASURED write 161554/005 | DESCRIPTION State 18 | 6 Zeilen, 48×48 PNG | UNKNOWN | action 334 MEASURED, Wirkung UNKNOWN | F20 effect UNKNOWN |
| 511 | Mirror-Shell / auch State-11-Titel in ID5-DESCRIPTION | 26 | int 0 | unklar | MEASURED | ID5 nennt 511 als Titelmodell von State 11; Mirror-Rolle nicht daraus ableiten | 0 | UNKNOWN | — | MEASURED write, Zweck UNKNOWN |
| 512 | — | 26 | string | Permission-Text | MEASURED | App-String | Grant mirroring permission | UNKNOWN | — | MEASURED write |
| 513 | — | 26 | string | Not-ready-Text | MEASURED | App-String | Screen mirroring not ready | UNKNOWN | — | MEASURED write |
| 521 | State 11 Liste laut DESCRIPTION | 26 in 143542 | resourceId 122 | unklar | MEASURED | DESCRIPTION | imageId 122 | UNKNOWN | — | MEASURED write, Zweck UNKNOWN |
| 531 | FullImage / historische Mirror-Doku | — | — | nicht F20-belegt | nicht geschrieben | SOURCE-DOCUMENTATION | — | UNKNOWN | — | UNKNOWN / F20-NOT-PROVEN |
| 563 | — | 26 | resourceId | Icon | MEASURED imageId 122 | — | 122 | UNKNOWN | — | MEASURED write |
| 636 | multimediaInfo | — | — | Multimedia-Info | nicht geschrieben | DESCRIPTION event 7 | — | UNKNOWN | — | SOURCE-DOCUMENTATION |
| 637 | multimediaInfo | — | — | Multimedia-Info | nicht geschrieben | DESCRIPTION event 7 | — | UNKNOWN | — | SOURCE-DOCUMENTATION |
| 638 | statusbar | — | — | Statuszeile | nicht geschrieben | DESCRIPTION event 8 | — | UNKNOWN | — | SOURCE-DOCUMENTATION |
| 643 | notification icon | — | — | Now-playing-Icon | nicht geschrieben | DESCRIPTION event 4 | — | UNKNOWN | — | SOURCE-DOCUMENTATION |

Weitere geschriebene Handle-24-Modelle (338, 444, 451, 452, 454, 455, 459, 462, 464–475, 524–526, 546, 549, 551, 554, 556, 653–655, 172, 302) sind als Writes MEASURED. Ihre DESCRIPTION-Rolle steht in `ID5-DESCRIPTION-MAP.md`. Diese Karte erklärt unbekannte IDs nicht künstlich.

Popup event 1/5, statusbar event 8, multimediaInfo event 7, instrumentCluster: SOURCE-DOCUMENTATION / HYPOTHESIS. In den 30.12.-F20-Captures nicht als diese Event-IDs gemessen. Die Writes auf 535/536/540 sind MEASURED; die Kombi-Wirkung ist UNKNOWN.

---

## 20. Evidence Graph

```text
CAP-20261230-161554
        ↓
rhmi_setData
        ↓
handle 24 / model 456
        ↓
320×320 JPEG, 11758 B, sha256 53bfc9c1…
        ↓
BINARY_PAYLOAD
        ↓
F20-MEASURED
        ↓
Music cover bytes on wire
        ↓
A-2026-198 logger.binary_payload = MEASURED
```

```text
CAP-20261230-161427
        ↓
CDS visibleContext 50062 / Screen Mirroring / appType 4
        ↓
handle 26
        ↓
setData 511 / 513 / 512 / 563
        ↓
result=ok
        ↓
NO FRAME PAYLOAD, frameStats.frames=0, model 531 absent
        ↓
Mirror control shell = MEASURED
        ↓
Actual mirror transport = UNKNOWN
        ↓
capability aaidrive.mirror.frame.transport bleibt UNKNOWN
```

```text
CAP-20261230-161554
        ↓
actionId 329, arg key 1 = 5,4,3,2,1
        ↓
rhmi_ackActionEvent success false,false,false,false,true
        ↓
result=ok
        ↓
targetModel/targetState fehlen
        ↓
E22 ACK semantics = UNKNOWN
```

```text
CAP 005
        ↓
av_requestConnection ENTERTAINMENT handle 1
        ↓
av_connectionGranted + av_playerStateChanged PLAY
        ↓
MEASURED in 005
        ↓
161554 same day, Spotify MediaSession, 0 AV events
        ↓
Spotify-AV-Regel bleibt UNKNOWN
```

---

## 21. Contradictions

| Frühere Aussage | Neue Evidenz | Bewertung |
|-----------------|--------------|-----------|
| 570 sichtbar in State 24 | DESCRIPTION bindet 570 an State 18; 161554 schreibt 570, ohne State-Readback | REJECTED / CONTAMINATED |
| Handle 26 fehlt | 161427/143542 setData; 161554 118× triggerEvent auf Handle 26 | REJECTED |
| Logger kann keine Binary Payloads | 161554: 194 BINARY_PAYLOAD, 16 unique hashes | REJECTED |
| Model 531 = F20 Mirror | 0× Modell 531 in den F20-Captures | UNKNOWN |
| ACK success=true = State change | targetModel/targetState fehlen; 329 gemischt | UNKNOWN |
| result=ok = HU hat Mirror oder Frames akzeptiert | 161427 result=ok bei frameStats.frames=0 | REJECTED |
| Fehlende Mirror-IMAGEDATA = Mirror kaputt | Logger kann Musik-Binaries; Mirror-Fenster zeigt nur Permission-Shell | REJECTED |
| Spotify nutzt nie AV | 005 hat AV; 161554 hat 0 AV | REJECTED |
| 512/513 sind HU-Fehlermeldungen | Strings kommen als App-`setData` | INFERENCE, App-Ursprung |
| `spotifyExcludedFromAm` kippt erst ~16:17:46 | Rohdaten seq 114, 16:16:14Z | REJECTED; Spotify-Bericht inzwischen auf 16:16:14 korrigiert |
| labdbg 161554 setProperty betrifft Mirror Handle 26 | 161554 setProperty liegt auf Handle 24; Handle 26 setProperty liegt in 143542 | REJECTED für 161554; Protokollnotiz war falsch zugeordnet |
| 7T-Mirror-Capture ist F20-Evidenz | 7T major 4, localhost 4004, Kommentar sim | REJECTED |
| Fehlender `rhmi_create` = Create hat nicht stattgefunden | Fenster starten mid-session | REJECTED; korrekt ist NOT CAPTURED |
| 515 = bewiesene AM-App-Liste | Spotify in 515 ohne am_registerApp; registered bleibt Audible | INFERENCE, nicht MEASURED |

Rohdaten haben Vorrang. Der Spotify-Bericht auf main nennt 16:16:14 bereits korrekt. Die Protokollreferenz zu setProperty/Handle 26 wird mit dieser Lieferung korrigiert.

---

## 22. Unknowns

- Wo die tatsächlichen Screen-Mirror-Frames laufen. P0-1.
- Welche targetModel/targetState-Kette die ACK-Semantik erzeugt. P0-2.
- Was State 18 und Modell 570 auf dem F20 tatsächlich bewirken. P0-3.
- HU-Wirkung von Property 3 VISIBLE und Property 6 LIST_COLUMNWIDTH.
- Bedeutung von Property 8 und 22.
- Bedeutung von HMI-Parametern 4, 5, 6.
- Ob Modell 515 die AM-Liste ist.
- Ob und wann Spotify AV nutzt.
- MediaSession playback state in diesen Captures.
- observedState der HU während der Fenster.
- Kombi-Wirkung der Writes auf 535/536/540.
- Popup, Statusbar, MultimediaInfo, Events 659–661.
- BCL/RFCOMM/Watchdog/SAS innerhalb der 30.12.-Fenster.
- Ob 161427 jemals MediaProjection hatte.
- Modellzweck von 511 und 521 auf Handle 26.
- `av_requestContext` und `am_onAppEvent` in diesen Fenstern.

---

## 23. Recommended Experiments

### P0-1 MIRROR-FRAME-CAPTURE

Frage: Wo laufen die tatsächlichen Screen-Mirror-Frames?

Capture vor HU-Navigation starten, labdbg ≥ `252342d`, `mirrorPolicy=ALL`. Telefon zeigt Muster A→B→C. Operator bestätigt sichtbares Spiegelbild mit Zeitstempel. Danach prüfen: CDS 50062, Handle 26, `BINARY_PAYLOAD` oder anderer Frame-Kanal, mindestens zwei Hashes korreliert zu A/B/C. Fehlen Frames bei sichtbarem HU-Bild: Transport außerhalb des beobachteten RHMI-Pfads, nicht „Mirror kaputt“.

### P0-2 E22-ACK-TARGET

Frage: Welche targetModel/targetState-Kette erzeugt die ACK-Semantik?

Basic-Debug-RPC oder instrumentierter labdbg-Pfad. actionId 329 mit Capture. Loggen: ACK-Phase, folgendes setData, CDS, HU-Foto. success allein reicht nicht.

### P0-3 STATE18-570-VERIFY

Frage: Was bewirken State 18 und Modell 570 auf dem F20?

State 18 vor 570-`setData` herstellen. Layout mit CustomActions-Referenz vergleichen. Nicht aus labdbg-Musikcaptures ableiten.

### P1

VISIBLE-PROPERTY, LISTINDEX, focusEvent, Selection, 515/AM, Statusbar, MultimediaInfo, Popup, Instrument Cluster. Jeweils Wire plus HU-Foto. Capability Map nicht aus Negativfenstern hochstufen.

---

## 24. Zeitliche Korrelation

Wiederholte Fortschritts-Ticks und doppelte CDS-Zeilen sind verdichtet. Die Reihenfolge folgt `sequenceId` und `ts`.

### 24.1 Mirror 161427

| Zeit | Layer | Handle | Kommando/Event | Parameter | Ergebnis | Klassifikation | Interpretation |
|------|-------|--------|----------------|-----------|----------|----------------|----------------|
| 16:14:27 | Capture | — | CAPTURE_START | — | — | MEASURED | Fensterbeginn, Session läuft bereits |
| 16:14:33 | CDS | 6/7 | hmi.graphicalContext | visibleContext=20, Media/Radio, appType=1 | — | MEASURED | HU-Kontext vor Mirror |
| 16:14:34 | AM | — | am_sync | registered=Audible, exclusion=false | — | MEASURED | Discovery |
| 16:14:37 | CDS | 6/7 | hmi.graphicalContext | visibleContext=50062, Screen Mirroring, appType=4 | — | MEASURED | Mirror-Kontext |
| 16:14:37 | RHMI | 26 | rhmi_triggerEvent | event 1, {0:false} | ok | MEASURED | Shell-Trigger |
| 16:14:37 | RHMI | 26 | rhmi_setData | model 511 = 0 | ok | MEASURED | Wire-Write |
| 16:14:37 | RHMI | 26 | rhmi_setData | model 513 = Screen mirroring not ready | ok | MEASURED | App-Text |
| 16:14:38 | RHMI | 26 | rhmi_setData | model 512 = Grant mirroring permission | ok | MEASURED | App-Text |
| 16:14:38 | RHMI | 26 | rhmi_setData | model 563 = imageId 122 | ok | MEASURED | Resource, kein Frame |
| 16:14:38 | RHMI | 26 | rhmi_triggerEvent | event 3 | ok | MEASURED | zweiter Event-Typ |
| 16:15:05 | Capture | — | CAPTURE_STOP | frames=0 | — | MEASURED | kein Frame im Fenster |

### 24.2 Spotify 161554

| Zeit | Layer | Handle | Kommando/Event | Parameter | Ergebnis | Klassifikation | Interpretation |
|------|-------|--------|----------------|-----------|----------|----------------|----------------|
| 16:15:54 | AM | — | am_sync | Audible, exclusion=false | — | MEASURED | Startzustand |
| 16:15:58 | RHMI | 24 | onActionEvent / ACK | action 336, success true | ok | MEASURED | Interaktion |
| 16:15:58 | CDS | 6/7 | hmi.graphicalContext | 50017 Apps | — | MEASURED | Kontext |
| 16:15:58 | RHMI | 24 | setData | model 515 = Audible | async | MEASURED | eine Listenzeile |
| 16:15:58 | MediaSession | — | media_sessions | Audible | — | MEASURED | noch kein Spotify |
| 16:16:12 | CDS | 6/7 | hmi.graphicalContext | 20 Media/Radio | — | MEASURED | Kontextwechsel |
| 16:16:14 | RHMI | 24 | onActionEvent | 336, dann 272 index 0 | ACK ok | MEASURED | Listenwahl |
| 16:16:14 | MediaSession | — | media_sessions | Spotify + Audible | — | MEASURED | Spotify-Session |
| 16:16:14 | AM | — | am_sync | exclusion=true, registered=Audible | — | MEASURED | Exclusion kippt hier |
| 16:16:14 | RHMI | 24 | setData | 515 = Audible + Spotify | async | MEASURED | zweite Zeile |
| 16:16:14 | App | — | spotify_connect_failed | — | — | MEASURED | nicht Etch-Audio |
| 16:16:14 | RHMI | 24 | setData | 445 DIAMANTE, 446 Like a Prayer | async | MEASURED | Metadaten |
| 16:16:15 | RHMI | 24 | setData | 447 Like a Prayer; 456 JPEG 320×320 | async | MEASURED | Titel und Cover-Bytes |
| 16:16:16 | CDS | 6/7 | hmi.graphicalContext | 50013 | — | MEASURED | Kontext nach Spotify-Daten |
| 16:16:16 | RHMI | 24 | setData | 444 Spotify; 535 Tabelle; 536 EntICPlaylist | async | MEASURED | Shell plus IC-Write |
| 16:16:43 | RHMI | 24 | setProperty | component 70, property 6, 57,0,10,* | async | MEASURED | Spaltenbreite gesendet |
| 16:17:02 | RHMI | 24 | setData | 570, 6 Aktionszeilen | async | MEASURED | Write, Sichtbarkeit UNKNOWN |
| 16:17:06 | RHMI | 24 | action 329 / ACK | index 5, success false | ok | MEASURED | ACK ohne Target |
| 16:17:13 | RHMI | 24 | action 329 / ACK | index 1, success true | ok | MEASURED | success ≠ State-Beweis |
| 16:18:16 | Capture | — | CAPTURE_STOP | 194 BINARY_PAYLOAD | — | MEASURED | Logger-Positivkontrolle |

### 24.3 AV 005

| Zeit | Layer | Handle | Kommando/Event | Parameter | Ergebnis | Klassifikation | Interpretation |
|------|-------|--------|----------------|-----------|----------|----------------|----------------|
| 14:28:24 | MediaSession | — | media_sessions | Spotify | — | MEASURED | Session vor AV |
| 14:28:35 | CDS | 3 | entertainment.multimedia | They Don't Care About Us | — | MEASURED | CDS-Titel |
| 14:29:06 | RHMI | 24 | onActionEvent | — | ACK folgt | MEASURED | Aktion vor AV |
| 14:29:06 | AV | 1 | av_requestConnection | ENTERTAINMENT | — | MEASURED | AV-Anforderung |
| 14:29:07 | CDS | 3 | entertainment.multimedia | Titel/Artist leer | — | MEASURED | paralleler CDS-Wechsel |
| 14:29:07 | AV | 1 | av_requestPlayerState | PLAY | — | MEASURED | Play-Anforderung |
| 14:29:07 | AV | 1 | av_connectionGranted | ENTERTAINMENT | — | MEASURED | Grant |
| 14:29:07 | AV | 1 | av_playerStateChanged | PLAY | — | MEASURED | PLAY gemeldet |

---

## 25. Sequenzdiagramme

### Diagramm B1 — Mirror-Permission-Fenster 161427

```mermaid
sequenceDiagram
    participant U as User
    participant A as AAIdrive labdbg
    participant E as Etch
    participant C as CDS
    participant H as F20 HU

    Note over A,H: Session bereits aktiv. create/initialize NOT CAPTURED
    H-->>C: graphicalContext 20 Media/Radio
    C-->>A: CDS event
    U->>H: Mirror-Menü öffnen
    H-->>C: visibleContext 50062 Screen Mirroring appType 4
    C-->>A: CDS event
    A->>E: rhmi_triggerEvent handle 26 event 1
    E-->>A: result ok
    A->>E: setData 26/511 = 0
    E-->>A: result ok
    A->>E: setData 26/513 Screen mirroring not ready
    E-->>A: result ok
    A->>E: setData 26/512 Grant mirroring permission
    E-->>A: result ok
    A->>E: setData 26/563 imageId 122
    E-->>A: result ok
    A->>E: rhmi_triggerEvent handle 26 event 3
    E-->>A: result ok
    Note over A,H: Kein BINARY_PAYLOAD. Frame-Transport UNKNOWN
```

### Diagramm B2 — Spotify-Eintritt 161554

```mermaid
sequenceDiagram
    participant MS as MediaSession
    participant A as AAIdrive labdbg
    participant AM as AM
    participant E as Etch
    participant R as RHMI handle 24
    participant C as CDS
    participant H as F20 HU

    AM-->>A: am_sync Audible exclusion false
    H-->>R: action 336
    R-->>A: onActionEvent
    A->>E: ackActionEvent 336 success true
    E-->>A: result ok
    H-->>C: context 50017 Apps
    A->>E: setData 24/515 Audible
    MS-->>A: media_sessions Audible
    H-->>C: context 20 Media/Radio
    H-->>R: action 272 index 0
    MS-->>A: media_sessions Spotify + Audible
    AM-->>A: am_sync exclusion true registered Audible
    A->>E: setData 24/515 Audible + Spotify
    A->>E: setData 445/446/447
    A->>E: setData 456 JPEG 320x320
    H-->>C: context 50013
    Note over A,H: 0 AV events in this window
```

### Diagramm B3 — AV in 005

```mermaid
sequenceDiagram
    participant MS as MediaSession
    participant A as AAIdrive labdbg
    participant AV as AV
    participant H as F20 HU

    MS-->>A: com.spotify.music
    A->>AV: av_requestConnection handle 1 ENTERTAINMENT
    AV->>H: AV request
    A->>AV: av_requestPlayerState PLAY
    H-->>AV: av_connectionGranted
    H-->>AV: av_playerStateChanged PLAY
    AV-->>A: granted / PLAY
```

### Diagramm B4 — Action 329

```mermaid
sequenceDiagram
    participant H as F20 HU
    participant R as RHMI
    participant A as AAIdrive labdbg
    participant E as Etch

    H->>R: onActionEvent 329 arg key1=5
    R->>A: action
    A->>E: ackActionEvent 329 confirmId 1 success false
    E-->>A: result ok
    H->>R: onActionEvent 329 arg key1=1
    R->>A: action
    A->>E: ackActionEvent 329 success true
    E-->>A: result ok
    Note over A,H: targetModel/targetState NOT CAPTURED. HU state UNKNOWN
```

---

## 26. Flowchart

### Diagramm C-Entscheidung

```mermaid
flowchart TD
  START[Capture-Zeile] --> CONN{Etch-Antwort oder laufende Session?}
  CONN -->|nein| UNK1[UNKNOWN / reconnect]
  CONN -->|ja| LAYER{Layer}
  LAYER --> CDS[CDS graphicalContext]
  LAYER --> AM[AM sync oder register]
  LAYER --> AV[AV nur wenn im Fenster]
  LAYER --> RHMI[RHMI handle]
  RHMI --> H24{Handle}
  H24 -->|24| MUSIC[Musikmodelle]
  H24 -->|26| MIRROR[Mirror-Shell]
  H24 -->|anderes| CLASS[klassifizieren]
  MUSIC --> WIRE{Wire result}
  MIRROR --> WIRE
  WIRE -->|ok oder async ohne Fehler| SEM{HU-Wirkung separat belegt?}
  WIRE -->|Fehler| ERR[Wire-Fehler]
  SEM -->|Foto CDS oder Readback| MEAS[MEASURED semantic]
  SEM -->|nur Kommando| UNK2[UNKNOWN semantic]
  MIRROR --> FRAME{Frame-Bytes im Fenster?}
  FRAME -->|nein| NF[ACTUAL MIRROR FRAME TRANSPORT NOT OBSERVED]
```

### Diagramm C — RHMI State / Data / Action

```mermaid
stateDiagram-v2
    [*] --> SessionAlreadyUp: F20 capture start
    SessionAlreadyUp --> LifecycleNotCaptured: create resource initialize NOT CAPTURED
    LifecycleNotCaptured --> DataPlane: setData setProperty triggerEvent MEASURED
    DataPlane --> ActionIn: onActionEvent MEASURED
    ActionIn --> AckSent: ackActionEvent MEASURED
    AckSent --> ObservedUnknown: observedState UNKNOWN
    DataPlane --> HmiEvent: onHmiEvent param 23 MEASURED
    HmiEvent --> VisibilityUnknown: VISIBLE name is documentation
    ObservedUnknown --> [*]: disconnect or capture stop
```

`requestedState` und `observedState` bleiben getrennt. Ein ACK oder ein `setData` setzt observedState nicht.

---

## 27. Simulator-Mindestumfang

Ein Simulator, der diesen beobachteten Ablauf nachbildet, braucht mindestens:

- Etch-RPC `ver_getVersion` mit 5.3.0 für das F20-Profil. 7T major 4 ist ein anderes Profil.
- CDS `hmi.graphicalContext` mit den gemessenen Kontexten 20, 50017, 50013, 50062.
- RHMI Handle 24: setData für 445/446/447/456/458/515, ACK-Pfad, HMI-Events.
- RHMI Handle 26: setData 511/512/513/563, triggerEvent 1 und 3, optional setProperty 3.
- AM: `am_sync` mit registered und `spotifyExcludedFromAm`; `am_registerApp` für YouTube/Audible; Spotify ohne Register als beobachteter Fall.
- AV nur als optionaler Pfad, weil 005 ihn zeigt und 161554 ihn nicht zeigt.
- `result=ok` nur als Wire-Antwort, ohne automatische UI-Wirkung.
- Kein Modell 531 als F20-Pflichtmodell.
- Frame-Transport als offenen Kanal, nicht als bewiesenes Handle-26-JPEG.

BCL-Handshake gehört in einen Transport-Simulator. Die 30.12.-App-Captures liefern diese Bytes nicht.

---

## 28. Fehlersuche

| Symptom | Zuerst prüfen | Nicht daraus schließen |
|---------|---------------|------------------------|
| Kein RHMI-Write im Capture | Logger-Fenster, Session schon aktiv, Handle | Lifecycle sei ausgefallen |
| Cover fehlt | Handle 24, Modell 456, BINARY_PAYLOAD, HU-Foto | Mirror-Transport |
| Mirror-Menü ohne Bild | CDS 50062, Handle 26 Texte, dann Frame-Kanal | Mirror sei tot, nur weil 531 fehlt |
| Spotify fehlt in AM | am_sync, media_sessions, 515 | 515 sei die AM-Liste |
| Kein Tonsteuerpfad | AV-Fenster; 161554 hat 0 AV | Spotify nutze nie AV |
| Liste reagiert nicht | actionId, ACK success, targetModel | success=true sei State-Wechsel |
| Element unsichtbar | setProperty 3 ist nur TX | VISIBLE-Kommando sei Sichtbarkeit |
| 570 unklar | State-18-Test | State-24-Foto |

---

## 29. Capability Map

`docs/basic/capability-map.yaml` und `.json` wurden für diese Karte gelesen und nicht geändert.

`aaidrive.mirror.frame.transport` bleibt **UNKNOWN**.  
`mirror.model531.f20` bleibt **UNKNOWN**.  
Keine Capability wurde hochgestuft.

---

## 30. What we now know

Nur FACT / MEASURED.

- Die 30.12.-F20-Rohcaptures stammen von `me.hufman.androidautoidrive.labdbg`.
- F20 `ver_getVersion` antwortet mit major 5, minor 3.
- CDS `visibleContext=50062`, `menuTitle=Screen Mirroring`, `appType=4` in 161427 und 143542.
- Handle 26 schreibt in 161427 die Modelle 511=0, 513, 512, 563=imageId 122, jeweils `result=ok`.
- Handle 26 ist in 161554 mit 118 `triggerEvent` event 1 aktiv, ohne Mirror-`setData`.
- Handle 24 schreibt die Musikmodelle einschließlich 445/446/447 und 456 JPEG 320×320.
- 161554 enthält 194 `BINARY_PAYLOAD`, 16 unique hashes, max 16700 B.
- 161427 enthält 0 Frames und kein Modell 531.
- `spotifyExcludedFromAm` wird in 161554 um 16:16:14Z true; `am_sync.registered` bleibt Audible.
- Spotify erscheint ohne `am_registerApp` in MediaSession und Modell 515.
- 005 enthält AV ENTERTAINMENT, Grant und PLAY. 161554 enthält 0 AV-Events.
- actionId 329 in 161554: 4× ACK success false, 1× true.
- `rhmi_setProperty` ist auf dem Draht: Handle 26 Property 3 in 143542, Handle 24 Properties 1/2/3/6/8/22 in 161554.
- Modell 570 wird in 161554 als 6×3-Tabelle geschrieben.
- `rhmi_create` / `checkResource` / `setResource` / `initialize` / `setState` sind in den F20-Fenstern nicht enthalten.

## 31. What we strongly suspect

Nur INFERENCE.

- 512/513 sind App-Texte der Mirror-Permission-UI.
- MediaSession Spotify speist die RHMI-Metadaten 445–447 und das Cover 456.
- Modell 515 verhält sich wie eine App-Quellenliste, ohne AM-Identität zu beweisen.
- Key 1 der Action-Args ist der Listenindex.
- Fehlende Mirror-Frames können Logger-Lücke oder ein anderer Transport sein.
- CDS 50013 nach den Spotify-Writes gehört zur geöffneten Spotify-Ansicht.

## 32. What remains unknown

- Mirror-Frame-Transport.
- ACK-Target-Semantik.
- F20-Wirkung von State 18 / Modell 570.
- HU-Wirkung der Properties.
- 515 als AM-Liste.
- Spotify-AV-Regel.
- observedState, Kombi, Popup, Statusbar, MultimediaInfo.
- BCL-Parameter innerhalb dieser Fenster.

## 33. What was rejected

- Handle 26 fehle.
- Der Logger könne keine Binärpayloads.
- Modell 531 sei der F20-Mirror-Beweis.
- 570 sei durch State-24-Läufe als sichtbar belegt.
- `result=ok` beweise HU-Wirkung.
- Fehlende Mirror-Bytes bewiesen ein kaputtes Mirror.
- Spotify nutze nie AV.
- `spotifyExcludedFromAm` kippe erst gegen 16:17:46.
- 161554-`setProperty` liege auf Mirror Handle 26.
- 7T-Captures seien F20-Feldbeweis.
- Fehlender Create im Mid-Session-Capture bedeute, Create sei nicht gelaufen.

## 34. What should be tested next

1. P0-1 MIRROR-FRAME-CAPTURE mit sichtbarem A/B/C und Hash-Korrelation.
2. P0-2 E22-ACK-TARGET mit targetModel/targetState und HU-Beobachtung.
3. P0-3 STATE18-570-VERIFY auf dem Basic-Pfad.
4. P1 VISIBLE, LISTINDEX, 515/AM, Kombi/Status/Popup.

---

## 35. Change / Finding Report

Code wurde nicht geändert. Zwei Dokumentationsstellen waren durch Rohdaten falsch bzw. zu korrigieren.

### Finding 1 — setProperty-Handle in der Protokollreferenz

| Feld | Inhalt |
|------|--------|
| Finding | `RHMI-PROTOCOL-REFERENCES.md` ordnete labdbg-161554-`setProperty` dem Mirror Handle 26 zu. |
| Evidence | 161554: alle `rhmi_setProperty` auf Handle 24. Handle 26 Property 3 liegt in 143542, `result=ok`. 161427 hat kein setProperty. |
| Current implementation | Doku-Satz, kein Parser. |
| Problem | Falsche Handle-Zuordnung vermischt Musik-Shell und Mirror-Shell. |
| Recommended change | Satz auf die Rohcaptures korrigieren. In dieser Lieferung umgesetzt. |
| Risk | gering |
| Required field test | keiner für die Korrektur; VISIBLE-Wirkung bleibt P1 |
| Evidence classification | MEASURED |

### Finding 2 — ACK und Action ohne Target-Felder

| Feld | Inhalt |
|------|--------|
| Finding | `rhmi_onActionEvent` und `rhmi_ackActionEvent` tragen actionId, confirmId, success und Action-Args. targetModel/targetState fehlen. |
| Evidence | 161554 action 329, ACK-Args `(24, 329, 1, success)`. |
| Current implementation | labdbg-Journal; Basic-Observed-State-Machine trennt ACK_SENT bereits von HU-Wirkung. |
| Problem | Ein Simulator oder eine Auswertung kann aus success=true keinen State-Wechsel ableiten. |
| Recommended change | Logger um targetModel/targetState erweitern, falls die App sie setzt. Keine spekulative Semantik implementieren. |
| Risk | mittel, wenn Auswertungen success als Erfolg lesen |
| Required field test | P0-2 |
| Evidence classification | MEASURED für das Fehlen der Felder; UNKNOWN für die Semantik |

### Finding 3 — Async-setData ohne Wire-Result

| Feld | Inhalt |
|------|--------|
| Finding | 161554 `RHMI_DATA` hat 1535× kein `result`. `result=ok` steht an sync ACK, sync trigger und in 161427 an sync setData. |
| Evidence | capture.jsonl Layer `ASYNC_BG` vs `PROXY_SYNC`. |
| Current implementation | Logger schreibt Result nur auf dem Sync-Pfad. |
| Problem | „alle setData result=ok“ ist für die Musik-Shell nicht aus dem Log belegbar. |
| Recommended change | Async-Completion oder Exception explizit journalisieren. |
| Risk | mittel für Transportfehler-Suche |
| Required field test | Capture mit absichtlich unterbrochener Session |
| Evidence classification | MEASURED |

### Finding 4 — HMI-Event ohne eventId im Detail

| Feld | Inhalt |
|------|--------|
| Finding | `rhmi_onHmiEvent` speichert die Parametermap, nicht die Event-ID 11. |
| Evidence | 161554 keys 23, 4, 5, 6; eventId im Detail leer. |
| Current implementation | Detail-Flattening unvollständig. |
| Problem | VISIBLE-Korrelation braucht die Event-ID. |
| Recommended change | eventId und Komponentenbezug in `RHMI_EVENT` schreiben. |
| Risk | gering bis mittel |
| Required field test | P1 VISIBLE |
| Evidence classification | MEASURED |

### Finding 5 — Transport unterhalb Etch fehlt im App-Capture

| Feld | Inhalt |
|------|--------|
| Finding | F20-Fenster enthalten keine BCL-, RFCOMM-, Handshake- oder Watchdog-Zeilen. |
| Evidence | Token-Suche 0; `source=etch` nur als RPC-Journal. |
| Current implementation | labdbg sieht den localhost-Etch-Pfad. |
| Problem | Transportfehler sind in diesen Captures nicht von RHMI-Fehlern unterscheidbar. |
| Recommended change | Optionaler BCL-Mitschnitt außerhalb der App, getrennt vom RHMI-Journal. |
| Risk | gering, wenn die Lücke dokumentiert bleibt |
| Required field test | paralleler Transport-Capture |
| Evidence classification | NOT CAPTURED |

### Finding 6 — 161554 Integrität

| Feld | Inhalt |
|------|--------|
| Finding | `integrityStatus=CAPTURE_ARTIFACT_REFERENCE_BUG`. Die 194 `.bin` liegen trotzdem unter `resources/rhmi/`. |
| Evidence | metadata.json und Spotify-Bericht. |
| Current implementation | artifactPath-Präfix fehlerhaft. |
| Problem | Automatische Leser, die nur dem Pfad folgen, finden die Bytes nicht. |
| Recommended change | artifactPath relativ zum Bundle schreiben. |
| Risk | mittel für Offline-Auswertung |
| Required field test | erneuter Capture nach Logger-Fix |
| Evidence classification | MEASURED |

### Finding 7 — 7T-Bundles im Mirror-Ordner

| Feld | Inhalt |
|------|--------|
| Finding | `screen-mirror-captures/` enthält F20-161427 und 7T-Sim-Bundles. |
| Evidence | 7T major 4, `127.0.0.1:4004`, Kommentar `spotify_mirror_sim_v3`. |
| Current implementation | gemeinsamer Ordner. |
| Problem | Ein Ordnername kann Sim-Lifecycle als F20-Lifecycle lesen lassen. |
| Recommended change | Sim-Bundles getrennt halten oder im Index als Desk markieren. |
| Risk | mittel für Evidenzvermischung |
| Required field test | keiner |
| Evidence classification | FACT aus metadata |

Keine spekulative Implementierung von Mirror-Frames, State 18 oder Property-Wirkung.

---

## 36. Abschluss-Checkliste

- [x] Roh-Captures ausgewertet
- [x] Zeitliche Reihenfolge rekonstruiert
- [x] CDS integriert
- [x] RHMI integriert
- [x] AM integriert
- [x] AV integriert
- [x] MediaSession berücksichtigt
- [x] Etch/BCL berücksichtigt
- [x] Handles dokumentiert
- [x] Models dokumentiert
- [x] setData dokumentiert
- [x] setProperty dokumentiert
- [x] setState dokumentiert (NOT CAPTURED)
- [x] triggerEvent dokumentiert
- [x] Action Events dokumentiert
- [x] ACK dokumentiert
- [x] Resource Lifecycle berücksichtigt (NOT CAPTURED)
- [x] Screen Mirroring separat behandelt
- [x] Mirror Frame Transport nicht überinterpretiert
- [x] Model 531 nicht als F20-Fakt dargestellt
- [x] State 18/570 nicht mit State 24 vermischt
- [x] 515 nicht als bewiesene AM-Semantik dargestellt
- [x] spotifyExcludedFromAm=16:16:14Z berücksichtigt
- [x] result=ok nur als Wire-Evidenz behandelt
- [x] BINARY_PAYLOAD Logger-Nachweis berücksichtigt
- [x] UNKNOWN/INFERENCE sichtbar
- [x] Widersprüche dokumentiert
- [x] keine Capability unberechtigt hochgestuft
- [x] keine Security-Artefakte verändert
- [x] iDrive Basic / iDrive Lab / AAIdrive sauber getrennt
- [x] Mermaid-Diagramme erzeugt
- [x] Command Matrix erzeugt
- [x] Handle Matrix erzeugt
- [x] Model Matrix erzeugt
- [x] Evidence Graph erzeugt
- [x] offene P0/P1-Experimente aufgeführt
