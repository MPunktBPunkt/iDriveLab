# Navigation in iDriveSim — Darstellung (2027-01-02)

iDriveSim trennt **zwei** „Navigation“-Begriffe. Für iDrive Basic **Navi/Karte** relevant ist nur **CDS GPS** (Punkt 2).

## 1. HU-Menü-Navigation (`NavigationState`)

**Was:** Bildschirm-Stack der **Headunit-Oberfläche** (Media/Radio-Listen, Home-Tiles, Spotify-Zweige …), **keine** Straßenkarte.

**Modell:** `NavigationState` in iDriveSim (`currentScreenId`, `selectedItemId`, `stack`, `activeArea`, `focusIndex`). Gesteuert über `HuRuntime` + Controller-Actions (`RotateClockwise`, `Press`, `Back`, `Media`, …). Dokumentation im Sim-Repo: `docs/ui-navigation.md`, `docs/ui-state-model.md`.

**Darstellung im Lab:**

| Modus | URL / API | Sichtbar |
|--------|-----------|----------|
| **Web-Preview** | `IDRIVESIM_ENABLE_WEB_UI=1` → `http://<host>:38304/` | Tab **HU** = aktuelles `ScreenModel` (Liste/Kacheln); Tab **Debug** → Karte **STATE** mit Screen/Selected/Focus |
| **API only** (Desk-Default) | `GET /api/state`, `GET /api/screens/current` | JSON; Root liefert nur Hinweistext |

Am Forschungshost ist `idrivesim-web` meist **`IDRIVESIM_ENABLE_WEB_UI=0`** (nur Tunnel **4004–4008** + API). Screenshots unten von temporärem Preview auf **38305** mit `IDRIVESIM_ENABLE_WEB_UI=1`.

![iDriveSim HU — Media/Radio Liste (NavigationState media.sources)](artifacts/idrivesim-hu-navigation-preview-20270102.png)

![iDriveSim Debug — STATE (navigation.currentScreenId …)](artifacts/idrivesim-debug-navigation-state-20270102.png)

**Live-Stand (Sim auf :38304, 2027-01-02):** z. B. `currentScreenId: media.sources`, `selectedItemId: app.music`, Stack `home.tiles` — dieselbe Logik wie in der Debug-Tabelle.

## 2. Fahrzeug-Navigation / GPS (CDS)

**Was:** Properties wie `navigation.GPSPosition`, `navigation.GPSExtendedInfo`, `navigation.guidanceStatus`, … — **Wire-Daten** für die **Phone-App** (iDrive Basic Tab Navi, CDS-Gruppe `NAVI` / `POSITION`).

**Darstellung in iDriveSim:** **Keine** Karten- oder Routen-UI im Simulator. Werte kommen aus CDS-Profil/Fixture (z. B. `fixtures/bmw/f20-tunnel-20261216/cds_field.json`) und werden über **Etch/CDS** an die App gesendet, sobald Basic subscribed ist. Tempo für die Ziel-Sperre kommt aus `driving.speedActual`, nicht aus der Navi-Simulation auf dem Telefon.

**iDrive Basic** rendert Karte/Route **lokal** (MapLibre + Valhalla); iDriveSim liefert dafür höchstens CDS-Positionen, nicht die Telefon-Karte.

## Kurzvergleich

| Aspekt | iDriveSim | iDrive Basic 0.6.2k |
|--------|-----------|---------------------|
| HU-Listen / Controller | Web-Preview + `/api/commands` | — |
| GPS / Routing | CDS-JSON auf dem Wire | Tab **Navi**, Karte, Valhalla |
| Screenshot-Thema | Media/Radio-Screen = Menü-Navigation | `062k-7t-navi-*` Artefakte |

---
*Screenshots: Playwright gegen Preview-Instanz; Pfad `docs/lab-results/artifacts/`.*