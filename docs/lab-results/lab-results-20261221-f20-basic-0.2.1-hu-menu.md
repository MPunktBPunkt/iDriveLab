# F20 Feldtest — iDrive Basic Tab „Menü“ (AM Stufe 1, **0.2.1**)

**Build:** `lab.idrive.basic` **0.2.1** (versionCode **43**)  
**Gerät:** OnePlus **CPH2581**, Android SDK **36**  
**Datum:** 2026-12-21 (Europe/Berlin)  
**Tunnel:** myBMW `127.0.0.1:4007`  
**Diagnose:** `~/idrive-lab/inbox/basic-status/status-20261221-162830Z.json`  
**Parallel aktiv:** nur iDrive Basic (iDriveLab Auto-HU-Menü aus)

## Ausgangslage

Unter **iDriveLab** (`lab.idrive.console`, Session `075256`, 0.4.4) war der AM-Eintrag samt
`am_onAppEvent` und gelbem Ladekreis nach dem Tipp belegt. Offen blieb dieselbe Kette unter
**`lab.idrive.basic`** mit dem neuen Tab **Menü** in Basic.

## Ablauf

| Schritt | Uhrzeit (lokal) | Erwartung | Beobachtung |
|---------|-----------------|-----------|-------------|
| Basic **AUTHENTICATED**, Tab „Menü“ | 17:27 | Button aktiv | OK |
| **Menüeintrag anmelden** | 17:27:43 | Chips grün, Handle | **AM-Handle 1**, `am/registered` in Diagnose |
| HU: Medienliste | 17:27+ | „iDrive Basic“, Multimedia | Eintrag **sichtbar** (Martin) |
| Eintrag antippen | 17:28:20 | Zähler +1, `am_onAppEvent` | **1 Tipp**, `am/app_event` ~37 s nach Registrierung |
| Reaktion HU nach dem Tipp | 17:28+ | Ladekreis (ohne freigegebenes RHMI) | **Gelber Ladekreis** (wie Lab 0.4.4) |
| HU-Fehler-Karte in der App | — | leer bei Stufe 1 | **Keine** `exceptionText` bei AM |

SAS im selben Lauf: Kit-Merge **`kit_merge_external_app_p7b`**, cert SHA **`b512116d5a65f0fc`**,
`pkg=lab.idrive.basic`, OEM `de.bmw.connected.mobile20.row` — analog zu früheren Basic-F20-Läufen.

## HU-Fehler (wörtlich)

Keine Einträge in der Karte **HU-Fehler** (Stufe 1 ohne RHMI-Upload).

## Diagnose-Tags (Auszug)

- `am/create` → `app=lab.idrive.basic` (16:27:43Z)
- `am/handle` → `id=1`
- `am/registered`
- `am/app_event` (16:28:20Z) nach Menü-Tipp

## Ergebnis / Follow-up

- [x] **Stufe 1 belegt** für `lab.idrive.basic`: AM-Registrierung, sichtbarer Eintrag, `am_onAppEvent`, HU-Ladekreis.
- [ ] **Stufe 2:** RHMI nur mit freigegebenem Paket (`rhmi-authorized/`, Whitelist im SAS-APP-Zertifikat).
  **AAIdrive-DESCRIPTION-Bytes sind für Basic nicht übertragbar** — anderer `applicationId` /
  anderes Zertifikat als AAIdrive.
- [x] App **0.2.2+:** Tab **Menü** mit Stufe-2-Karte (RHMI-Minimal-Experiment, `setResource` erwarten
  `failed` bis Whitelist), optional `rhmi_triggerEvent` nach Tipp wenn RHMI jemals `ready` wird.

**Referenzen:** [DEVELOPER-BASIC](../basic/DEVELOPER-BASIC.md) Tab Menü,
[DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION](../DEVELOPER-RHMI-AAIDRIVE-AUTHORIZATION.md),
[lab-results-20261216-f20-idrivelab-044-hu-menu-cds.md](lab-results-20261216-f20-idrivelab-044-hu-menu-cds.md).