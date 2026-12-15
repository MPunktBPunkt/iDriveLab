# AAIdrive-Parität — Backlog iDriveLab

Stand: **15. Dezember 2026** (F20-SAS **0.3.46**). Referenz: [AAIDRIVE-DEEP-ANALYSIS.md](AAIDRIVE-DEEP-ANALYSIS.md).

Legende: ✅ erledigt · 🚧 in Arbeit · ⬜ offen

---

## P0 — SAS & Transport (Feld-Gate)

| ID | Aufgabe | Status | Notizen |
|----|---------|--------|---------|
| P0-1 | myBMW-Tunnel (`TCP_ETCH`) in iDriveLab | ✅ | 0.3.31+ |
| P0-2 | Etch-Ping beim Tunnel-Open | ✅ | 0.3.32 `tunnel_etch_ping` |
| P0-3 | Wire-Queue **CarProber-Priorität** am Tunnel (Kit-Merge vor `oem_getCertificates`) | ✅ | 0.3.33 |
| P0-4 | F20: HU-akzeptiertes PKCS#7 (`sas-app.p7b` Kit-Merge + Tunnel) | ✅ | **0.3.46** `session-20261215-134131` **AUTHENTICATED** ([Bericht](../lab-results/lab-results-20261215-f20-idrivelab-046-authenticated.md)); Connection-`appName` |
| P0-5 | Nach `AUTHENTICATED`: Capabilities in Session + UI-Hinweis (`entryCount`) | ⬜ | Decoder vorhanden |

---

## P1 — App Manager (Medienliste)

| ID | Aufgabe | Status | Notizen |
|----|---------|--------|---------|
| P1-1 | `am_create("0", AAIdrive-8-Byte-Blob)` | ✅ | 0.3.33 |
| P1-2 | `am_addAppEventHandler` vor `am_registerApp` | ✅ | 0.3.33 |
| P1-3 | `am_registerApp` mit **Int-Map** (Icon, weight, category, …) | ✅ | 0.3.34 `EtchNested.encodeIntKeyedMap` |
| P1-4 | Optional: zweiter Eintrag „AAIdrive-Style“ App-ID | ⬜ | Probe |
| P1-5 | `am_onAppEvent` dekodieren / loggen | ✅ | 0.3.34 Decoder + UI-Hinweis |

---

## P2 — CDS

| ID | Aufgabe | Status | Notizen |
|----|---------|--------|---------|
| P2-1 | `cds_getPropertyAsync` mit **`ident`** (aus Katalog/Capabilities) | ✅ | 0.3.34 Kit-Idents + Probe-Override |
| P2-2 | `cds_addPropertyChangedEventHandler` + Intervalle | ✅ | 0.3.34 default 300 ms |
| P2-3 | Probe / `probe-f20-lab.json` mit `ident` pro Property | ✅ | `registerIdents` in probe.json |
| P2-4 | UI: Live-Updates ohne erneutes Tippen | ✅ | **0.3.48** Auto-Daten nach AUTHENTICATED; Subscribe-Intervall probe |

---

## P3 — RHMI (eigene Menüs)

| ID | Aufgabe | Status | Notizen |
|----|---------|--------|---------|
| P3-1 | `rhmi_create` + `rhmi_initialize` (Minimal) | ✅ | 0.3.34 Button „RHMI Shell“ |
| P3-2 | `rhmi_setResource` DESCRIPTION (kleines XML) | ✅ | `assets/lab/rhmi_minimal_description.xml` |
| P3-3 | TEXTDB / IMAGEDB | ⬜ | ZIP-Assets |
| P3-4 | Event-Handler + `rhmi_setData` Schleife | 🚧 | `rhmi_addHmiEventHandler`; kein Kit-Runtime |
| P3-5 | HU-Vorschau / F20-Nachweis dokumentieren | ⬜ | [F20-RHMI-SUFFICIENCY](https://github.com/MPunktBPunkt/iDriveSim/blob/feature/bluetooth-capture/docs/F20-RHMI-SUFFICIENCY.md) |

---

## P4 — Simulator & Docs

| ID | Aufgabe | Status | Notizen |
|----|---------|--------|---------|
| P4-1 | iDriveSim Etch-only Listener (Tunnel-Backlog §5) | ⬜ | idrivesim Repo |
| P4-2 | `analyze_idrivelab_session.py` Tunnel-Flag | ⬜ | |
| P4-3 | Tiefenanalyse-Doc | ✅ | dieses Repo |
| P4-4 | CONNECTED-LOCALHOST-TUNNEL.md | ✅ | idrivesim |

---

## Implementierungsreihenfolge (empfohlen)

1. **P0-3 + P0-4** — SAS am Tunnel wie CarProber; Feld mit `sas-app.p7b` testen.
2. **P1-1…P1-2** — AM-Lebenszyklus; Sim `am_create` Zähler grün.
3. **P2** — CDS ident + Subscribe (nach AUTHENTICATED).
4. **P3** — RHMI nur nach grünem SAS am F20 oder Sim-Stubs erweitern.

---

## Akzeptanzkriterien „wie AAIdrive“ (F20)

- [x] `_result_sas_login` accepted (AUTHENTICATED) — **15.12.2026** `session-20261215-134131`
- [ ] `_result_rhmi_getCapabilities` groß / 176 Keys
- [ ] Medienliste: sichtbarer Eintrag mit Icon (nicht nur NP-Zeilen)
- [ ] CDS: ≥4 Properties mit gültigem `ident` ≠ 0
- [ ] RHMI: DESCRIPTION hochgeladen, HU zeigt App-Seite (nicht nur Labor-Strings)

Session **Senden** nach jedem Meilenstein; keine PKCS#7-Secrets ins Git.