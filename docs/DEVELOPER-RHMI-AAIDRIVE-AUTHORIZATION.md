# RHMI-Ressourcen & Autorisierung — Tiefenanalyse (AAIdrive-Quellen)

Stand der Quellenanalyse: **17.12.2026**. Nachtrag **25.12.2026:** W0 liest die APP-Leaf-Digests; ID5 unter Spotify-SAS ist MATCH (E17); Basic hat ID5 am F20 hochgeladen und READY/View erreicht (#27, #33, #34). iDriveLab-eigene Bytes unter Lab-SAS bleiben `setResource failed.`. Aktueller Basic-Stand: [RHMI-EVIDENCE](basic/RHMI-EVIDENCE.md), [Landkarte](basic/ID5-DESCRIPTION-MAP.md).

Gegenstand der Analyse vom 17.12.: Warum F20 **`setResource failed.`** für iDriveLab liefert, welche Ressourcen AAIdrive nutzt, und ob wir sie für **`lab.idrive.console`** übernehmen oder anpassen dürfen.

**Siehe auch:** [DEVELOPER-RHMI.md](DEVELOPER-RHMI.md), [DEVELOPER-SAS-MYBMW.md](DEVELOPER-SAS-MYBMW.md), [lab-results-20261216-f20-idrivelab-044-hu-menu-cds.md](lab-results/lab-results-20261216-f20-idrivelab-044-hu-menu-cds.md), Technology-Audit [A-2026-189](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/f20-idfrivelab-post-sas-cds-2026-12), [bimmergestalt-rhmi-checkresource-2026-11-17](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/bimmergestalt-rhmi-checkresource-2026-11-17).

**Quell-Pins (Research-Host):**

| Repo | Commit | Pfad |
|------|--------|------|
| AAIdrive | `18a19de` | `/home/martin/projects/AAIdrive` |
| IDriveConnectKit | `95492b0` | `/home/martin/projects/IDriveConnectKit` |
| IDriveConnectKitAndroid | (Submodule/Gradle dep) | `CarAppAssetResources.kt` |

---

## 1. Evidenzstufen (GPT/Mistral-Review, 17.12.2026)

| Aussage | Status |
|---------|--------|
| `checkResource` ≠ `verifyResource` ≠ `setResource` | **Desk FACT** |
| `checkResource(true)` → kein Upload, weiter bis `initialize` | **Desk + Feld** (B3 / Music) |
| SHA-256-Digests in APP-Zertifikat (`SAS.Digests.*`) | **Desk STRONG** |
| AAIdrive **lädt** DESCRIPTION **immer** hoch | **REJECTED** — oft Cache-Hit, 0× `setResource` |
| AAIdrive nutzt OEM-Bytes + Runtime-`setData` | **STRONG** (Code + Feldmuster) |
| iDriveLab/Basic eigene Bytes scheitern wegen Digest-Mismatch | **FIELD SUPPORTED** (E6, E16a); W0 24.12. `NO_MATCH` |
| `smartthings.p7b` allein erklärt Lab-Reject | **DESK FACT** für ID5-Bytes (E18 `NO_MATCH`); SAS-Slot und RHMI-Slot weiter trennen |

Feldplan und App-Tab: [DEVELOPER-RHMI-EXPERIMENTS.md](DEVELOPER-RHMI-EXPERIMENTS.md).

## 2. Kurzantwort

| Frage | Antwort |
|-------|---------|
| Sind die „freigegebenen“ RHMI-Pakete bekannt? | **Ja:** AAIdrive `carapplications/<slot>/` plus W0-Digest-Listen im APP-Leaf. ID5-SHA steht in Spotify-/B3-APP (E17). |
| Können wir dieselben Bytes in **iDriveLab** senden? | Lab-Console unter Lab-SAS: weiter Reject. **Basic** + Spotify-SAS + unveränderte ID5-Bytes: Upload/READY/View **FIELD** (#27, #33, #34). |
| Dürfen/können wir XML/ZIPs **modifizieren**? | Geänderte Bytes → neuer SHA-256 → ohne neues Zertifikat **`setResource failed`** (**Desk STRONG**). OEM-Assets nicht blind in öffentliche App packen. |
| „Apple-ID“? | **Nein** — **`applicationId`** / Digests / ggf. `createSecurityContext`. |

---

## 3. Drei getrennte Ebenen (häufig verwechselt)

```mermaid
flowchart TB
  subgraph android [Android / myBMW]
    P[applicationId z.B. lab.idrive.console]
    SM[SecurityModule createSecurityContext + signChallenge]
    P7B[APP-P7B auf Wire merged mit connection-Leaf]
  end
  subgraph etch_sas [Etch SAS pro TCP-Client]
    SC[sas_certificate + sas_login]
  end
  subgraph rhmi [RHMI-Subsystem]
    RC[rhmi_create RHMIMetaData id]
    CR[rhmi_checkResource MD5 + rhmi_setResource]
    VI[HU verifyResource SHA-256 vs SAS.Digests.*]
    IN[rhmi_initialize]
  end
  P --> SM
  P7B --> SC
  SM --> SC
  SC --> RC
  RC --> CR
  CR --> VI
  VI -->|Digest match| IN
  VI -->|Digest mismatch| FAIL[setResource failed.]
```

### 3.1 Android-SAS (`applicationId`)

- Jede installierte App nutzt **`createSecurityContext(packageName, appName)`** über myBMW/Connected-SecurityModule ([DEVELOPER-SAS-MYBMW.md](DEVELOPER-SAS-MYBMW.md)).
- AAIdrive **labdbg** kann **`SecurityAccess.customPackageName = me.hufman.androidautoidrive`** setzen, obwohl die APK **`…labdbg`** heißt — Signatur muss trotzdem zur OEM-Zulassung passieren.
- iDriveLab: eigenes **`lab.idrive.console`**, eigenes Debug-Keystore-Material / dist-`sas-app.p7b` (smartthings-APP für Kit-Merge). **Das allein autorisiert keine beliebige RHMI-DESCRIPTION.**

### 3.2 Etch „Car-Application“-Slot (mehrfach pro Phone-App)

AAIdrive öffnet **mehrere** Etch-Verbindungen mit **unterschiedlichen** `sas_certificate`-Bundles:

| Subsystem | Asset-Name (`carapplications/…`) | `rhmi_create` metadata id (Beispiel) | SAS-Zertifikat |
|-----------|----------------------------------|--------------------------------------|----------------|
| Musik | `multimedia` | `me.hufman.androidautoidrive.music` | `multimedia/rhmi/bmw/multimedia.p7b` (+ merge) |
| Karte | `smartthings` | `me.hufman.androidautoidrive.map` | `smartthings.p7b` |
| Benachrichtigung | `basecoreOnlineServices` | (Notification-Pfad) | eigenes `.p7b` |
| Kalender, News, BMW One, Spotify, … | je Ordner | je Service | je `.p7b` |

Quelle: `MusicApp.kt` (`rhmi_create` + `rhmi_setResourceCached`×3), `MapApp.kt`, `CarAppAssetResources.kt`.

**Wichtig:** `am_registerApp` (Medienliste) und **Musik-RHMI** teilen sich nicht automatisch dieselbe SAS-Session — jeder Dienst loggt sich mit **seinem** PKCS#7 ein.

### 3.3 RHMI-Ressourcen-Whitelist (DESCRIPTION / TEXTDB / IMAGEDB)

Zwei Prüfungen auf der HU (Audit [bimmergestalt-rhmi-checkresource](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/bimmergestalt-rhmi-checkresource-2026-11-17)):

| Mechanismus | Hash | Zweck |
|-------------|------|--------|
| **`rhmi_checkResource`** | **MD5** der Ressourcen-Bytes | HU-**Cache**: „habe ich diesen Blob schon?“ → `true` = kein Upload |
| **`verifyResource` (HU)** | **SHA-256** in APP-Zertifikat `SAS.Digests.RHMIDescriptions` / `ImageDatabases` / `TextDatabases` | **Autorisierung**: nur gelistete Digests dürfen per `setResource` ankommen |

Client-Helfer (IDriveConnectKit):

```kotlin
// IDriveConnectKit/.../RHMIUtils.kt @ 95492b0
val hash = md5sum(data)
val cached = rhmi_checkResource(hash, handle, data.size, "", type)
if (!cached) {
    rhmi_setResource(handle, data, type)
}
```

**`checkResource == false`** heißt **nicht** „HU erlaubt Upload“, sondern nur **Cache-Miss** — der Upload kann danach trotzdem an **`verifyResource`** scheitern (`exceptionText` **`setResource failed.`**).

---

## 4. Inventar `carapplications/` (AAIdrive `18a19de`, im Repo)

Öffentlich im AAIdrive-Tree unter `app/src/main/assets/carapplications/` (Extrakte aus Connected/MyBMW-APKs laut `external/README.md`). **Keine `.p7b`-Bodies in iDriveLab-Git.**

| Slot (`name`) | `ui_description.xml` (Bytes) | Typisches `.p7b` | RHMI-Ressourcen (AAIdrive) |
|---------------|-------------------------------|------------------|----------------------------|
| `multimedia` | 86 307 | `multimedia.p7b` | DESCRIPTION + TEXTDB + IMAGEDB |
| `smartthings` | 85 586 | `smartthings.p7b` | DESCRIPTION + IMAGEDB (TEXTDB im Map-Pfad auskommentiert) |
| `spotify` | 92 085 | `spotify.p7b` | wie Multimedia |
| `basecoreOnlineServices` | 84 584 | `basecoreOnlineServices.p7b` | Notification-Vollpaket |
| `bmwone` | 54 639 | `bmwone.p7b` | + WIDGETDB (Statusleiste) |
| `calendar` | 13 598 | `calendar.p7b` | voll |
| `news` | 13 943 | `news.p7b` | CarInfo/Readout-Basis |
| `carinfo_unsigned` | — | *(kein signiertes RHMI-Paket)* | nur TEXTDB/IMAGEDB für „unsigned“-Pfad |
| `cdsbaseapp` | — | `cdsbaseapp.p7b` | CDS-Hilfs-APP (CarProber) |

**Beispiel-Hashes (Musik, BMW-Pfad)** — zur Repro/Cache-Seedung, **keine Freigabe für iDriveLab**:

| Datei | SHA-256 |
|-------|---------|
| `multimedia/rhmi/ui_description.xml` | `d29028f7830d353fedbf7e03635292c4b2e0a9f0189b1270e3bbe624a4136983` |
| `multimedia/rhmi/bmw/images.zip` | `fe019ca268693d7b5d555279a704aaf58b2370be1dba9d51a54e27e0a471e10a` |
| `multimedia/rhmi/bmw/texts.zip` | `d7f27e5e22dc1677e64f7150f9a148cbd89e7219fe09eb38bd0385004965c78d` |

Layout der Pfade (`CarAppAssetResources.kt`):

- Zertifikat: `carapplications/$name/rhmi/$brand/$name.p7b` oder `carapplications/$name/$name.p7b`
- UI: `carapplications/$name/rhmi/ui_description.xml` (oder `common/` / brand)
- ZIPs: `images.zip`, `texts.zip` unter brand oder `common`

`getAppCertificate(brand)` merged **immer** `mergeBMWCert(appP7b, fetchBMWCerts(brand))` vor `sas_certificate` — gleiche Wire-Klasse wie iDriveLab Kit-Merge.

---

## 5. Referenz-Ablauf Musik (Upload nur bei Cache-Miss)

Am F20 kann **Musik** mit **11× `checkResource` → true** und **0× `setResource`** laufen — die HU hat die **~86 KiB** DESCRIPTION bereits. AAIdrive manipuliert danach **Runtime-Modelle** (`setData`/`setProperty`), nicht zwingend einen frischen XML-Upload.

## 5a. Spotify-Layout vs. Multimedia (AAIdrive)

AAIdrive implementiert **keinen** separaten Etch-Client „Spotify RHMI“ mit `com.spotify.music` als `rhmi_create`-Id. Stattdessen:

| Aspekt | ID5 + `supportsId5Playback()` | Sonst (ID4 / Fallback) |
|--------|-------------------------------|-------------------------|
| Asset-Slot (`CarAppAssetResources`) | **`spotify`** | **`multimedia`** |
| APP-P7B | `carapplications/spotify/spotify.p7b` | `…/multimedia/rhmi/bmw/multimedia.p7b` |
| DESCRIPTION | ~92 085 B (ID5-Spotify-Layout aus Connected/basecore) | ~86 307 B Musik-Layout |
| `rhmi_create` metadata id | **`me.hufman.androidautoidrive.music`** (beide) | gleich |
| Medienliste | Spotify-**App-Icon oft aus AM gefiltert**; OEM-Entry-Button steuert Fokus | normale `AMAppList` über entdeckte Apps |

Telefonseitig steuert AAIdrive **`com.spotify.music`** über App Remote / Web API; die **HU-Oberfläche** kommt aus dem **whitelisted** RHMI-Paket des gewählten Slots. iDriveLab kann das **nicht** durch bloßes Kopieren der XML ersetzen — siehe [DEVELOPER-RHMI-EXPERIMENTS.md](DEVELOPER-RHMI-EXPERIMENTS.md) (Bündel-Matrix + W3).

## 5b. Referenz-Ablauf Musik (Code) (Feld-relevant)

Aus `AAIdrive/.../music/MusicApp.kt` (gekürzt):

1. TCP Etch zum Tunnel-Port (z. B. **4007**).
2. `sas_certificate(merge(multimedia.p7b))` → Challenge → `signChallenge` → `sas_login`.
3. `rhmi_create(null, RHMIMetaData("me.hufman.androidautoidrive.music", …))`.
4. `rhmi_setResourceCached` für **DESCRIPTION**, **TEXTDB**, **IMAGEDB** (jeweils MD5-Check, ggf. Upload).
5. `rhmi_initialize(handle)`.
6. Handler + `loadFromXML(ui_description)` auf dem Phone (UI-Logik, unabhängig von HU-Cache).

Parallel: **`AMAppList`** registriert Spotify/YouTube-Einträge in der Medienliste — anderer AM-Handle, gleiche oder andere Etch-Session je nach Implementierung.

**iDriveLab-Feld (16.12.2026):** Ein **einziger** SAS-Login mit Lab-APP, dann `rhmi_create` mit **`lab.idrive.console.rhmi`**, Upload von **eigener** Lab-XML (~4 KiB / ~1 KiB) → **beides** `setResource failed.` — konsistent mit **fehlendem Digest** für diese Bytes unter **dieser** App-/Session-Kombination.

---

## 6. „Sneaky“- und Unsigned-Pfade (AAIdrive)

Manche Features senden **nur DESCRIPTION** (signed) und lassen TEXTDB/IMAGEDB weg, um Whitelist-Probleme zu vermeiden (`CarInfoApp.kt`: Kommentar „sneaky“). Optional:

- `carinfo_unsigned` / `id5statusbar_unsigned` — **nicht** BMW-signierte ZIPs.
- Build-Flag **`SEND_UNSIGNED_RESOURCES`** (`app/build.gradle`) — nur sinnvoll, wenn die HU **`verifyResource`** gedehnt/patched ist (Community-Diskussion [#801](https://github.com/BimmerGestalt/AAIdrive/discussions/801)); **nicht** Ziel für serien-F20-Lab.

Diese Abkürzungen erklären **nicht** iDriveLab: wir senden bereits **minimale** DESCRIPTION und werden trotzdem abgelehnt.

---

## 7. Entscheidungsmatrix: verwenden / modifizieren

| Strategie | SAS | RHMI-Ressourcen | HU-Menü „iDriveLab“ | Empfehlung |
|-----------|-----|-----------------|---------------------|------------|
| AAIdrive unverändert fahren | AAIdrive PKCS#7 | OEM-`multimedia`/`smartthings` Bytes | Zeigt **AAIdrive**-Musik/Karte, nicht iDriveLab | **Referenz** / Wire-Vergleich |
| OEM-`ui_description.xml` in iDriveLab APK, Metadata=iDriveLab | Lab smartthings SAS | gleiche Bytes, **anderer** `rhmi_create`-id | Erwartung: **Reject** (Digest an **multimedia.p7b** gebunden, nicht an Lab-Identität) | Nur kontrolliertes **Experiment** mit Session-Log |
| Lab-XML / eigenes Layout | Lab SAS | eigene Bytes | **Beobachtet: Reject** (0.4.1–0.4.5) | Nur Sim / Dokumentation |
| `rhmi-authorized/` mit **von BMW freigegebenem** Paket für **eure** App | passendes APP-P7B + `createSecurityContext` | **unveränderte** authorized Bytes | Zielpfad **0.4.9+** (`RhmiAssets.kt`) | **Einziger seriennaher Weg** |
| XML/ZIP editieren (Logo, Texte) | — | geänderte SHA-256 | Reject bis BMW neues Zertifikat ausstellt | Produkt nur nach Freigabe |

**Modifikation:** Inhaltliche Änderungen (Strings, Layout-IDs, Bilder in IMAGEDB) sind nur nutzbar, wenn die **neuen** SHA-256-Werte in einem **für eure App gültigen** `*.p7b` eingetragen sind. Das ist der normale OEM-Connected-App-Prozess, nicht „Fork von AAIdrive-XML“.

**Commit-Policy:** Wie bei SAS keine PKCS#7-Rohbytes ins iDriveLab-Git — `rhmi-authorized/` lokal bzw. Research-Host-Build-Pipeline ([DEVELOPER-RHMI.md](DEVELOPER-RHMI.md)).

---

## 8. iDriveLab-Implementierung (0.4.10)

| Komponente | Verhalten |
|------------|-----------|
| `RhmiCalls.LAB_APP_ID` | `lab.idrive.console.rhmi` (Metadata bei `rhmi_create`) |
| `RhmiInstallation` | Entspricht **`rhmi_setResourceCached`** (check → set → initialize) |
| `RhmiAssets` + `vehicle-bmw` | Verlangt **`assets/rhmi-authorized/`** (`description.xml`, `layout.properties` mit SHA-256, optional ZIPs) — **kein** Fallback auf `assets/lab/rhmi_*` am Fahrzeug |
| Sim / BCL | Weiterhin Lab-`DESCRIPTION` für iDriveSim |

**Parity-Arbeit (engineering, nicht Audit-Ersatz):**

1. Feld-Session AAIdrive: `files/lab/rhmi/` (labdbg) vs. `remoting-journal.jsonl` — DESCRIPTION/IMAGEDB/TEXTDB-Größen und MD5/SHA dokumentieren (bereits ~92 KiB / ~162 KiB Musik in [lab-results-20261214](lab-results/lab-results-20261214-f20-vehicle-aaidrive-idrivelab.md)).
2. iDriveSim: Fixtures `fixtures/rhmi/apps/` mit Digest-Seeds (MD5-Cache) — **simuliert** Freigabe, ersetzt kein F20-Whitelist.
3. Partner/OEM: Klärung, ob ein **`lab.idrive.console`**-APP-Zertifikat mit **eigenen** `SAS.Digests.*` existieren kann (gleiche Klasse wie Connected-Third-Party-Apps).

---

## 9. Offene Punkte

| ID | Thema | Status |
|----|-------|--------|
| R-AUTH-01 | Vollständige Digest-Liste für `multimedia.p7b` am Lab-F20 auslesen (ohne PKCS#7 in Git) | offen |
| R-AUTH-02 | Korrelation `rhmi_create` metadata id ↔ SAS-APP-Slot ↔ Digest-Set | teilweise (Musik/Map getrennt belegt) |
| R-AUTH-03 | Erfolgreicher iDriveLab-HU-Open mit `rhmi-authorized/` | offen — **C-POST-RHMI-002** |
| R-AUTH-04 | `rhmi_getCapabilities` Write-Fail vor CDS-Batch (Scheduling) | offen — siehe [16.12. Feldlauf](lab-results/lab-results-20261216-f20-idrivelab-044-hu-menu-cds.md) |
| R-AUTH-05 | Spotify-Slot: merged `spotify.p7b` + Spotify-DESCRIPTION unter `…music` metadata | offen — W0/W3 [DEVELOPER-RHMI-EXPERIMENTS.md](DEVELOPER-RHMI-EXPERIMENTS.md) |

---

## 10. Repro (Quellen lesen)

```bash
# Kit-Helfer
sed -n '1,30p' ~/projects/IDriveConnectKit/core/src/jvmMain/kotlin/io/bimmergestalt/idriveconnectkit/RHMIUtils.kt

# Musik-Lifecycle
rg -n 'rhmi_setResourceCached|rhmi_create|sas_certificate' \
  ~/projects/AAIdrive/app/src/main/java/me/hufman/androidautoidrive/carapp/music/MusicApp.kt

# Asset-Pfade
sed -n '1,75p' ~/projects/IDriveConnectKitAndroid/src/main/java/io/bimmergestalt/idriveconnectkit/android/CarAppAssetResources.kt

# Hashes Multimedia-Bundle
sha256sum ~/projects/AAIdrive/app/src/main/assets/carapplications/multimedia/rhmi/ui_description.xml \
  ~/projects/AAIdrive/app/src/main/assets/carapplications/multimedia/rhmi/bmw/{images,texts}.zip
```

Feld-iDriveLab:

```bash
rg 'setResource failed|hu_menu_blocked|rhmi_blocked' \
  ~/idrive-lab/inbox/session-20261216-*/events.jsonl
```