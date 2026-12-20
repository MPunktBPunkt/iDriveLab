# F20 Feldlauf 18.12.2026 — iDrive Basic 0.1.16 + iDriveLab 0.4.13

**Zweck:** Auswertung der am Research-Host eingegangenen Uploads nach einer Fahrt mit **beiden** Apps (`lab.idrive.basic` und `lab.idrive.console`). Evidence: `~/idrive-lab/inbox/` (nicht im Git-Repo).

**Gerät:** OnePlus **CPH2581** (7T), Android **36**, myBMW-Tunnel **`127.0.0.1:4007`**, `linkProfile` **vehicle-bmw**. SAS-Material durchgängig **`kit_merge_external_app_p7b`**, **6774 B**, SHA256-Prefix **`b512116d5a65f0fc`** (wie 15.–17.12.).

| Artefakt | UTC / Lokal (Berlin) | App |
|----------|----------------------|-----|
| `basic-status/status-20261218-073359Z.json` | 07:33:59 / **08:33** | Basic **0.1.16 (17)** |
| `session-20261218-073811/` | 07:38:11 → 07:43:19 (~5 min) | Lab **0.4.13** |
| `status/status-20261218-074603Z.json` | 07:46:03 / 08:46 | Lab Status nach Session 1 |
| `session-20261218-074624/` | 07:46:24 → 07:47:33 (~1 min) | Lab **0.4.13** |
| `status/status-20261218-074743Z.json` | 07:47:43 / 08:47 | Lab Status nach RHMI-Lauf |

Vorgänger gleicher CDS-Breite: [lab-results-20261217-f20-idrivelab-0410-cds-rhmi-tab.md](lab-results-20261217-f20-idrivelab-0410-cds-rhmi-tab.md) (`074424`, **167× RESPONSE**). Basic erstmals F20: [lab-results-20261217-f20-idrive-basic-authenticated.md](lab-results-20261217-f20-idrive-basic-authenticated.md) (**0.1.10**).

---

## 1. Kurzfassung

| Bereich | iDrive Basic 0.1.16 | iDriveLab 0.4.13 |
|---------|---------------------|------------------|
| **Tunnel** | **4007** (Diag) | **4007** (beide Sessions) |
| **SAS** | **accepted**, `pkg=lab.idrive.basic` | **accepted**, `pkg=lab.idrive.console` (beide) |
| **Live-Telemetrie** | **ja** — `telemetryLive: true`, CDS `first_event` **`engine.RPMSpeed`**, 5 Properties subscribed | nicht Schwerpunkt |
| **CDS-Feldkatalog** | 5 feste Properties (UI-Tacho) | **`073811`:** sequentiell **264** Namen → **167× RESPONSE** (wie 17.12.) |
| **Capabilities** | — | `capabilities.json` weiter **leer** (`UNKNOWN`, kein persistiertes `rhmi_getCapabilities`) |
| **RHMI Minimal (Tab)** | — | **`074624`:** **`setResource failed.`** (930 B DESCRIPTION); Retries **`RHMI application was already connected`** |

**Fazit:** Verbindung und SAS sind für **beide Paket-IDs** am F20 stabil. **Basic** liefert belastbaren Live-CDS-Nachweis in der Diagnose. **Lab** reproduziert die breite CDS-Einmallese; **RHMI-Upload** bleibt an derselben HU-Hürde wie am 16./17.12.

---

## 2. iDrive Basic — `status-20261218-073359Z.json`

| Feld | Wert |
|------|------|
| `connection.phase` | **AUTHENTICATED** |
| `connection.telemetryLive` | **true** (Fortschritt ggü. 17.12.-Uploads mit `false`) |
| Tunnel | `tunnel/port_open` **4007** |
| SAS | `login_result` **accepted**; OEM-Trace **`pkg=lab.idrive.basic`**, 512 B Signatur |
| CDS (Diag-Ring) | `cds/subscribed` **count=5**; `cds/first_event` **`engine.RPMSpeed`** |

Operator-Sicht (grüner Hintergrund, Tachowerte) ist mit der Diagnose **konsistent**.

Screenshots (18.12., `docs/basic/screenshots/`): App zeigt u. a. **1930 U/min**, **74 km/h**, Tank **42** mit **709 km** Reichweite, Verbrauch **5,9 / 7,7 l/100 km**, GPS ~47,98° / 10,28°; Kombi-Foto ~**708 km** Reichweite, Tanknadel deutlich **über** 42 %.

**Tank-Anzeige (Bugfix nach Auswertung):** CDS `sensors.fuel.tanklevel` ist bei BMW/AAIdrive **Volumen in Litern**, nicht Prozent (`CDSMetrics.fuelLevel` → `fuelUnits.fromCarUnit`). **42 l** bei ~6 l/100 km und **709 km** passt zur Physik; die App zeigte fälschlich **42 %**. Ab folgendem Build: Label **„42 l“**, Tank-Icon skaliert gegen ~65 l Nominalvolumen.

---

## 3. iDriveLab — Session `20261218-073811` (CDS)

| Metrik | Wert |
|--------|------|
| Dauer | ~5 min |
| `TCP_TUNNEL_OPEN` | myBMW localhost, Port **4007** |
| SAS | Challenge `b4e2543d…`, `_result_sas_login` **`authOutcome: accepted`** |
| Auslöser | `LAB_DIAG` **`cds_probe_sequential_start`**, `propertyCount=264` |
| `cds.jsonl` | **431** Zeilen, **167** DISTINCT Properties mit **RESPONSE** |
| Domänen (Auszug) | entertainment **40**, driving **36**, navigation **26**, sensors **15**, controls **14**, climate **9**, engine **6**, … |
| RHMI | `rhmi/events.jsonl` **leer** (kein Etch-Menü in dieser Session) |

**Status-Upload `074603Z`** (nach dieser Session): `link.phase` **ENDED**, `authPhase` **AUTHENTICATED**; `registerSummary` enthält bereits ausgewertete Probe-Ergebnisse (u. a. `api.carcloud` **INVALID** `{"error":400}` — Einzelfeld, kein SAS-Regression).

---

## 4. iDriveLab — Session `20261218-074624` (RHMI-Tab)

Kurzlauf (~69 s) nach erneutem Connect; Fokus **RHMI-Experiment** `LAB_MINIMAL` (930 B DESCRIPTION, sha256 **`b7224f4f…`** — identisch zum Minimal-Bundle vom 17.12.).

| Schritt | Ergebnis |
|---------|----------|
| SAS | erneut **accepted** |
| `rhmi_create` | Handle **21** |
| `rhmi_checkResource` / `rhmi_setResource` (DESCRIPTION) | HU: **`setResource failed.`** |
| Folgeversuche | `rhmi_create` → Text **„RHMI application was already connected“**; `rhmi_bootstrap_failed` / `rhmi_session_discarded` |
| CDS | **`cds.jsonl` leer** (kein Daten-Tab in diesem Lauf) |

**Status `074743Z`:** noch **`authPhase: AUTHENTICATED`**, `link.phase` **CONNECTED**, `lastEvent` **`_result_rhmi_create`** — passt zu offenem RHMI-Versuch am Ende.

---

## 5. Epistemik / Nächste Schritte

- **Beide Apps parallel am selben F20-Tunnel** ist technisch plausibel (getrennte SAS-Identität); zeitlich: zuerst Basic-Telemetrie (~07:30–07:33), dann Lab CDS (~07:38), dann Lab RHMI (~07:46).
- **Offen (unverändert):** RHMI-**DESCRIPTION**-Freigabe; persistierte **Capabilities**-Map in `capabilities.json`.
- **Empfohlen:** Referenz-Session `073811` für CDS-Matrix mit [DEVELOPER-CDS-PROPERTY-REFERENCE.md](../DEVELOPER-CDS-PROPERTY-REFERENCE.md) abgleichen; RHMI weiter über [DEVELOPER-RHMI-EXPERIMENTS.md](../DEVELOPER-RHMI-EXPERIMENTS.md) / Authorization-Spur, nicht über erneutes SAS-Tuning.

---

## 6. Reproduktion auf dem Host

```bash
# Pfade (nur Inbox, nicht git)
ls -la ~/idrive-lab/inbox/session-20261218-073811/
ls -la ~/idrive-lab/inbox/session-20261218-074624/
jq '.connection' ~/idrive-lab/inbox/basic-status/status-20261218-073359Z.json
jq '.link.authPhase,.link.phase' ~/idrive-lab/inbox/status/status-20261218-074743Z.json
```