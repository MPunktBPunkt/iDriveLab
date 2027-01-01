# Lab 0.6.2f — State-12 Vollbild-Probe

**Build:** `0.6.2f` / **117** · Profil **nur** `id5-mirror-lab` (Tab Vollbild).

## Ziel

Prüfen, ob die HU ein **größeres** JPEG auf Modell **528** (Komponente **71**, State **12**) anzeigt, wenn Layout-Properties als **Zahlen** gesendet werden — außerhalb des Cover-Slots **456**.

## Desk

| Thema | Stand |
|--------|--------|
| Property-Wire | **9/10/20/21** → `EtchInts`; **1/2/3** bool; **6** Text |
| Ablauf | Taste **204** (HU) → Fokus **Event 1** State **12** → Chrome hide → **71** layout → **528** JPEG |
| Stufen | 180² @10,10 · 400×240 · 700×400 · 800×480 · 800×480 @−40,−60 |
| Varianten | A: Liste **70** `VISIBLE=false` · B: **70** `POSITION_X=-50000` |

## Feld (Martin, V1–V4)

| Nr. | Ergebnis | Notiz |
|-----|----------|--------|
| V1 | offen | State 12 per Taste 204 |
| V2 | offen | Fotos Stufe 1–5 |
| V3 | offen | Zurück → erneut öffnen |
| V4 | offen | Diagnose-Export |

## Auswertung (nach Fotos)

- **Stufe 1 sichtbar, 2–5 klein:** HU ignoriert Layout → als Nächstes **441** State 10 prüfen.
- **Bild wächst:** sichtbare Fläche aus Raster ablesen.
- **Kein Bild:** `state12ProbeJournal` / HU-Antworten auf Property **3** und Modell **528**.