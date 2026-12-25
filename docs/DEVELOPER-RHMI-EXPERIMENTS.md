# RHMI-Feldexperimente (W0–W2)

Stand der W0–W2-Vorlage: **17.12.2026**. Nachtrag **25.12.2026:** W0 ist lesbar; E16b Upload **FIELD** (#27); Basic-ID5 READY/View **FIELD** (#33/#34). Lab-Tab **RHMI** bleibt der Console-Pfad. Basic-Feld: [E22](basic/E22-ACTION-RESEARCH.md). Epistemik: [DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION.md](DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION.md).

## Bündel-Matrix: F20 vs. Sim (Spotify · Multimedia · Lab · Authorized)

Kurz: **„Zertifiziert“** heißt SHA-256 der Ressourcen steht im **APP-PKCS#7 der aktiven SAS-Session** (`SAS.Digests.*`) und passt zu **unveränderten** Bytes — nicht „beliebige OEM-XML kopieren“.

| Bündel | Quelle | `linkProfile` / Transport | SAS auf dem Wire (typisch) | `rhmi_create` metadata id | F20-HU | Sim (iDriveSim Feldprofil) | Menü-Eintrag AM |
|--------|--------|---------------------------|----------------------------|---------------------------|--------|----------------------------|-----------------|
| **Authorized** | `assets/rhmi-authorized/` (lokal, nicht im Git) | `vehicle-bmw`, Tunnel/RFCOMM | Lab- oder partner-spezifisches APP-P7B + Kit-Merge | `lab.idrive.console.rhmi` | **Zielpfad** (R-AUTH-03 offen) | Nur wenn Digest in Sim-Seed / Policy | Auto-HU-Menü / RHMI-Tab |
| **Lab XML** | `assets/lab/rhmi_lab_menu_description.xml` | `idrivesim` oder Desk | Lab `sas-app.p7b` | `lab.idrive.console.rhmi` | **Reject** (FIELD FACT 0.4.x) | OK nach LAB_MINIMAL-Policy (Desk) | AM nach Bootstrap (Sim) |
| **Minimal** | `assets/lab/rhmi_minimal_description.xml` | wie Lab | Lab SAS | `lab.idrive.console.rhmi` | **Reject** | Bootstrap-Test | optional |
| **Import** | `files/rhmi/imported/description.xml` | wie gewählt | Lab SAS | `lab.idrive.console.rhmi` | **Reject** (eigene Bytes) | nur wenn Digest erlaubt | optional |
| **AAIdrive Multimedia** | `AAIdrive/.../carapplications/multimedia/` | F20 Tunnel (eigene Session) | `multimedia.p7b` + `mergeBMWCert` | `me.hufman.androidautoidrive.music` | **Referenz** (Cache-Hit häufig) | Fixtures / golden | `AMAppList` + Musik-UI |
| **AAIdrive Spotify-Layout** | `AAIdrive/.../carapplications/spotify/` | wie Musik, **ID5**-Pfad | **`spotify.p7b`** + Merge | **weiterhin** `…music` (nicht `com.spotify.music`) | **Referenz** (Hypothese: Digest in **merged** Wire-P7B) | Digest-Seed `LAB_MINIMAL` ≠ Spotify | **kein** Spotify-Icon in AM, wenn ID5-Shell aktiv |
| **OEM Spotify Connected** (historisch) | Spotify-APK / myBMW | Tunnel | `com.spotify.music.p7b` | Spotify-Metadaten | OEM-App, nicht iDriveLab | — | OEM |

**Parallele Apps (7T-Desk):** Nur **eine** Etch-Client-App mit offener Session (iDriveLab **oder** Basic); **AAIdrive** beenden. **myBMW** beim Tunnel **laufen lassen**; bei RFCOMM-Sim ggf. myBMW `force-stop` ([LAB-TRANSPORT-TUNNEL.md](LAB-TRANSPORT-TUNNEL.md)).

**Was „Spotify-Vorlage übernehmen“ nicht bedeutet:** Die ~92 KiB `spotify/rhmi/ui_description.xml` in iDriveLab packen und unter `lab.idrive.console.rhmi` + Lab-`sas-app.p7b` senden — erwartbar dasselbe **`setResource failed.`** wie bei Lab-XML ([DEVELOPER-RHMI.md](DEVELOPER-RHMI.md)).

## Evidenzstufen (verbindlich)

| Aussage | Stufe |
|---------|--------|
| `checkResource` ≠ `verifyResource` ≠ `setResource` | **Desk FACT** (Audit checkresource-2026-11-17) |
| `checkResource(true)` → kein `setResource` für diesen Typ | **Desk + Feld** (B3 / AAIdrive Music) |
| Ressourcen über `SAS.Digests.*` (SHA-256) autorisiert | **Desk STRONG** (Doku + Code) |
| iDriveLab DESCRIPTION `setResource failed` (0.4.4–0.4.5) | **FIELD FACT** (C-POST-RHMI-005) |
| Abgelehnt weil Digest ∉ Zertifikat der SAS-Session | **DESK FACT** für ID5 unter Basic+smartthings (W0 24.12.); eigene Basic-Bytes **FIELD SUPPORTED** (E6); ID5 unter Smartthings **FIELD** (E16a); identischer ID5-Upload unter Spotify-SAS **FIELD** (#27, E16b) |
| `smartthings.p7b` deckt ID5-Spotify-Bytes nicht ab | **DESK FACT** (W0 `NO_MATCH` auf allen drei Typen) — SAS-Slot und RHMI-Slot weiter trennen |
| Runtime-UI ohne eigene XML (OEM-Hülle + `setData`) | **STRONG** (AAIdrive). Basic-ID5: Shell-`setData` **FIELD** Wire (#36/#37); sichtbarer DEBUG-Inhalt 25.12. |

## W0 — Desk (vor F20)

Tool im Repo (seit 24.12.2026: **jedes X.509 im PKCS#7** einzeln; Digest-Listen aus **`SAS.CertificateType=APP`**, nicht aus **APP_AUTH**):

```bash
python3 tools/rhmi-digest-matrix.py \
  --cert ~/projects/bt-analyzer/docs/evidence/FIELD_B3_GATEB_20261121T112446Z/forensic/SAS_CERTIFICATE.p7b \
  --description ~/projects/AAIdrive/app/src/main/assets/carapplications/spotify/rhmi/ui_description.xml \
  --imagedb ~/projects/AAIdrive/app/src/main/assets/carapplications/spotify/rhmi/bmw/images.zip \
  --textdb ~/projects/AAIdrive/app/src/main/assets/carapplications/spotify/rhmi/bmw/texts.zip

python3 tools/rhmi-digest-matrix.py \
  --cert ~/idrive-lab/dist/sas-app-smartthings.p7b \
  --description ~/projects/AAIdrive/app/src/main/assets/carapplications/spotify/rhmi/ui_description.xml \
  --imagedb ~/projects/AAIdrive/app/src/main/assets/carapplications/spotify/rhmi/bmw/images.zip \
  --textdb ~/projects/AAIdrive/app/src/main/assets/carapplications/spotify/rhmi/bmw/texts.zip

python3 tools/rhmi-digest-matrix.py \
  --cert ~/idrive-lab/dist/sas-app-multimedia-bmw.p7b \
  --description ~/projects/AAIdrive/app/src/main/assets/carapplications/multimedia/rhmi/ui_description.xml \
  --imagedb ~/projects/AAIdrive/app/src/main/assets/carapplications/multimedia/rhmi/bmw/images.zip \
  --textdb ~/projects/AAIdrive/app/src/main/assets/carapplications/multimedia/rhmi/bmw/texts.zip

python3 tools/rhmi-digest-matrix.py \
  --cert ~/idrive-lab/dist/sas-app.p7b \
  --description app/src/main/assets/lab/rhmi_minimal_description.xml
```

Ergebnis interpretieren:

- `MATCH` → SHA-256 steht in der vollständig gelesenen Liste.
- `NO_MATCH` → Liste vollständig gelesen, SHA-256 fehlt.
- `UNREADABLE` → Zertifikat oder Liste nicht zuverlässig auswertbar. Das ist kein negatives Ergebnis.
- `NOT_AVAILABLE` → Datei fehlt.
- **Kein PKCS#7 ins Git.**

## W1 — Feld (eine Session, RHMI-Tab)

Voraussetzung: **AUTHENTICATED**, Aufnahme an.

| Schritt | A (Referenz-Bytes) | B (eigene Bytes) |
|---------|-------------------|------------------|
| Bündel | ggf. später: multimedia-Bytes + passendes SAS (separates Etch — **noch nicht** in App) | Tab: **Minimal** / **Import** / **Lab XML** |
| Aktion | **Bootstrap starten** | gleich |
| Log | `LAB_DIAG` `rhmi_check_result`, `rhmi_set_result`, `rhmi_initialize_result` | gleich |

**Diskriminator:**

- A ok, B fail → **Digest-/Autorisierung** wahrscheinlich.
- beide fail → Slot, Metadata, Session, Timing.
- beide ok → Hypothese überarbeiten.

Aktuell (0.4.9): Haupt-SAS bleibt Lab-`sas-app.p7b`; W1-B mit Minimal/Import ist **ohne multimedia-SAS** — testet weiterhin „eigene XML unter Lab-SAS“ (Hypothese schärfen, nicht volles A-Paar).

## W2 — Runtime-OEM-Hülle (nach W1)

Wenn Cache-Hit auf OEM-DESCRIPTION möglich ist (wie AAIdrive Musik):

1. `rhmi_initialize` + Handler
2. Fokus/State wie [DEVELOPER-RHMI-GRAPHICS.md](DEVELOPER-RHMI-GRAPHICS.md)
3. Eigenes Menü nur über **`rhmi_setData` / Actions** — keine zweite DESCRIPTION.

## App: Tab RHMI

| Funktion | Zweck |
|----------|--------|
| Bündel **Authorized / Lab / Minimal / Import** | DESCRIPTION-Quelle wählen |
| **XML importieren** | `files/rhmi/imported/description.xml` |
| **Bootstrap starten** | Volle Kette check → set → initialize |
| **Menüeintrag** | `am_create` / `am_registerApp` (wenn RHMI schon ready; sonst voller Pfad) |
| Schalter **AM+Menü** | AM automatisch im selben Lauf wie Bootstrap |
| Log-Zeilen | Spiegel der letzten `LAB_DIAG`-Schritte |

Auto-HU-Menü (Lab-Tab): am F20 **Authorized** (`vehicle-bmw`, myBMW-Tunnel z. B. **4007**); am Desk-Sim nur **`127.0.0.1:4004`** ohne Car Accessory → **`idrivesim`** und **LAB_MINIMAL** (ab **0.4.13**; nicht mehr „alle Ports 4004–8 = Sim“).

## AAIdrive: Spotify-Implementierung (Code-Analyse)

Quellen: AAIdrive `18a19de` auf dem Research-Host (`MusicAppService.kt`, `MusicApp.kt`, `CarAppAssetResources.kt`, `external.gradle`). Spotify ist **kein** zweites RHMI-Programm neben iDriveLab, sondern ein **Layout-Paket** für dieselbe **Musik-Car-App**.

### Architektur (zusammengefasst)

```mermaid
flowchart LR
  subgraph phone [Telefon]
    MAS[MusicAppService]
    MA[MusicApp eigene Etch-Session]
    SAC[SpotifyAppController / Web API]
    SPM[com.spotify.music]
  end
  subgraph hu [HU / Tunnel]
    SAS[SAS mit merged APP-P7B]
    RHMI[RHMI Handle + OEM DESCRIPTION]
    AM[App Manager Liste]
  end
  MAS --> MA
  MA --> SAS
  SAS --> RHMI
  MA --> AM
  SAC --> SPM
  MA -. Steuerung .-> SPM
```

1. **Eigene Verbindung:** `MusicApp` öffnet wie andere Car-Apps einen **eigenen** TCP-Etch-Client (`LabEtch.open`), **nicht** die iDriveLab-Hauptsession.
2. **Asset-Slot wählen** (`MusicAppService.kt`): Unterstützt das Fahrzeug **ID5-Playback** (`supportsId5Playback()`), lädt AAIdrive **`CarAppAssetResources(context, "spotify")`** — sonst **`"multimedia"`**. Das betrifft **P7B + DESCRIPTION + TEXTDB + IMAGEDB**, nicht das Android-Paket `com.spotify.music` als RHMI-Id.
3. **SAS:** `getAppCertificate(brand)` liefert `spotify/spotify.p7b` bzw. `multimedia.p7b`, immer **`mergeBMWCert(..., fetchBMWCerts(brand))`**, dann `sas_certificate` → `signChallenge` (myBMW) → `sas_login`.
4. **RHMI-Bootstrap** (`MusicApp.createRhmiApp()`):
   - `rhmi_create` mit **`me.hufman.androidautoidrive.music`** (fest, auch im Spotify-Layout).
   - `rhmi_setResourceCached` für **DESCRIPTION, TEXTDB, IMAGEDB** aus dem gewählten Slot (`spotify` oder `multimedia`).
   - `rhmi_initialize`, Action/HMI-Handler mit Ident **`me.hufman.androidautoidrive.music`**.
   - `loadFromXML(ui_description)` auf dem Telefon für State/Action-Mapping.
5. **Medienliste (AM):** `AMAppList` registriert entdeckte Player (`androidautoidrive.$packageName`). Im **Spotify-ID5-Modus** wird **`com.spotify.music` aus der AM-Liste gefiltert** — die HU nutzt die **Spotify-OEM-RHMI-Hülle** (Entry-Button); AAIdrive steuert Inhalt per **`rhmi_setData`** / Actions. Shortcut-Klicks auf den Spotify-Entry werden per **`ContextTracker`** von Medien-Tasten vs. Nutzer unterschieden (`isIntentionalSpotifyClick()`).
6. **Spotify-APK:** App Remote + optionale Web API (Suche); **kein** separates `rhmi_create` für `com.spotify.music` in diesem Pfad.

### Herkunft der Spotify-Assets

`app/buildtools/external.gradle` extrahiert aus einer **Spotify Connected APK** (extern, nicht im AAIdrive-Git):

- `spotify/spotify.p7b` ← `com.spotify.music.p7b`
- `spotify/rhmi/ui_description.xml` ← BMW **basecore …/multimedia/id5/v3/ui_description.xml** (ID5-Spotify-Layout)
- `spotify/rhmi/bmw/images.zip`, `texts.zip` ← Spotify-Paket

Desk-Größen (AAIdrive-Tree): DESCRIPTION **92 085 B**, MD5 **e9e31c31…** (SHA-256 **8e1d0b21…**). Roh-`spotify.p7b` (7 404 B) zeigt per `rhmi-digest-matrix.py` **keine** lesbaren `SAS.Digests.*` in ASCII — die **merged Wire-P7B** nach `mergeBMWCert` ist für W0 relevant.

### Was wir übernehmen können — und was nicht

| Idee | F20-tauglich? | Anmerkung |
|------|---------------|-----------|
| Spotify-XML + `spotify.p7b` in **iDriveLab**-APK, Metadata **`lab.idrive.console.rhmi`**, Lab-SAS | **Nein** (erwartet Reject) | Digest-/Slot-Kopplung; Lizenz (Spotify-OEM-Extrakt) |
| Wie AAIdrive: **eigene Etch-Session**, `spotify.p7b`-Merge-SAS, **`…music`**, Spotify-Bytes hochladen | **Experiment (W3)** | Hypothese: HU prüft Digests gegen **Wire-Zertifikat**, nicht gegen Android-Paketname; **kein** öffentliches Re-Packaging |
| Nur **Architektur**: `rhmi_setResourceCached`-Kette, `rhmi_dispose` bei Reconnect, `AMAppList`-Gewichte, combinedAction/sync, Runtime-`setData` statt XML editieren | **Ja** (schrittweise) | iDriveLab hat bereits `RhmiInstallation` + Tab RHMI; Musik-Views fehlen |
| **Authorized**-Ordner mit **für `lab.idrive.console` freigegebenem** Paket | **Ja** (Ziel) | Einziger seriennaher Weg ohne Spotify-Fork |
| Spotify als **Menü-Icon** ohne OEM-RHMI | Teilweise | Nur AM-Eintrag reicht nicht für eigene HU-Oberfläche — braucht akzeptiertes DESCRIPTION |

**Empfohlene Parity-Schritte für iDriveLab (engineering):**

1. **W0:** `rhmi-digest-matrix.py` mit **merged** `spotify.p7b` (nach Kit-Merge wie am Wire) und Spotify-DESCRIPTION/IMAGEDB/TEXTDB — dokumentieren ob SHA-256 ∈ `SAS.Digests.*`.
2. **W3 (neu, Desk/Sim):** Optionaler Lab-Modus „Referenz Musik-Session“ (nur Research-Build): zweite Session oder Script, das AAIdrive-Musikpfad spiegelt — **ohne** Spotify-Assets im öffentlichen APK.
3. **W2:** Wenn einmal **irgendein** authorized DESCRIPTION durch ist: Menü **nur** per `rhmi_setData` / Actions pflegen ([DEVELOPER-RHMI-GRAPHICS.md](DEVELOPER-RHMI-GRAPHICS.md)), analog AAIdrive nach Cache-Hit.
4. **Nicht** Spotify-Blobs in `idrivelab` git committen; Verweise auf AAIdrive `external/` + lokale W0-Tools.

Detail-Inventar und Entscheidungsmatrix: [DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION.md](DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION.md) §4–§7.

## Session-Triage

```bash
rg 'rhmi_experiment_bundle|rhmi_check_result|rhmi_set_result|rhmi_initialize_result' session-*/events.jsonl
```

Neue `LAB_DIAG`-Steps: siehe [DEVELOPER-SESSION-FORMAT.md](DEVELOPER-SESSION-FORMAT.md).