# F20 Tagesauswertung 23.12.2026 — iDrive Basic 0.2.6.5/6 + AAIdrive (5× Lab-Diagnose)

**Inbox:** `~/idrive-lab/inbox/`  
**Basic:** `basic-menu/run-*.json` (**14** Exporte, Läufe #1–#14)  
**AAIdrive:** `aaidrive-lab-20261223-{074407,074758,074906,075019,113523}`

Vorberichte: [AAIdrive Tiefenanalyse](lab-results-20261223-f20-aaidrive-music-deep-analysis.md), [Basic 0.2.6.5 Release](lab-results-20261223-basic-0265-release.md).  
**Ausführliche Gesamtauswertung + Repo-Daten:** [Felddaten-Paket 22.–23.12.](lab-results-20261223-f20-inbox-datapackage-auswertung.md) → [`docs/examples/f20-field-20261222-23/`](../examples/f20-field-20261222-23/README.md).  
**AAIdrive 23.12. (9× Upload, checkResource-Tabelle):** [Sessions-Auswertung](lab-results-20261223-f20-aaidrive-sessions-auswertung.md).  
**0.2.6.7 im Auto / nachgerechnete Paketdaten:** [Tiefenanalyse](lab-results-20261223-f20-tiefenanalyse-0267.md).

---

## Kurzfassung

| Spur | Ergebnis |
|------|----------|
| **Basic 0.2.6.4** (Läufe #1–#11, `launch=NORMAL`) | Wie 22.12.: eigene RHMI-Layouts → `checkResource` MISS → `setResource failed`; **`am-custom-icon`**: Eintrag + Icon + Spinner; **`am-alternative-category`**: kein sichtbarer HU-Eintrag |
| **Basic 0.2.6.5** (Läufe #12–#14, `launch=F20`, OnePlus 12) | Nur **AM-Kontrollprofile** (`am-only`, `am-custom-icon`, `am-alternative-category`); **kein** `basic-vehicle` / ZIP-Import / Aktion **101**; Export **ohne** `endReason` → Auswertung **INCOMPLETE** (→ Fix **0.2.6.6** `EXPORT_SNAPSHOT` beim Senden) |
| **AAIdrive** (9 Uploads; [Sessions](lab-results-20261223-f20-aaidrive-sessions-auswertung.md)) | Morgen: AM **Audible/VLC**, AV **Audible granted**, Aktion **336** OK; Nachmittag **18a19de** (Lab-Button **16:24 Z**), **13×** `checkResource`; **`rhmi_setData` am 23.12.: 0** trotz Cover — **18a19de** ohne Proxy-Fix; nächster Dist **`ba8be35`** |

---

## 1. iDrive Basic — alle 14 Läufe

| # | Version | Launch | Profil | RHMI | Operator (Auszug) |
|---|---------|--------|--------|------|-------------------|
| 1–2,7–10 | 0.2.6.4 | NORMAL | basic-* / am-* | FAILED bzw. OFF | Wie Feldmatrix 22.12. |
| 3–6,11 | 0.2.6.4 | NORMAL | am-* | OFF | #4,#11 `am-custom-icon`: Eintrag+Icon+Spinner |
| **12** | **0.2.6.5** | **F20** | am-only | OFF | Eintrag, kein Icon, Spinner |
| **13** | **0.2.6.5** | **F20** | am-custom-icon | OFF | Eintrag+Icon+Spinner (Kontrolle bestätigt) |
| **14** | **0.2.6.5** | **F20** | am-alternative-category | OFF | Kein Eintrag/Icon (wie 0.2.6.4) |

`analysis.interaction` bei #12–#14: `focusSent=false`, `ackSent=false` — erwartbar für reine AM-Profile ohne RHMI-Bedienpfad.

**Fehlend für Abnahme 0.2.6.5:** `basic-vehicle` mit **`launch=F20`**, optional importiertes **`multimedia-reference`**, Bedienversuch Aktion **101** mit `focusSent`/`ackSent`-Nachweis.

```bash
python3 scripts/compare-basic-field-runs.py --include-normal \
  ~/idrive-lab/inbox/basic-menu/run-*.json | jq '.profiles | keys'
python3 scripts/analyze-inbox-f20-day.py --day 2026-12-23 --compare-basic
```

---

## 2. AAIdrive — fünf Uploads

| Ordner (CET) | Journal (live) | Schwerpunkt |
|--------------|----------------|-------------|
| 074407 | ~1,0 MB kumulativ | Erste Fahrt: **Audible/VLC** `am_registerApp`, **AV granted**, **336** |
| 074758–075019 | Rotation-Segmente | CDS + `am_sync` |
| **113523** (~12:35) | ~803 KB | Nachmittag; `id5Playback` zuletzt false/true gemischt; **kein** frisches `av_requestConnection` in Top-RPC |

Musik-Journal (113523, `--since 2026-12-23`): `spotify_connect_failed` (OAuth), `notificationListenerGranted=true`, viele `cds_onPropertyChangedEvent`.

**Cover vs. Journal:** Operator — Spotify-Cover auf HU (bei Titelwechsel „doppelt“ = zwei Albumart-Modelle in `PlaybackView`). Technisch müssen das `rhmi_setData`-JPEGs sein; im labdbg-Journal fehlen sie, weil **sync** `rhmi_setData` bisher im Proxy **nicht** geloggt wurde (nur `RHMIApplicationEtchBackground`).

---

## 3. Abgeleitete Maßnahmen (umgesetzt)

| Maßnahme | Repo | Status |
|----------|------|--------|
| **Senden** schließt offene Feld-Läufe (`EXPORT_SNAPSHOT`) | iDriveLab **0.2.6.6** | umgesetzt |
| **Multimedia-Referenz-Shell** (Demo-Metadaten, Sim) | iDriveLab **0.2.6.7** | umgesetzt — [Doku](../basic/DEVELOPER-MENU-RHMI.md#multimedia-shell-0267) |
| Inbox-Tagesauswertung Basic+AAIdrive | `scripts/analyze-inbox-f20-day.py` | umgesetzt |
| **`rhmi_setData`-Fallback** für sync-Etch (Cover-Forensik) | AAIdrive `LabRemotingServerProxy` | umgesetzt — **neues labdbg-APK** bauen/installieren |
| Nächster Feldversuch Basic | Operator | `basic-vehicle` + ZIP, **Feldtest beenden** vor Vergleichsexport |
| Spotify-Suche / YouTube-Liste | Operator + AAIdrive | OAuth; YouTube einblenden (Swipe) |

---

## 4. Nächste Schritte (Priorität)

1. **OnePlus 12:** Basic **0.2.6.7** holen → F20-Feldtest → **`am-custom-icon`** (Kontrolle) → importiertes **`basic-vehicle`**-Paket → Aktion **101** → **Feldtest beenden** → Senden.
2. **7T/Sim:** `multimedia-reference` mit ID5-Bundle → nach `READY` [Shell-Bedienung](../basic/DEVELOPER-MENU-RHMI.md#multimedia-shell-0267) (Transport, Demo-Cover im Export).
3. **AAIdrive:** labdbg mit Proxy-`setData`-Log neu bauen, Fahrt + **eine** Lab-Diagnose nach Ende; `rhmi_setData` mit `bytes:>3000` erwarten.
4. **Spotify:** OAuth in **Musik → Berechtigungen** (Suche HU).
5. Host: `analyze-inbox-f20-day.py --day 2026-12-23` nach nächster Session.

---

## Verweise

- [DEVELOPER-MENU-RHMI — F20-Feldtest](../basic/DEVELOPER-MENU-RHMI.md#f20-feldtest)
- AAIdrive: `docs/lab-music-diagnostics.md`