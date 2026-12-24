# 7T + iDriveSim — Basic **0.2.14**, RHMI + SSH-Debugkanal (24.12.2026 Abend)

**Gerät:** OnePlus **7T** (`HD1900`), USB **`e095fdd8`**, WLAN **`192.168.178.43:<port>`** (Beispiel **40203**, Port dynamisch)  
**App:** `lab.idrive.basic` **0.2.14** (`versionCode` 65)  
**Sim:** `idrivesim-web`, `adb reverse` **4004–4008**, TCP-Etch-Tunnel  
**Normative Wege:** [DEVELOPER-LAB-EQUIPMENT.md](../DEVELOPER-LAB-EQUIPMENT.md) (WLAN-ADB, RHMI-Debug **SSH**)

## Gesamtergebnis

| Schritt | Ergebnis | Hinweis |
|---------|----------|---------|
| Sim **AUTHENTICATED** | **PASS** | USB und WLAN (nach ggf. App-Neustart; Kaltstart über WLAN manchmal Hänger bei `sas/start`) |
| `lab-basic-idrivesim-rhmi-menu.sh` + **`basic-minimal`** | **PASS** (USB, 0.2.14 mit noch altem Profil-Picker) | Mehrere Läufe **PASS** `rhmi/ready`; Log z. B. `basic-7t-rhmi-menu-20261224T222058Z.log` |
| Gleiches Skript über **WLAN** nach **0.2.14 E22-UI** | **FAIL** Profilauswahl | `FAIL: select a built-in profile first` — Menü nur noch **ID5 E22**; manuell **Menüeintrag anmelden** |
| **RPC + SSH** Debugkanal | **PASS** (Auth + Forward) | `RhmiDebugChannel`: `listening on 127.0.0.1:18765`, `SSH reverse forward 192.168.178.187:18765`; Host `debug_hello` / `debug_auth_result` ok |
| `rhmi_diagnose` | **teilweise** | **`rhmi_session_inactive`** ohne zuvor **`rhmi/ready`**; mit aktiver Session erwartbar **ok** |
| Debug-Automation `lab-basic-rhmi-debug-channel.sh` | **unzuverlässig** vom **Menü**-Tab | Drawer **Einstellungen** besser von **Fahrt**; siehe Equipment-Doku |
| **`lab.mobile.agent`** auf **18765** | **Blocker** wenn aktiv | `am force-stop lab.mobile.agent` vor Debug-Kanal |

## ConnectionDiag (RHMI, Auszug — `basic-minimal`, Sim)

```text
rhmi/bootstrap {app=lab.idrive.basic.rhmi, profile=basic-minimal, types=DESCRIPTION}
am/registered {app=lab.idrive.basic}
rhmi/ready {app=lab.idrive.basic.rhmi}
```

## Debugkanal (SSH, kein VPN am 7T-Desk)

- UI: **Einstellungen** → **RPC** → **SSH** → **Debug-Kanal öffnen** (Lab-SSH-Passwort auf dem Handy nötig).
- Host: `RHMI_DEBUG_PORT=18765 ./scripts/rhmi-debug-cmd.sh 127.0.0.1 "$TOKEN" rhmi_diagnose`
- Token: logcat `RhmiDebugChannel:I` (nicht weiterleiten).

## Artefakte (Research-Host, nicht Git)

| Pfad |
|------|
| `~/idrive-lab/inbox/basic-verify/basic-7t-rhmi-menu-20261224T*.log` |
| `~/idrive-lab/inbox/basic-verify/ui-rhmi-20261224T*/` |

## Offen / nächste Schritte

1. ~~Gesamtbericht §7/8~~ → erledigt in [RHMI-Gesamtbericht 24.12.](lab-results-20261224-rhmi-gesamtbericht.md).
2. ~~`lab-basic-idrivesim-rhmi-menu.sh` E22-Default~~ → Skript-Default **`id5-spotify-basic-rhmi`** (siehe Repo).
3. Ein grüner End-to-End-Smoke: **`rhmi/ready` → SSH-Kanal → `rhmi_diagnose` ok**.

## Siehe auch

- Früherer Abbruch (Morgen, offline): [lab-results-20261224-basic-0212-debug-7t.md](lab-results-20261224-basic-0212-debug-7t.md) (historisch)
- F20 Referenz: [#34 READY](lab-results-20261224-f20-basic-0212-run34-ready.md)
- [DEVELOPER-RHMI-DEBUG-CHANNEL.md](../basic/DEVELOPER-RHMI-DEBUG-CHANNEL.md)