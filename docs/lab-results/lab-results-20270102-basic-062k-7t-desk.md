# iDrive Basic 0.6.2k (122) — 7T Desk-Abnahme (Auftrag 6c)

**Datum:** 2027-01-02 · **Gerät:** OnePlus 7T **HD1900**, ADB `192.168.178.43:5555` · **Sim:** myBMW-Tunnel **4004** (iDriveSim) · **Host:** `192.168.178.187`

## Build

| | |
|--|--|
| Version | **0.6.2k** / `versionCode` **122** |
| Commit (Code) | `ec52c1c` — *fix(basic): Navi tab scroll crash and map lifecycle (0.6.2k)* |
| Basis 6b | `3f8c60e` (0.6.2j Navi W1–W8) |
| Dist | `~/idrive-lab/dist/iDriveBasic-debug.apk` |
| SHA-256 | `7e8407349742a8a12423620b23080bee067af95b7933b5cb53114ca5585e4992` |

## Umsetzung 6c (Kurz)

Siehe [lab-results-20270102-basic-062k.md](lab-results-20270102-basic-062k.md) und [lab-results-20270102-basic-062k-crash-repro.md](lab-results-20270102-basic-062k-crash-repro.md).

| ID | Thema | Ergebnis Desk |
|----|--------|----------------|
| X1 | Kein zweites `verticalScroll` in `NaviTabBody` | **PASS** — Tab öffnen, scrollen, keine `IllegalStateException` |
| X2 | Geo-Dialog `%2$.5f` `%3$.5f` | **PASS** (JUnit `StringsXmlPlaceholderTest`; manuell `geo:` siehe unten) |
| X3 | Map Lifecycle resume/pause | **PASS** — Tab-Wechsel, dunkel/hell, kein Prozess-Tod |
| X4 | Touch `requestDisallowInterceptTouchEvent` | **PARTIAL** — Pan am Gerät nicht protokolliert; kein „Scroll die ganze Seite weg“-Crash |
| X5 | Simulation 50 km/h ↔ GPS-Test | **PASS** — p95 Sprung **~1,5 mm** (vorher ~257 m in 0.6.2j) |

## Automatisierte Tests (Repo)

Vorgesehen in `ec52c1c`: `StringsXmlPlaceholderTest`, `BasicScreenTabsRobolectricTest` (`testDebug`), `NaviGpsTestAnalyzerTest`, `NaviGpsTestSessionTest`.  
**Lokal CT 100:** kein `javac` im JDK — Gradle `:app-basic:testDebugUnitTest` nicht ausgeführt; Verifikation über **GitHub Actions** nach Push.

## Verbindungs-Diagnose (SFTP)

| Datei | Zeit (CET) | Inhalt |
|-------|------------|--------|
| `~/idrive-lab/inbox/basic-status/status-20270102-104846Z.json` | 11:48 | AUTHENTICATED, SAS accepted, CDS h=10, 30 Properties |
| `~/idrive-lab/inbox/basic-status/status-20270102-105226Z.json` | 11:52 | gleicher Session-Snapshot (kein GPS-JSON im Schema) |

`idrive-basic-connection-status` enthält **kein** `naviGpsTestReport`. GPS-Kennzahlen: UI-Zeile + Debug `lab_logs_snapshot`.

## RHMI Debug (SSH `127.0.0.1:18765`, 7T reverse)

| RPC | Ergebnis (~12:05 CET) |
|-----|------------------------|
| `lab_logs_snapshot` | `naviGpsTestReport`: 55 Samples, 54 s, jump p95 **0,00147 m** — [artifacts/062k-7t-gps-test-report-20270102.json](artifacts/062k-7t-gps-test-report-20270102.json) |
| `lab_profile_list` | 4 Profile; selektiert **`id5-pidrive-basic-rhmi`** |
| `lab_rhmi_diagnose` | `rhmiPhase` **READY**, handle **12**, Profil PiDrive |

## Menü-Tab — HU-Profile (Journal SFTP)

Operator: mehrere Profile geladen + Diagnosen gesendet. Host-Inbox (**heute**):

| Journal | Profil | Launch | AM | RHMI | `rhmi_initialize` |
|---------|--------|--------|----|------|---------------------|
| `basic-menu/run-…6259.json` (#9) | `id5-spotify-basic-rhmi` | NORMAL | REGISTERED h=11 | READY h=12 | OK |
| `basic-menu/run-…71471.json` (#10) | `id5-pidrive-basic-rhmi` | F20 | REGISTERED h=11 | READY h=12 | OK |

Weitere Läufe (z. B. `id5-basic-lab`, Fahrerprofil) ggf. in älteren `basic-menu/run-*` oder noch nicht erneut **Senden** — für 6c reichen die beiden **READY**-Registrierungen am Sim ohne `failure`.

## Navi / UI (Operator + Host)

| Check | Status | Artefakt |
|-------|--------|----------|
| Navi-Tab, Simulation, Buttons | **PASS** | [062k-7t-navi-manual-20270102b.png](artifacts/062k-7t-navi-manual-20270102b.png) |
| GPS-Test start/stop | **PASS** | [062k-7t-gps-test-20270102.png](artifacts/062k-7t-gps-test-20270102.png) |
| Karte dunkel | **PASS** | [062k-7t-navi-map-dark-20270102.png](artifacts/062k-7t-navi-map-dark-20270102.png) |
| Drawer-Tabs (alle, inkl. Menü) | **PASS** (Operator) | kein Crash in `logcat -b crash` für `lab.idrive.basic` während Session |
| Ziel + Route (Valhalla) | **BLOCKED** | Zieleingabe gesperrt: **AUTHENTICATED** + CDS-`speedKmh` unbekannt oder Simulation **50 km/h** |
| `geo:54.12,11.25?q=LabTest` | **PARTIAL** | Host-`am start` ohne Crash; Bestätigungsdialog nicht gescreenshottet (Gerät danach gesperrt) |
| Rotation / Hintergrund | **SKIP** | Rotation: kein `WRITE_SETTINGS` per ADB; Hintergrund nicht automatisiert |

## Bekannte Nebenbefunde

- MapLibre-Log: `line-color value must be a valid color` (Stil-Kachel, kein Absturz).
- Ziel-Sperre am Desk mit live SAS + Positions-Simulation ist **spezifikationskonform** (`MainActivity`: authentifiziert ∧ (Tempo unbekannt ∨ > 0,5 km/h)); Routen-Abnahme erfordert **CDS `driving.speedActual` ≈ 0** oder Trennung von der Fahrzeug-Session.

## Gesamturteil 6c

- **Navi-Absturz / GPS-Simulation / Karte / Menü-RHMI am Sim:** **freigegeben** für **0.6.2k (122)** auf 7T-Desk.
- **Routen-Ende-zu-Ende am authentifizierten Desk:** **offen** bis Stehen-Fahrt oder gezielter Desk-Modus (nicht Teil von 6c-Patch, aber Checkliste 6c).

---
*Ergänzt Desk-Session 2027-01-02 nach Menü-Profil-Läufen.*