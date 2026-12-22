# F20 Feldtest — iDrive Basic **0.2.4** `checkResource` + AM-Regression

**Build:** `lab.idrive.basic` **0.2.4** (versionCode **46**)  
**Datum:** 2026-12-22, ~08:20–08:23 (Europe/Berlin)  
**Profil A:** `basic-minimal` — Basic minimal (DESCRIPTION)  
**Profil B:** `am-only` — AM nur (Stufe 1), danach **1×** HU-Menütipp  
**Tunnel:** myBMW (AUTHENTICATED vor Anmeldung Menü — aus Session-Kontext)  
**Diagnose-Upload:** nach Lauf optional `~/idrive-lab/inbox/basic-status/status-*.json` (**Diagnose senden**)

## Kurzfassung

| Lauf | Kette | Ergebnis |
|------|--------|----------|
| **A** `basic-minimal` | AM **1** → RHMI **21** → `checkResource` **MISS** → `setResource` | **`setResource failed.`** (wie 0.2.2, jetzt mit **BOOL**-Pfad belegt) |
| **B** `am-only` | AM **1**, RHMI aus | **OK** — `am_onAppEvent`, `presses=1` |

Offener Messpunkt aus der [0.2.3-Vorlage](lab-results-TEMPLATE-basic-f20-0.2.3-checkresource.md) ist damit **geschlossen** (E4/E5).  
Ursache der Ablehnung bleibt **Whitelist/Digest**, nicht blindes `checkResource` (E6).

## Desk (W0) — DESCRIPTION vs. `sas-app.p7b`

Asset `rhmi_basic_minimal_description.xml`: **933 B**, SHA-256 **`7a68e6b55cf815c4464c97b3b66e91dcdedef76c40f7056e83541b2e1a737e7e`**, MD5 (Cache-ID) **`615d1bed6b9e38b8b93f079caf1bc272`**.

```bash
python3 tools/rhmi-digest-matrix.py \
  --cert ~/idrive-lab/dist/sas-app.p7b \
  --description app-basic/src/main/assets/rhmi/rhmi_basic_minimal_description.xml
```

→ `in SAS.Digests.RHMIDescriptions: **NO**` (Roh-P7B ohne lesbare Digest-ASCII — wie in anderen W0-Läufen; Wire-Merge am Fahrzeug bleibt maßgeblich).

## Lauf A — Protokoll (Tab **Kopieren**)

```text
iDrive Basic 0.2.4 — AM lab.idrive.basic
profile=basic-minimal Basic minimal (DESCRIPTION)
phase=REGISTERED am=1 rhmi=21 presses=0
rhmi=FAILED setResource failed. check=DESCRIPTION miss (result=false  resultKind=BOOL)
rhmi-steps:
  rhmi_create DONE
  rhmi_checkResource DONE DESCRIPTION miss (result=false  resultKind=BOOL)
  rhmi_setResource FAILED
  rhmi_initialize PENDING
  rhmi_addHmiEventHandler PENDING
  rhmi_addActionEventHandler PENDING
HU errors:
  08:20:40.544 _result_rhmi_setResource: setResource failed.
  08:20:40.545 rhmi: setResource failed.
Log:
  08:20:40.180 -> am_create
  08:20:40.216 <- _result_am_create result=1  resultKind=INT
  08:20:40.217 -> am_addAppEventHandler
  08:20:40.280 <- _result_am_addAppEventHandler
  08:20:40.284 -> am_registerApp
  08:20:40.348 <- _result_am_registerApp
  08:20:40.380 -> rhmi_create
  08:20:40.397 <- _result_rhmi_create result=21  resultKind=INT
  08:20:40.400 -> rhmi_checkResource(DESCRIPTION)
  08:20:40.454 <- _result_rhmi_checkResource result=false  resultKind=BOOL
  08:20:40.457 <- rhmi_checkResource DESCRIPTION miss (result=false  resultKind=BOOL)
  08:20:40.488 -> rhmi_setResource(DESCRIPTION)
  08:20:40.544 <- _result_rhmi_setResource resultKind=MALFORMED  exceptionText=setResource failed.
```

### Interpretation A

| Schritt | Beobachtung |
|---------|-------------|
| `checkResource` | `result=false`, `resultKind=BOOL` → HU hat **keinen** Cache-Treffer (MD5/Größe) → Pfad **MISS** |
| `setResource` | HU `verifyResource` lehnt ab → `exceptionText=setResource failed.`, `resultKind=MALFORMED` |
| `initialize` | **nicht** versucht (Installation bricht korrekt ab) |
| Menütipp | nicht in diesem Lauf (`presses=0`) |

Vergleich **0.2.2:** gleiches RHMI-Handle **21** und gleicher Fehlertext; **0.2.4** liefert zusätzlich **MISS**-Label, **rhmi-steps** und **`resultKind`** auf `checkResource`/`setResource`.

## Lauf B — Protokoll (Tab **Kopieren**)

```text
iDrive Basic 0.2.4 — AM lab.idrive.basic
profile=am-only AM nur (Stufe 1)
phase=REGISTERED am=1 rhmi=- presses=1
rhmi=OFF  check=
Log:
  08:22:21.144 -> am_create
  08:22:21.203 <- _result_am_create result=1  resultKind=INT
  08:22:21.221 -> am_addAppEventHandler
  08:22:21.268 <- _result_am_addAppEventHandler
  08:22:21.274 -> am_registerApp
  08:22:21.320 <- _result_am_registerApp
  08:22:44.559 <- am_onAppEvent handle=1  ident=lab.idrive.basic.am  amAppId=lab.idrive.basic  amEventDetail=lab.idrive.basic · lab.idrive.basic.am
```

### Interpretation B

- Stufe-1-Regression **0.2.4** = **grün** (analog 0.2.1 / 0.2.3 `am-only`).
- Kein `rhmi_*` — Profil korrekt.
- ~23 s zwischen `am_registerApp` und `am_onAppEvent` = Zeit bis HU-Tipp.

## Prüfpunkte (Vorlage)

| Prüfpunkt | A `basic-minimal` | B `am-only` |
|-----------|-------------------|-------------|
| `_result_rhmi_checkResource` mit `resultKind` | ✅ BOOL | — |
| Pfad CACHED → `initialize` | ❌ nicht zutreffend (MISS) | — |
| Pfad MISS → `setResource` | ✅ → failed (erwartet ohne Whitelist) | — |
| Kopfzeile `profile=` / `rhmi=` / `check=` | ✅ | ✅ |
| `am_onAppEvent` nach Tipp | — | ✅ |

## Follow-up / nächster Schritt

1. **[E7 offen]** Freigegebenes Paket: `rhmi-authorized/` + SAS-APP mit `SAS.Digests.RHMIDescriptions` für die Ziel-SHA (nicht Minimal-Asset unter Basic-Id).
2. **Nach erstem erfolgreichen `setResource` am F20:** erneut anmelden und Pfad **CACHED** → `rhmi_initialize` → Handler → `rhmi_triggerEvent` beim Tipp messen.
3. **Parallel 7T/iDriveSim:** Layout/Navigation unter [RHMI-PLAN-032.md](../basic/RHMI-PLAN-032.md) **0.2.5** ohne F20-Upload-Abhängigkeit.
4. **Optional:** SFTP-Profil aus `docs/basic/assets/basic-rhmi/` auf Host `dist/basic-rhmi/` — gleiche SHA wie Builtin; Feldwert erst nach Whitelist.

**Evidenztabelle:** [RHMI-EVIDENCE.md](../basic/RHMI-EVIDENCE.md)  
**Siehe auch:** [Tagesauswertung 21.12.](lab-results-20261221-f20-basic-menu-tagesauswertung.md), [0.2.2 RHMI](lab-results-20261221-f20-basic-0.2.2-hu-menu-rhmi.md)