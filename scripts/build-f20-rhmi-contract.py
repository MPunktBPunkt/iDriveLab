#!/usr/bin/env python3
"""Erzeugt fixtures/f20/f20-rhmi-contract.json aus den F20-Mitschnitten. Im Wurzelordner von iDriveLab starten."""
import json
import hashlib
import sys

OUT = sys.argv[1] if len(sys.argv) > 1 else "fixtures/f20/f20-rhmi-contract.json"
b = "docs/examples/f20-field-20261230-aaidrive-hu-captures/captures/"
NAV = {168, 172, 176, 180, 184, 188, 236, 259, 302, 331, 338}


def ent(det):
    o = {}
    for a in (det.get("args") or {}).get("args", []):
        for e in a["arg"].get("entries", []):
            v = e["value"]
            x = v.get("value")
            k = v.get("valueKind")
            o[e["key"]] = {"type": k, **({"length": len(x)} if k == "string" and x is not None else {"value": x})}
    return o


cases = []
src = {}
for c in ["005", "CAP-20261230-143741", "CAP-20261230-161554"]:
    raw = open(b + c + "/capture.jsonl", "rb").read()
    src[c] = hashlib.sha256(raw).hexdigest()
    R = [json.loads(l) for l in raw.splitlines()]
    ev = []
    for d in R:
        x = d.get("detail") or {}
        t = d["type"]
        q = d["sequenceId"]
        s = d["ts"][11:19]
        if t == "RHMI_EVENT" and x.get("handle", 24) == 24:
            if x.get("actionId"):
                ev.append((q, s, {"dir": "HU>APP", "m": "rhmi_onActionEvent", "actionId": x["actionId"], "args": ent(x)}))
            else:
                ev.append(
                    (
                        q,
                        s,
                        {
                            "dir": "HU>APP",
                            "m": "rhmi_onHmiEvent",
                            "componentId": x["componentId"],
                            "eventId": x["propertyId"],
                            "args": ent(x),
                        },
                    )
                )
        elif t == "RHMI_DATA" and isinstance(x.get("value"), dict):
            v = x["value"]
            if x["modelId"] in NAV:
                ev.append(
                    (
                        q,
                        s,
                        {
                            "dir": "APP>HU",
                            "m": "rhmi_setData",
                            "modelId": x["modelId"],
                            "type": v["valueKind"],
                            "value": v.get("value"),
                        },
                    )
                )
            elif v.get("valueKind") == "dataTable" and x["modelId"] in (458, 515, 530, 535, 554, 556, 570):
                ev.append(
                    (
                        q,
                        s,
                        {
                            "dir": "APP>HU",
                            "m": "rhmi_setData",
                            "modelId": x["modelId"],
                            "type": "dataTable",
                            **{k: v[k] for k in ("virtualTable", "fromRow", "numRows", "totalRows", "numColumns", "totalColumns")},
                        },
                    )
                )
        elif t == "RHMI_CALL" and x.get("method") == "rhmi_ackActionEvent":
            a = [z["arg"].get("value") for z in x["args"]]
            ev.append((q, s, {"dir": "APP>HU", "m": "rhmi_ackActionEvent", "actionId": a[1], "confirmId": a[2], "success": a[3]}))
        elif t == "RHMI_CALL" and "propertyId" in x:
            ev.append(
                (
                    q,
                    s,
                    {
                        "dir": "APP>HU",
                        "m": "rhmi_setProperty",
                        "componentId": x["componentId"],
                        "propertyId": x["propertyId"],
                        "type": x["value"]["valueKind"],
                        "value": x["value"].get("value"),
                    },
                )
            )
    i = 0
    while i < len(ev):
        q, s, e = ev[i]
        if e["m"] == "rhmi_onActionEvent" and e["dir"] == "HU>APP":
            j = i + 1
            st = [{"seq": q, **e}]
            while j < len(ev) and ev[j][2]["m"] != "rhmi_onActionEvent" and len(st) < 40:
                st.append({"seq": ev[j][0], **ev[j][2]})
                j += 1
            cases.append({"capture": c, "time": s, "actionId": e["actionId"], "steps": st})
            i = j
        else:
            i += 1
out = {
    "schema": 1,
    "title": "F20 RHMI-Vertrag aus Fahrzeug-Mitschnitten vom 30.12.2026",
    "evidence": "F20-MEASURED",
    "identity": "AAIdrive music, handle 24",
    "forLabIdriveBasic": "INFERENCE bis zum eigenen Feldtest",
    "notes": [
        "Argumentschluessel stehen hier als Text, weil JSON nur Textschluessel kennt. Auf der Leitung sind sie int (INFERENCE: Basic kodiert rhmi_triggerEvent mit int-Schluesseln und Event 6 auf State 24 wirkt am F20). Rohbytes eines HU-Ereignisses liegen nicht vor.",
        "Zeitaufloesung der Quelle: 1 s. Reihenfolge nach sequenceId des Mitschnitts.",
        "Inhalte von Tabellen, Titeln und Sucheingaben sind nicht enthalten, bei Text nur die Laenge.",
        "seq ist die Nummer im Original. Luecken sind weggelassene Inhalte. Andere Ereignisse zwischen zwei Aktionen gehoeren zur vorherigen Aktion.",
    ],
    "sources": src,
    "cases": cases,
}
json.dump(out, open(OUT, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
print(len(cases), hashlib.sha256(open(OUT, "rb").read()).hexdigest())