# Lab-Ergebnis 2026-12-14 — F20-Fahrt: AAIdrive labdbg + iDriveLab 0.3.35

**Kontext:** Echte Head Unit **BMW 38304** (`D4:36:39:CF:E1:B5`, RFCOMM Kanal **10** beobachtet), Telefon **OnePlus 12** (`CPH2581`, SDK 36). AAIdrive **labdbg** (`untagged-3-f929252-dirty-labdbg`) über **myBMW-Tunnel** `127.0.0.1:4007`. iDriveLab **0.3.35** parallel getestet (erster Versuch fehlgeschlagen, zweiter nach vorherigem App-Start).

**Inbox auf dem Research-Host** (`~/idrive-lab/inbox/`):

| Artefakt | Pfad | Hochgeladen (Host, ~UTC+1) |
|----------|------|----------------------------|
| AAIdrive Lab-Diagnose #1 | `aaidrive-lab-20261214-150421/` | 16:04 |
| AAIdrive Lab-Diagnose #2 | `aaidrive-lab-20261214-151108/` | 16:11 |
| iDriveLab Session (Versuch 1) | `session-20261214-150721/` | 16:08 |
| iDriveLab Session (Versuch 2) | `session-20261214-151452/` | 16:16 |

---

## Kurzfassung

| Komponente | Ergebnis |
|------------|----------|
| **AAIdrive labdbg** | **Erfolgreich:** SAS-Login, RHMI/AM (Musik), 176 Capability-Keys (**F20**, **BMW ID6L**, 800×480), PKCS#7-Wire-Capture, CDS/GPS vom HU. |
| **AAIdrive „Screen Mirroring“** | **Nicht in den Artefakten:** keine `screen-mirror-journal.jsonl`, keine `screen_mirror`/`frame_sent`-Einträge — passt zur gebauten **nomap**-Lab-APK (kein `MapAppService` / VirtualDisplay). |
| **iDriveLab Versuch 1** | **Fehlgeschlagen:** Direktes **RFCOMM** zum F20, BCL bis Etch-OPEN **4004**, danach nur Watchdog — **kein SAS/Etch-App-Traffic**. `SAS_AUTH cert_prepare_failed` / `missing_sas_app_p7b`, Abbruch nach ~30 s. |
| **iDriveLab Versuch 2** | **Teilweise:** **myBMW-Tunnel** `4007` offen (nach App-Fokus), automatischer **`rhmi_getCapabilities`-Ping** → HU-Antwort **`param handle is invalid.`** — erwartbar **ohne vorheriges SAS-Login** auf dem Tunnel; Session `partial`, keine dekodierten Capabilities. |

```mermaid
sequenceDiagram
    participant HU as F20 HU
    participant myBMW as myBMW Proxy
    participant AA as AAIdrive labdbg
    participant IL as iDriveLab

    Note over AA,myBMW: 15:03–15:04Z — AAIdrive OK
    AA->>myBMW: TCP 127.0.0.1:4007
    myBMW->>HU: Etch SAS + RHMI/AM
    AA->>AA: Lab-Diagnose → inbox 150421

    Note over IL,HU: 15:07Z — iDriveLab Versuch 1 FAIL
    IL->>HU: RFCOMM ch10 BCL
    IL->>HU: OPEN Etch 4004
    Note over IL: missing_sas_app_p7b
    HU-->>IL: socket closed

    Note over AA,myBMW: 15:10Z — AAIdrive Session 2
    AA->>myBMW: erneute SAS/RHMI
    AA->>AA: Lab-Diagnose → inbox 151108

    Note over IL,myBMW: 15:14Z — iDriveLab Versuch 2 PARTIAL
    IL->>myBMW: TCP 4007
    IL->>HU: rhmi_getCapabilities (ohne SAS)
    HU-->>IL: param handle is invalid
```

---

## 1. AAIdrive labdbg — Session A (`aaidrive-lab-20261214-150421`)

**Zeitfenster (Journal):** Etch ab `2026-12-14T15:03:08Z`, mehrere parallele Verbindungen auf `127.0.0.1:4007`.

### SAS / Wire

- `sas-wire/`: `bundle-appRaw_bmw.p7b` (6177 B), `bundle-mergedWire_bmw.p7b` (6774 B), `last-wire-bundle.p7b` (8001 B), Challenge 16 B, Sign-Response 512 B.
- Journal: Kontext `installPackage=me.hufman.androidautoidrive.labdbg`, `oemSecurityPackage=me.hufman.androidautoidrive` (Release-OEM für SAS).
- Remoting: `sas_certificate` → `sas_login` erfolgreich protokolliert.

### RHMI / AM

- `rhmi_getCapabilities` / **176** Einträge; Highlights: `vehicle.type=F20`, `hmi.type=BMW ID6L`, `hmi.display-width=800`, `hmi.display-height=480`.
- `rhmi_create` / `rhmi_initialize`, `rhmi_setResourceCached` (Musik DESCRIPTION/IMAGEDB/TEXTDB), zahlreiche `rhmi_setData` (Medienliste/Labels).
- `am_create` / `am_registerApp` (2× Musik-App-Registrierungen im Lauf).
- HU-Callbacks: `rhmi_onHmiEvent` (u. a. `kind=map` auf Music-Widgets), **`cds_onPropertyChangedEvent`** (GPS ~47.98°N, 10.19°E; `navigation.currentPositionDetailedInfo` mit **`error:401`** — CDS-Berechtigung/Scope, nicht Transport).

### Umfang

- `remoting-journal.jsonl`: **147** Zeilen (~32 KiB).
- `rhmi/`: je ein Satz Music-Ressourcen (DESCRIPTION 92 KiB, IMAGEDB 162 KiB).

---

## 2. AAIdrive labdbg — Session B (`aaidrive-lab-20261214-151108`)

**Nutzerangabe:** zweite Fahrt mit „Screen Mirroring“. Upload **16:11** Host-Zeit.

### Was tatsächlich ankam

- **`remoting-journal.jsonl`:** **323** Zeilen (~77 KiB) — **kumulatives** Telefon-Journal (enthält Session A **und** Session B).
- Zweite Car-Phase ab **`2026-12-14T15:10:15Z`**: erneutes `sas_certificate`/`sas_login`, zweites Capability-Snapshot, **doppelte** Music-RHMI-Ressourcen in `resources-index.jsonl` (Timestamps 15:03 und 15:10).
- **`screen-mirror-journal.jsonl`:** **fehlt** im SFTP-Bundle (auf dem Gerät vermutlich leer / nicht angelegt).
- Kein Eintrag `type`/`source` **`screen_mirror`** im Remoting-Journal (Grep über gesamte Datei).

### Interpretation Screen Mirroring

Die am Lab-Host verteilte APK ist **`assembleNomapNonalyticsFullDebug`**. In diesem Flavor gibt es **kein** `gmap`/`mapbox`-`MapAppService`, **kein** `VirtualDisplay` / `FrameUpdater`-Pfad — `LabScreenMirrorLog` wird nur aus Map-Flavor-Code aufgerufen ([`FrameUpdater.kt`](https://github.com/BimmerGestalt/AAIdrive/blob/main/app/src/main/java/me/hufman/androidautoidrive/carapp/maps/FrameUpdater.kt), [`gmap/.../MapAppService.kt`](https://github.com/BimmerGestalt/AAIdrive/tree/main/app/src/gmap)).

Was im Journal **`kind=map`** bei `rhmi_onHmiEvent` bedeutet: **RHMI-Widget-Typ der Musik-Oberfläche**, nicht JPEG-Spiegelung der Handy-Karte.

**Fazit:** HU-Karten-Spiegelung ist mit der **aktuellen nomap-labdbg-APK** nicht messbar. Für den nächsten Feldtest: **`gmapNonalyticsFullDebug`** (oder mapbox) bauen und erneut **Lab-Diagnose senden**.

### Technische Schulden (Lab-Upload)

- `manifest.json` im Bundle verweist noch auf `uploadNote` der ersten Session (`…150421`); `capturedAt` nicht auf Session B aktualisiert — kosmetisch, Auswertung über Journal-Zeitstempel.

---

## 3. iDriveLab — Versuch 1 (`session-20261214-150721`)

| Feld | Wert |
|------|------|
| State | `complete` (15:07:21–15:07:52 Z, ~31 s) |
| Transport | **RFCOMM direkt**, Kanal **10**, Peer **BMW 38304** |
| `packets.bin` | 530 B (nur **BCL**, kein Etch-Payload) |
| Capabilities | leer (`Awaiting _result_rhmi_getCapabilities`) |

**Ablauf (events.jsonl):**

1. `connect_preflight`, ACL, `RFCOMM_OPEN` ch10.
2. BCL: `INIT`, `HANDSHAKE` (v5, buffer 16384), `SELECT_PROTO`, `OPEN` **5001** (Watchdog), `OPEN` **4004** (Etch).
3. Ab dann nur **Watchdog DATA** / `DATA_ACK` — **kein** `sas_certificate`, kein Etch-Remoting.
4. `SAS_AUTH` / `cert_prepare_failed` / **`missing_sas_app_p7b`** (15:07:32 Z).
5. `LINK_FAULT` / `RFCOMM_CLOSED` (15:07:52 Z).

**Ursache (Code, 0.3.35):** Profil **`vehicle-bmw`** verlangt `files/secrets/sas-app.p7b` (Kit-APP aus Connected) und für SAS-Merge **myBMW-Tunnel** (`TCP_ETCH`), nicht rohes RFCOMM-Feld-SAS ([`ConsoleViewModel.kt`](../app/src/main/kotlin/lab/idrive/console/ConsoleViewModel.kt) ~1269–1304).

**Warum „erster Versuch“ scheiterte:** Nicht BT-Reachability — BCL/Etch-Port waren offen — sondern **fehlendes SAS-Material auf dem Telefon** + falscher Transport für F20-SAS-Pfad.

---

## 4. iDriveLab — Versuch 2 (`session-20261214-151452`)

| Feld | Wert |
|------|------|
| State | **`partial`** |
| Transport | **myBMW-Tunnel** `127.0.0.1:4007` |
| `packets.bin` | 116 B |
| Ereignisse | **6** (nur Preflight + ein Etch-Roundtrip) |

**Ablauf:**

1. `tunnel_preflight`, `TCP_TUNNEL_OPEN`.
2. `tunnel_etch_ping` → ausgehend `rhmi_getCapabilities`.
3. Antwort `_result_rhmi_getCapabilities` mit Etch-String **`param handle is invalid.`**

**Warum es sich „besser“ anfühlte:** Tunnel und UI-Phase **CONNECTED** — myBMW-Proxy lief, weil **iDriveLab zuvor geöffnet** war (Foreground / aktive Car-Session von AAIdrive+myBMW). Das ist **kein** vollständiges iDriveLab-Login.

**Warum der Ping fehlschlägt:** `sendTunnelEtchPing()` feuert **`rhmi_getCapabilities` sofort nach TCP-Open**, **ohne** `sas_certificate` → `signChallenge` → `sas_login` auf diesem Etch-Kanal ([`ConsoleViewModel.kt`](../app/src/main/kotlin/lab/idrive/console/ConsoleViewModel.kt) ~1670–1696). Die HU lehnt RPC ohne gültigen Remoting-Handle ab — gleiches Muster wie „Proxy lebt, App-Session noch nicht“.

**Capabilities.json:** unverändert leer.

---

## 5. Vergleich AAIdrive vs iDriveLab (dieser Feldtag)

| Thema | AAIdrive labdbg | iDriveLab 0.3.35 (diese Sessions) |
|-------|-----------------|-----------------------------------|
| Transport zum HU | myBMW localhost **4007** (via Connected) | V1: RFCOMM · V2: Tunnel **4007** |
| SAS / PKCS#7 | Wire-Bundles + Login OK | V1: abgebrochen vor SAS · V2: kein SAS versucht |
| RHMI Capabilities | 176 Keys, F20/ID6L | Keine dekodierte Liste |
| Menü / AM | `am_*`, Music-RHMI | Nicht erreicht |
| Journal-Tiefe | 147–323 RPC-Zeilen | V1: BCL only · V2: 1 Etch-Fehler |

AAIdrive ist auf diesem Tag der **vollständige Referenzpfad** über myBMW. iDriveLab liefert **wertvolle Negativ-/Teilbeweise** für Preflight, SAS-Material und Tunnel-Ping- Semantik.

---

## 6. CDS / GPS (AAIdrive)

- Wiederholte `navigation.GPSPosition` / `GPSExtendedInfo` (ca. 594 m, standing).
- `navigation.currentPositionDetailedInfo` → **`error:401`** — personal CDS nicht freigeschaltet; für SAS/RHMI-Musik nicht blockierend.

---

## 7. Maßnahmen (für nächste Iteration)

Priorität aus den **beobachteten** Daten — Umsetzung bewusst in einem Folgeschritt:

### P0 — iDriveLab am F20

1. **`sas-app.p7b` auf das Telefon** deployen (`files/secrets/sas-app.p7b`, Host-Skript `deploy-sas-app-p7b.sh` / Docs `F20-SAS-APP-P7B.md`).
2. **F20-Workflow in der UI schärfen:** Bei `vehicle-bmw` **myBMW-Tunnel** als Standard; direktes RFCOMM nicht als „Anmelden“-Pfad anbieten, solange `cert_field_transport_blocked` gilt.
3. **Tunnel-Ping vs Erwartung:** Nutzer-Hinweis, dass `param handle is invalid` **nach Tunnel-Open ohne SAS** normal ist; erst **Anmelden** (SAS wie AAIdrive), dann Capabilities/Menü.
4. **Foreground / myBMW:** Beim Connect Preflight prüfen, ob `127.0.0.1:400x` erreichbar ist — sonner Hinweis „myBMW + iDriveLab zuerst öffnen“ (entspricht deinem Zweitversuch).

### P1 — AAIdrive Lab

5. **Screen-Mirror-Feldtest:** Lab-APK als **`gmapNonalyticsFullDebug`** (oder mapbox) bauen/publizieren; erneut fahren; `screen-mirror-journal.jsonl` muss `frame_sent` enthalten. Entwickler-Doku: [RHMI-GRAPHICS-AND-SCREEN-MIRROR-DEVELOPER-GUIDE.md](RHMI-GRAPHICS-AND-SCREEN-MIRROR-DEVELOPER-GUIDE.md).
6. **Journal-Rotation beim Upload:** Nach SFTP `remoting-journal.jsonl` rotieren oder Session-Stamp in Manifest, damit Inbox-Sessions nicht kumulieren.

### P2 — Parallele Apps

7. **SPP-Konkurrenz:** AAIdrive labdbg und iDriveLab RFCOMM nicht parallel am selben F20 erwarten; für iDriveLab-Feldtest nur Tunnel, AAIdrive hält BT über myBMW.

### P3 — Auswertung / Diff

8. **Diff AAIdrive `remoting-journal` vs iDriveLab `packets.jsonl`** sobald iDriveLab SAS+Menü schafft (gleiches HU, gleicher Tag).
9. **CDS 401** optional: Connected-Berechtigungen / personal CDS für Nav-Details (nicht für Musik-Parität P0).

---

## 8. Reproduktion / Pfade

```bash
# Inbox (Research-Host)
ls -la ~/idrive-lab/inbox/aaidrive-lab-20261214-150421
ls -la ~/idrive-lab/inbox/aaidrive-lab-20261214-151108
ls -la ~/idrive-lab/inbox/session-20261214-150721
ls -la ~/idrive-lab/inbox/session-20261214-151452

# AAIdrive RPC-Zählung
rg -o '"method":"[^"]+"' ~/idrive-lab/inbox/aaidrive-lab-20261214-151108/remoting-journal.jsonl | sort | uniq -c

# iDriveLab SAS-Fehler Versuch 1
rg 'SAS_AUTH|LINK_FAULT|missing_sas' ~/idrive-lab/inbox/session-20261214-150721/events.jsonl

# iDriveLab Tunnel-Ping Versuch 2
rg 'tunnel_|rhmi_getCapabilities|invalid' ~/idrive-lab/inbox/session-20261214-151452/events.jsonl
```

---

## Verweise

- [LAB-STACK-CAPABILITIES.md](../archive/LAB-STACK-CAPABILITIES.md)
- [F20-FIRST-DRIVE.md](../archive/F20-FIRST-DRIVE.md)
- [F20-SAS-AAIDRIVE-WIRE-PLAN.md](F20-SAS-AAIDRIVE-WIRE-PLAN.md)
- AAIdrive Lab-Diagnose: `LabDiagnosticsCapture`, SFTP `idrive-lab/inbox/aaidrive-lab-*`