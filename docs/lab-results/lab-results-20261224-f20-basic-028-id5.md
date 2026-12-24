# F20 · iDrive Basic 0.2.8 — ID5-Digest-Feldplan (#25–#29)

**Datum:** 24.12.2026 (Vormittag)  
**APK:** 0.2.8 (58), danach Fix `reference_unavailable`  
**Exports:** `~/idrive-lab/inbox/basic-menu/run-179810*` (#15–#29)  
**launch:** `NORMAL` (Telefon-Feldmodus)  
**Referenz:** [Feldplan 0.2.7](../basic/DEVELOPER-MENU-RHMI.md#id5-feldplan-027), [RHMI-EVIDENCE](../basic/RHMI-EVIDENCE.md)

Vorgänger **#18–#23 (0.2.7):** nur `reference_unavailable` (AM-Icon ≠ `AmAppSpec.BASIC`-Singleton) — **nicht** HU-Policy.

---

## 1. Kurzfassung

| Lauf | Profil | Kernergebnis |
|------|--------|--------------|
| **#25** | `multimedia-reference` | Smartthings-SAS · **MISS → setResource failed** (Kontrolle E18) |
| **#26** | `id5-spotify-basic-rhmi` | Spotify-SAS · Primär **fehlgeschlagen** (wie #25 auf DESCRIPTION) |
| **#27** | `id5-spotify-basic-rhmi` | Spotify-SAS + **`lab.idrive.basic.rhmi`** · **MISS×3 → setResource OK → initialize OK** → Abbruch `rhmi_addActionEventHandler` |
| **#28** | `id5-spotify` | Musik-Metadaten · **Cache true×3** (nach #27) · **initialize OK** → gleicher Handler-Abbruch |
| **#29** | `id5-smartthings-control` | Smartthings-SAS · **Cache true×3** · **initialize OK** → Handler-Abbruch (**kein** Upload-Nachweis) |

**E16b:** Lauf **#27** belegt Basic-Upload der drei ID5-Bytes unter Spotify-SAS (Feldbefund, ein erfolgreicher Pfad).

---

## 2. AM vs. Spotify-Eintrag (AAIdrive vs. Basic)

| | AAIdrive (ID5-Spotify-Slot) | Basic `id5-spotify*` (bis 0.2.8) |
|---|------------------------------|-----------------------------------|
| **`am_registerApp` App-Id** | `me.hufman.androidautoidrive.music` | **`lab.idrive.basic`** (nur Icon wie Spotify) |
| **`rhmi_create` App-Id** | `…music` | Profilabhängig (`lab.idrive.basic.rhmi` oder `…music`) |
| **OEM `com.spotify.music` in AM** | gefiltert; HU zeigt Spotify-Hülle | **nicht** von Basic registriert |
| **Tipp auf HU-Eintrag** | `am_onAppEvent` an Musik-Ident | nur wenn HU **unseren** Eintrag mit `lab.idrive.basic` sendet |

Basic **startet nicht** den OEM-Spotify-AM-Eintrag und **lauscht nicht** auf `com.spotify.music`.  
Die gemeldeten **zusätzlichen Spotify-Icons/Einträge** (#27–#29) sind Folge der Kombination aus **Spotify-Icon + paralleler RHMI-Session** — nicht ein Nachbau des AAIdrive-„über Spotify starten“-Pfads.

**Versuch ab 0.2.9:** Profil **`id5-spotify-music-am`** — `am_registerApp` und RHMI-Handler wie AAIdrive (`me.hufman.androidautoidrive.music`), weiter Spotify-SAS + ID5 + Musik-Metadaten; Export enthält `amAppId`.

---

## 3. Messdetails (Auszug)

### #27 — Primärversuch (entscheidend)

- `sasAppAsset`: `secrets/sas-app-spotify.p7b`
- `rhmiMetaAppId`: `lab.idrive.basic.rhmi`
- `resourceBytes`: 92085 / 393 / 162483
- `steps`: checkResource **MISS** (D/T/I) → setResource **OK** (≈1,4 s / 80 ms / 2,6 s) → **initialize OK** (231 ms)
- `failure`: `HU_EXCEPTION` bei **`rhmi_addActionEventHandler`** (`resultKind=MALFORMED`)
- Operator: neuer Spotify-Eintrag, **nicht antippbar**; `presses=2`

### #28 / #29 — Cache nach #27

- Alle `checkResource` → **CACHED** (`result=true`), **kein** `setResource` in `steps`
- `initialize` OK — zeigt **Cache-Pfad**, nicht erneute Digest-Freigabe (#29 unter Smartthings-SAS daher für Upload-Kontrolle **nicht** verwertbar)

### Gemeinsamer Abbruch #27–#29

Nach `rhmi_addHmiEventHandler` **OK** scheitert **`rhmi_addActionEventHandler`** — kein `READY`, keine Ansicht (`VIEW_OPENED=false`, Spinner beobachtet).

---

## 4. Evidenz-Update (Vorschlag)

| ID | Änderung |
|----|----------|
| **E16b** | **FIELD** (Lauf #27) |
| **Neu** | Handler-Ident / READY unter ID5-Shell mit Basic-`eventIdent` — **OPEN** (#27–#29) |

---

## 5. Nächste Schritte

1. **0.2.9:** `id5-spotify-music-am` — prüfen ob AAIdrive-AM-Ident + Handler-Kette **READY** und Tipp auf Musik-Eintrag ermöglicht.
2. Optional Repro #27 nach klarem Spotify-Reconnect (#26 als Gegenlauf).
3. Smartthings-**Upload** nur mit frischem MISS-Pfad (Cache leeren / neue Session), nicht #29.