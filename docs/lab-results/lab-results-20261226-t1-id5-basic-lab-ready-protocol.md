# T1 — `id5-basic-lab` · BASIC_LAB READY (Feldmessung A-2026-191)

**Stand:** 26.12.2026 · **Ziel:** Exit-Kriterium 6 — Reference-Policy **`BASIC_LAB`** am echten F20 bis **`rhmiPhase=READY`**, ohne RHMI-Inhalt nach READY.

**Voraussetzung:** Debug-APK **≥ 0.2.21.0** (`versionCode` 73); Policy ab **0.2.17** — Run **#41** (`launch=NORMAL`) ist der Gegenbeweis, kein RHMI-Fehler.

## Testprofil

| Feld | Wert |
|------|------|
| `profile` | `id5-basic-lab` |
| `build` | `0.2.21.0` / `versionCode` 73 (oder neuer) |
| Menü-Launch | **`F20`** (nicht `NORMAL`) |
| `referencePolicy` | **`BASIC_LAB`** |
| DESCRIPTION / SAS / Resource-Paket | unverändert (Spotify-ID5-Bundle) |

## Erwarteter Ablauf (Wire)

```
AM create → register → SAS → rhmi_create → setResource(DESCRIPTION)
→ rhmi_initialize → rhmi_addActionEventHandler(actionId=-1) → READY
```

Danach **sofort stoppen** — keine weiteren RHMI-Schreibvorgänge.

## Operator-Schritte

1. Debug-APK installieren, F20 verbinden (RFCOMM/myBMW wie üblich).
2. Tab **Menü** → Launch **`F20`** wählen.
3. Profil **ID5 RHMI Lab** (`id5-basic-lab`).
4. **Anmelden** / Menü-Session starten, bis UI **`RHMI READY`** zeigt.
5. **Nicht** die Spotify/ID5-App auf der HU öffnen (kein AM-Icon-Druck).  
   Erster HU-Öffnen löst `openRhmiOnPress` aus → `rhmi_triggerEvent` + volles Shell-`setData` (inkl. `id5MenuLab`).
6. **Id5 Lab Console:** nicht **Publizieren**, kein Image Lab, keine Slideshow, keine Toolbar-ACKs.
7. Menü-Session **beenden** (Trennen / Stopp).
8. Feldlauf exportieren (Assistent / SFTP-Inbox) **oder** parallel Evidence-JSON nur wenn später M1 folgt (T1 selbst braucht kein Lab-Evidence).

## Erfolgskriterien im Feldexport (`idrive.basic.field-runs.v1`)

| Schlüssel | Erwartung |
|-----------|-----------|
| `profile` | `id5-basic-lab` |
| `launch` | `F20` |
| `referencePolicy` | `BASIC_LAB` |
| `failure` | absent |
| `rhmiPhase` (Ende) | `READY` |
| `presses` | **0** (kein HU-App-Öffnen) |
| Timeline | `rhmi_addActionEventHandler` mit **`actionId=-1`**; kein `reference_unavailable` |
| `rhmi_setData` | **keine** TX nach READY (oder nur Bootstrap — kein Shell-Publish) |

`referencePolicy=BASIC_LAB` im Export entspricht **`referenceAllowed=true`** für dieses Profil unter `launch=F20` ([`CarService.kt`](../../app-basic/src/main/kotlin/lab/idrive/basic/CarService.kt) setzt `f20ReferenceConfirmed`).

## Mindest-Metadaten (Run-Notiz / TA-Evidence)

```text
experiment_id=T1-basic-lab-ready
profile=id5-basic-lab
build=0.2.21.0
versionCode=73
launch=F20
referencePolicy=BASIC_LAB
SAS result, rhmi_handle, setResource, initialize, addActionEventHandler, actionId=-1
rhmiPhase=READY, READY timestamp, AM handle
```

## Danach: M1 (Mirror-Lab POC)

Siehe [ID5-BASIC-LAB-PROFILE](../basic/ID5-BASIC-LAB-PROFILE.md) Image Lab · Ab **0.2.22.0**: Testkarte **512×288**, `imageJournal` im Evidence-Export.

**T2 (E22 #39)** und **M1** strikt getrennte Sessions — nicht in einem Lauf mischen.

## Verweise

- Feldtag #41/#42: [lab-results-20261226-f20-basic-0216-field.md](lab-results-20261226-f20-basic-0216-field.md)
- Profil: [ID5-BASIC-LAB-PROFILE.md](../basic/ID5-BASIC-LAB-PROFILE.md)
- READY + `actionId=-1`: [lab-results-20261224-f20-basic-0212-run34-ready.md](lab-results-20261224-f20-basic-0212-run34-ready.md)