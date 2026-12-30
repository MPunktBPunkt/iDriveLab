#!/usr/bin/env python3
"""Extract structured facts from labdbg research capture.jsonl bundles."""
from __future__ import annotations

import json
import re
import sys
from collections import Counter, defaultdict
from pathlib import Path
from typing import Any


def load_meta(bundle: Path) -> dict[str, Any]:
    meta_path = bundle / "metadata.json"
    if meta_path.is_file():
        return json.loads(meta_path.read_text(encoding="utf-8"))
    cap = bundle / "capture.jsonl"
    if cap.is_file():
        line = cap.read_text(encoding="utf-8").splitlines()[0]
        obj = json.loads(line)
        return obj.get("metadata") or {}
    return {}


def cell_strings(rows: list) -> list[str]:
    out: list[str] = []
    for row in rows or []:
        if not isinstance(row, list):
            continue
        for cell in row:
            c = (cell or {}).get("cell") or {}
            if c.get("valueKind") == "string" and c.get("value"):
                out.append(str(c["value"]))
    return out


def extract_am_register(detail: dict[str, Any]) -> dict[str, Any] | None:
    method = detail.get("method")
    if method != "am_registerApp":
        return None
    args = detail.get("args") or []
    handle = None
    app_id = None
    name = None
    category = None
    image_id = None
    for a in args:
        idx = a.get("index")
        arg = a.get("arg") or {}
        if idx == 0 and arg.get("valueKind") == "int":
            handle = arg.get("value")
        if idx == 1 and arg.get("valueKind") == "string":
            app_id = arg.get("value")
        if idx == 2 and arg.get("valueKind") == "map":
            for ent in arg.get("entries") or []:
                k = ent.get("key")
                v = ent.get("value") or {}
                if k == "1":
                    name = v.get("value")
                if k == "3":
                    category = v.get("value")
                if k == "0" and v.get("valueKind") == "int":
                    image_id = v.get("value")
    if not app_id and detail.get("detail"):
        inner = detail["detail"]
        app_id = inner.get("appId")
        name = inner.get("name")
        handle = inner.get("handle")
    return {
        "handle": handle,
        "appId": app_id,
        "name": name,
        "category": category,
        "imageId": image_id,
    }


def analyze_bundle(bundle: Path) -> dict[str, Any]:
    cap = bundle / "capture.jsonl"
    if not cap.is_file():
        raise FileNotFoundError(cap)

    meta = load_meta(bundle)
    types: Counter[str] = Counter()
    music: Counter[str] = Counter()
    am_regs: list[dict[str, Any]] = []
    am_regs_seen: set[str] = set()
    av_conns: list[dict[str, Any]] = []
    app_events: list[dict[str, Any]] = []
    rhmi_models: Counter[int] = Counter()
    rhmi_handles: Counter[int] = Counter()
    setdata_strings: list[dict[str, Any]] = []
    setdata_tables: list[dict[str, Any]] = []
    imagedata: list[dict[str, Any]] = []
    cds_titles: list[dict[str, Any]] = []
    span: list[str] = []
    stop_ts = None

    with cap.open(encoding="utf-8") as f:
        for line in f:
            line = line.strip()
            if not line:
                continue
            try:
                o = json.loads(line)
            except json.JSONDecodeError:
                continue
            t = o.get("type") or "?"
            types[t] += 1
            ts = o.get("ts")
            if ts:
                if not span:
                    span.append(ts)
                span.append(ts)
            if t == "CAPTURE_STOP":
                stop_ts = ts

            if t == "music_discovery":
                music[o.get("event") or "?"] += 1

            detail = o.get("detail") or {}
            method = detail.get("method") or o.get("method")

            if t in ("AM_CALL", "rpc_out") and method == "am_registerApp":
                reg = extract_am_register(detail)
                if not reg and o.get("type") == "rpc_out":
                    reg = extract_am_register(detail.get("detail") or detail)
                if reg and reg.get("appId"):
                    key = f"{reg.get('handle')}:{reg['appId']}"
                    if key not in am_regs_seen:
                        am_regs_seen.add(key)
                        am_regs.append({**reg, "ts": ts})

            if method == "av_requestConnection":
                d = detail.get("detail") or detail
                av_conns.append(
                    {
                        "ts": ts,
                        "handle": d.get("handle"),
                        "appPackage": d.get("appPackage"),
                        "appName": d.get("appName"),
                        "type": d.get("type"),
                    }
                )

            if method == "am_onAppEvent":
                app_events.append({"ts": ts, "detail": detail})

            if t == "RHMI_DATA" and method == "rhmi_setData":
                mid = detail.get("modelId")
                h = detail.get("handle")
                if mid is not None:
                    rhmi_models[int(mid)] += 1
                if h is not None:
                    rhmi_handles[int(h)] += 1
                val = detail.get("value") or {}
                vk = val.get("valueKind")
                if vk == "string" and val.get("value"):
                    s = str(val["value"])
                    if len(setdata_strings) < 400:
                        setdata_strings.append(
                            {"ts": ts, "handle": h, "modelId": mid, "value": s}
                        )
                elif vk == "dataTable":
                    rows = val.get("rows") or []
                    labels = cell_strings(rows)
                    sample = labels[:12]
                    if len(setdata_tables) < 80:
                        setdata_tables.append(
                            {
                                "ts": ts,
                                "handle": h,
                                "modelId": mid,
                                "rows": val.get("numRows"),
                                "cols": val.get("numColumns"),
                                "labels": sample,
                            }
                        )
                    for row in rows:
                        for cell in row:
                            c = (cell or {}).get("cell") or {}
                            if c.get("resourceDataType") == "IMAGEDATA":
                                imagedata.append(
                                    {
                                        "ts": ts,
                                        "modelId": mid,
                                        "byteLength": c.get("byteLength"),
                                        "width": c.get("width"),
                                        "height": c.get("height"),
                                        "sha256": c.get("sha256"),
                                        "mime": c.get("mime"),
                                    }
                                )

            if t == "CDS_EVENT" and detail.get("propertyId") == "hmi.graphicalContext":
                args = detail.get("args") or []
                for a in args:
                    arg = a.get("arg") or {}
                    if arg.get("valueKind") == "string" and "menuTitle" in (arg.get("value") or ""):
                        m = re.search(r'"menuTitle":"([^"]+)"', arg["value"])
                        if m and len(cds_titles) < 40:
                            cds_titles.append({"ts": ts, "menuTitle": m.group(1)})

    # dedupe consecutive CDS titles
    dedup_cds: list[dict[str, Any]] = []
    prev = None
    for c in cds_titles:
        if c["menuTitle"] == prev:
            continue
        prev = c["menuTitle"]
        dedup_cds.append(c)

    unique_strings = sorted({x["value"] for x in setdata_strings if len(x["value"]) > 1})

    return {
        "bundleId": bundle.name,
        "path": str(bundle),
        "meta": meta,
        "span": [span[0], stop_ts or (span[-1] if span else None)],
        "eventCount": sum(types.values()),
        "types": dict(types.most_common()),
        "music_discovery": dict(music.most_common()),
        "am_registerApp": am_regs,
        "av_requestConnection": av_conns,
        "am_onAppEvent_count": len(app_events),
        "rhmi_top_models": rhmi_models.most_common(25),
        "rhmi_handles": rhmi_handles.most_common(10),
        "imagedata_samples": imagedata[:30],
        "imagedata_count": len(imagedata),
        "large_jpeg_frames": [
            x for x in imagedata if (x.get("byteLength") or 0) > 20000
        ][:20],
        "setdata_table_samples": setdata_tables[:25],
        "unique_ui_strings": unique_strings[:120],
        "cds_menu_titles": dedup_cds,
        "screen_mirror_strings": [
            s
            for s in unique_strings
            if re.search(r"mirror|Mirror", s, re.I)
        ],
        "quality_tier": (
            "referenz"
            if types.get("RHMI_DATA", 0) >= 50
            else "mittel"
            if types.get("RHMI_DATA", 0) >= 5
            else "duenn"
        ),
    }


def main() -> None:
    bundles = [Path(p) for p in sys.argv[1:]]
    if not bundles:
        print("usage: analyze-aaidrive-research-capture.py BUNDLE_DIR ...", file=sys.stderr)
        sys.exit(2)
    out = [analyze_bundle(b) for b in bundles]
    json.dump(out, sys.stdout, indent=2, ensure_ascii=False)
    sys.stdout.write("\n")


if __name__ == "__main__":
    main()