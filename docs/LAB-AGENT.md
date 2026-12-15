# iDriveLab ↔ Lab Agent

Die APK **`lab.mobile.agent`** ([`mobile/android-lab/AGENT-APK.md`](../../mobile/android-lab/AGENT-APK.md)) läuft parallel zu iDriveLab. **iDriveLab nutzt sie bereits** über `LabAgentClient` (`127.0.0.1:18765`): Tab Verbindung → Karte **Lab Agent** (Status, BMW koppeln, RFCOMM ch6).

**iDriveSim** nutzt dieselbe API vom Research-Host: [`idrivesim/docs/LAB-AGENT-PHONE.md`](../../idrivesim/docs/LAB-AGENT-PHONE.md), Skript `scripts/lab_agent_phone.sh`.

Dieses Dokument listet zusätzlich, was **langfristig in iDriveLab eingebaut** werden kann (ohne die Agent-APK zu ersetzen).

---

## 1. Bluetooth — API-Parität (Priorität hoch)

| Lab Agent heute | In iDriveLab einbauen |
|-----------------|------------------------|
| `createBond()` + Scan nach Name/MAC | In `BluetoothCatalog`: `bond(address)`, `startDiscovery()` / `stopDiscovery()`, Receiver für `BOND_STATE_*` |
| `BtStatus` JSON (bonded + discovered) | Bereits `bonded()` / UI-Liste — **öffentlichen** Diagnose-Endpunkt oder Debug-Screen „BT-Snapshot“ |
| `rfcommProbe(ch6)` | Kurzer Test-Button / Diagnose vor Sim-Link („SPP ch6 offen?“) — Logik ähnlich `RfcommLink`, aber mit Timeout und klarem PASS/FAIL |
| ACL `connect()` (Reflection) | Optional `connectAcl()` mit Fehlerausgabe in Session-Events (`BLUETOOTH_ACL_REQUEST`) |

**Intent für Cursor:** `lab.idrive.action.BOND_HU` mit Extra `mac=00:1A:7D:DA:71:02` — startet Bond ohne HTTP-Forward.

---

## 2. Kopplungs-SSP (Priorität hoch)

| Lab Agent | iDriveLab |
|-----------|-----------|
| `LabAccessibilityService` bestätigt „Koppeln“ | Optional gleicher **Accessibility-Service** im Debug-Build (`applicationIdSuffix .debug`) oder ein Schalter „Lab: Auto-Kopplung“ |
| Broadcast `PAIRING_REQUEST` | Zusätzlich: in `BluetoothCatalog` **PairingReceiver** nur für HU-MAC, Event in `events.jsonl` (`PAIRING_REQUEST`, `PAIRING_CONFIRMED`) |

Ohne Root bleibt **kein** stilles `setPairingConfirmation` — Accessibility oder sichtbarer Dialog.

---

## 3. Was bewusst **nicht** in iDriveLab gehört

| Funktion | Begründung |
|----------|------------|
| Generischer HTTP-Server auf 18765 | Sicherheits- und Scope-Modell von iDriveLab (Capture-FGS, keine offene Loopback-API) |
| Boot-Auto-Start | Lab Agent; iDriveLab startet on-demand |
| Beliebiges UI-Tappen | Agent + uiautomator2; iDriveLab nur BT/Protocol |

Stattdessen: iDriveLab **nutzt** installierten Lab Agent per `adb forward` in Dokumentation, oder die obigen **Intents/Funktionen** duplizieren nur BT-Relevantes.

---

## 4. Session / Sim-Integration (Priorität mittel)

- Nach erfolgreichem Bond: `connect_preflight` in Session soll **`bondState=BONDED`** und **`aclConnected`** von `BluetoothDevice` lesen (nicht nur lokales `BLUETOOTH_CONNECTED`).
- Fehlerhinweis in UI wenn `rfcomm=NOT_SEEN` und Bond fehlt: Verweis auf **Lab Agent** + iDriveSim [`LAB-REAL-BT-ONEPLUS.md`](https://github.com/MPunktBPunkt/iDriveSim/blob/main/docs/LAB-REAL-BT-ONEPLUS.md).
- `IDRIVESIM_PEER_ONEPLUS`: `48:01:C5:6A:4A:1C` — einmalig in Lab-Config; iDriveLab-Anzeige „Peer MAC“ aus BuildConfig/Settings.

---

## 5. HCI / Logs (Priorität niedrig)

- Lab Agent exportiert **kein** btsnoop (Policy). iDriveLab: weiter **`packets.bin`** + optional Nutzer-Hinweis „HCI: Host Capture“ (`BLUETOOTH-CAPTURE.md`).
- Optional: Button „Bugreport anstoßen“ (Intent) — schwer, nicht priorisiert.

---

## 6. Umsetzungsreihenfolge (Vorschlag)

1. `BluetoothCatalog.bond()` + Bond-State in Console-UI / Session-Events  
2. `rfcommProbe` Diagnose vor „Mit Simulator verbinden“  
3. Deep Link / Broadcast `BOND_HU`  
4. Accessibility nur im **debug**-Flavor oder versteckter Lab-Schalter  
5. Doku in [archive/LAB-PHONE-ADB-CAPABILITIES.md](archive/LAB-PHONE-ADB-CAPABILITIES.md) verlinken

---

## Referenzen

- Mobile Lab Agent: `mobile/android-lab/AGENT-APK.md`
- Skripte: `mobile/android-lab/scripts/adb-bt-bmw-pair.sh`, `adb-agent-install.sh`
- Sim Runbook: iDriveSim [`LAB-REAL-BT-ONEPLUS.md`](https://github.com/MPunktBPunkt/iDriveSim/blob/main/docs/LAB-REAL-BT-ONEPLUS.md)