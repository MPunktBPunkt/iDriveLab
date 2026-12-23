#!/usr/bin/env python3
"""Offline-Abnahme E13: basic-vehicle, Aktion 101 im iDriveSim-Lab.

Manuelle Erhebung (kein iDriveSim-Exportformat):
1. Ohne Fahrzeug, iDriveSim im Standardprofil lab mit TCP-Etch-Tunnel.
   BASIC_RHMI_PROFILE=basic-vehicle ./scripts/lab-basic-idrivesim-rhmi-menu.sh
   Vor der Anmeldung den Simulator im Debugger beobachten. Pro Verbindung
   (TcpEtchTunnelConnection.RunAsync, eigene Stub-Instanz) einen neuen lokalen
   positiven Sitzungsindex vergeben. Bei rhmi_create in EtchSasStub die
   Zuordnung appId=lab.idrive.basic.rhmi und zugeteilten handle prüfen.
2. Media/Radio -> iDrive Basic öffnen, Werte konstant lassen. Im Simulator
   EtchSasStub.NoteVoidMethod, Fall rhmi_setData: nur decoded.Handle und
   decoded.ModelId für 41..45 notieren, keine Inhalte. Nach dem ersten
   vollständigen Satz einmal „Aktualisieren“ (Button 16) auf der HU drücken.
3. TX erst nach erfolgreichem WriteAsync/FlushAsync der Outbox in RunAsync:
   EtchCodec.TryExtractTypeHash(body) == EtchHashes.RhmiOnActionEvent,
   TryExtractHandle(body) und TryExtractIntFieldPublic(body, EtchHashes.ActionId)
   prüfen. RX in NoteVoidMethod, Fall rhmi_ackActionEvent: actionId,
   EtchCodec.TryExtractHandle(msg) und EtchCodec.TryExtractBoolField(msg,
   EtchSdbm.Hash("success")) prüfen. Erneut fünf RX-Modelle beobachten.
   Kein weiterer Tipp, Reconnect oder Wertwechsel. Bei Lücken, nicht
   bedienbarem Button oder fehlenden Feldern OPEN. Telefon-Log, Vorschau,
   Zähler und bloßes Einreihen in die Outbox sind keine Wire-Belege.

Redigiertes UTF-8-JSON, genau ein Versuch (Zahlen beispielhaft):
  {"schema":"basic.vehicle.sim-wire.v1","source":"iDriveSim","simProfile":"lab",
   "profile":"basic-vehicle","appId":"lab.idrive.basic.rhmi","handle":23,
   "complete":false,"events":[]}
complete nur bei lückenlos beobachtetem Fenster auf true setzen. In events
genau die folgenden 12 Beobachtungen in Wire-Reihenfolge, seq fortlaufend
1..12, session=Sitzungsindex, TX/RX aus Simulatorsicht:
  {"seq":1,"session":1,"handle":23,"direction":"RX","operation":"rhmi_setData","modelId":41}
  (ebenso für die übrigen vier Modelle)
  {"seq":6,"session":1,"handle":23,"direction":"TX","operation":"rhmi_onActionEvent","actionId":101}
  {"seq":7,"session":1,"handle":23,"direction":"RX","operation":"rhmi_ackActionEvent","actionId":101,"success":true}
  (erneut je ein RX rhmi_setData für 41..45)
Kein Rohmaterial, keine Modellwerte, Freitexte oder Gerätekennungen.
PASS (0) prüft die Konsistenz dieser manuellen Belege, nicht deren Herkunft.
Fehlende, widersprüchliche oder ungültige Belege: OPEN (2).
"""
import argparse
import json
from pathlib import Path


HEADER = {"schema": "basic.vehicle.sim-wire.v1", "source": "iDriveSim", "simProfile": "lab",
          "profile": "basic-vehicle", "appId": "lab.idrive.basic.rhmi"}
COMMON = {"seq", "session", "handle", "direction", "operation"}
MODELS = {41, 42, 43, 44, 45}


def unique_object(pairs):
    obj = dict(pairs)
    if len(obj) != len(pairs):
        raise ValueError("duplicate key")
    return obj


def is_id(value):
    return type(value) is int and 0 < value <= 2**31 - 1


def snapshot(events):
    return all(
        row.keys() == COMMON | {"modelId"} and row["direction"] == "RX"
        and row["operation"] == "rhmi_setData" and is_id(row["modelId"])
        for row in events
    ) and {row["modelId"] for row in events} == MODELS


def check(evidence):
    """Return the first missing proof, or None for one unambiguous refresh."""
    if (not isinstance(evidence, dict) or evidence.keys() != HEADER.keys() | {"events", "complete", "handle"}
            or any(evidence[key] != value for key, value in HEADER.items())
            or evidence["complete"] is not True or not is_id(evidence["handle"])):
        return "vollständiger Simulatorbeleg für basic-vehicle fehlt"
    rows = evidence["events"]
    if not isinstance(rows, list) or len(rows) != 12:
        return "kein eindeutiges Fenster aus zwei Modellsätzen, Aktion und Bestätigung"
    for seq, row in enumerate(rows, 1):
        if (not isinstance(row, dict) or not COMMON <= row.keys()
                or not all(is_id(row[key]) for key in ("seq", "session", "handle"))
                or row["seq"] != seq or row["session"] != rows[0]["session"]
                or row["handle"] != evidence["handle"]):
            return "Reihenfolge, Sitzung oder RHMI-Handle nicht durchgängig belegt"
    if not snapshot(rows[:5]):
        return "erster Modellsatz 41..45 fehlt"
    action, ack = rows[5:7]
    if (action.keys() != COMMON | {"actionId"} or action["direction"] != "TX"
            or action["operation"] != "rhmi_onActionEvent"
            or not is_id(action["actionId"]) or action["actionId"] != 101):
        return "HU-Aktion 101 fehlt"
    if (ack.keys() != COMMON | {"actionId", "success"} or ack["direction"] != "RX"
            or ack["operation"] != "rhmi_ackActionEvent" or not is_id(ack["actionId"])
            or ack["actionId"] != action["actionId"] or ack["success"] is not True):
        return "passende positive Bestätigung fehlt"
    if not snapshot(rows[7:]):
        return "erneuter Modellsatz 41..45 nach Bestätigung fehlt"
    return None


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("evidence", nargs="?", type=Path, help="Redigierter JSON-Beleg eines Lab-Laufs")
    args = parser.parse_args(argv)
    reason = "kein Simulatorbeleg"
    if args.evidence is not None:
        try:
            data = json.loads(args.evidence.read_text(encoding="utf-8-sig"), object_pairs_hook=unique_object)
            reason = check(data)
        except (OSError, ValueError, RecursionError):
            reason = "Beleg nicht lesbar oder ungültiges JSON"
    if reason:
        print("OPEN:", reason)
        return 2
    print("PASS: Offline-Beleg E13 – HU-Aktion 101, positive Bestätigung und erneute Modelle 41..45")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
