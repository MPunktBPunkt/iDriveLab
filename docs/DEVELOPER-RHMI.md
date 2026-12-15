# RHMI & App Manager

Stand: **0.4.2**. Grafik und DESCRIPTION im Detail: [DEVELOPER-RHMI-GRAPHICS.md](DEVELOPER-RHMI-GRAPHICS.md).

## Zwei Pfade in iDriveLab

### 1. Legacy „Menü senden“ (Labor / Sim)

- `am_create` → Handle → `am_registerApp` + vier `rhmi_setData` auf Musik-Modelle **444–447**, Handle **23** (B3-Spine, `SIMULATOR`/Fremdapp-Beleg).
- Kein eigenes RHMI-`DESCRIPTION`-Set; kein vollwertiger Medienlisten-Eintrag mit eigener Car-App.

### 2. Auto-HU-Menü & RHMI Shell (0.4.x, F20-Ziel)

Nach **AUTHENTICATED** (Schalter **Auto-HU-Menü**, Tab **Lab**):

1. **`am_create` / `am_registerApp`** — Eintrag **iDriveLab** in der HU-Liste (Feld OK, A-2026-189).
2. **`rhmi_create`** mit `RHMIMetaData` (eigene App-ID).
3. **`rhmi_setResource`** — DESCRIPTION-XML (`assets/lab/rhmi_lab_menu_description.xml` bzw. minimal für Tests).
4. Warten auf **`_result_rhmi_setResource`** (ab **0.4.2** vor `rhmi_initialize`).
5. **`rhmi_initialize`**, Event-Handler, **`rhmi_setState`** / Content-Updates.
6. Screens: Logo (IMAGEDATA), Live-Values (CDS-Anbindung), Control mit `rhmi_ackActionEvent` zurück zur App.

Fehler aus der HU erscheinen in `exceptionText` auf `_result_rhmi_*` (Decoder ab 0.4.2).

**Feldblocker (0.4.1, Session 174135):** `_result_rhmi_setResource` → „setResource failed“, `rhmi_initialize` Error **204** — Menü sichtbar, öffnet nicht. **0.4.2** adressiert Bootstrap-Reihenfolge; Nachweis **OPEN** in A-2026-189.

## Capabilities

- `rhmi_getCapabilities` liefert eine große String-Map (~**176** Merkmale am F20-Typ, **SIMULATOR** bis Dekodierung in Session).
- Dekodierung füllt `capabilities.json` mit `items[]`; leere Datei bedeutet nicht „keine HU-Antwort“, sondern oft „noch nicht angefragt/dekodiert“.

## Ereignisse

- RHMI-Etch-Namen mit bekanntem Hash → zusätzlich `rhmi/events.jsonl`.
- `rhmi_onHmiEvent` / `rhmi_onActionEvent` erkannt; Payload-Felder für Replay noch nicht voll ausgepackt — Rohbytes bleiben in `events.jsonl` / `packets.bin`.

## Darstellung

Kein Pixel-genaue HU-Vorschau in der App: `rhmi/resources.json` dokumentiert die Lesart der Console, nicht das Fahrzeugdisplay.