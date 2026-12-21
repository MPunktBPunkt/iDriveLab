# F20 Feldtest — iDrive Basic Tab „Menü“ (RHMI Stufe 2 Experiment, **0.2.2**)

**Build:** `lab.idrive.basic` **0.2.2** (versionCode **44**)  
**Gerät:** OnePlus **CPH2581**, Android SDK **36**  
**Datum:** 2026-12-21, ~17:49 (Europe/Berlin)  
**Tunnel:** myBMW `127.0.0.1:4007`  
**Diagnose:** `~/idrive-lab/inbox/basic-status/status-20261221-164949Z.json`  
**Einstellung:** Schalter **RHMI-Minimal beim Anmelden mitstarten** = **an**

## Kurzfassung

| Kette | Ergebnis |
|-------|----------|
| AM `lab.idrive.basic` | **OK** — Handle **1**, `registered` |
| RHMI `lab.idrive.basic.rhmi` | **`setResource failed.`** auf DESCRIPTION (Minimal-XML) |
| RHMI-Handle HU | **21** (`_result_rhmi_create`) |
| Menü-Tipp | **`am_onAppEvent`** (kein `rhmi_triggerEvent`, weil RHMI nicht `ready`) |

Damit ist die UI-Erwartung in **0.2.2** bestätigt: eigenes Minimal-Layout unter Basic-Zertifikat wird
von der HU wie iDriveLab abgelehnt — **kein** AAIdrive-Shortcut ohne `rhmi-authorized/`-Whitelist.

## Protokoll (aus Tab **Kopieren**)

```text
phase=REGISTERED handle=1 presses=1
rhmi=FAILED setResource failed.

  17:49:33.829 -> am_create
  17:49:33.868 <- _result_am_create result=1
  17:49:33.869 -> am_addAppEventHandler
  17:49:33.899 <- _result_am_addAppEventHandler
  17:49:33.902 -> am_registerApp
  17:49:33.946 <- _result_am_registerApp
  17:49:33.949 -> rhmi_create
  17:49:34.247 -> rhmi_checkResource(DESCRIPTION)
  17:49:34.251 <- _result_rhmi_create result=21
  17:49:34.314 -> rhmi_setResource(DESCRIPTION)
  17:49:34.332 <- _result_rhmi_checkResource
  17:49:34.391 <- _result_rhmi_setResource exceptionText=setResource failed.
  17:49:39.678 <- am_onAppEvent handle=1 ident=lab.idrive.basic.am amAppId=lab.idrive.basic
```

## Diagnose-Tags (Auszug)

| Zeit (Z) | Tag | Message | Felder |
|----------|-----|---------|--------|
| 16:49:33.828 | `am` | `create` | `app=lab.idrive.basic` |
| 16:49:33.869 | `am` | `handle` | `id=1` |
| 16:49:33.948 | `rhmi` | `bootstrap` | `app=lab.idrive.basic.rhmi` |
| 16:49:33.951 | `am` | `registered` | `app=lab.idrive.basic` |
| 16:49:34.391 | `rhmi` | `failed` | `reason=setResource failed.` |
| 16:49:39.678 | `am` | `app_event` | `app=lab.idrive.basic` |

## Follow-up

- [x] Stufe-2-Experiment am F20 gemessen (Ablehnung wie Lab Minimal).
- [ ] Nächster Schritt: **freigegebenes DESCRIPTION-Paket** für `lab.idrive.basic` / SAS-Zertifikat
  (`rhmi-authorized/`, SHA-Liste) — erst dann erneut `setResource` und Menü-UI testen.

**Siehe auch:** [lab-results-20261221-f20-basic-0.2.1-hu-menu.md](lab-results-20261221-f20-basic-0.2.1-hu-menu.md) (Stufe 1),
[DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION.md](../DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION.md).