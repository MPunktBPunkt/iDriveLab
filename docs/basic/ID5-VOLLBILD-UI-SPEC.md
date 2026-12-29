# UI-Spezifikation — Tab „Vollbild“ (Debug-APK)

**Stand:** 29.12.2026 · **Implementierung:** Basic **0.3.16** (`FullScreenTabBody`) — **UI-Flow wird neu geplant**, siehe **[ID5-VOLLBILD-PLAN.md](ID5-VOLLBILD-PLAN.md)** (eigener Menüeintrag + `id5-mirror-lab`).  
**Transport-Spezifikation:** [ID5-VOLLBILD-TAB-SPEC.md](ID5-VOLLBILD-TAB-SPEC.md) · **Forensic Review:** [lab-results-20261226-aaidrive-screen-mirror-forensic-review.md](../lab-results/lab-results-20261226-aaidrive-screen-mirror-forensic-review.md).

> **Geplant (29.12.):** „Vollbild aktivieren“ startet AM/RHMI-Registrierung für Profil **`id5-mirror-lab`** (eigene Session), nicht nur einen UI-Schalter. Bis zur Umsetzung gilt: RHMI READY vom Tab **Menü** erforderlich (Legacy).

---

## Position

Drawer-Reihenfolge: Verbindung → Fahrzeug → (Expert) → Menü → **Vollbild** → Einstellungen.  
Nur **`BuildConfig.DEBUG`** (Release-Stub ohne Tab).

---

## Bedienlogik (keine V0/V1/V2 im UI)

```
EINSTIEG · Vollbild aktivieren
    ↓
BILDTEST
    ├── Datei wählen → Bild senden   (Roh-JPEG, keine erzwungene Skalierung)
    └── Testprofil ▼ → Senden       (intern Id5LabTestPattern)
    ↓
DIAGNOSE · Diagnose senden          (SFTP wie Einstellungen)
```

| Control | Verhalten |
|---------|-----------|
| **Vollbild aktivieren** | **Geplant:** Menüeintrag anmelden (`id5-mirror-lab`). **Ist (0.3.16):** schaltet nur Testbereich frei |
| **Datei wählen** | `OpenDocument(image/*)`; Anzeige Dateiname |
| **Bild senden** | Bytes unverändert → `FullScreenImageRequest(FILE)` → Journal |
| **Testprofil** | 512×288 Standard, 800×480, 256×144, 128×72 |
| **Senden** (Profil) | `TEST_PATTERN` → gleicher Wire-Pfad |
| **Diagnose senden** | `buildBasicStatusReport` — unabhängig vom Bildtest |

**Nicht im UI:** Model-IDs, States, WIDTH/HEIGHT, VirtualDisplay, Qualität, FPS, ACK, Toolbar.

---

## Zustände

| Phase | UI |
|-------|-----|
| Inaktiv | Nur „Vollbild aktivieren“ |
| Aktiviert, Menü nicht READY | Hinweis „RHMI READY erforderlich“ |
| Bereit | Datei- und Profil-Pfade aktiv |
| Senden | Buttons gesperrt, Statuszeile nach Ergebnis |

Voraussetzung Wire: aktive Menü-Session im Tab **Menü** (empfohlen `id5-basic-lab`, `launch=F20`, READY).

---

## Technisches Modell

```kotlin
FullScreenImageRequest(
    source = FILE | TEST_PATTERN,
    payload = jpegBytes,
    target = IMAGE_456,  // intern; Default
    profile = STANDARD_512_288?,  // nur TEST_PATTERN
)
```

Provenance Wire: **`FULLSCREEN_TAB`**. Journal: `Id5LabImageJournal` (wie Image Lab).

Später ohne UI-Änderung: `target = IMAGE_441`, `source = SCREEN_CAPTURE`.

---

## Feld-Roadmap (intern, nicht im Tab)

| Stufe | Inhalt |
|-------|--------|
| T1 | BASIC_LAB READY-only |
| M1 | 512×288 / Datei oder Profil → **456** |
| M1.1 | DESCRIPTION-Image-Knoten vermessen (456/455/441, Defaults) |
| M1.2 | kontrolliert `setProperty` WIDTH/HEIGHT (Developer, nicht Tab) |
| M2 | dynamische Folge |
| M3 | größte ID5-Fläche |
| V2 | MediaProjection / VirtualDisplay |

---

## M1-Ergebnis-Matrix (Operator)

| Beobachtung | Schluss |
|-------------|---------|
| `setDataOk=false` | Transport/Payload |
| `setDataOk=true`, HU ändert sich | IMAGEDATA auf 456 **FIELD** |
| Wire OK, HU unverändert | Darstellung/State |
| nur Cover-Bereich | 456 = Widget |
| unerwartet groß | Layout/Properties-Hinweis → M1.2 |