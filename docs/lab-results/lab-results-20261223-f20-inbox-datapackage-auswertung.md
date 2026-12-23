# F20 Felddaten 22.–23.12.2026 — Auswertung AAIdrive labdbg + iDrive Basic

**Zweck:** Auswertung der per SFTP übertragenen Inbox-Daten (ohne iDriveLab-`session-*`-Capture), versioniertes Datenpaket im Repo, damit Du lokal nachrechnen kannst.

**Datenpaket (Repo):** [`docs/examples/f20-field-20261222-23/`](../examples/f20-field-20261222-23/README.md)  
**Host-Inbox (Original):** `~/idrive-lab/inbox/`  
**Erzeugung Paket:** `python3 scripts/export-f20-field-inbox-to-repo.py`

Verwandte Berichte: [22.12. Basic+AAIdrive](lab-results-20261222-f20-basic-tagesauswertung.md), [23.12. AAIdrive Musik](lab-results-20261223-f20-aaidrive-music-deep-analysis.md), [23.12. Kurz kombiniert](lab-results-20261223-f20-combined-tagesauswertung.md).

---

## Kurzfassung

| Spur | Zeitraum | Kernbefund |
|------|----------|------------|
| **iDrive Basic 0.2.6.4** | 22.12. Nachmittag, 11 Läufe (`launch=NORMAL`) | **AM** stabil **REGISTERED**; **eigene RHMI** → `checkResource(DESCRIPTION)` **MISS** → `setResource` **HU_EXCEPTION**; **`am-custom-icon`** sichtbar; **`am-alternative-category`** ohne HU-Eintrag |
| **iDrive Basic 0.2.6.5** | 23.12. Vormittag, 3 Läufe (`launch=F20`, OnePlus 12) | Nur AM-Kontrollprofile; **kein** `basic-vehicle`/ZIP; Exporte **ohne** `endReason` → Status **INCOMPLETE** (Fix **0.2.6.6** `EXPORT_SNAPSHOT` beim Senden) |
| **AAIdrive labdbg** | 22.12. | SAS + **176** Caps **F20**; **86×** `rhmi_setData` am 22.12.; **kein** Musik-`am_registerApp` / **kein** `av_*`; Aktion **336** → leerer Kontext |
| **AAIdrive labdbg** | 23.12. | **Audible/VLC** per **AM**, **AV**-Pfad mit **`av_connectionGranted`**; Aktion **336** **OK**; **`notificationListenerGranted: true`**; **`rhmi_setData` am Fahrtag: 0** im Journal (Cover lief am HU — Logging-Lücke sync-Etch); **63×** `spotify_connect_failed` (OAuth) morgens, Nachmittag-Upload **5×** |

**Transport:** myBMW-Tunnel **`127.0.0.1:4007`**, OEM `de.bmw.connected.mobile20.row`, SAS Wire-Merge-Klasse **6774 B** (SHA-Präfix **`b512116d5a65f0fc`**). Nur **ein** aktiver Fahrzeugclient pro Runde.

---

## 1. Datenbestand

### 1.1 Im Repo (`docs/examples/f20-field-20261222-23/`)

| Artefakt | Anzahl / Größe | Nutzen |
|----------|----------------|--------|
| `basic-menu/run-*.json` | **14** Exporte | Vollständige `idrive.basic.field-runs.v1` inkl. `timeline`/`analysis` |
| `basic-status-redacted/` | Snapshots 21.–22.12. | Verbindungsphase, `menuHu`; **Server-Zugang redigiert** |
| `basic-runs-index.json` | 14 Läufe kompakt | Schneller Überblick RHMI-Kette |
| `basic-compare-all.json` | Maschinenvergleich | `compare-basic-field-runs.py --include-normal` |
| `aaidrive/summaries.json` | **7** Bundles | RPC-Zähler, `last_am_sync`, **kein** Megabyte-Journal |
| `aaidrive/*-timeline-*.json` | Kern-TX/RX | SAS, AM/AV, Aktionen |
| `aaidrive-analyze-host.txt` | Text | `analyze-lab-music-journal.py` |

Volljournale **`remoting-journal.jsonl`** (kumulativ ab 14.12.) bleiben auf dem Host unter `aaidrive-lab-*` (~0,6–1,1 MB pro Upload).

### 1.2 Nur Host-Inbox

- **Basic:** kein separater `session-*`-Baum am 22./23.12. — Wire für Basic = FieldJournal/Senden.
- **AAIdrive:** `rhmi/`, `sas-wire/` in den Bundles (nicht ins Repo kopiert; Größe/Binärdaten).

---

## 2. iDrive Basic — Läufe #1–#14

### 2.1 Übersicht

| # | Version | Launch | Profil | AM | RHMI | Wire (RHMI) | Operator |
|---|---------|--------|--------|----|------|-------------|----------|
| 1 | 0.2.6.4 | NORMAL | basic-vehicle | REGISTERED | FAILED | check **MISS** → set **HU_EXCEPTION** | ENTRY, Spinner |
| 2 | 0.2.6.4 | NORMAL | basic-minimal | REGISTERED | FAILED | wie #1 | wie #1 |
| 3 | 0.2.6.4 | NORMAL | am-only | REGISTERED | OFF | — | ENTRY, Spinner |
| 4 | 0.2.6.4 | NORMAL | am-custom-icon | REGISTERED | OFF | — | ENTRY, **ICON**, Spinner |
| 5–6 | 0.2.6.4 | NORMAL | am-alternative-category | REGISTERED | OFF | — | **kein** ENTRY |
| 7 | 0.2.6.4 | NORMAL | basic-minimal | REGISTERED | FAILED | Wdh. | wie #2 |
| 8 | 0.2.6.4 | NORMAL | basic-static | REGISTERED | FAILED | eigene DESC-SHA | wie #1 |
| 9 | 0.2.6.4 | NORMAL | basic-focus-only | REGISTERED | FAILED | wie #2 | wie #1 |
| 10 | 0.2.6.4 | NORMAL | basic-vehicle | REGISTERED | FAILED | Wdh. | wie #1 |
| 11 | 0.2.6.4 | NORMAL | am-custom-icon | REGISTERED | OFF | — | wie #4 |
| **12** | **0.2.6.5** | **F20** | am-only | REGISTERED | OFF | — | ENTRY, Spinner |
| **13** | **0.2.6.5** | **F20** | am-custom-icon | REGISTERED | OFF | — | ENTRY, ICON, Spinner |
| **14** | **0.2.6.5** | **F20** | am-alternative-category | REGISTERED | OFF | — | **kein** ENTRY |

**Einheitliche RHMI-Blockade (0.2.6.4, Profile mit DESCRIPTION):**

```text
am_create → am_registerApp (lab.idrive.basic)
  → rhmi_create OK
  → rhmi_checkResource(DESCRIPTION) → MISS (false)
  → rhmi_setResource(DESCRIPTION) → HU_EXCEPTION „setResource failed.“
  → (kein rhmi_initialize)
```

Das ist **identisch** zur 22.12.-checkResource-Session und zum Sim-Grün **nicht** widersprüchlich: iDriveSim akzeptiert andere DESCRIPTION-Klassen; der F20 lehnt **lab-eigene** Bundles ab.

### 2.2 Launch-Modus 0.2.6.5 (Läufe #12–#14)

- `launch=F20`, `launchSource=PHONE` — expliziter F20-Feldtest-Pfad.
- `analysis.interaction`: `focusSent=false`, `ackSent=false` — erwartbar ohne RHMI/`basic-vehicle`.
- **`endReason` fehlt** in allen drei Exporten → `compare-basic-field-runs` meldet **INCOMPLETE** / **UNKNOWN**. Ursache: Senden schloss die offene Feld-Session nicht; behoben in **0.2.6.6** durch Snapshot beim Senden.

### 2.3 Diagnose-Snapshots (Basic)

Letzter Nachmittags-Snapshot 22.12.: `basic-status/status-20261222-150235Z.json` (im Paket redigiert): **`AUTHENTICATED`**, App **0.2.6.4**, zuletzt Profil **`am-custom-icon`**, `menuHu.pressCount: 1`, `rhmiPhase: OFF`.

Am 23.12. liegt **kein** zusätzlicher `basic-status`-Upload in der Inbox — nur die drei Menü-Senden-Exporte (#12–#14).

### 2.4 Lokale Auswertung

```bash
# Index lesen
jq '.runs[] | {number, version, launch, profile, rhmiChain, observations}' \
  docs/examples/f20-field-20261222-23/basic-runs-index.json

# Vergleich alle Läufe
python3 scripts/compare-basic-field-runs.py --include-normal \
  docs/examples/f20-field-20261222-23/basic-menu/run-*.json | jq '.profiles | keys'

# Tagesübersicht Host (optional)
python3 scripts/analyze-inbox-f20-day.py --day 2026-12-23 --compare-basic
```

---

## 3. AAIdrive labdbg

### 3.1 Zwei-Tage-Vergleich (`summaries.json`)

| Metrik | 22.12. (`150748`) | 23.12. (`074407`, Filter Tag) |
|--------|-------------------|-------------------------------|
| Events mit `ts` am Tag | 963 | 763 |
| **`rhmi_setData`** am Tag | **86** | **0** |
| **`am_registerApp`** (Tag) | 2 (Google/Alexa-Pfad) | 4 (+ **Audible**, **VLC**) |
| **`av_create` / `av_requestConnection`** | 0 | 1 / 1 |
| **`spotify_connect_failed`** | 0 | **63** |
| **`notificationListenerGranted`** (letztes env) | — | **true** |
| Musik-AM Sync (`spotifyExcludedFromAm`) | — | **true**, `validCount` 3 |

**Interpretation:** Am 23.12. ist der **Medien-Dienstpfad** (AM für Dritt-Apps + AV) erstmals voll sichtbar. Gleichzeitig fehlt im **Tagesjournal** jede `rhmi_setData`-Zeile — obwohl am HU Spotify-Cover lief (Operator). Historische `rhmi_setData` im kumulativen Journal stammen von **14.12.** (`source=rhmi_bg`); am **23.12.** laufen Cover-Updates vermutlich über den **sync-Etch-Pfad**, den `LabRemotingServerProxy` bisher nicht loggte (Fix in AAIdrive, neues labdbg-APK nötig).

### 3.2 Morgen 23.12. — fünf Uploads

| Ordner (CET) | Journal | Rolle |
|--------------|---------|--------|
| `074407` | ~1,0 MB kumulativ | Gesamter Morgen inkl. Archiv; **erste** `am_registerApp` Audible/VLC |
| `074758`–`075019` | Rotation | Kürzere Segmente; viel CDS + `rhmi_onActionEvent` |
| `113523` | ~803 KB | **Nachmittag**; **2324** `cds_onPropertyChangedEvent`; `amRegisterCount=0` am Ende |

Kernsequenz (UTC **07:42:28**, Bundle `074407`, siehe auch `aaidrive/*-timeline-2026-12-23.json`):

1. SAS **6774 B** + Login **512 B** → Caps **176**, **F20**, 800×480  
2. `environment`: Notification-Listener **granted**, Spotify installiert + API-Key  
3. `media_sessions`: Spotify, Audible, VLC  
4. Musik-RHMI: `rhmi_create` → `rhmi_setResourceCached` ×3 → `rhmi_initialize`  
5. `am_registerApp` **Audible**, **VLC**; `music_discovery` / `am_sync`: Spotify **excluded from AM**, `validCount=3`  
6. `av_create`, `av_requestConnection` (Audible) → **`av_connectionGranted`**  
7. `rhmi_onActionEvent` **336** → `rhmi_ackActionEvent` **success**

### 3.3 Nachmittag `113523`

- Weiter **`spotify_connect_failed`** (5× im Tagesfilter dieses Segments) — OAuth/Web-API.  
- **`last_am_sync`**: `amRegisterCount: 0`, `registered: []` — AM-Registrierungen am Ende der Session nicht mehr aktiv (Disconnect/Neustart/Timing).  
- **`id5Playback`**: in `environment` zuletzt **false** (Musikpfad evtl. anderer Client oder Pause).

### 3.4 22.12. — zwei Uploads

| | `150420` | `150748` |
|--|----------|----------|
| `rhmi_setData` (22.12.) | 71 | **86** |
| `rhmi_onActionEvent` | 1 | 1 |
| Screen-Mirror-Journal | **nein** (nur `rhmi_setData` Modell 515 / Kartenpfad) | längere Session, gleiches Muster |

Details: [22.12. Tagesauswertung](lab-results-20261222-f20-basic-tagesauswertung.md) §3.

### 3.5 Lokale Auswertung

```bash
# Repo-Zusammenfassung
jq '.[] | {bundle, eventsOnDay, rhmi_setDataOnDay, last_am_sync}' \
  docs/examples/f20-field-20261222-23/aaidrive/summaries.json

# Volljournal auf dem Host
python3 ~/projects/AAIdrive/scripts/analyze-lab-music-journal.py \
  ~/idrive-lab/inbox/aaidrive-lab-20261223-074407/remoting-journal.jsonl \
  --since 2026-12-23
```

---

## 4. Querbezüge Basic ↔ AAIdrive

| Frage | Basic | AAIdrive |
|-------|-------|----------|
| AM-Eintrag sichtbar? | **ja** (`lab.idrive.basic`, teils Icon) | **ja** für whitelisted Musik-Apps (23.12.) |
| Eigene RHMI-Oberfläche | **nein** (F20 lehnt DESCRIPTION) | **ja** (whitelisted **92 085 B** Musik-DESCRIPTION) |
| HU nach Menütipp | Spinner, `am_onAppEvent` | Spotify-Shell, Cover (23.12.) |
| Sim-Referenz | E10–E12 **OK** auf iDriveSim | — |

**Schluss:** Der F20 behandelt **AAIdrive-Musik-RHMI** und **lab.idrive.basic-RHMI** unterschiedlich — kein Widerspruch, sondern **Freigabe/Whitelist** vs. **eigene Lab-Bundles**.

---

## 5. Offene Punkte und empfohlene Feldfolge

1. **Basic 0.2.6.7** installieren → `basic-vehicle` mit **`launch=F20`**, optional importiertes **`multimedia-reference`** (F20 nur Sichttest; Shell-Demo auf Sim siehe [Multimedia-Shell](../basic/DEVELOPER-MENU-RHMI.md#multimedia-shell-0267)), Aktion **101**, dann **Feldtest beenden** und Senden (vollständiger `endReason` + `interaction`).  
2. **AAIdrive:** labdbg mit **`rhmi_setData`-Proxy-Log** neu bauen; eine Lab-Diagnose **nach** Fahrtende; `rhmi_setData` mit großen Byte-Payloads erwarten.  
3. **Spotify:** OAuth in AAIdrive **Musik → Berechtigungen** (HU-Suche).  
4. Nach nächster Session: `python3 scripts/export-f20-field-inbox-to-repo.py` erneut ausführen oder Tagesanalyse `analyze-inbox-f20-day.py`.

---

## 6. Reproduzierbarkeit

| Schritt | Befehl |
|---------|--------|
| Paket aktualisieren | `python3 scripts/export-f20-field-inbox-to-repo.py` |
| Basic vergleichen | `scripts/compare-basic-field-runs.py` |
| Inbox-Tag | `scripts/analyze-inbox-f20-day.py --day YYYY-MM-DD` |
| AAIdrive Musik | `~/projects/AAIdrive/scripts/analyze-lab-music-journal.py` |

**Privacy:** `basic-status` im Paket ohne SSH-Host/Benutzer; keine VIN in den `basic-menu`-Exporten (Stichprobe). SAS-Zertifikatsbytes nur als Längen/SHA in Timelines, nicht als PEM im Repo.