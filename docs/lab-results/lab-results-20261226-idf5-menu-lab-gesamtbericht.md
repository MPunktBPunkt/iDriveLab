# ID5-Menü-Lab — Gesamtbericht Beschriftung, Symbole, Apps-Listen (26.12.2026)

**Auslöser:** Debug-Session am **7T** (RHMI-Debugkanal, `rhmi_diagnose`), Auswertung der AAIdrive-Aufzeichnungen vom **23.12.**, Feldläufe **#38** (25.12.) und Menü-Lab in **iDrive Basic 0.2.18–0.2.19** (lokal).  
**Normativ:** [ID5-DESCRIPTION-MAP](../basic/ID5-DESCRIPTION-MAP.md) · [Toolbar-Korrelation AAIdrive ↔ Basic](lab-results-20261225-f20-e22-toolbar-aaidrive-basic-desk-correlation.md) · [AAIdrive Tiefenanalyse 23.12.](lab-results-20261223-f20-aaidrive-music-deep-analysis.md) · [Dummy-Listen-Lab](lab-results-20261226-idf5-menu-dummy-lists.md)

---

## 1. Kurzfassung

| Thema | Stand Basic (Menü-Lab) | AAIdrive / F20-Referenz |
|--------|------------------------|-------------------------|
| **Toolbar-Beschriftung** (Long-Press / Tooltip) | `rhmi_setData` **String** auf **464–474** (Apps … Wiederholen) | Gleicher Pfad (`PlaybackView.initWidgetsLater`) |
| **Listen-Titel** nach Navigation | String auf **511** (Apps), **550** (Suche), **524** (Queue), … | `state.getTextModel()` z. B. `MUSIC_APPLIST_TITLE` → **„Apps“** |
| **Listeninhalt** | Dummy **Action1…5** auf **515**, **554**, **530**, … ab **READY** | Echte Daten: Discovery, Browse, Queue, Custom Actions |
| **Sidebar links (458)** | **Zurück / Titel / Nächster**, IMAGEID **160/161** | Gleiches **10-Spalten**-`PlaylistItem`-Encoding |
| **App-Liste bei „Apps“** | **Noch nicht** produktiv — nur Platzhalter auf **515** | `AppSwitcherView` + `validApps` + 3-Spalten-Zeilen (Checkmark, **48×48**-Icon, Name) |
| **Zufallswiedergabe** | Lab-Tooltip **„Zufall“**; fälschlich Dummy-**Liste** auf State **18** | **Kein** Listen-Screen — `toggleShuffle()` + **`RHMIActionAbort`**, Tooltip dynamisch (z. B. „Zufallswiedergabe“) |
| **AM-Liste** (Connected Drive / Medien) | Basic: optional **`am_registerApp`** (eigener Eintrag), **nicht** die Spotify-Innen-App-Liste | Audible/VLC per **`am_registerApp`**; Spotify auf ID5 oft **ohne** AM-Eintrag |

**Fazit:** Beschriftungen und statische Symbole sind über **`rhmi_setData`** gut beherrschbar, sobald SAS/RHMI **READY** ist. **Gefüllte** App-, Browse- und Queue-Listen erfordern dieselbe RHMI-Tabelle wie AAIdrive, aber **zusätzliche Telefonlogik** (Medien-Sessions, AV-Kontext, Browse-API). Der Debugkanal eignet sich zum Verifizieren von Snapshots; **`rhmi_diagnose`** meldet ohne aktive HU-Session **`rhmi_session_inactive`**.

---

## 2. Sichtbare Shell und Navigationsmodell

Die HU-Fotos vom **25.12.** zeigen **`audioHmiState` 24** (Spotify-ID5-Layout), nicht die Achter-Toolbar von State **10**.

```mermaid
flowchart LR
  subgraph hu [HU DESCRIPTION]
    TB[Toolbar 6 Tasten]
    PL[Playlist 458 links]
    META[Titel/Artist/Cover 447/445/456]
    ST[hmiState 11 Apps / weitere States]
  end
  subgraph phone [Telefon]
    ACK[rhmi_ackActionEvent confirmId=1]
    SD[rhmi_setData String / Table / IMAGEID]
  end
  TB -->|rhmi_onActionEvent 198-243| ACK
  ACK --> SD
  SD --> ST
  SD --> PL
  SD --> META
```

Jeder Toolbar-Druck ist in der XML ein **`combinedAction`**: Die HU kann **lokal** einen Ziel-**State** fokussieren; gefüllte Listen und korrekte Tooltips kommen erst, wenn das Telefon **`rhmi_setData`** (und ACKs) liefert — exakt das Muster aus AAIdrive-Journal **23.12.** (ACK **198** → Listen-Events **272** → `triggerEvent` / Tabellen).

---

## 3. Wie Einträge beschriftet werden

### 3.1 Toolbar-Tooltips (die sechs Icons unten)

| Modell-ID | Typ | Basic-Menü-Lab | AAIdrive-String (DE-Übernahme) |
|-----------|-----|----------------|--------------------------------|
| **464** | `raDataModel` | Apps | `MUSIC_APPLIST_TITLE` |
| **466** | `raDataModel` | Durchsuchen | `MUSIC_BROWSE_TITLE` |
| **468** | `raDataModel` | Warteschlange | `MUSIC_QUEUE_TITLE` |
| **470** | `raDataModel` | Aktionen | Custom-Actions-Titel (Buch-Taste) |
| **472** | `raDataModel` | Zufall | Shuffle-Tooltip (wird dynamisch gesetzt) |
| **474** | `raDataModel` | Wiederholen | Repeat-Tooltip |

**Wire:** `rhmi_setData(handle, modelId, String)` — kein TEXTDB-Upload nötig, solange die Shell bereits autorisiert ist.

**Feld (#38, 25.12.):** Alle sechs Toolbar-Paare (**Select 238–243**, **Druck 198–213**) am F20 bestätigt; Beschriftung sichtbar erst ab **0.2.18** Menü-Lab bzw. wenn Tooltips gesetzt werden (vorher leere OEM-Strings aus IMAGEDB/TEXTDB-Defaults).

### 3.2 Listen- und Screen-Titel

Nach Navigation öffnet die DESCRIPTION jeweils einen **`hmiState`** mit **`textModel`**:

| Ziel (Toolbar 1–4) | State (Kurz) | Titel-Modell | Listen-Modell | Select-Action (Beispiel) |
|--------------------|--------------|--------------|---------------|---------------------------|
| **Apps** | **11** | **511** | **515** | **272** |
| **Durchsuchen** | **12** (u. a.) | **550** | **554** | Browse-spezifisch |
| **Warteschlange** | **12** | **524** | **530** | Queue |
| **Aktionen** (Buch) | **18** | **569** | **570** | Custom Actions |

**Apps-State in XML:** `hmiState id="11" textModel="511"` mit Liste **`list id="60" model="515" action="256" selectAction="272"`** — bis zu **fünf** paralleler Listen (**515, 517, 519, 521, 523**) für Kategorien/Spaltenlayout der OEM-Oberfläche.

Basic setzt heute:

- **`511` → `"Apps"`** (und analog Titel für andere Ziele),
- Zeilen nur auf **einer** Liste (`515` …), nicht auf allen fünf Spalten.

### 3.3 Sidebar-Playlist (458) — Texte, nicht Toolbar

Modell **458** (`modelType=PlayList`, **10 Zellen/Zeile**):

| Zeile | Label (Basic-Lab) | Spalte mit Text (AAIdrive) |
|-------|-------------------|----------------------------|
| 0 | Zurück | `firstText` |
| 1 | Aktueller Tracktitel | `firstText` (Mitte) |
| 2 | Nächster | `firstText` |

Zusätzlich **`rhmi_setData` Int** auf **459** (Fokuszeile = 1) ist in AAIdrive üblich; Basic fokussiert über Tabelleninhalt.

**Audible-Parität:** Operator sah **Nächster** aus; Basic demonstriert deaktiviertes **Nächster** bei Ziel **Warteschlange** (`playlistSkipFlags`).

### 3.4 TEXTDB vs. Runtime-Strings

Statische OEM-Texte (z. B. Plugin-Name **„Spotify“**, TEXTDB-Eintrag **163**) liegen in **TEXTDB**. Für **dynamische** Menüs überschreibt AAIdrive fast alles per **`setData` auf `raDataModel`** — das ist der für Basic relevante Pfad (kein neues DESCRIPTION hochladen).

---

## 4. Symbole austauschbar — wo und wie

### 4.1 Regel: Modelltyp entscheidet den Payload-Typ

| UI-Ort | Modell-IDs | Typ in XML | Korrektes `setData` | Falsches `setData` (Feld 25.12.) |
|--------|------------|------------|---------------------|--------------------------------|
| **Toolbar-Icons** | **465–475** | `imageIdModel` | **`IMAGEID`** (154–159 Default) | JPEG → **`MALFORMED`**, leere Toolbar |
| **Cover / große Bilder** | **456, 455**, … | `raImageModel` | **`IMAGEDATA`** (JPEG) | — |
| **Shuffle/Repeat-Icon** | an Button gebunden | `imageIdModel` | **`IMAGEID`** wechseln (`SHUFFLE_OFF` / `ON` in IMAGEDB) | — |
| **Listenzeile Icon** | Zelle in `RHMIDataTable` | Tabellenzelle | **`IMAGEDATA`** (JPEG) **oder** **`IMAGEID`** | — |
| **Playlist links** | Spalte 1 pro Zeile | 10-Spalten-Row | IMAGEID **160/161** für Skip | 3-Spalten-Phone-Menü auf **458** → falsches Layout (E28, 25.12. dokumentiert) |

Implementierung in Basic: [`RhmiDataTable.kt`](../../protocol/src/main/kotlin/lab/idrive/protocol/etch/RhmiDataTable.kt) — `IconMenuRow(iconJpeg, iconImageId)`, `encodePlaylistItemRow`, `encodeAudioHmiPlaylist`.

### 4.2 App-Liste (515) — AAIdrive-Zeilenformat

`AppSwitcherView` baut **3 Spalten** pro Zeile:

1. **Spalte 0:** leer oder **Checkmark-`IMAGEID`** (aktive App),
2. **Spalte 1:** **`IMAGEDATA`** — App-Icon **48×48** JPEG aus `PackageManager`,
3. **Spalte 2:** App-Name (`String`).

**Symbole austauschbar:** pro Zeile beliebiges JPEG in Spalte 1 oder feste **IMAGEID** aus **IMAGEDB** (Checkmark). Basic Dummy-Listen nutzen noch den **3-Byte-Platzhalter** (`1,2,3`) aus Simulator-Tests — Feld: Icons in der App-Liste **noch nicht** bewusst gesetzt.

### 4.3 AM-Icons (separater Kanal)

Einträge in der **HU-Medienliste außerhalb** der Spotify-Shell (Connected Drive / App-Picker) kommen von **`am_registerApp`** mit **48×48**-Bitmap — **nicht** identisch mit RHMI-Liste **515**. AAIdrive 23.12.: **Audible**, **VLC** registriert; **Spotify** bei ID5 oft **`spotifyExcludedFromAm`** (Steuerung über RHMI-Shell + Session).

### 4.4 Debug-RPC (25.12. Batterie-Script)

`rhmi_set_data_image` / IMAGEID-Restore für Toolbar dokumentiert in [Tagesauswertung 25.12.](lab-results-20261225-f20-basic-0215-dec25-tagesauswertung.md): **465→154 … 475→159** stellt Toolbar wieder her.

---

## 5. „Zufallswiedergabe“ im HU-Bild

**Beobachtung:** In Screenshots / HU erscheint beim **fünften** Toolbar-Icon lang der Text **„Zufallswiedergabe“** (oder Varianten je nach Shuffle-Status).

**AAIdrive-Verhalten (Referenz):**

- Taste **5** = **`shuffleButton`**, nicht „Aktionen öffnen“.
- Aktion **210/242**: ruft **`controller.toggleShuffle()`** auf und wirft **`RHMIActionAbort`**, damit die HU **nicht** auf den gleichen Ziel-State wie die **Buch-/Custom-Actions**-Taste navigiert.
- Tooltip und Icon werden in **`redrawShuffleButton()`** aus Übersetzungen + **`musicImageIDs.SHUFFLE_OFF/ON`** aktualisiert — daher **„Zufallswiedergabe“** als **String auf Modell 472**, kein eigener Listen-Screen.

**Basic Menü-Lab (0.2.18/19) — Abweichung:**

- Tooltip **472** = kurz **„Zufall“** (statisch).
- Mapping führt fälschlich zu **State 18 / Liste 570** mit **Shuffle1…Shuffle5** — das ist **nur Lab-Platzhalter**, nicht AAIdrive-semantisch.

**Empfehlung:** Produktpfad für Taste 5 = **ACK + Shuffle-Status** (MediaSession), **keine** `setData`-Liste; optional **IMAGEID** auf **473** und String auf **472** wie AAIdrive.

**Operator #38:** Taste 5 als **„Aktionen“** kommentiert — HU-Iconografie kann Buch vs. Shuffle verwechseln; Wire **242/210** ist eindeutig Shuffle-Pfad in ID5-`AudioHmiState`.

---

## 6. Was passiert, wenn du auf „Apps“ tippst?

### 6.1 Zwei Ebenen (wichtig für Planung)

| Ebene | Was der Nutzer sieht | Mechanismus |
|-------|----------------------|-------------|
| **A — RHMI-Innenansicht „Apps“** | Titel **Apps**, Liste der **Musik-Apps** (Spotify, Audible, …) innerhalb der Spotify-Shell | Toolbar → State **11**, **`rhmi_setData`** auf **511** + **515** |
| **B — AM / Connected Drive** | App-Kacheln in der äußeren Medienliste | **`am_registerApp`** (eigener Etch-Dienst) |

AAIdrive nutzt **beides**: RHMI für die Shell, AM für dynamische Drittapps (23.12.: Audible/VLC). Spotify auf ID5 oft nur in **A** (Session + RHMI), nicht in **B**.

### 6.2 Ablauf AAIdrive (Apps-Innenliste) — Soll-Prozess für Basic

1. **HU:** `rhmi_onActionEvent` **198** (Druck) oder **238** (Select) — Toolbar Taste 1.  
2. **Telefon:** sofort **`rhmi_ackActionEvent(..., confirmId=1, true)`**.  
3. **HU:** wechselt Fokus auf **`hmiState` 11** (laut `combinedAction` / lokale Navigation).  
4. **Telefon / AppSwitcherView:**  
   - `state.textModel` = **„Apps“** (`MUSIC_APPLIST_TITLE`),  
   - `appDiscovery.discoverAppsAsync()` → `validApps` (MediaSession-Scan, Notification-Listener, Filter),  
   - `listApps.model` = **RHMIDataTable** mit Zeilen aus **`MusicAppInfo`** (Icon + Name),  
   - optional **FocusEvent** mit Listenindex der **aktuellen** App.  
5. **HU:** `rhmi_onActionEvent` **272** (Zeile gewählt) → **`av_requestContext(app)`** wechselt Player-Kontext.  
6. **Parallel:** `updateAmApps()` → **`am_registerApp`** für Apps, die in der **AM-Liste** erscheinen sollen (Spotify gefiltert wenn ID5-Playback aktiv).

Journal **23.12. ~11:45Z:** **198** ACK → **272** ACK — genau dieses Muster.

### 6.3 Was Basic heute macht (0.2.19)

| Schritt | Basic |
|---------|--------|
| Tooltips **464–474** | ja, ab Shell-Start |
| ACK Toolbar / Listen-Nav-IDs | ja (`confirmId=1`, Menü-Lab) |
| Titel **511 = Apps** | ja |
| Liste **515** | **Action1…Action5** (Dummy), **keine** echten Paketnamen/Icons |
| `validApps` / Discovery | **nein** |
| `av_requestContext` | **nein** (kein vollwertiger AV-Musikstack in Basic) |
| Zeilen-Klick **272** | ACK, aber **keine** App-Umschaltung |

**Warum das reicht zum Wire-Lernen:** Export/Debug zeigt **`rhmi_setData`** mit **`modelId=515`** und Tabellengröße — HU kann Liste rendern, ohne dass Produktlogik fertig ist.

**Was für echte Apps fehlt:**

1. **`MusicAppDiscovery`-Äquivalent** — welche Pakete sind steuerbar (Sessions, Hide-Liste, Spotify-Sonderfall).  
2. **Zeilen-Encoder** wie `AppSwitcherView.convertRow` (Checkmark + JPEG + Name).  
3. **Lifecycle:** bei Fokus State 11 / erstem **198** Liste neuzeichnen; bei App-Wechsel Checkmark-Spalte aktualisieren.  
4. Optional **AM-Sync** wenn Einträge auch außerhalb der Shell sichtbar sein sollen.

### 6.4 Durchsuchen / Bibliothek / Playlists (Taste 2 und 4)

| Taste | AAIdrive | Datenquelle | RHMI-Ziel (Basic-Lab) |
|-------|----------|-------------|------------------------|
| **2 Lupe** | `BrowseView.pushBrowsePage` — Hierarchie **Bibliothek**, Ordner, ggf. `SearchInputView` | `MusicController` / Web-API (Spotify: OAuth nötig — Operator 23.12. **Suche kaputt**) | **550 / 554** Dummy |
| **4 Buch** | **Custom Actions** (Kapitel, Geschwindigkeit, …) | `MusicMetadata.customActions` | **569 / 570** Dummy |
| **3 Queue** | `EnqueuedView` | Warteschlange der Session | **524 / 530** Dummy |

**Fazit:** „Apps“ ist der **einfachste** nächste echte Listenpfad (diskrete Apps, begrenzte Zeilenzahl). **Browse/Playlists** brauchen paginierte Bäume und ggf. OAuth — gleiche **`rhmi_setData`-Tabelle**, mehr Telefon-State.

---

## 7. Debug-Session 26.12. (7T, beendet)

| Punkt | Ergebnis |
|-------|----------|
| Kanal | Nach Neustart **RPC+SSH**; Auth ok; wedged **CLOSE-WAIT**-Sockets nach vielen Tests — **Kanal schließen/öffnen** oder App neu starten hilft |
| Transport Desk | **`adb forward tcp:18766 tcp:18765`** zuverlässiger als `adb reverse`, wenn SSH-Reverse auf **192.168.178.187:18765** nicht lauscht |
| Token | Nur der in **EncryptedSharedPreferences** / aktuelles Logcat gilt; ältere kopierte Tokens → **`bad_token`** |
| `rhmi_diagnose` | Mit offenem Kanal aber **`rhmiPhase=IDLE`** → **`rhmi_session_inactive`** — Menü/READY am Sim oder F20 nötig |
| Telefon-Build beim Test | **`0.2.16.1`**; Menü-Lab **0.2.19** lokal, noch nicht auf 7T installiert |

---

## 8. Evidenz-Matrix

| ID / Lauf | Aussage |
|-----------|---------|
| **AAIdrive 23.12.** | Apps-Pfad AM+AV; **511/515**-Semantik; **272**; Spotify nicht in AM bei ID5 |
| **Basic #38** | Toolbar-IDs **FIELD**; Listeninhalt ohne Menü-Lab noch nicht Thema |
| **Basic 25.12. DEBUG** | Shell-Strings/Cover **DEBUG**; IMAGEID-Toolbar-Restore |
| **Menü-Lab 0.2.18** | Tooltips + Listen bei Toolbar-Öffnung |
| **Menü-Lab 0.2.19** | Listen ab **READY**, **458** 10-Spalten |
| **Offen** | Echte **515**-App-Zeilen; Shuffle ohne Dummy-Liste; E22 Produkt-ACK #39 |

---

## 9. Empfohlene Implementierungsreihenfolge (Basic)

1. **Apps (515):** `validApps` aus `MediaSessionManager` (minimal) → `encodePhoneMenuRows` mit **echten Icons** (48×48 JPEG) + Namen; auf **272** Paket aus Zeile → Kontextwechsel (zunächst Log / Toast, später AV).  
2. **Symbole:** pro Zeile `iconImageId` oder JPEG; Checkmark-Spalte für aktive App.  
3. **Shuffle/Repeat:** Tooltips **472/474** + **IMAGEID 473/475** an Session koppeln; **`RHMIActionAbort`**-Semantik nachbauen (kein Listen-State für Taste 5).  
4. **Queue (530):** MediaSession-Queue oder Lab-Fixliste.  
5. **Browse (554):** erst nach Spotify-OAuth oder lokaler Datei-Browse — gleicher Table-Encoder.

---

## 10. Verweise im Repo

| Dokument / Code | Inhalt |
|-----------------|--------|
| [`RhmiId5MenuLab.kt`](../../feature-rhmi/src/main/kotlin/lab/idrive/feature/rhmi/RhmiId5MenuLab.kt) | IDs, Dummy-Prefixe, ACK-Menge |
| [`RhmiMultimediaShell.kt`](../../feature-rhmi/src/main/kotlin/lab/idrive/feature/rhmi/RhmiMultimediaShell.kt) | Snapshot, **458**-Encoding |
| [`multimedia-shell-bindings.json`](../../app-basic/src/main/assets/multimedia-shell-bindings.json) | `id5MenuLab: true` |
| AAIdrive `AppSwitcherView.kt` | Referenz **515**-Zeilen |
| AAIdrive `PlaybackView.kt` | Tooltips, Shuffle-Abort |
| HU-Fotos | [`docs/basic/screenshots/`](../basic/screenshots/) (25.12.) |

---

*Bericht erstellt nach Ende der Debug-Session am 26.12.2026; baut auf Desk-Korrelation und F20-Feldläufen auf, ohne neue Rohdaten aus dem Fahrzeug am Berichtstag.*