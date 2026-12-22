# AAIdrive labdbg — Musikdienste, Diagnose & Dist (22.12.2026 Abend)

**Ziel:** Erklären, warum **AAIdrive Lab** (`me.hufman.androidautoidrive.labdbg`) am F20 **keine Musikdienste** in der Telefon-UI anzeigt (Block-Icon / durchgestrichener Kreis), während die **Store-AAIdrive**-Musik funktioniert — und einen **messbaren** labdbg-Stand bereitstellen.

**Bezug Tagesauswertung:** [F20 Basic 22.12.](lab-results-20261222-f20-basic-tagesauswertung.md) Abschnitt 3 (leeres HU-Menü nach Aktion **336**, kein dynamisches `am_registerApp` für Musik).

---

## Kurzfassung

| Thema | Ergebnis |
|-------|----------|
| **Ursache (labdbg)** | Getrenntes Paket → eigener Notification-Listener; **`probeApps`** lief nur über Telefon-UI, nicht beim Car-Connect; Dist-Build oft **`SpotifyApiKey=unset`** → `connectable=false` |
| **Fix (Code, AAIdrive)** | `discoverApps()` + **`probeApps(false)`** beim Musik-Car-Start; Journal **`type=music_discovery`**; erweiterte **ETCH-RPC**-Protokollierung |
| **Dist (Research-Host)** | `~/idrive-lab/dist/AAIdrive-labdbg-debug.apk` — Build `AAIdrive/scripts/build-lab-apk.sh` mit `~/idrive-lab/secrets/aaidrive-gradle.properties` (Spotify-Client-ID, nicht in Git) |
| **iDriveLab** | **Host → AAIdrive Lab holen** (SFTP `idrive-lab/dist/AAIdrive-labdbg-debug.apk`) |
| **7T-Smoke** | `adb install -r` OK; `notificationListenerGranted=true`; Journal `probe_batch_start` mit `browseApps=4` — **kein** Ersatz für F20-Feldtest |

---

## Symptom vs. Store-App

- In der **Musik-App-Liste** (labdbg): Einträge mit **`ic_block`** wenn `!(connectable \|\| controllable \|\| possiblyControllable)` (`musicapp_listitem.xml`).
- Der Workaround „Musik-Tab → Dienste wählen“ scheitert in labdbg, wenn Apps als **nicht verfügbar** markiert sind.
- **F20 ID5:** Spotify erscheint oft **nicht** als `am_registerApp`, sondern über **RHMI** + `av_requestContext`; leeres Menü wenn **`validApps`** leer bleibt.

---

## Lab-Diagnose (`music_discovery`)

Hochgeladen mit **Lab-Diagnose senden** → `files/lab/remoting-journal.jsonl` (gleiche Datei wie RHMI/AM-RPC).

| `event` | Bedeutung |
|---------|-----------|
| `environment` | Spotify-Key, Spotify installiert, Notification-Listener, ID5-Modus |
| `probe_batch_start` / `probe_finished` | MediaBrowser-Probe |
| `media_sessions` | Aktive Sessions (braucht Notification-Zugriff) |
| `am_sync` | `validCount`, `amRegisterCount`, registrierte Pakete |
| `spotify_connect_failed` | App-Remote / OAuth |

**AAIdrive-Repo:** `docs/lab-music-diagnostics.md`, Auswertung:

```bash
python3 /path/to/AAIdrive/scripts/analyze-lab-music-journal.py \
  ~/idrive-lab/inbox/aaidrive-lab-*/remoting-journal.jsonl \
  --since 2026-12-22
```

**iDriveLab-Wire-Vergleich:** [DEVELOPER-RHMI.md](../DEVELOPER-RHMI.md) (Journal-Paarung mit `compare-aaidrive-idrivelab-inbox.sh`).

---

## Build & Secrets (Host, nicht Git)

```bash
cd ~/projects/AAIdrive
cp docs/lab-music-build.example.properties ~/idrive-lab/secrets/aaidrive-gradle.properties
# Client-ID eintragen (labdbg-Paket + Debug-SHA1 im Spotify-Dashboard)
FLAVOR=nomapNonalyticsFull ./scripts/build-lab-apk.sh
```

- **`nomapNonalyticsFull`:** Standard-Lab-APK ohne Maps-Journal.
- **`gmapNonalyticsFull`:** nur wenn **Screen-Mirror**-Journal (`screen-mirror-journal.jsonl`) gebraucht wird (+ Maps-Key).

Staged APK (Beispiel 22.12. Abend):

- **versionName:** `untagged-4-18a19de-dirty-labdbg` (vor Commit/Push; Git-Stand kann abweichen)
- Manifest **`com.spotify.music.API_KEY`** gesetzt (≠ `unset`)

---

## Feld-Checkliste (nach **AAIdrive Lab holen**)

1. **Benachrichtigungszugriff** für `me.hufman.androidautoidrive.labdbg`.
2. **Musik → Berechtigungen** (sichtbar mit gültigem Spotify-Key) — Spotify verbinden.
3. **Nur ein Tunnel-Client** (Basic/iDriveLab getrennt halten).
4. F20 verbinden → HU-Musik prüfen → **Lab-Diagnose senden**.
5. Host: `analyze-lab-music-journal.py` + optional Paarung mit iDriveLab-Session.

---

## iDrive Basic — Opt-in **8 Feldprofile** bei `MenuLaunch.NORMAL`

Für F20-Matrix ohne Simulator-Launch:

```bash
./gradlew :app-basic:publishBasicDist -PbasicFieldProfiles=true
```

→ optional `~/idrive-lab/dist/iDriveBasic-debug-8profiles.apk` und Hinweiszeile im Menü-Tab (`EXPOSE_FIELD_TEST_PROFILES`). Standard-Dist unverändert `iDriveBasic-debug.apk` ohne Property.

---

## Verweise

- [DEVELOPER-RHMI-EXPERIMENTS.md](../DEVELOPER-RHMI-EXPERIMENTS.md) — AAIdrive Musik / Spotify-Layout / ID5
- [DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION.md](../DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION.md) — whitelisted DESCRIPTION (~92 KiB)
- AAIdrive: `docs/lab-music-diagnostics.md`