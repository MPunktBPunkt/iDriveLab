# F20 Feldtest — Basic **0.2.3** `checkResource` / Profil **basic-minimal** (Vorlage)

**Build:** `lab.idrive.basic` **0.2.3** (versionCode **45**)  
**Profil:** Dropdown **basic-minimal** (oder `basic-minimal-sftp` nach SFTP-Sync)  
**Gerät:**  
**Datum:**  
**Diagnose:** `~/idrive-lab/inbox/basic-status/status-*.json`

## Prüfpunkte (Tab Menü → **Kopieren**)

- [ ] `_result_rhmi_checkResource` zeigt **`resultKind=BOOL`** oder **`resultKind=INT`**
- [ ] Dekodiertes Ergebnis sichtbar (z. B. `result=true` = CACHED, `result=false` = MISS — siehe Log-Zeile)
- [ ] Pfad **CACHED:** `checkResource` → direkt **`rhmi_initialize`** (kein `setResource` für DESCRIPTION)
- [ ] Pfad **MISS:** `checkResource` → **`rhmi_setResource`** → (erwartet oft `setResource failed.` ohne Whitelist)
- [ ] Kopfzeile enthält `profile=…`, `rhmi=…`, `check=…`

## Protokoll (einfügen)

```text

```

## Ergebnis

| Pfad | beobachtet? |
|------|-------------|
| CACHED → initialize | |
| MISS → setResource → failed/ok | |

Nach dem Lauf: [RHMI-EVIDENCE.md](../basic/RHMI-EVIDENCE.md) Zeilen E4/E5/E6 aktualisieren.