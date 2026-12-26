# Profil `id5-basic-lab` (F20 RHMI Lab Console)

**Stand:** 0.2.22 · Debug-APK · T1 READY-Protokoll: [lab-results-20261226-t1-id5-basic-lab-ready-protocol.md](../lab-results/lab-results-20261226-t1-id5-basic-lab-ready-protocol.md) · F20-Feld #41: [lab-results-20261226-f20-basic-0216-field.md](../lab-results/lab-results-20261226-f20-basic-0216-field.md)

## Zweck

Experimentier- und Demonstrationsoberfläche auf der **bereits akzeptierten ID5-Shell** (dieselben RHMI-Bytes wie `id5-spotify-basic-rhmi`), **ohne** E22-Feldläufe oder ACK-Forschung zu vermischen.

| Profil | `referencePolicy` | Menü-Zweck |
|--------|-----------------|------------|
| `id5-spotify-basic-rhmi` | **E22_FIELD** | Feldtest **F20** + Feldfreigabe (#34, #38, #39 ACK) |
| `id5-basic-lab` | **BASIC_LAB** | **F20**-Lab-Menü oder **iDriveSim** — nicht `NORMAL` am Auto |

Am Fahrzeug: **Debug** → Menümodus **F20** wählen, dann Profil **ID5 RHMI Lab**. Unter normalem `NORMAL` endet die Registrierung mit `reference_unavailable` (Feldbeweis #41).

## Top-5 (v1)

1. **Metadata** — Track / Artist / Album → Modelle **447 / 445 / 446**
2. **Cover** — Galerie → JPEG → **456 / 455**
3. **Playlist** — Zeilen-Editor → **458** (Phone-Menu-Encoding)
4. **Action Monitor** — `rhmi_onActionEvent`, **ACK**-Buttons (confirmId=1 / ohne), Filter 198–243
5. **ID5-Menü-Lab** (0.2.18+, `id5MenuLab`) — Tooltips + Dummy-Listen **1–4**; Shuffle/Repeat (**5–6**) nur Tooltip/IMAGEID — [Auswertung](../lab-results/lab-results-20261226-idf5-menu-dummy-lists.md)
6. **Image Lab** — Testkarte **512×288** (FRAME/TIME/Modell), Slideshow auf **456/455**; `imageJournal` pro `SetDataImage`
7. **Evidence Export** — `files/id5-lab-evidence/RHMI-LAB-*.json` inkl. `referencePolicy` + `imageJournal`

## Bedienung

1. Menü-Tab → Profil **ID5 RHMI Lab**
2. Wie E22: verbinden, **Anmelden** bis **RHMI READY**
3. Lab-Karte: Text/Cover/**Publizieren**; optional Playlist; Monitor beobachten
4. **Evidence JSON speichern** (lokal); SFTP-Feldexport weiter über Assistent bei Bedarf

## Capability-Grenzen

- Keine neue DESCRIPTION; nur belegte Modelle aus [ID5-DESCRIPTION-MAP](ID5-DESCRIPTION-MAP.md) und `multimedia-shell-bindings.json`
- **Kein** JPEG auf Toolbar-`imageIdModel` **465–475** (nur **IMAGEID**; Menü-Lab setzt **473/475** für Shuffle/Repeat)
- Live-Mirror / VirtualDisplay: eigenes Profil **`id5-mirror-lab`** ([Konzept](ID5-MIRROR-LAB-PROFILE-CONCEPT.md)). Dieses Profil bleibt bei einmaligem Cover.
- Browse-State-Editor / Demo-Mode → Backlog nach E22 #39

## Technik

- `RhmiDebugOp.ShellApply` / `SetPhonePlaylist` über `CarService.executeMenuDebug` während aktiver Menü-Session
- Provenance Wire: `ID5_LAB`
- Korrelation Toolbar: [lab-results-20261225-f20-e22-toolbar-aaidrive-basic-desk-correlation.md](../lab-results/lab-results-20261225-f20-e22-toolbar-aaidrive-basic-desk-correlation.md)