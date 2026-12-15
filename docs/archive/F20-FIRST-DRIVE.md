# Erster F20-Fahrzeugtest mit iDriveLab

Stand: Dezember 2026. Ziel ist eine **eigene** RFCOMM-Sitzung mit vollständigem Mitschnitt — kein Mitlesen über AAIdrive. Die Anmeldung läuft wie bei AAIdrive über **myBMW** (Challenge signieren, kein Schlüssel in iDriveLab).

## Was sich vom Simulator unterscheidet

| Thema | iDriveSim | F20 im Auto |
| --- | --- | --- |
| SAS | Stub nimmt beliebiges Zertifikat/Login an | PKCS#7 → 16-Byte-Challenge → 512-Byte-Signatur über myBMW |
| Menü/CDS | oft ohne vorheriges SAS | in der Regel erst nach angenommenem `sas_login` |
| SPP-Kanal | Labor-HU | Nur **eine** App gleichzeitig; AAIdrive **beenden** oder nicht verbinden |
| Eligibility | CoD `0x340408`, A2DP-Hinweis im Labor | Bluetooth **verbunden** (nicht nur gekoppelt); myBMW sieht das Auto |

Protokollreferenz: iDriveSim [F20-SAS-Authentisierung](https://github.com/MPunktBPunkt/iDriveSim/blob/feature/bluetooth-capture/docs/F20-SAS-AUTHENTISIERUNG.md), [android-hilfsapp](https://github.com/MPunktBPunkt/iDriveSim/blob/feature/bluetooth-capture/docs/ideas/android-hilfsapp.md).

## Wie AAIdrive SAS schafft (und was davon auf iDriveLab übertragbar ist)

Am **Draht** ist die Reihenfolge für beide Apps gleich: Phone sendet `sas_certificate` (PKCS#7-Bündel) → Head Unit antwortet mit `_result_sas_certificate` (16-Byte-Challenge **oder** Fehlertext) → Phone sendet `sas_login` (512-Byte-Signatur). Die Challenge wird **nicht** in iDriveLab gerechnet, sondern in der installierten **myBMW-/Connected-App** über `SecurityModule` / `ICarSecurityService.signChallenge` (native `libaudio.so`).

Was AAIdrive **zusätzlich** mitbringt:

1. **Registrierte App-Identität** — `createSecurityContext(connectedPackage, appName)` mit dem **eigenen** App-Namen, den BMW für AAIdrive im Connected-Stack kennt (nicht `lab.idrive.console`). Das PKCS#7 aus `getCertificates` ist an diese Identität gebunden.
2. **HU-Trust** — Im Auto prüft die Head Unit, ob das Bündel gültig und für genau diese Remote-App freigegeben ist. Der **iDriveSim-Stub** nimmt dagegen oft dieselben Bytes ohne PKI-Check an.
3. **Kein „grünes AAIdrive“-Erben** — Wenn AAIdrive vorher SAS grün zeigt, heißt das nur: *AAIdrive-Paket + AAIdrive-appName + deren Zertifikat* wurden akzeptiert. Das überträgt sich **nicht** auf iDriveLab, solange die HU kein für `lab.idrive.console` gültiges Bündel sieht.

iDriveLab ab **0.3.11**: Status **REJECTED** statt hängendem **CERT_SENT**; **LOCAL** `SAS_AUTH` in `events.jsonl`. Ab **0.3.12**: HU-Fehltext im Decoder, F20-**appName-Sweep** (`cert_probe`), kein zweites „Anmelden“ nach REJECTED ohne Trennen.

Ab **0.3.30**: Validity-Warnung gemäß B3/NotAfter-Epistemik. Golden-Wire: [F20-SAS-B3-GOLDEN-WIRE.md](F20-SAS-B3-GOLDEN-WIRE.md). Tab **Verbindung**: `linkProfile`, ACL, **F20-Checkliste**, Zertifikatszeile; **`LAB_DIAG` connect_preflight**, **`responseHex`**; Einstellungen → **SAS-Material**. Desk **C-SAS-006** ersetzt **nicht** HU-Akzeptanz ( [lab-results-20261212-135440.md](../lab-results/lab-results-20261212-135440.md) ).

AAIdrive-Parität (Analyse + Backlog): [AAIDRIVE-DEEP-ANALYSIS.md](AAIDRIVE-DEEP-ANALYSIS.md), [AAIDRIVE-PARITY-BACKLOG.md](AAIDRIVE-PARITY-BACKLOG.md).

Ab **0.3.32**: zweiter Transport **myBMW-Tunnel** (wie AAIdrive) — TCP `127.0.0.1:4004–4008`, **rohes Etch**, kein BCL in iDriveLab. **SAS bleibt Pflicht:** Zertifikat und `signChallenge` weiter über myBMW; danach Menü/CDS wie über RFCOMM (`cds_create` / `cds_getPropertyAsync`). Beim Tunnel-Open sendet die App automatisch **`rhmi_getCapabilities`** (Etch-Ping, `LAB_DIAG tunnel_etch_ping`). Gegen **iDriveSim** weiter **RFCOMM direkt** nutzen (kein localhost-Proxy am Telefon). Referenz: iDriveSim [CONNECTED-LOCALHOST-TUNNEL.md](https://github.com/MPunktBPunkt/iDriveSim/blob/feature/bluetooth-capture/docs/CONNECTED-LOCALHOST-TUNNEL.md).

Ausführlicher SAS-Befund (Felddaten, Sequenzdiagramm, Root Cause): **[F20-SAS-OBSERVED.md](F20-SAS-OBSERVED.md)**.

Optionen für ein echtes F20-Grün:

- **PKCS#7 unter** `Android/data/lab.idrive.console/files/secrets/sas-bundle.p7b`, das die HU für diese Remote-App akzeptiert (BMW-Freigabe / Lab-Material — **nicht** ins Repo).
- Oder OEM-Kontext finden, bei dem `getCertificates` für `lab.idrive.console` + passendem `appName` ein **vom Auto akzeptiertes** Bündel liefert (siehe `SAS_AUTH.contextAttempts` in der Session).

`linkProfile`: nur Adresse `00:1A:7D:DA:71:02` = Simulator; echter F20 mit Namen „BMW 38304“ = `vehicle-bmw`.

## Vorbereitung auf dem OnePlus

1. **iDriveLab 0.3.0** (oder neuer) installieren — gleicher Debug-Signierschlüssel wie zuvor, sonst Update holen über Server oder Neuinstallation.
2. **myBMW** installiert, Fahrzeugprofil vorhanden, **am Auto eingeloggt** (oder unmittelbar vor dem Test im Stand).
3. **AAIdrive nicht verbunden** — die App den SPP-Kanal nicht halten lassen.
4. **SSH-Server** in iDriveLab eingetragen und **Test** erfolgreich (Sessions später per **Senden** nach Debian).
5. Optional: PKCS#7-Bündel nur auf dem Telefon ablegen, wenn myBMW kein Bundle für `lab.idrive.console` liefert:
   - Pfad: `Android/data/lab.idrive.console/files/secrets/sas-bundle.p7b`
   - **Nicht** ins Git, nicht per SFTP hochladen, wenn es Zertifikatsmaterial enthält.
6. Im Auto: **Motor an oder KL15**, Head Unit wach; Handy-Bluetooth mit dem Fahrzeug **verbunden**.

## Ablauf in der App (Reihenfolge)

### Transport RFCOMM (Forschung / iDriveSim)

1. **Verbindung** — Transport **RFCOMM direkt**, gekoppeltes BMW-Gerät, bevorzugt **Kanal 6** (SPP-UUID als Fallback).
2. Warten bis **Live** / INIT und Handshake in den Ereignissen erscheinen (Handshake-Referenz F20: Version 5, Instanz 14, Puffer `0x4000` — nur Hinweis, kein harter Pass/Fail).
3. **Anmelden** — sendet `sas_certificate`, wartet auf Challenge, ruft myBMW zum Signieren auf, sendet `sas_login`.
   - Status **AUTHENTICATED** und Hinweis „Head Unit hat sas_login angenommen“.
   - Bei **REJECTED**: Session offen lassen, **Trennen**, `events.jsonl` prüfen; Session **Senden** zur Analyse.
4. **Capabilities** (optional) — `rhmi_getCapabilities`; große Antwort steht in den Ereignissen, Katalog-Dekodierung folgt später.
5. **Menü senden** — wie im Simulator (`am_create` → Handle → Registrierung + vier `rhmi_setData`).
6. **Register lesen** — `cds_create` und die vier benannten Properties (kein VIN-Abruf).
7. **Trennen** — Session wird abgeschlossen.
8. **Sessions → Senden** — Debian: `~/idrive-lab/inbox/session-<id>/`.

### Transport myBMW-Tunnel (Car-App wie AAIdrive)

1. **Verbindung** — Transport **myBMW-Tunnel**; myBMW hält RFCOMM/BCL, iDriveLab spricht TCP auf dem angekündigten Port (oft **4007** bei BT, nicht blind nur 4004). **Über Ankündigung** oder **Scan 4004–8**. Schalter **Auto verbinden** / **Auto-Anmelden (SAS)** standardmäßig **an** ([../LAB-ADB.md](../LAB-ADB.md)).
2. Nach **TCP-Tunnel offen** (Profil `vehicle-bmw`): **kein** automatischer RHMI-Ping vor SAS — warten auf **AUTHENTICATED** (Auto-Anmelden oder einmal **Anmelden**).
3. **Nicht** **Anmelden** drücken, wenn Status schon **AUTHENTICATED** — zweiter SAS-Versuch am F20 endet oft in **REJECTED** (Rate-Limit/SecurityException). Ab **0.3.47** ist der Button dann deaktiviert.
4. Nach **AUTHENTICATED**: **Auto-Daten (CDS)** (**0.3.48+**) oder manuell **Register lesen** / **Menü senden** — siehe [../FIELD-F20-DATA.md](../FIELD-F20-DATA.md). HU-Eintrag „iDriveLab“ ≠ AAIdrive-Musik-RHMI.
5. Erwartung: innerhalb von **30 s** mindestens **eingehende** Bytes vom Proxy; sonst `LINK_FAULT` (myBMW nicht am Fahrzeug / kein Accessory).

**Referenz-Erfolg 15.12.2026:** [lab-results-20261215-f20-idrivelab-046-authenticated.md](../lab-results/lab-results-20261215-f20-idrivelab-046-authenticated.md) (`session-20261215-134131`, **0.3.46**).

## Erfolgskriterien für den ersten Ausflug

- Mindestens eine Session mit sichtbarem `_result_sas_certificate` (16-Byte-Challenge) und `_result_sas_login` ohne Ablehnung.
- Optional: `_result_rhmi_getCapabilities` mit großem Payload.
- Optional: `_result_am_create` / `cds_onPropertyChangedEvent` für die bekannten Register.
- **Nicht** nötig beim ersten Mal: sichtbarer Medienlisten-Eintrag oder RHMI-Vorschau — das ist ein späterer Schritt (Beschreibung, `rhmi_checkResource`).

## Typische Fehler

| Symptom | Wahrscheinliche Ursache |
| --- | --- |
| RFCOMM timeout / kein HANDSHAKE | Nur gekoppelt, nicht verbunden; falsches BT-Gerät |
| Keine Challenge nach Zertifikat | Etch noch nicht offen; falsche Reihenfolge; oder HU lehnt Zertifikat ab — UI **REJECTED**, `certificateError` in `_result_sas_certificate` / `SAS_AUTH` |
| **AUTHENTICATED**, dann **REJECTED** nach Button | Zweites **Anmelden** auf derselben HU-Session — nur **Trennen** und neu verbinden, Auto-Anmelden abwarten |
| UI bleibt CERT_SENT (ältere APK) | HU hat String-Fehler statt Challenge geschickt — **0.3.11+** aktualisieren |
| myBMW signiert nicht / leere Signatur | OEM-Modul nicht erreichbar; App-Paket nicht freigegeben — dann `sas-bundle.p7b` oder Blocker dokumentieren |
| `SecurityException` auf Login | HU lehnt Zertifikat/Signatur ab — Feldmitschnitt vergleichen, **kein** zweiter Login-Versuch mit eingebettetem Schlüssel |
| Menü ohne Wirkung trotz SAS | Capabilities, RHMI-Beschreibung oder App-Manager — trotzdem Session senden |

## Was bewusst fehlt

- Kein automatischer Knock, kein Kanal-10-Failover.
- Capabilities werden nicht in der UI ausgepackt.
- Kein RHMI-Upload / `rhmi_checkResource`.
- Kein Ersatz für myBMW durch eingebettete Schlüssel.

## Nach dem Test auf Debian

```bash
ls -la ~/idrive-lab/inbox/
# events.jsonl nach sas_, rhmi_getCapabilities, am_, cds_ durchsuchen
```

Wenn SAS steht, nächste Schritte im Repo: Capabilities-Katalog dekodieren, dann RHMI-Beschreibung und Fahrzeug-Menü — Aktueller Stand: [DEVELOPER-ARCHITECTURE.md](../DEVELOPER-ARCHITECTURE.md).