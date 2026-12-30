#!/usr/bin/env python3
"""Second-round forensics on labdbg research capture bundles (desk, no new field run)."""
from __future__ import annotations

import json
import re
import sys
from collections import Counter, defaultdict
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any


@dataclass
class ModelLife:
    model_id: int
    handle: int | None
    count: int = 0
    first_ts: str | None = None
    last_ts: str | None = None
    value_kinds: Counter = field(default_factory=Counter)
    max_bytes: int = 0
    sample_strings: list[str] = field(default_factory=list)


def parse_jsonl(path: Path) -> list[dict[str, Any]]:
    out: list[dict[str, Any]] = []
    with path.open(encoding="utf-8") as f:
        for line in f:
            line = line.strip()
            if not line:
                continue
            try:
                out.append(json.loads(line))
            except json.JSONDecodeError:
                continue
    return out


def analyze_capture(bundle: Path) -> dict[str, Any]:
    cap = bundle / "capture.jsonl"
    events = parse_jsonl(cap) if cap.is_file() else []
    meta = {}
    mp = bundle / "metadata.json"
    if mp.is_file():
        meta = json.loads(mp.read_text(encoding="utf-8"))

    models: dict[tuple[int, int | None], ModelLife] = {}
    handles: dict[int, list[dict[str, Any]]] = defaultdict(list)
    layers: list[dict[str, Any]] = []
    binary_hits: list[dict[str, Any]] = []
    image_matrix: list[dict[str, Any]] = []
    am_regs: list[dict[str, Any]] = []
    av_events: list[dict[str, Any]] = []
    ms_events: list[dict[str, Any]] = []
    cds_samples: list[dict[str, Any]] = []

    for o in events:
        ts = o.get("ts")
        t = o.get("type")

        if t == "music_discovery":
            ev = o.get("event")
            if ev == "media_sessions":
                ms_events.append({"ts": ts, "detail": o.get("detail")})
            if ev == "am_sync":
                layers.append({"ts": ts, "layer": "am_sync", "detail": o.get("detail")})

        if t in ("AM_CALL", "rpc_out") and (o.get("method") or o.get("detail", {}).get("method")) == "am_registerApp":
            d = o.get("detail") or {}
            if d.get("appId") or d.get("method") == "am_registerApp":
                am_regs.append({"ts": ts, "type": t, "detail": d})

        method = (o.get("detail") or {}).get("method") or o.get("method")
        if method and "av_" in str(method):
            av_events.append({"ts": ts, "method": method, "detail": o.get("detail")})

        if t == "CDS_EVENT":
            pid = o.get("propertyId")
            payload = None
            for a in (o.get("detail") or {}).get("args", []):
                v = (a.get("arg") or {}).get("value")
                if isinstance(v, str) and len(v) > 20:
                    payload = v
            if pid and len(cds_samples) < 200:
                cds_samples.append({"ts": ts, "propertyId": pid, "payload": payload})

        if t != "RHMI_DATA" or method != "rhmi_setData":
            continue

        d = o.get("detail") or {}
        mid = d.get("modelId")
        h = d.get("handle")
        if mid is None:
            continue
        key = (int(mid), int(h) if h is not None else None)
        life = models.get(key)
        if not life:
            life = ModelLife(model_id=key[0], handle=key[1])
            models[key] = life
        life.count += 1
        if ts and (life.first_ts is None or ts < life.first_ts):
            life.first_ts = ts
        if ts and (life.last_ts is None or ts > life.last_ts):
            life.last_ts = ts

        val = d.get("value") or {}
        vk = val.get("valueKind") or "?"
        life.value_kinds[vk] += 1

        if vk == "string" and val.get("value"):
            s = str(val["value"])
            if len(life.sample_strings) < 8 and s not in life.sample_strings:
                life.sample_strings.append(s)
        elif vk == "dataTable":
            for row in val.get("rows") or []:
                for cell in row:
                    c = (cell or {}).get("cell") or {}
                    if c.get("valueKind") == "string" and c.get("value"):
                        s = c["value"]
                        if len(life.sample_strings) < 12 and s not in life.sample_strings:
                            life.sample_strings.append(s)
                    if c.get("resourceDataType") == "IMAGEDATA":
                        bl = c.get("byteLength") or 0
                        life.max_bytes = max(life.max_bytes, bl)
                        image_matrix.append(
                            {
                                "ts": ts,
                                "handle": h,
                                "modelId": mid,
                                "byteLength": bl,
                                "width": c.get("width"),
                                "height": c.get("height"),
                                "sha256": c.get("sha256"),
                                "mime": c.get("mime"),
                                "channel": "IMAGEDATA",
                            }
                        )
                    if c.get("valueKind") == "resourceId":
                        image_matrix.append(
                            {
                                "ts": ts,
                                "handle": h,
                                "modelId": mid,
                                "imageId": c.get("imageId"),
                                "channel": "IMAGEID",
                            }
                        )
        elif vk == "resourceData":
            bl = val.get("byteLength") or 0
            life.max_bytes = max(life.max_bytes, bl)
            image_matrix.append(
                {
                    "ts": ts,
                    "handle": h,
                    "modelId": mid,
                    "byteLength": bl,
                    "width": val.get("width"),
                    "height": val.get("height"),
                    "sha256": val.get("sha256"),
                    "mime": val.get("mime"),
                    "channel": "IMAGEDATA-direct",
                }
            )

        if h is not None:
            handles[int(h)].append(
                {"ts": ts, "modelId": mid, "valueKind": vk, "source": o.get("source")}
            )

        raw_len = val.get("byteLength") or 0
        if raw_len >= 8000 or (vk == "bytes" and raw_len > 500):
            binary_hits.append(
                {
                    "ts": ts,
                    "handle": h,
                    "modelId": mid,
                    "valueKind": vk,
                    "byteLength": raw_len,
                }
            )

    # mirror-specific strings on handle 26
    mirror_handle_ops = [
        h
        for hid, evs in handles.items()
        if hid == 26
        for h in evs
    ]

    res_dir = bundle / "resources" / "rhmi"
    artifacts: list[dict[str, Any]] = []
    if res_dir.is_dir():
        for p in sorted(res_dir.iterdir()):
            if not p.is_file():
                continue
            data = p.read_bytes()
            magic = data[:4].hex() if len(data) >= 4 else ""
            artifacts.append(
                {
                    "file": p.name,
                    "bytes": len(data),
                    "magic4": magic,
                }
            )

    model_summary = sorted(
        [
            {
                "modelId": m.model_id,
                "handle": m.handle,
                "count": m.count,
                "first_ts": m.first_ts,
                "last_ts": m.last_ts,
                "value_kinds": dict(m.value_kinds),
                "max_payload_bytes": m.max_bytes,
                "sample_strings": m.sample_strings[:10],
            }
            for m in models.values()
        ],
        key=lambda x: (-x["count"], x["modelId"]),
    )

    large_images = sorted(
        [x for x in image_matrix if (x.get("byteLength") or 0) >= 5000],
        key=lambda x: -(x.get("byteLength") or 0),
    )[:40]

    return {
        "bundleId": bundle.name,
        "meta": meta,
        "eventCount": len(events),
        "model_lifecycle": model_summary,
        "handle_activity": {
            str(k): {"event_count": len(v), "first": v[0]["ts"], "last": v[-1]["ts"]}
            for k, v in sorted(handles.items())
        },
        "am_registerApp": am_regs,
        "media_sessions": ms_events[:30],
        "av_events": av_events[:40],
        "cds_property_ids": dict(Counter(c["propertyId"] for c in cds_samples)),
        **_cds_aggregates(cds_samples),
        "binary_payload_hits_ge_8k": binary_hits,
        "large_imagedata_ge_5k": large_images,
        "mirror_handle_26_ops": mirror_handle_ops[:30],
        "artifact_files": artifacts,
        "capture_integrity": _integrity(bundle, events),
    }


def _cds_aggregates(cds_samples: list[dict[str, Any]]) -> dict[str, Any]:
    titles: Counter[str] = Counter()
    contexts: Counter[str] = Counter()
    for c in cds_samples:
        p = c.get("payload") or ""
        m = re.search(r'"menuTitle":"([^"]*)"', p)
        if m and m.group(1):
            titles[m.group(1)] += 1
        m2 = re.search(r'"visibleContext":(\d+)', p)
        if m2:
            contexts[m2.group(1)] += 1
    return {
        "cds_menu_titles": [
            {"menuTitle": t, "count": n} for t, n in titles.most_common(25)
        ],
        "cds_visible_contexts": [
            {"visibleContext": v, "count": n} for v, n in contexts.most_common(15)
        ],
    }


def _integrity(bundle: Path, events: list[dict]) -> dict[str, Any]:
    types = Counter(o.get("type") for o in events)
    refs: set[str] = set()
    missing: list[str] = []
    for o in events:
        d = o.get("detail") or {}
        val = d.get("value") or {}

        def walk(obj: Any) -> None:
            if isinstance(obj, dict):
                ap = obj.get("artifactPath")
                if ap:
                    refs.add(ap.split("/")[-1])
                for v in obj.values():
                    walk(v)
            elif isinstance(obj, list):
                for x in obj:
                    walk(x)

        walk(val)
        walk(d)

    rhmi_dir = bundle / "resources" / "rhmi"
    on_disk = {p.name for p in rhmi_dir.glob("*")} if rhmi_dir.is_dir() else set()
    for r in refs:
        if r and r not in on_disk and "resource-handle" not in r:
            missing.append(r)

    start = next((o for o in events if o.get("type") == "CAPTURE_START"), None)
    stop = next((o for o in events if o.get("type") == "CAPTURE_STOP"), None)
    return {
        "types": dict(types),
        "rhmi_data": types.get("RHMI_DATA", 0),
        "cds_event": types.get("CDS_EVENT", 0),
        "has_start_stop": bool(start and stop),
        "artifact_refs_in_jsonl": len(refs),
        "artifact_files_on_disk": len(on_disk),
        "missing_artifact_files": sorted(missing)[:30],
        "tier": (
            "referenz"
            if types.get("RHMI_DATA", 0) >= 50
            else "mittel"
            if types.get("RHMI_DATA", 0) >= 5
            else "duenn"
        ),
    }


def cross_bundle_summary(bundles: list[dict[str, Any]]) -> dict[str, Any]:
    """P0: source path comparison Spotify / YouTube / Audible evidence."""
    rows = []
    for b in bundles:
        bid = b["bundleId"]
        am = b.get("am_registerApp") or []
        apps = []
        for a in am:
            d = a.get("detail") or {}
            if d.get("name"):
                apps.append(d.get("name"))
            elif d.get("args"):
                pass
        ms = bool(b.get("media_sessions"))
        av = bool(b.get("av_events"))
        models = {m["modelId"] for m in b.get("model_lifecycle") or []}
        rows.append(
            {
                "bundleId": bid,
                "comment": (b.get("meta") or {}).get("comment"),
                "am_registerApp": apps,
                "media_sessions": ms,
                "av_wire": av,
                "has_models": {
                    "445": 445 in models,
                    "446": 446 in models,
                    "447": 447 in models,
                    "456": 456 in models,
                    "458": 458 in models,
                    "515": 515 in models,
                    "512": 512 in models,
                    "513": 513 in models,
                },
                "handle_26": "26" in (b.get("handle_activity") or {}),
                "large_imagedata_count": len(b.get("large_imagedata_ge_5k") or []),
                "binary_hits_8k": len(b.get("binary_payload_hits_ge_8k") or []),
            }
        )
    return {"source_path_matrix": rows}


def main() -> None:
    roots = [Path(p) for p in sys.argv[1:]]
    if not roots:
        print("usage: forensic-aaidrive-capture-deep.py BUNDLE_DIR ...", file=sys.stderr)
        sys.exit(2)
    reports = [analyze_capture(r) for r in roots]
    out = {
        "schema": "aaidrive-capture-forensic-v1",
        "bundles": reports,
        "cross_bundle": cross_bundle_summary(reports),
    }
    json.dump(out, sys.stdout, indent=2, ensure_ascii=False)
    sys.stdout.write("\n")


if __name__ == "__main__":
    main()