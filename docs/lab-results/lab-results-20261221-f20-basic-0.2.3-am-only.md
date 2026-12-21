# F20 Feldtest — iDrive Basic **0.2.3** Profil **am-only** (Stufe 1 Regression)

**Build:** `lab.idrive.basic` **0.2.3** (versionCode **45**)  
**Profil:** `am-only` — **AM nur (Stufe 1)**, kein RHMI-Bootstrap  
**Gerät:** OnePlus **CPH2581**, Android SDK **36**  
**Datum:** 2026-12-21 ~21:20–21:22 (Europe/Berlin)  
**Diagnose:** `status-20261221-202155Z.json` (primär), Bestätigung `status-20261221-202446Z.json` (gleiche AM-Zeiten)  
**Tunnel:** myBMW (AUTHENTICATED, `telemetryLive`)  
**Tageskontext:** [lab-results-20261221-f20-basic-menu-tagesauswertung.md](lab-results-20261221-f20-basic-menu-tagesauswertung.md)

## Kurzfassung

| Prüfpunkt | Ergebnis |
|-----------|----------|
| AM-Registrierung | **OK** — Handle **1**, Phase `REGISTERED` |
| `resultKind` in Kopier-Log | **`resultKind=INT`** bei `_result_am_create result=1` |
| RHMI | **OFF** (`rhmi=-`, kein `rhmi_create` im Log — erwartet für `am-only`) |
| Menü-Tipp | **1×** `am_onAppEvent`, `amAppId=lab.idrive.basic` |

Regression gegen [0.2.1 Stufe 1](lab-results-20261221-f20-basic-0.2.1-hu-menu.md): gleiches AM-Verhalten; **0.2.3** liefert zusätzlich typisierte `result`-Felder im Tab-Protokoll.

## Protokoll (Tab **Kopieren**, nach Tipp)

```text
iDrive Basic 0.2.3 — AM lab.idrive.basic
profile=am-only AM nur (Stufe 1)
phase=REGISTERED am=1 rhmi=- presses=1
rhmi=OFF  check=

  21:20:39.942 -> am_create
  21:20:40.010 <- _result_am_create result=1  resultKind=INT
  21:20:40.027 -> am_addAppEventHandler
  21:20:40.103 <- _result_am_addAppEventHandler
  21:20:40.109 -> am_registerApp
  21:20:40.171 <- _result_am_registerApp
  21:21:36.079 <- am_onAppEvent handle=1  ident=lab.idrive.basic.am  amAppId=lab.idrive.basic  amEventDetail=lab.idrive.basic · lab.idrive.basic.am
```

## Diagnose-Tags (Auszug)

| Zeit (Z) | Tag | Message |
|----------|-----|---------|
| 20:20:39.941 | `am` | `create` |
| 20:20:40.027 | `am` | `handle` id=1 |
| 20:20:40.173 | `am` | `registered` |
| 20:21:36.080 | `am` | `app_event` |

Keine `rhmi/*`-Tags (Profil `am-only`).

Zwischen-Upload **202111Z**: nur `registered`, noch kein `app_event` (Diagnose vor HU-Tipp).

## Log-Vollständigkeit (Tab Kopieren)

Für `am-only` ist die AM-Sequenz plus ein `am_onAppEvent` **ausreichend und vollständig**; fehlende `resultKind` auf Handler/Register = HU ohne `result`-Feld bei Erfolg. Kein Etch-Rohjournal in Basic-Diagnose.

## Offen / Nächster Lauf

- [ ] Profil **`basic-minimal`**: `_result_rhmi_checkResource` mit `resultKind` und Pfad **CACHED → initialize** vs **MISS → setResource** — [Vorlage](lab-results-TEMPLATE-basic-f20-0.2.3-checkresource.md).

**Referenzen:** [RHMI-EVIDENCE.md](../basic/RHMI-EVIDENCE.md), [DEVELOPER-MENU-RHMI.md](../basic/DEVELOPER-MENU-RHMI.md).