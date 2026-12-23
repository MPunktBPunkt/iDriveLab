# iDrive Basic 0.2.6.5 (53) — Freigabeentscheidung & Dist

**Hinweis:** Nachfolger auf `main` u. a. **0.2.6.6** (`EXPORT_SNAPSHOT`), **0.2.6.7**
(Multimedia-Referenz-[Demo-Shell](../basic/DEVELOPER-MENU-RHMI.md#multimedia-shell-0267)) —
siehe [CHANGELOG](../basic/CHANGELOG.md).

**Leitmotiv:** Eine Ansicht, eine Bedienaktion.  
**Dist (Research-Host):** `~/idrive-lab/dist/iDriveBasic-debug.apk` — **0.2.6.5 (53)**, ~19,1 MiB.  
**Telefon:** iDriveLab **Host → iDrive Basic holen** (SFTP).

---

## Entscheidung aus den Messungen

| Spur | Befund | Konsequenz für 0.2.6.5 |
|------|--------|-------------------------|
| **F20 22.12.** Basic **0.2.6.4**, elf Versuche, sieben von acht Profilen | `am-custom-icon`: Eintrag, Icon, Tipp. **Alle sechs** eigenen Layouts: DESCRIPTION → MISS → `setResource failed` vor `initialize`. `multimedia-reference` fehlt in der Laufübersicht. | **Kein neuntes Layout auf Verdacht.** Bedienpfad: vorhandenes **`basic-vehicle`** mit „Aktualisieren“ (Aktion **101**). Referenz nur **Sichttest**, keine Bedienlogik. |
| **F20 23.12.** [AAIdrive labdbg](lab-results-20261223-f20-aaidrive-music-deep-analysis.md) | Drei Ressourcen, `initialize`, Aktion **336** bestätigt. **Ersetzt keine** Basic-Freigabe oder Mediensteuerungs-Pflicht. Cover sichtbar, **keine** `rhmi_setData` im Upload — Operator- und Journal-Ebene **trennen**. | AAIdrive = Vergleichsdaten; Basic bleibt an **eigenes**, freigegebenes Interaktionspaket gebunden. |
| **Freigabe Basic RHMI** | Ungeklärt | Keine fremde Kennung, keine geänderte Anmeldung, kein Erzwingen von `initialize`. |

Normative Schritte: [DEVELOPER-MENU-RHMI → F20-Feldtest](../basic/DEVELOPER-MENU-RHMI.md#f20-feldtest), [DEVELOPER-BASIC](../basic/DEVELOPER-BASIC.md).

---

## Neu in 0.2.6.5 (Tab **Menü**, Debug)

- **F20-Feldtest** am **OnePlus 12** starten/beenden — ohne Rechner.
- **Privater ZIP-Import** mit Ressourcenprüfung (`FieldPackageStore` / `FieldPackageValidation`).
- Getrennte Profile **`multimedia-reference`** (Sichttest) und **`basic-vehicle`** (Aktion **101**).
- Installationsschritte mit **erstem Abbruchgrund**; Fokus, Bedienaktion, Bestätigung und HU-Rückmeldung **getrennt**.
- Erweiterter JSON-Export (`launchSource`, `analysis.interaction`); `compare-basic-field-runs.py --include-normal` trennt NORMAL-Läufe.
- Simulator: `lab-basic-idrivesim-accept-vehicle.py` für Aktion **101**.

---

## Prüfung vor Dist (23.12.2026)

| Check | Ergebnis |
|-------|----------|
| Python (`test_basic_*`, `test_cds_reference`) | **40** Tests OK |
| JVM ohne SDK (`check-basic-release.sh`) | OK |
| `:feature-rhmi:testDebugUnitTest`, `:app-basic:testDebugUnitTest` | OK (JDK 17, `ANDROID_HOME`) |
| `./gradlew :app-basic:publishBasicDist` | OK → `iDriveBasic-debug.version.txt` = `0.2.6.5 (53)` |

---

## Nächster Feldversuch (OnePlus 12)

1. **Menü → F20-Feldtest starten** (neue Verbindung, Standbestätigung).
2. Kontrolle: **`am-custom-icon`** (bekannter AM-Pfad).
3. Optional: importiertes **`multimedia-reference`**-Paket — nur Sicht.
4. Bedienversuch nur mit **freigegebenem** interaktivem Paket + passender Aktion (**101** bei `basic-vehicle`).
5. Bei Ablehnung **stoppen** — nicht denselben Fehlversuch wiederholen.

**Erfolg am F20** = sichtbare Ansicht **und** bediente Aktion **und** Bestätigungsnachweis im Export — nicht allein REGISTERED/READY/SENT.

---

## Verweise

- [CHANGELOG 0.2.6.5](../basic/CHANGELOG.md)
- [22.12. F20 Tagesauswertung](lab-results-20261222-f20-basic-tagesauswertung.md)
- [23.12. AAIdrive Tiefenanalyse](lab-results-20261223-f20-aaidrive-music-deep-analysis.md)