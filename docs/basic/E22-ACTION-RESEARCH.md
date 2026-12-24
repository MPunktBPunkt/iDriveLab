# E22 — Action-Semantik und ACK (nach #34)

**Stand:** 0.2.13 · Referenzlauf [#34](../lab-results/lab-results-20261224-f20-basic-0212-run34-ready.md) bleibt **eingefroren**.

Authorization → RHMI READY → ID5-View (**E21d/e, E24 = FIELD**) sind abgeschlossen. Offen: **E22** (`rhmi_ackActionEvent`, **`confirmId`**, Zuordnung `rhmi_onActionEvent` ↔ Bedienung).

## Menü-Tab (Debug-APK)

| Modus | Profile im Dropdown |
|--------|---------------------|
| **Normal / F20 am Telefon** | `am-only`, `basic-minimal`, `basic-vehicle`, **`id5-spotify-basic-rhmi`** (Standard) |
| **F20-Feldtest** | nur **`id5-spotify-basic-rhmi`** |
| **iDriveSim** | volle Lab-Matrix (AM-Experimente, Referenz Smartthings, ID5-Basic) |

**Entfernt aus dem Menü** (Historie bleibt in Git/Exports): `id5-spotify-music-am` (#33), Smartthings-**multimedia-reference** am Fahrzeug, E21-Matrix-Profile auf dem Telefon.

## Run-Plan

### #35 — E22-A · Trace (kein RPC-Schreiben)

- Profil: **`id5-spotify-basic-rhmi`**, `launch=NORMAL` oder Feld-Export.
- **Rhmi-Debug:** TRACE an, **RPC aus**.
- Ablauf: READY → Menü auf HU → **einen** Eintrag tippen → gesamte `rhmi_onActionEvent`-Kette notieren.
- Ziel-Matrix: Zeit · actionId · sichtbares UI-Element (nicht `336` aus #33 als Default).

Bekannte IDs aus #34 (Ausgangspunkt): **238** (direkt nach Open), später **198, 207, 210, 239–242**.

### #36 — E22-B · ein ACK

- Separater Lauf; **nicht** #34/#35 überschreiben.
- Debug: **RPC + TRACE**, genau **ein** `rhmi_ackActionEvent` mit **`confirmId=1`** für die in #35 gemappte actionId.
- Messen: ACK-TX → HU-Antwort → folgende HMI-/Action-Events → Operator-Assistent.

### Danach

Menüinhalt (TEXTDB/DESCRIPTION/IMAGEDB ↔ Einträge) erst nach reproduzierbarem E22.

## Provenance

- Feldbefund: JSON-Export über Assistent (wie bisher).
- Live-Korrelation: [DEVELOPER-RHMI-DEBUG-CHANNEL.md](DEVELOPER-RHMI-DEBUG-CHANNEL.md) · `scripts/rhmi-debug-client.sh`