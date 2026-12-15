#!/usr/bin/env python3
"""Build a short AAIdrive vs iDriveLab diff from paired inbox folders (F20 field triage)."""

from __future__ import annotations

import argparse
import hashlib
import json
import re
import sys
from datetime import datetime
from pathlib import Path

INBOX = Path.home() / "idrive-lab" / "inbox"


def sha256_prefix(path: Path, nbytes: int = 8) -> str:
    if not path.is_file():
        return "—"
    h = hashlib.sha256(path.read_bytes()).hexdigest()
    return h[: nbytes * 2]


def file_size(path: Path) -> int | None:
    return path.stat().st_size if path.is_file() else None


def load_json(path: Path) -> dict | None:
    if not path.is_file():
        return None
    try:
        return json.loads(path.read_text(encoding="utf-8"))
    except json.JSONDecodeError:
        return None


def parse_sas_wire_journal(lab: Path) -> dict:
    journal = lab / "sas-wire" / "sas-wire-journal.jsonl"
    out: dict = {
        "phases": {},
        "has_carprober_sas": False,
    }
    if not journal.is_file():
        return out
    for line in journal.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if not line:
            continue
        try:
            ev = json.loads(line)
        except json.JSONDecodeError:
            continue
        typ = ev.get("type")
        phase = ev.get("phase", "")
        if typ == "bundle" and phase:
            out["phases"].setdefault(phase, {})["bundle_" + ev.get("label", "?")] = ev.get("bytes")
        if typ == "challenge" and phase:
            out["phases"].setdefault(phase, {})["challenge_hex"] = ev.get("hex")
            out["phases"].setdefault(phase, {})["challenge_ok"] = ev.get("ok")
        if typ == "sign_response" and phase:
            out["phases"].setdefault(phase, {})["sign_len"] = ev.get("len")
        if phase == "carprober" and typ in ("bundle", "challenge", "sign_response"):
            out["has_carprober_sas"] = True
    return out


def parse_remoting(lab: Path) -> dict:
    path = lab / "remoting-journal.jsonl"
    out = {
        "lines": 0,
        "tunnel": None,
        "sas_certificate_bytes": None,
        "sas_login": False,
        "sas_login_result_ok": False,
        "capability_keys": None,
    }
    if not path.is_file():
        return out
    lines = [ln for ln in path.read_text(encoding="utf-8").splitlines() if ln.strip()]
    out["lines"] = len(lines)
    pending_login = False
    for line in lines:
        try:
            ev = json.loads(line)
        except json.JSONDecodeError:
            continue
        if ev.get("type") == "connection_open" and out["tunnel"] is None:
            host = ev.get("host", "")
            port = ev.get("port", "")
            out["tunnel"] = f"{host}:{port}" if host else str(port)
        if ev.get("method") == "sas_certificate":
            detail = ev.get("detail") or {}
            if isinstance(detail, dict) and detail.get("certBytes"):
                out["sas_certificate_bytes"] = detail["certBytes"]
            pending_login = False
        if ev.get("method") == "sas_login":
            out["sas_login"] = True
            pending_login = True
        if ev.get("method") == "_result_sas_login" and pending_login:
            detail = ev.get("detail") or {}
            text = json.dumps(detail) if isinstance(detail, dict) else str(detail)
            if "SecurityException" not in text and "exception" not in text.lower():
                out["sas_login_result_ok"] = True
            pending_login = False
    caps = load_json(lab / "rhmi" / "capabilities-latest.json")
    if caps:
        out["capability_keys"] = len(caps)
    return out


def _latest_sas_attempt_events(events: list[dict]) -> list[dict]:
    """Keep only SAS_AUTH events sharing the latest attemptId (no cross-attempt mixing)."""
    sas = [ev for ev in events if ev.get("name") == "SAS_AUTH"]
    if not sas:
        return []
    attempt_ids = [ev.get("semantic", {}).get("attemptId") for ev in sas if ev.get("semantic", {}).get("attemptId")]
    if not attempt_ids:
        return sas
    pick = attempt_ids[-1]
    return [ev for ev in sas if ev.get("semantic", {}).get("attemptId") in (None, pick)]


def parse_idrivelab_session(session: Path) -> dict:
    meta = load_json(session / "metadata.json") or {}
    manifest = load_json(session / "manifest.json") or {}
    events_path = session / "events.jsonl"
    out = {
        "session_id": manifest.get("sessionId") or session.name.removeprefix("session-"),
        "state": manifest.get("state", "?"),
        "app_version": manifest.get("appVersion") or meta.get("appVersion"),
        "link_profile": meta.get("linkProfile"),
        "peer": None,
        "transport": None,
        "strategy": None,
        "cert_bytes": None,
        "cert_sha_prefix": None,
        "challenge_hex": None,
        "sas_authenticated": False,
        "cert_error": None,
        "missing_app_p7b": False,
        "tunnel_ping_invalid": False,
        "event_count": 0,
        "packets_bytes": file_size(session / "packets.bin"),
        "attempt_id": None,
        "selection_status": None,
    }
    bt = meta.get("bluetooth") or {}
    if isinstance(bt, dict):
        out["peer"] = bt.get("name") or bt.get("address")

    if not events_path.is_file():
        return out

    events = []
    for line in events_path.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if not line:
            continue
        try:
            events.append(json.loads(line))
        except json.JSONDecodeError:
            continue
    out["event_count"] = len(events)

    for ev in events:
        name = ev.get("name", "")
        sem = ev.get("semantic") or {}
        proto = ev.get("protocol") or {}
        if name == "TCP_TUNNEL_OPEN":
            out["transport"] = f"myBMW-Tunnel {proto.get('host', '127.0.0.1')}:{proto.get('port', '?')}"
        if name == "RFCOMM_OPEN" and not out["transport"]:
            ch = proto.get("channel", "?")
            out["transport"] = f"RFCOMM ch{ch}"
        if name == "tunnel_etch_ping":
            out["tunnel_ping_invalid"] = True
        detail = str(sem.get("authDetail") or sem.get("message") or sem.get("note") or "")
        if "param handle is invalid" in detail:
            out["tunnel_ping_invalid"] = True

    for ev in _latest_sas_attempt_events(events):
        sem = ev.get("semantic") or {}
        step = sem.get("step", "")
        out["attempt_id"] = sem.get("attemptId") or out["attempt_id"]
        if step == "cert_wire_selection":
            out["selection_status"] = sem.get("selectionStatus")
            if sem.get("selectedStrategy"):
                out["strategy"] = sem.get("selectedStrategy")
        if sem.get("strategyId") and not out["strategy"]:
            out["strategy"] = sem.get("strategyId")
        if step == "cert_sent" and sem.get("wireCertBytes"):
            out["cert_bytes"] = sem.get("wireCertBytes")
            if sem.get("certSha256Prefix"):
                out["cert_sha_prefix"] = sem.get("certSha256Prefix")
        if step == "challenge_received" and sem.get("challengeHex"):
            out["challenge_hex"] = sem.get("challengeHex")
        if step == "hu_login_result" and sem.get("loginOutcome") == "accepted":
            out["sas_authenticated"] = True
        if step == "cert_rejected":
            out["cert_error"] = sem.get("certificateError") or sem.get("authDetail") or step
        if step == "cert_prepare_failed":
            if sem.get("error") == "missing_sas_app_p7b":
                out["missing_app_p7b"] = True
            if sem.get("reason") == "REQUIRED_MISSING":
                out["cert_error"] = "LOCAL: required kit_merge missing (no HU wire)"
        if step == "cert_probe":
            pass

    return out


def aaidrive_summary(aa: Path) -> dict:
    wire = parse_sas_wire_journal(aa)
    rem = parse_remoting(aa)
    cp = wire["phases"].get("carprober", {})
    merged_p7b = aa / "sas-wire" / "bundle-mergedWire_bmw.p7b"
    if not merged_p7b.is_file():
        merged_p7b = aa / "sas-wire" / "last-wire-bundle.p7b"
    return {
        "folder": aa.name,
        "transport": rem["tunnel"] or "—",
        "sas_ok": rem["sas_login_result_ok"] and cp.get("sign_len") == 512,
        "merged_wire_bytes": cp.get("bundle_mergedWire_bmw") or file_size(merged_p7b),
        "app_raw_bytes": cp.get("bundle_appRaw_bmw") or file_size(aa / "sas-wire" / "bundle-appRaw_bmw.p7b"),
        "oem_side_bytes": cp.get("bundle_bmwSide_bmw") or file_size(aa / "sas-wire" / "bundle-bmwSide_bmw.p7b"),
        "challenge_hex": cp.get("challenge_hex", "—"),
        "merged_sha_prefix": sha256_prefix(merged_p7b),
        "remoting_lines": rem["lines"],
        "capability_keys": rem["capability_keys"],
        "has_carprober_sas": wire["has_carprober_sas"],
    }


def idrivelab_summary(il: Path) -> dict:
    return parse_idrivelab_session(il)


def fmt_transport(aa: dict, il: dict) -> tuple[str, str]:
    return aa.get("transport") or "—", il.get("transport") or "—"


def fmt_sas(aa: dict, il: dict) -> tuple[str, str]:
    if aa.get("sas_ok"):
        aa_s = f"OK (merged {aa.get('merged_wire_bytes')} B, login)"
    elif aa.get("has_carprober_sas"):
        aa_s = f"partiell (carprober wire {aa.get('merged_wire_bytes')} B)"
    else:
        aa_s = "kein SAS-Wire (nur context?)"
    if il.get("sas_authenticated"):
        il_s = "OK (challenge + login)"
    elif il.get("challenge_hex"):
        il_s = f"Challenge {il['challenge_hex'][:16]}…"
    elif il.get("missing_app_p7b"):
        il_s = "abgebrochen: missing_sas_app_p7b"
    elif il.get("tunnel_ping_invalid") and not il.get("strategy"):
        il_s = "kein SAS; Tunnel-Ping invalid handle"
    elif il.get("cert_error"):
        il_s = f"Reject: {il['cert_error']}"
    else:
        il_s = "kein SAS / nicht versucht"
    return aa_s, il_s


def render_markdown(aa: dict, il: dict, aa_path: Path, il_path: Path, title: str | None) -> str:
    aa_t, il_t = fmt_transport(aa, il)
    aa_s, il_s = fmt_sas(aa, il)
    lines = []
    if title:
        lines.append(f"# {title}")
        lines.append("")
    lines.append("## Inbox-Paare")
    lines.append("")
    lines.append("| App | Ordner | Pfad |")
    lines.append("| --- | --- | --- |")
    lines.append(f"| AAIdrive labdbg | `{aa_path.name}` | `{aa_path}` |")
    lines.append(f"| iDriveLab | `{il_path.name}` | `{il_path}` |")
    lines.append("")
    lines.append("## Kurzfassung")
    lines.append("")
    lines.append("| Komponente | Ergebnis |")
    lines.append("| --- | --- |")
    lines.append(f"| **AAIdrive (Referenz)** | {aa_s} |")
    lines.append(f"| **iDriveLab** | {il_s} |")
    lines.append("")
    lines.append("## Vergleich (Struktur Feldtag 14.12.2026)")
    lines.append("")
    lines.append("| Thema | AAIdrive labdbg (Gold) | iDriveLab |")
    lines.append("| --- | --- | --- |")
    lines.append(f"| Transport zum HU | myBMW localhost **{aa_t}** | {il_t} |")
    lines.append(
        f"| SAS / PKCS#7 | merged **{aa.get('merged_wire_bytes', '—')} B** "
        f"(APP {aa.get('app_raw_bytes', '—')} + OEM {aa.get('oem_side_bytes', '—')}); "
        f"SHA `{aa.get('merged_sha_prefix', '—')}` | "
        f"Strategie `{il.get('strategy') or '—'}`; "
        f"Wire **{il.get('cert_bytes') or '—'} B**; "
        f"SHA `{il.get('cert_sha_prefix') or '—'}` |"
    )
    lines.append(
        f"| HU-Challenge (16 B) | `{aa.get('challenge_hex', '—')}` | "
        f"`{il.get('challenge_hex') or '—'}` |"
    )
    lines.append(
        f"| RHMI Capabilities | **{aa.get('capability_keys') or '—'}** Keys | "
        f"Events **{il.get('event_count')}**; `packets.bin` **{il.get('packets_bytes') or 0} B**; "
        f"State `{il.get('state')}` |"
    )
    lines.append(
        f"| Journal-Tiefe | `remoting-journal.jsonl` **{aa.get('remoting_lines')}** Zeilen | "
        f"`events.jsonl` **{il.get('event_count')}** Zeilen |"
    )
    lines.append(
        f"| App-Version | labdbg (manifest) | **{il.get('app_version') or '—'}**; "
        f"Profil `{il.get('link_profile') or '—'}` |"
    )
    lines.append("")
    lines.append("## Pflichtfelder-Check (AAIdrive Referenz)")
    lines.append("")
    checks = [
        ("`sas-wire/bundle-mergedWire_bmw.p7b` (~6774 B)", aa.get("merged_wire_bytes") == 6774),
        ("`sas-wire/bundle-appRaw_bmw.p7b` (~6177 B)", aa.get("app_raw_bytes") == 6177),
        ("carprober challenge 16 B", bool(aa.get("challenge_hex") and aa.get("challenge_hex") != "—")),
        ("`remoting-journal` sas_login", aa.get("sas_ok")),
        ("iDriveLab `kit_merge_external_app_p7b`", "kit_merge" in str(il.get("strategy") or "")),
        ("iDriveLab `challenge_received`", bool(il.get("challenge_hex"))),
    ]
    lines.append("| Check | OK |")
    lines.append("| --- | --- |")
    for label, ok in checks:
        lines.append(f"| {label} | {'✓' if ok else '✗'} |")
    lines.append("")
    lines.append(
        "*AAIdrive **carprober** / **mergedWire_bmw** ist der F20-SAS-Goldanker; "
        "iDriveLab soll dieselbe PKCS#7-Größenklasse auf dem Tunnel liefern.*"
    )
    lines.append("")
    return "\n".join(lines)


def find_latest_pair(inbox: Path) -> tuple[Path, Path] | None:
    aa_dirs = sorted(inbox.glob("aaidrive-lab-*"), key=lambda p: p.stat().st_mtime, reverse=True)
    il_dirs = sorted(inbox.glob("session-*"), key=lambda p: p.stat().st_mtime, reverse=True)
    for aa in aa_dirs:
        if not (aa / "sas-wire").is_dir() and not (aa / "remoting-journal.jsonl").is_file():
            continue
        stamp = aa.name.removeprefix("aaidrive-lab-")
        # same UTC day prefix YYYYMMDD
        day = stamp[:8]
        for il in il_dirs:
            sid = il.name.removeprefix("session-")
            if sid.startswith(day) and (il / "events.jsonl").is_file():
                return aa, il
    if aa_dirs and il_dirs:
        return aa_dirs[0], il_dirs[0]
    return None


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--aaidrive", type=Path, help="Inbox aaidrive-lab-* directory")
    parser.add_argument("--idrivelab", type=Path, help="Inbox session-* directory")
    parser.add_argument("--latest-pair", action="store_true", help="Newest AA + session from same day")
    parser.add_argument("--inbox", type=Path, default=INBOX)
    parser.add_argument("-o", "--out", type=Path, help="Write markdown to file (else stdout)")
    parser.add_argument("--title", type=str, default=None)
    args = parser.parse_args()

    if args.latest_pair:
        pair = find_latest_pair(args.inbox)
        if not pair:
            print("No inbox pair found", file=sys.stderr)
            return 1
        aa_path, il_path = pair
    else:
        if not args.aaidrive or not args.idrivelab:
            parser.error("provide --aaidrive and --idrivelab, or --latest-pair")
        aa_path, il_path = args.aaidrive.expanduser(), args.idrivelab.expanduser()

    if not aa_path.is_dir() or not il_path.is_dir():
        print("Missing inbox directories", file=sys.stderr)
        return 1

    md = render_markdown(
        aaidrive_summary(aa_path),
        idrivelab_summary(il_path),
        aa_path.resolve(),
        il_path.resolve(),
        args.title,
    )
    if args.out:
        args.out.write_text(md, encoding="utf-8")
        print(f"Wrote {args.out}")
    else:
        print(md)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())