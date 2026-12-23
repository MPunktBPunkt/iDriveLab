# F20 AAIdrive labdbg — Session-Auswertung 23.12.2026 (vollständiger Tag)

**Inbox:** `~/idrive-lab/inbox/`  
**Kontext:** Nachmittags-Fahrt + mehrfach **Lab-Diagnose senden**. Ab **~16:24 Z** lief auf dem Feldtelefon **`untagged-4-18a19de-dirty-labdbg`**, geholt per **AAIdrive Lab holen** (SFTP `~/idrive-lab/dist/AAIdrive-labdbg-debug.apk`) — belegt in **`sas-wire/manifest.json`** (`capturedAt` **2026-12-23T16:24:40Z**). Die **Root-**`manifest.json` in den Uploads ist **irreführend** (`untagged-3-f929252`, `capturedAt` **14.12.**): bei **18a19de** wird sie nur beim **ersten** Lab-Setup geschrieben, nicht bei jedem Upload. **Nicht** auf dem Telefon am 23.12.: **`ba8be35`** (strukturiertes Logging, frisches Upload-Manifest) — bis **23.12. Abend** nur auf dem Rechner; danach im Dist ([Abschnitt 6](#6-nächste-schritte)).  
**Vormittag:** [Musik-Tiefenanalyse](lab-results-20261223-f20-aaidrive-music-deep-analysis.md), [Tages-Paket](lab-results-20261223-f20-inbox-datapackage-auswertung.md).

---

## Kurzfassung

| Thema | Befund |
|-------|--------|
| **Uploads 23.12.** | **9** Ordner `aaidrive-lab-20261223-*` (5× Vormittag, 4× Nachmittag ~16:26–16:45 Z) |
| **Feld-APK (Nachmittag)** | **`18a19de`** per Lab-Button (**16:24:40 Z**), nicht `ba8be35` |
| **`rhmi_setData` (ganzer Tag)** | **0** Zeilen mit `ts` **2026-12-23** — erwartbar für **18a19de** (kein `rpc_proxy`-`setData`); **Cover-Lücke** schließt erst mit **`ba8be35`** + Upload nach Fahrtende |
| **`rhmi_checkResource`** | **13** Aufrufe in der Kernsequenz **16:24:56–16:25:10 Z** (erstmals auswertbar aus `detail.args`) |
| **Musik-RHMI (Handle 23)** | DESCRIPTION **92 085 B** (`sha256` **`8e1d0b21…`**), TEXTDB **393 B**, IMAGEDB **162 483 B** → `rhmi_initialize` **23** |
| **Aktion 336** | **3×** `rhmi_onActionEvent` / `rhmi_ackActionEvent` **success** (Tagesfilter Journal `162727`) |
| **Spotify OAuth** | **21×** `spotify_connect_failed` (kumulativ Tag); `notificationListenerGranted: true` |
| **Root-Manifest** | Scheinbar veraltet (**14.12.** / **f929252**) — **nicht** die laufende APK; für Version **`sas-wire/manifest.json`** nutzen |

---

## 1. Upload-Übersicht

| Ordner (lokal CET) | Journal | Rolle |
|--------------------|---------|--------|
| `074407` | ~1,0 MB | Vormittag, kumulativ inkl. Archiv |
| `074758`–`075019` | Rotation | Vormittags-Segmente |
| `113523` | ~803 KB | Vormittag Nachmittag |
| `162615` | ~570 KB | Nachmittag; kumulativ bis ~16:26 Z |
| `162723` / `162727` | ~580–596 KB | Zwei Senden ~17:27 (Rotation `113534` / `162802`) |
| **`164530`** | ~211 KB | **Kurzes Restjournal** nach Rotation (~17:45), fast nur CDS/`rhmi_triggerEvent` |

**Auswertungsanker:** `aaidrive-lab-20261223-162727` (vollständigste Nachmittags-Spur).

**Versionsnachweis (Nachmittag):**

```json
// …/aaidrive-lab-20261223-162727/sas-wire/manifest.json
{ "versionName": "untagged-4-18a19de-dirty-labdbg", "capturedAt": "2026-12-23T16:24:40Z" }
```

```bash
python3 ~/projects/AAIdrive/scripts/analyze-lab-music-journal.py \
  ~/idrive-lab/inbox/aaidrive-lab-20261223-162727/remoting-journal.jsonl \
  --since 2026-12-23 \
  --manifest ~/idrive-lab/inbox/aaidrive-lab-20261223-162727/sas-wire/manifest.json
```

---

## 2. `rhmi_checkResource` — 13 Aufrufe (16:24:56–16:25:10 Z)

Aus `remoting-journal.jsonl` (`detail.args`: MD5-Digest **16 B**, Handle, Länge, Typ). **SHA-Präfix** = erste **8** Hex des geloggten `sha256`-Felds (bestehendes Journal, kein Voll-MD5).

| Zeit (Z) | Handle | Typ | byteLength | md5Prefix (8) | Anmerkung |
|----------|--------|-----|------------|---------------|-----------|
| 16:24:56 | 21 | DESCRIPTION | 13598 | `2149f3dd` | Kalender o.ä. |
| 16:24:56 | 22 | DESCRIPTION | 13943 | `112b1bc4` | Notification readout |
| 16:24:56 | 21 | IMAGEDB | 1576 | `7df13e5b` | |
| 16:24:56 | 23 | DESCRIPTION | 92085 | `a60555a1` | **Musik** — nach `setResourceCached` **92 085 B** |
| 16:24:56 | 24 | DESCRIPTION | 84584 | `c55d9fda` | Parallel-App |
| 16:24:56 | 21 | TEXTDB | 7195 | `28e9909b` | |
| 16:24:56 | 24 | TEXTDB | 5035 | `ef8cf34c` | |
| 16:24:56 | 23 | TEXTDB | 393 | `2ba02118` | Musik TEXTDB |
| 16:24:57 | 24 | IMAGEDB | 117006 | `09fbd1a8` | |
| 16:24:57 | 23 | IMAGEDB | 162483 | `c182fae1` | Musik IMAGEDB |
| 16:25:10 | 26 | DESCRIPTION | 54639 | `71e2d700` | Späterer Client |
| 16:25:10 | 26 | IMAGEDB | 15827 | `db6c0a61` | |
| 16:25:10 | 26 | WIDGETDB | 34322 | `5ef38fe4` | |

**Korrelation `setResource`:** Für **Musik (23)** folgen auf `setResourceCached` erneute **checkResource**-Zeilen mit passender **byteLength** (92085 / 393 / 162483). Explizite **`rhmi_setResource`**-/`_result_*`-Zeilen fehlen — Bibliothek nutzt **cached**-Pfad (nur manuelles `rhmi_setResourceCached`-Log). HU-Antwort **true/false** steht im alten Journal **nicht** als strukturiertes `rpc_in` (Abnahme für **`ba8be35`**-APK).

---

## 3. Aktions-IDs (Nachmittag 16:20 Z–Fenster + Tag)

Aus `rhmi_onActionEvent` / `rhmi_ackActionEvent` (altes `detail.args`-Format, **kein** `actionKey`):

| actionId | Vorkommen (16:2x-Fenster / Tag `162727`) | ack success |
|----------|------------------------------------------|-------------|
| **336** | 2 / **3** | ja |
| **272** | 5 / 9 | ja |
| **315** | 4 / 4 | ja |
| **238** | 3 / 3 | ja |
| **198** | 2 / 3 | ja |
| **239** | 2 / 2 | ja |
| **257** | 2 / 2 | ja |
| **201, 234, 298, 300** | je 1 | ja |

**336** bleibt der Spotify/ID5-Shell-Pfad; technische Zuordnung zur DESCRIPTION erst mit neuem Journal (`actionKey`).

---

## 4. Musik / AM / AV (Tag `162727`)

- **`music_discovery`:** `am_sync` **128**, `spotify_connect_failed` **21**, `notificationListenerGranted: true`
- **`am_registerApp`:** Google, Alexa, Audible, VLC (8× im `rpc_out`-Zähler)
- **`av_connectionGranted`:** 1×; **`av_playerStateChanged`:** 13×
- **`rhmi_setData`:** **0** am **23.12.** — Operator-Cover weiter **nicht** im Journal belegbar

---

## 5. Abgleich Vormittag vs. Nachmittag

| Metrik | Vormittag (`074407`) | Nachmittag (`162727`, Tagfilter) |
|--------|----------------------|----------------------------------|
| Events `2026-12-23` | 763 | **2234** (kumulatives Journal) |
| `rhmi_checkResource` | 13 | **13** (gleiche Kernsequenz, nicht erneut am Nachmittag) |
| `rhmi_setData` | 0 | **0** |
| `spotify_connect_failed` | 63 | **21** (Zähler im letzten Journal-Stand) |

Die **13** `checkResource`-Zeilen stammen aus **einem** Verbindungs-/App-Start um **16:24 Z**; der Vormittagsblock steckt im kumulativen Journal ohne erneutes Musik-Init im Nachmittags-Segment `164530`.

---

## 6. Nächste Schritte

1. **Am Telefon:** **AAIdrive Lab holen** (lädt `~/idrive-lab/dist/AAIdrive-labdbg-debug.apk`) — ab **23.12.2026 Abend** Dist-Stand **Commit `ba8be35`** (`publish-lab-apk.sh` auf dem Research-Host).
2. **Eine** Fahrt → **genau ein** Lab-Diagnose **nach** Ende; Root-`manifest.json` soll dann `versionName`/`capturedAt` des Uploads tragen (**ba8be35** schreibt Manifest pro Upload).
3. Erwartung im neuen Journal: `rhmi_setData` mit `valueKind=bytes` + `byteLength`, `rhmi_checkResource` **rpc_in** mit `result`/`elapsedMs`, `actionKey` für **336**

---

## Verweise

- [23.12. Musik-Tiefenanalyse](lab-results-20261223-f20-aaidrive-music-deep-analysis.md)
- [Datenpaket Basic+AAIdrive](../examples/f20-field-20261222-23/README.md)
- AAIdrive: `docs/lab-music-diagnostics.md`, `scripts/analyze-lab-music-journal.py`