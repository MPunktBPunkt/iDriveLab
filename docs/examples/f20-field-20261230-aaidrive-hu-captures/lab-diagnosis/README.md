# Lab-Diagnose-Uploads (30.12.2026)

## Post-Fahrt: `aaidrive-lab-20261230-144132`

**Empfangen:** 2026-12-30 ca. 15:41 CET auf dem Research-Host.

**Inhalt dieses Uploads:** ausschließlich das Unterverzeichnis `captures/` mit vier Research-Capture-Bundles:

| Bundle | `bundleSha256` (summary.json) |
|--------|-------------------------------|
| `005` | `b684e824e8f454e88346c4a6d9dd81dfaed9bed73340bec8b3c4c9bdb3c1ed5d` |
| `CAP-20261230-143411` | `d0dad6b209522598207ba4cae150352a77437aebd47d6ab8eb0375d1e7f870e0` |
| `CAP-20261230-143542` | `95280bddb155206bbd77c2cc5dc8cf198938a6c1ec4733bf67e57dff535b5059` |
| `CAP-20261230-143741` | `28d6052db01020968564089c39c0538397328c9f18b777916af5c9600d0bdca4` |

**Nicht enthalten** (im Gegensatz zu vollständigen Lab-Diagnose-Läufen wie `aaidrive-lab-20261230-133922`): `manifest.json`, `remoting-journal.jsonl`, `sas-wire/`, `rhmi/resources-index.jsonl` auf Root-Ebene. Die Wire-Tiefe steckt in den jeweiligen `capture.jsonl` pro Bundle.

Zusatz in `captures/005/`: `audio/relevant-events.jsonl` (AV-Entitlement-Zeitfenster um Spotify-Playback).

## Desk vor Fahrt: `aaidrive-lab-20261230-133922`

| Datei (Repo-Kopie) | Zweck |
|--------------------|--------|
| [`manifest-desk-20261230-133922.json`](manifest-desk-20261230-133922.json) | Artefaktliste inkl. Sim-Captures am Morgen |
| [`capabilities-desk-20261230-133922.json`](capabilities-desk-20261230-133922.json) | `rhmi_getCapabilities`-Snapshot vor HU-Fahrt |
| [`capabilities-desk-20261230-133922.meta.json`](capabilities-desk-20261230-133922.meta.json) | Meta zum Capability-Snapshot |
| [`capture-cmd-last-desk.txt`](capture-cmd-last-desk.txt) | Letzter Capture-Befehl auf dem Phone (Desk) |