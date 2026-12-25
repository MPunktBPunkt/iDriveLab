# Vision — iDrive Basic & Baukasten

**Ist (0.2.15):** Zweite App **`:app-basic`** mit schmalem UI, geteilter Runtime
(`:idrive-runtime`) für Tunnel+SAS+CDS, Debug-SFTP und Tab **Menü** (AM + ID5-RHMI).
Keine Session-Aufzeichnung. Das Baukasten-Zielbild unten beschreibt den nächsten
Extraktionsschritt (Feature-Module, dünnes Lab). Aktueller RHMI-Stand:
[DEVELOPER-MENU-RHMI.md](DEVELOPER-MENU-RHMI.md).

## Problem

**iDriveLab** ist ein Messinstrument: Sessions, Rohbytes, Labor-Schalter, SFTP, cert-Probes, RHMI-Feldversuche. Das ist richtig für Forschung, aber falsch als Fundament für zehn verschiedene „kleine HU-Ideen“ (Widget, Minimal-Menü, CDS-Dashboard, Screen-Mirror-Prototyp).

Heute teilen alle Features **eine** State-Maschine in `ConsoleViewModel` (~3300 Zeilen): Link, SAS, CDS-Subscribe, RHMI-Lab-Menü, Host/SFTP, Auto-Flags, UI-Notices.

## Zielbild „iDrive Basic“

Eine **minimale Android-App** (oder ein **library-first**-Artefakt), die ein Entwickler oder ein Feature-Modul voraussetzen kann:

1. **Transport wählen** — myBMW-Tunnel (F20) oder RFCOMM (Sim/Lab).
2. **Verbinden** — inkl. BCL-Bootstrap bzw. TCP-Etch, Link-Zustand `DISCONNECTED` → `CONNECTED` → optional `AUTHENTICATED`.
3. **SAS** — PKCS#7 über myBMW `signChallenge` (kein eingebetteter Privatkey).
4. **Etch senden/empfangen** — typisierte Hüllen (`MenuCalls`, `RhmiCalls`, … aus `:protocol`) oder Rohbytes.
5. **Optional aufzeichnen** — dieselbe Session-Pipeline wie heute (`:session` + `:capture`), abschaltbar für „nur Produkt“.

Basic zeigt **kein** volles Labor-UI: eher ein schmaler Status-Screen + Hook für Feature-UI (Compose-Navigation oder eingebettete Library).

## Zielbild „Baukasten“

| Baustein | Verantwortung | Beispiel-Nutzung |
|----------|----------------|------------------|
| **runtime / link-core** | Socket, Transport, Watchdog, Link-State, `sendEtch` | alle Apps |
| **auth-sas** | Zertifikat-Warteschlange, Challenge, Login, `AuthPhase` | alle F20-Features |
| **feature-cds** | Probe, Subscribe, Live-Flow | Tacho, Sparklines |
| **feature-rhmi** | AM-Register, create/setResource/initialize | Menüs, Spiegelung |
| **feature-research** | SFTP, Status-JSON, Lab-Intents | nur iDriveLab-Flavor |
| **ui-kit** (optional) | Hero, Connection-Card, Auth-Zeile | gemeinsames Look&Feel |

Features sind **Gradle-Module** oder klar getrennte Source-Sets, die nur über **öffentliche APIs** des Runtimes reden (Flows/Callbacks, keine direkte ViewModel-Reflection).

## Nicht-Ziele (vorerst)

- Kein SDK für Drittanbieter im Store-Sinne (Paket bleibt Forschung).
- Kein Ersatz für **IDriveConnectKit** / AAIdrive — eher **dünner** und transparent für Inbox/Forensik.
- Kein „alle 176 RHMI-Features“ in Basic — nur die Kette, die Features brauchen.

## Erfolgskriterien

- Zweite App (oder `:app-basic`) verbindet und authentifiziert mit **< 200 Zeilen** eigener UI-Logik.
- Neues Feature (z. B. nur CDS-Speed) = neues Modul + Eintrag in Navigation, **ohne** `ConsoleViewModel` zu wachsen.
- iDriveLab bleibt `:app-lab` und nutzt **dieselben** Core-Module; Labor-only Code wandert nach `:feature-research`.

## Bezug iDriveLab

iDriveLab wird langfristig **ein Konsument** des Baukastens, nicht der Ort, an dem Verbindungslogik lebt. Bis die Extraktion fertig ist, bleibt Lab die Referenzimplementierung (0.4.x).