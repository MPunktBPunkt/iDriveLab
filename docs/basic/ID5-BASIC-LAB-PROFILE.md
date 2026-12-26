# Profil `id5-basic-lab` (F20 RHMI Lab Console)

**Stand:** 0.2.16 · Debug-APK · Desk-Auswertung: [lab-results-20261225-f20-id5-basic-lab-profile-0216.md](../lab-results/lab-results-20261225-f20-id5-basic-lab-profile-0216.md)

## Zweck

Experimentier- und Demonstrationsoberfläche auf der **bereits akzeptierten ID5-Shell** (dieselben RHMI-Bytes wie `id5-spotify-basic-rhmi`), **ohne** E22-Feldläufe oder ACK-Forschung zu vermischen.

| Profil | `vehicleFieldRun` | Menü-Zweck |
|--------|-------------------|------------|
| `id5-spotify-basic-rhmi` | ja | **E22** Referenz (#34, #38, #39 ACK) |
| `id5-basic-lab` | nein | Metadaten, Cover, Playlist, Action-Monitor, Evidence |

## Top-5 (v1)

1. **Metadata** — Track / Artist / Album → Modelle **447 / 445 / 446**
2. **Cover** — Galerie → JPEG → **456 / 455**
3. **Playlist** — Zeilen-Editor → **458** (Phone-Menu-Encoding)
4. **Action Monitor** — `rhmi_onActionEvent`, ACK, `_result_*` (Filter 198–243)
5. **Evidence Export** — `files/id5-lab-evidence/RHMI-LAB-*.json`

## Bedienung

1. Menü-Tab → Profil **ID5 RHMI Lab**
2. Wie E22: verbinden, **Anmelden** bis **RHMI READY**
3. Lab-Karte: Text/Cover/**Publizieren**; optional Playlist; Monitor beobachten
4. **Evidence JSON speichern** (lokal); SFTP-Feldexport weiter über Assistent bei Bedarf

## Capability-Grenzen

- Keine neue DESCRIPTION; nur belegte Modelle aus [ID5-DESCRIPTION-MAP](ID5-DESCRIPTION-MAP.md) und `multimedia-shell-bindings.json`
- **Kein** JPEG auf Toolbar-`imageIdModel` **465–475** (IMAGEID-only; Feld-MALFORMED vermeiden)
- **Kein** Live-Mirror / VirtualDisplay in v1 — Konzept Phasen A–C: [ID5-MIRROR-LAB-PROFILE-CONCEPT](ID5-MIRROR-LAB-PROFILE-CONCEPT.md) (AAIdrive `FrameUpdater` / `FullImageView`)
- Browse-State-Editor / Demo-Mode → Backlog nach E22 #39

## Technik

- `RhmiDebugOp.ShellApply` / `SetPhonePlaylist` über `CarService.executeMenuDebug` während aktiver Menü-Session
- Provenance Wire: `ID5_LAB`
- Korrelation Toolbar: [lab-results-20261225-f20-e22-toolbar-aaidrive-basic-desk-correlation.md](../lab-results/lab-results-20261225-f20-e22-toolbar-aaidrive-basic-desk-correlation.md)