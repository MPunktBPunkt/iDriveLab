# Plan — Tab „Vollbild“ (Neuplanung 29.12.2026)

**Stand:** 02.01.2027 · **Status:** FS-0/FS-1 **implementiert**; Wire FS-2/FS-3 (Cover + Property-Pfad) **implementiert** — **Vergrößern** von Image-Komponenten (Layout 9/10/20/21) war bis **0.6.2e** nicht Feld-getestet; **0.6.2f** = State-12-Probe (528/@12, Komponente 71). F20-Fotos **ausstehend**.  
**Ersetzt/ergänzt UI-Flow:** [ID5-VOLLBILD-UI-SPEC.md](ID5-VOLLBILD-UI-SPEC.md) (26.12.) bleibt Referenz für Journal/Wire; dieser Plan definiert **Session, Menüeintrag und Phasen** neu.

---

## 1. Zielbild (kurz)

Der Tab **Vollbild** ist ein **eigenständiger Forschungs-Pfad**: Mit **„Vollbild aktivieren“** wird ein **eigener HU-Menüeintrag** angemeldet (AM + RHMI), gebunden an das Profil **`id5-mirror-lab`**, getrennt von E22 (`id5-spotify-basic-rhmi`), Lab (`id5-basic-lab`) und PiDrive.

Bildtransport bleibt staged (M1 → M3 → V2), aber **nicht** mehr abhängig davon, dass im Tab **Menü** bereits dieselbe Session mit `id5-basic-lab` läuft.

| Heute (0.3.16) | Soll |
|----------------|------|
| `Vollbild aktivieren` = nur UI-Flag | Aktivieren = **Registrierung starten** (AM → RHMI READY) |
| `sendFullScreenImage` nutzt `menu.value` der **Menü**-Session | Eigener State-Flow **`mirrorMenu`** (Handle, Phase, Profil) |
| Ziel fast nur **456** (Cover @ State 24) | Phase A weiter **456**; später Properties / andere States / eigene DESCRIPTION |
| Ein AM-Eintrag „iDrive Basic“ | **Zweiter Eintrag** (Anzeigename + Mirror-RHMI-Leaf), ohne E22-Feldlauf zu stören |

---

## 2. Neue Desk-Fakten (Nacht 28.–29.12.2026)

Aus [RHMI-PROTOCOL-REFERENCES.md](RHMI-PROTOCOL-REFERENCES.md), [RHMI-FIELD-PRIORITIES.md](RHMI-FIELD-PRIORITIES.md), Audits **A-2026-194** / **A-2026-195** (technology-audit):

1. **Combined actions:** `rhmi_setData(targetModel, hmiStateId)` **vor** `rhmi_ackActionEvent`, sonst kein sichtbarer State-Wechsel ([BMWConnectedAnalysis `rhmi-events.md`](https://github.com/BimmerGestalt/BMWConnectedAnalysis/blob/main/docs/rhmi-events.md)).
2. **`rhmi_onHmiEvent` Event 11 `VISIBLE`:** präziseres Ready-/Sichtbarkeitssignal als `rhmiPhase==READY` allein.
3. **Properties:** IDs **1/2/3/6** (ENABLED, SELECTABLE, VISIBLE, LIST_COLUMNWIDTH); Basic hat **`rhmi_set_property`** (0.3.15) — F20-Verhalten noch **UNKNOWN**.
4. **State ↔ Modell:** Listen **570 @ State 18**, nicht 24; FOCUS `componentId=24` beweist nicht State 18 ([RHMI-LIST-MECHANICS.md](RHMI-LIST-MECHANICS.md)).
5. **Spotify-ID5 State 19:** `popupHmiState` mit **Labels nur** (`ui_description.xml`) — **kein** Mirror-Image-State. `popupEvent` **5 → 19** ist Overlay, **kein** Ziel für `hmiAction`-Vollbild ([`rhmi-resources.md`](https://bimmergestalt.github.io/BMWConnectedAnalysis/rhmi-resources/) — `popupHmiState` nicht als `hmiAction`-Ziel).

**Konsequenz für Vollbild:** AAIdrive/Add-on-Vollfläche (Smartthings **PlainState + Image**, Modell **531**, State **19** im **Smartthings**-Bundle) ist **nicht** 1:1 auf Spotify-State **19** übertragbar. **F20:** Modell **531** / Mirror-Frame-Transport **UNKNOWN** — [RHMI-SCREEN-MIRROR-F20.md](RHMI-SCREEN-MIRROR-F20.md) (**A-2026-198**). Pfad B/C unten.

---

## 3. BMWConnectedAnalysis — was für Vollbild relevant ist

Primärquellen: [Site](https://bimmergestalt.github.io/BMWConnectedAnalysis/) · [GitHub `docs/`](https://github.com/BimmerGestalt/BMWConnectedAnalysis/tree/main/docs).

| Thema | Doku | Nutzen iDrive Basic |
|--------|------|---------------------|
| Ressourcen / States / `raImageModel` | [`rhmi-resources.md`](https://bimmergestalt.github.io/BMWConnectedAnalysis/rhmi-resources/) | `setData` + `setProperty`; `toolbarHmiState` vs `audioHmiState` |
| Actions / Focus / Combined | [`rhmi-events.md`](https://bimmergestalt.github.io/BMWConnectedAnalysis/rhmi-events.md) | Fokus auf Mirror-State; ACK-Kette wenn UI Toolbar nutzt |
| Karte / große Fläche | [`rhmi-map.md`](https://bimmergestalt.github.io/BMWConnectedAnalysis/rhmi-map.md) | Parität AAIdrive `visibleWidth×visibleHeight`, Padding-Offsets |
| AM-Eintrag | [`application-manager.md`](https://bimmergestalt.github.io/BMWConnectedAnalysis/application-manager.md) | Zweiter Listeneintrag = eigene App-Identität / Registrierung |

Normative Einordnung im Repo: [RHMI-PROTOCOL-REFERENCES.md](RHMI-PROTOCOL-REFERENCES.md) §4–5, §8, §10.

---

## 4. Forensic Review (unverändert gültig)

[Kurzfassung](../lab-results/lab-results-20261226-aaidrive-screen-mirror-forensic-review.md):

- Wire = **`IMAGEDATA` → `rhmi_setData`** auf `raImageModel` (**STRONG**).
- **456 (ID5 Cover) ≠ 531 (Smartthings Mirror)** — Cover-Tests beweisen kein AAIdrive-Vollbild.
- Vollbild in Source = **WIDTH/HEIGHT/POSITION_X/Y/VISIBLE** auf Image-Komponente + Fokus (`FullImageView` / `ImageState`).
- Nächster Basic-Schritt damals: **M1** auf **456** — bleibt **Phase FS-1**, aber auf **Mirror-Session**, nicht Menü-Session.

---

## 5. Profil `id5-mirror-lab`

Bereits konzipiert: [ID5-MIRROR-LAB-PROFILE-CONCEPT.md](ID5-MIRROR-LAB-PROFILE-CONCEPT.md).

| Feld | Vorschlag |
|------|-----------|
| **Katalog-ID** | `id5-mirror-lab` (neu in `BasicRhmiCatalog`, `PROTECTED_BUILTIN_IDS`) |
| **SAS** | Gleiche Spotify-APP-Leaf-P7B wie ID5-Profile (Upload-Risiko bewusst; Phase C alternative Leaf) |
| **DESCRIPTION (Phase A)** | Zunächst **gleiche** ID5-Spotify-Bytes wie E22/Lab — eigener **RHMI-Meta-/App-Pfad** am Phone |
| **AM-Anzeige** | „iDrive Basic Vollbild“ (oder EN „iDrive Basic Fullscreen“) — **eigener** `AmAppSpec` / `entryButton`-Text |
| **Menü-Dropdown** | Mirror-Profil **nur** aus Tab Vollbild wählbar/registrierbar; **nicht** im Phone-Menü-Dropdown (vermeidet Verwechslung mit E22) |
| **Provenance** | `FULLSCREEN_TAB`, Journal wie `Id5LabImageJournal` + optional `screen_mirror`/`frame_sent` |

**Zweiter HU-Eintrag — technische Hypothese:**

- Referenz: Add-on **`io.bimmergestalt.idriveconnectaddons.screenmirror`** = **eigene** App-ID; AAIdrive **Map** = `me.hufman.androidautoidrive.mapview` neben Musik.
- Basic-Vorschlag: zweites Spec-Paar z. B. Package weiter `lab.idrive.basic`, RHMI-Meta **`lab.idrive.basic.mirror`**, AM-Label separat; **Sim + F20 klären**, ob die HU **zwei** Multimedia-Einträge für ein APK zulässt oder ob ein **einziger** Eintrag mit **Profilwechsel** (Re-Register) nötig ist.
- **Fallback (FS-0):** ein physischer Eintrag, aber Registrierung **ausschließlich** aus Vollbild-Tab mit Mirror-Profil (trotzdem Entkopplung von E22-Session im Code).

---

## 6. Architektur (App)

```mermaid
flowchart TB
  subgraph tabs [Debug Drawer]
    M[Tab Menü]
    F[Tab Vollbild]
  end
  subgraph cs [CarService]
    AM1[AmMenuClient menu]
    AM2[AmMenuClient mirror]
  end
  M --> AM1
  F --> AM2
  AM1 --> E22[id5-spotify / lab / pidrive]
  AM2 --> MIR[id5-mirror-lab]
  F -->|sendFullScreenImage| AM2
```

| Komponente | Änderung |
|------------|----------|
| `CarService` | Zweiter `AmMenuClient?` + `StateFlow<HuMenuState>` **`mirrorMenu`**; Lifecycle: Aktivieren startet Register; Deaktivieren beendet **nur** Mirror (nicht `menu`) |
| `BasicViewModel` | `sendFullScreenImage` liest **`mirrorMenu`**; Fehler `mirror_not_registered` statt `rhmi_not_ready` vom Menü-Tab |
| `FullScreenTabBody` | UI: Registrierungs-Chips (AM/RHMI), Statuszeile Eintrag, **Deaktivieren**; Block „Bildtest“ erst nach READY |
| `BasicRhmiCatalog` | `loadId5MenuBundle(..., PROFILE_ID5_MIRROR_LAB, ...)` + optional leichtes `shellBindings` nur wenn nötig |
| Debug-RPC | `fullscreen_send` an **Mirror-Handle** binden, wenn Mirror-Session läuft |

**Konfliktregeln:**

- Gleichzeitig **E22-Feldprofil** am Menü-Client + Mirror-Register: **erlauben** (Ziel: zwei Einträge); bei HU-Limit Dokumentation + UI-Warnung.
- `launch=F20` + Feld-Ticket: Mirror-Register **ohne** E22-Bestätigung (kein `vehicleFieldRun` auf Mirror).

---

## 7. UI-Flow (Soll)

```
[EINSTIEG]
  Vollbild aktivieren  →  AM/RHMI-Register (id5-mirror-lab)
  (optional) Deaktivieren / Eintrag abmelden

[STATUS]
  AM-Phase · RHMI-Phase · „Eintrag: iDrive Basic Vollbild“

[BILDTEST]  (nur mirror RHMI READY)
  Datei wählen · Bild senden
  Testprofil ▼ · Senden

[DIAGNOSE]
  Diagnose senden (unverändert)
```

**Entfernen / nicht wieder einführen:** Abhängigkeit „zuerst Menü-Tab + id5-basic-lab“; versteckte Kopplung an `menu.selectedProfileId`.

**Operator-Hinweis (ein Zeile):** M1 testet **Cover 456** — das ist **kein** AAIdrive-Vollbild; Ergebnis-Matrix aus [ID5-VOLLBILD-UI-SPEC.md](ID5-VOLLBILD-UI-SPEC.md) bleibt.

---

## 8. Phasen

| Phase | Inhalt | RHMI | F20-Evidenz |
|-------|--------|------|-------------|
| **FS-0** | Tab-owned Register, `id5-mirror-lab`, eigener Client/State | wie Lab (ID5-Bytes), Handle getrennt | Eintrag sichtbar + READY |
| **FS-1 (M1)** | Statisches JPEG → **456** (ggf. **455**) | `setData` IMAGEDATA, Provenance `FULLSCREEN_TAB` | Operator-Matrix (setDataOk, HU-Fläche) |
| **FS-2 (M1.2)** | `rhmi_set_property` 9/10/20/21/3 auf Image-Komponente | `Id5FullscreenImageSend` vor jedem Frame (**SOURCE-CODE-FACT**) | F20-Wirkung **UNKNOWN** |
| **FS-2b** | Fokus + Event **11** | `RhmiMirrorObservedSession.beginFocusVisibleWait` + Tab-UI „ungesichert“ | F20-MEASURED **ausstehend** |
| **FS-3 (Phase B)** | **441/453/528/615** + `triggerEvent(6→state)` | `Id5RaImageSlot` (nur `raImageModel`) | F20 pro Modell: `lab-results-*-f20-vollbild-fs3-model-*.md` |
| **FS-4 (Phase C)** | Smartthings-artige DESCRIPTION + optional VirtualDisplay | Eigenes Leaf / SAS-Risiko E6/E18 | Forensic Review § B.1 |

**Nicht parallel:** E22-ACK-Feldtest (#39) und FS-3-State-Wechsel auf **demselben** Handle ohne Mission-Trennung.

---

## 9. Capability Map / Feldprotokolle

Neue/aktualisierte Einträge (YAML):

- `rendering.fullscreen.mirror_entry` — zweiter AM-Eintrag / Mirror-Register FS-0
- `rendering.fullscreen.bounds` — bestehend; an Mirror-Session koppeln
- `interaction.fullscreen.focus_visible` — Event 11 nach Aktivierung

Lab-Resultat-Vorlage: `lab-results-TEMPLATE-basic-id5-mirror-m1.md` (noch anlegen bei FS-1).

---

## 10. Implementierungs-Backlog (Priorität)

1. **Doku:** `id5-mirror-lab` in [ID5-MIRROR-LAB-PROFILE-CONCEPT.md](ID5-MIRROR-LAB-PROFILE-CONCEPT.md) Checkliste ↔ diesen Plan.
2. **Katalog + Assets:** Profil-ID, Titel-Strings, `AmAppSpec.MIRROR` (Namen mit Protocol-Review).
3. **CarService / ViewModel:** `mirrorMenu` + Register/Unregister API.
4. **FullScreenTabBody:** Aktivieren = Register; Status + Deaktivieren.
5. **Tests:** `BasicRhmiCatalogTest` Mirror-ID; Service-Test Register nur Mirror.
6. **Sim:** `BASIC_RHMI_PROFILE=id5-mirror-lab` in `lab-basic-idrivesim-rhmi-menu.sh` (oder Dediziert-Skript).
7. **Debug:** `fullscreen_send` → Mirror-Handle.
8. **FS-2:** `setProperty` im Mirror-Pfad (nicht nur RPC).

---

## 11. Offene Fragen

1. Erlaubt F20 **zwei** `am_registerApp` für `lab.idrive.basic` mit unterschiedlichen RHMI-Metas?
2. Max. Refresh-Rate auf **456** ohne State-Wechsel (Mirror-Slideshow)?
3. Reicht **Focus Event 6 → 24** für M1, oder braucht „größer“ zwingend State **10/12**?
4. Eigene DESCRIPTION (FS-4): separates SAS-Leaf vs. Spotify-Leaf — W0-Policy?

---

## 12. Siehe auch

- [ID5-VOLLBILD-TAB-SPEC.md](ID5-VOLLBILD-TAB-SPEC.md) — Transport-Stufen V0–V2
- [ID5-VOLLBILD-UI-SPEC.md](ID5-VOLLBILD-UI-SPEC.md) — Journal, Testprofile (wird an FS-0 angepasst)
- [RHMI-PROTOCOL-REFERENCES.md](RHMI-PROTOCOL-REFERENCES.md) · [RHMI-FIELD-PRIORITIES.md](RHMI-FIELD-PRIORITIES.md)
- [DEVELOPER-RHMI-GRAPHICS.md](../DEVELOPER-RHMI-GRAPHICS.md)
- Audit [A-2026-188](https://github.com/MPunktBPunkt/technology-audit/tree/main/audits/bmw-rhmi-imagedata-wire-2026-12) (IMAGEDATA-Wire)