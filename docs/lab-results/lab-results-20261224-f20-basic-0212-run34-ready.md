# F20 · iDrive Basic 0.2.12 — E21e: **READY + View** (#34)

**Datum:** 24.12.2026 (22:20–22:22 Ortszeit, Export 22:22)  
**Export (kanonisch):** `~/idrive-lab/inbox/basic-menu/run-1798147329673-34-a2cfbb46-61df-428f-bb8c-772c066a9c10.json`  
**Duplikat-Snapshot:** `run-1798147309486-34-39cf153b-15e1-4e3a-bee9-bb29fb090cc5.json`  
**Normativ:** [RHMI-EVIDENCE](../basic/RHMI-EVIDENCE.md) · [Run #33](lab-results-20261224-f20-basic-0211-run33-ready.md) · [Profil-Matrix](../basic/PROFILE-FIELD-STEERING.md)

**Gerät / Lab:** OnePlus 12 (WLAN `.205` während Debug-Vorabtests); F20-Session mit Tunnel.  
**Debugkanal:** nicht im Export (`launch=NORMAL`); Feldbefund **ohne** Debug-RPC.

---

## 1. Kernaussage (kontrollierter Identitätsvergleich)

**Nicht** „0.2.12 löst alles“, sondern: bei **gleichem ID5-Bytepaket und Spotify-SAS** wie #33 wechselt nur die **AM/RHMI-Identität** von AAIdrive-Musik zu **Basic** — und die HU liefert erneut **READY**, diesmal mit **sichtbarer View und Bedienbarkeit** (Operator + Export).

| Lauf | Build | Profil | `amAppId` / RHMI-`appId` | `actionId` Handler-TX | `rhmiPhase` | Operator (Assistent) |
|------|-------|--------|---------------------------|----------------------|-------------|----------------------|
| **#33** | 0.2.11 | `id5-spotify-music-am` | `me.hufman.androidautoidrive.music` | **-1** | **READY** | VIEW_OPENED=false |
| **#34** | 0.2.12 | `id5-spotify-basic-rhmi` | `lab.idrive.basic` / `lab.idrive.basic.rhmi` | **-1** | **READY** | **VIEW_OPENED=true, CONTROLS_WORK=true** |

**E21e:** `actionId=-1` auf `rhmi_addActionEventHandler` reicht auch unter **`lab.idrive.basic.rhmi.events`** — **FIELD** (#34).

**E21d** (nur Musik-Identität): bleibt durch #31 vs #33 abgesichert; #34 **erweitert** die Aussage auf Basic-Identität, ohne Musik-AM zu mischen.

---

## 2. Run-Metadaten (#34)

| Feld | Wert |
|------|------|
| `number` | 34 |
| `version` | **0.2.12** |
| `launch` | NORMAL |
| `profile` | **id5-spotify-basic-rhmi** |
| `sasAppAsset` | `secrets/sas-app-spotify.p7b` |
| `rhmiMetaAppId` | **lab.idrive.basic.rhmi** |
| `amAppId` | lab.idrive.basic |
| `amEventIdent` | lab.idrive.basic.am |
| `rhmiEventIdent` | lab.idrive.basic.rhmi.events |
| `category` | Multimedia |
| `focusEventId` / `stateId` | 6 / 24 |
| `amPhase` / `rhmiPhase` | REGISTERED / **READY** |
| `amHandle` / `rhmiHandle` | 1 / 21 |
| `presses` | 1 |
| `endReason` | EXPORT_SNAPSHOT |
| Session-Dauer | ~51 s (`startedAtMs` → `endedAtMs`) |
| `droppedEvents` | 0 |
| Ressourcen-SHA | DESCRIPTION `8e1d0b21…`, TEXTDB `075b21ee…`, IMAGEDB `bb927bab…` (ID5-Bundle, identisch #27/#33) |

---

## 3. RHMI-Bootstrap (Schritte)

Alle protokollierten Schritte **OK** bzw. **CACHED**; keine `errors[]`.

| Schritt | Outcome | elapsedMs |
|---------|---------|-----------|
| am_create | OK | 86 |
| am_addAppEventHandler | OK | 81 |
| am_registerApp | OK | 129 |
| rhmi_create | OK | 78 |
| rhmi_checkResource DESCRIPTION | CACHED | 109 |
| rhmi_checkResource TEXTDB | CACHED | 113 |
| rhmi_checkResource IMAGEDB | CACHED | 235 |
| rhmi_initialize | OK | 289 |
| rhmi_addHmiEventHandler | OK | 134 |
| rhmi_addActionEventHandler | OK | 95 |
| rhmi_triggerEvent (nach `am_onAppEvent`) | SENT | 6 |

`rhmi_setResource`: **SKIPPED** (Cache-Hit-Pfad wie #33).

---

## 4. Wire — Handler (#34)

**TX** `rhmi_addActionEventHandler` (requestId **55**):

```text
handle=21
ident=lab.idrive.basic.rhmi.events
actionId=-1
```

**RX** `_result_rhmi_addActionEventHandler`: `resultKind=MISSING`, **bodyLength=28** — gleiches Void-Akzept-Muster wie #33 (`VOID_ACCEPT_28B` in `analysis.handlerReplyMarkers`).

**TX** `rhmi_addHmiEventHandler`: analog #33, ident über Basic-RHMI-Meta (Timeline sequence 29–30).

---

## 5. Öffnen der View (nach READY)

Zeitachse ab HU-Öffnen (Export-Timeline, `sequence` / `offsetMs` seit Session-Start):

| seq | offsetMs | Richtung | Operation | Wesentliche Felder |
|-----|----------|----------|-----------|-------------------|
| 34 | 8307 | RX | `am_onAppEvent` | `handle=1` |
| 35 | 8311 | TX | `rhmi_triggerEvent` | `handle=21`, `eventId=6`, `state=24` |
| 37 | 8373 | RX | `_result_rhmi_triggerEvent` | MISSING, 28 B |
| 38 | 8439 | RX | `rhmi_onHmiEvent` | `eventId=11`, `componentId=24` |
| 39 | 8448 | RX | `rhmi_onHmiEvent` | `eventId=1`, `componentId=24` |
| 40 | 8557 | RX | `rhmi_onActionEvent` | **`actionId=238`** (~170 ms nach HMI-Events) |
| 41–48 | 38476–43740 | RX | `rhmi_onActionEvent` ×8 | Burst nach ~30 s HU-Bedienung (siehe §6) |

Gesamt: **48** Timeline-Einträge, `droppedEvents=0`, `errors=[]`.

`analysis.interaction`: `focusRequestId=56`, `focusSent=true`, `focusReply=OK`, **`ackSent=false`** (kein `rhmi_ackActionEvent` in der Timeline).

---

## 6. `rhmi_onActionEvent` (HU → Basic)

Im Export **kein** `actionId=336` (abweichend von #33, wo 336 dominant war). Beobachtete **actionId**-Werte in #34:

| actionId | Anzahl (Timeline) |
|----------|-------------------|
| 238 | 1 (direkt nach Open) |
| 198, 239, 240, 241, 242, 210, 207 | je 1 (Burst ~38–44 s nach Start) |
| 241 | 2 (wiederholt) |

Basic sendete **kein** `rhmi_ackActionEvent` (`ackSent=false`). Kein Debug-RPC in diesem Lauf.

**Vorsicht:** Die Bedeutung einzelner actionIds ist **nicht** aus diesem Export ableitbar; für E22 müssen gezielte ACK-Versuche (`confirmId`) separat gefahren werden.

---

## 7. Feld-Assistent (Operator)

Werte aus `observations` im Export (nicht aus Debug-RPC):

| Schlüssel | Wert |
|---------|------|
| ENTRY_VISIBLE | true |
| ICON_VISIBLE | true |
| SPINNER | false |
| **VIEW_OPENED** | **true** |
| **CONTROLS_WORK** | **true** |
| `comment` | *(leer)* |

Damit ist #34 nicht nur ein Registrierungs-READY wie #33, sondern ein **sichtbar geöffnetes** ID5-Menü unter Basic-Identität — **ohne** dass Basic einen ACK auf die Action-Events gesendet hat.

---

## 8. Vergleich #33 ↔ #34 (nur dokumentierte Fakten)

| Aspekt | #33 | #34 |
|--------|-----|-----|
| Build | 0.2.11 | 0.2.12 |
| Profil | music-am | basic-rhmi |
| SAS | Spotify | Spotify |
| ID5-SHA | gleich | gleich |
| Handler `actionId` | -1 | -1 |
| READY | ja | ja |
| VIEW_OPENED (Operator) | false | **true** |
| CONTROLS_WORK | false | **true** |
| Dominantes onActionEvent | 336 (2×) | 198–242, kein 336 |
| ACK | nein | nein |

Unterschiede bei **actionId**-Mustern und **View** können HU-Zufall, Session-Cache oder Identitäts-Effekt sein — **keine** alleinige Schlussfolgerung ohne weitere A/B-Läufe.

---

## 9. Nächste Schritte (Priorität)

| Prio | Was | Warum |
|------|-----|--------|
| **P2 / E22** | `rhmi_ackActionEvent` mit **`confirmId=1`** (Desk: AAIdrive; optional Debug-RPC **eigener Run**) | `ackSent=false`; View ist offen, ACK-Pfad ungetestet |
| **Repro** | #34 einmal wiederholen (gleiches Profil, SSH-Senden) | n=1 → Stabilität |
| **Optional** | #33 unter 0.2.12 mit gleicher HU-Session | Build vs. Identität trennen |
| **Debug** | Trace bei Bedarf; **nicht** mit ACK-E22 mischen | Evidenz-Provenance |

---

## 10. Ledger (nach #34)

| ID | Status |
|----|--------|
| **E21d** | **FIELD** (#31 vs #33, Musik-Identität) |
| **E21e** | **FIELD** (#34, Basic-Identität + `actionId=-1`) |
| **E23** | **FIELD** (#33 + #34: READY unter Spotify-ID5) |
| **E24** | **FIELD** (#34: VIEW_OPENED + CONTROLS_WORK unter Basic-ID5) — *neu, siehe RHMI-EVIDENCE* |
| **E22** | **OPEN** (confirmId / ACK; #34 bestätigt weiterhin kein ACK) |

---

## 11. Reproduktion (Kurz)

1. iDrive Basic **0.2.12** Debug, F20 **AUTHENTICATED**, Fahrzeug steht.  
2. Menü → Profil **`E16/E21 Basis · Spotify-SAS…`** (`id5-spotify-basic-rhmi`).  
3. **Menüeintrag anmelden** (Feld-Bestätigung).  
4. Warten **READY** → HU-Eintrag öffnen → Assistent ausfüllen → **Senden · Versuch #34**.

---

## 12. Lab-Kontext (ohne Evidenz für E21e)

Am selben Abend war der **RHMI-Debugkanal** (0.2.12, TCP **18765** auf dem Lab-Telefon **192.168.178.205**) per `debug_hello` in den Modi **RAW_ETCH+VPN** und **RPC+VPN** erreichbar. Der dokumentierte Feldbefund **#34** lief mit `launch=NORMAL` — Registrierung und Menüöffnung **ohne** Injektion über den Debugkanal. Voller RPC-Zugriff setzt einen **geöffneten Kanal + Token** voraus (Volltoken u. a. Logcat `RhmiDebugChannel`, siehe [DEVELOPER-RHMI-DEBUG-CHANNEL](../basic/DEVELOPER-RHMI-DEBUG-CHANNEL.md)).

---

## 13. Export-Provenance

| Feld | Wert |
|------|------|
| Export-Datei | `run-1798147329673-34-a2cfbb46-61df-428f-bb8c-772c066a9c10.json` |
| Größe | ~30 KiB (ein Run in `runs[]`) |
| `endReason` | EXPORT_SNAPSHOT |
| `startedAtMs` / `endedAtMs` | Session ~51,3 s |
| Rohdaten | bleiben unter `~/idrive-lab/inbox/` (nicht im Git-Repo) |