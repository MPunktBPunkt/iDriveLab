# iDriveLab — ADB / Fernsteuerung (Lab)

Ab **0.3.45** kann das Forschungshandy **ohne UI-Taps** angemeldet werden — wichtig für WLAN-ADB, wenn niemand am Gerät sitzt.

## Intent-Aktionen

| Aktion | Wirkung |
|--------|---------|
| `lab.idrive.console.action.START_AUTH` | `startAuth()` — nur wenn Link **CONNECTED** |
| `lab.idrive.console.action.CONNECT_TUNNEL` | Transport **myBMW-Tunnel**, dann Connect (Extras siehe unten) |
| `lab.idrive.console.action.DISCONNECT` | Verbindung trennen |

Extras für `CONNECT_TUNNEL` (optional):

- `host` — Default `127.0.0.1`
- `port` — Default `4004`
- `brand` — z. B. `bmw` (Ankündigungs-Hinweis)

Beispiele (WLAN-ADB, Gerät `IP:PORT`):

```bash
adb -s 192.168.178.43:38547 shell am start -a lab.idrive.console.action.CONNECT_TUNNEL \
  -e host 127.0.0.1 -e port 4007 -e brand bmw \
  -n lab.idrive.console/.lab.LabCommandActivity

adb -s 192.168.178.43:38547 shell am start -a lab.idrive.console.action.START_AUTH \
  -n lab.idrive.console/.lab.LabCommandActivity
```

Wenn die App kalt war, werden Befehle **in einer Queue** gehalten und ausgeführt, sobald `MainActivity`/`ConsoleViewModel` läuft.

## Auto-Anmelden (wie AAIdrive CarProber)

AAIdrive sendet `sas_certificate` / `sas_login` automatisch, sobald ein localhost-Port offen ist. iDriveLab macht das nun optional nach **CONNECTED**:

| Schalter | Ort | Default |
|----------|-----|---------|
| **Auto-Anmelden (SAS)** | Verbindung → **myBMW-Tunnel** | **an** |
| **Auto-Anmelden (Sim)** | Verbindung → **RFCOMM** | **aus** (wegen `wire-one-shot.flag`) |

F20-Ablauf aus der Ferne:

1. myBMW am Auto verbinden (hält BT).
2. iDriveLab: **myBMW-Tunnel**, **Auto verbinden** + **Auto-Anmelden** an (Defaults).
3. Optional nur per ADB: `CONNECT_TUNNEL` dann `START_AUTH`, falls Auto-Anmelden aus.

**Wichtig (F20):** Nach erfolgreichem Auto-Anmelden zeigt die App **AUTHENTICATED** — **nicht** nochmal **Anmelden** tippen (zweiter SAS-Versuch → HU **rejected**). Ab **0.3.47** ist der Button im Erfolgszustand deaktiviert. Siehe [lab-results/lab-results-20261215-f20-idrivelab-046-authenticated.md](lab-results/lab-results-20261215-f20-idrivelab-046-authenticated.md).

## UI-Automatisierung

Der **Anmelden**-Button hat `contentDescription = "Anmelden"` für UIAutomator (`tap_text` / `content-desc`).

## Sicherheit

`LabCommandActivity` ist `exported` — beabsichtigt für das **Lab-APK** auf dem Forschungshandy, nicht für Store-Builds.