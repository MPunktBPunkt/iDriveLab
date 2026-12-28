from __future__ import annotations

import json
import re
from copy import deepcopy
from datetime import datetime, timezone
from pathlib import Path
from typing import Any

from .classification import VALID_EVIDENCE_STATUSES, capability_status_for_outcome

CAP_DIR = Path(__file__).resolve().parents[2] / "docs" / "basic"
DEFAULT_MAP_PATH = CAP_DIR / "capability-map.yaml"
DEFAULT_MAP_JSON = CAP_DIR / "capability-map.json"

_ID_RE = re.compile(r"^[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+$")


def _load_struct(path: Path) -> dict[str, Any]:
    text = path.read_text(encoding="utf-8")
    if path.suffix == ".json":
        return json.loads(text)
    try:
        import yaml  # type: ignore
    except ImportError:
        j = path.with_suffix(".json")
        if j.is_file():
            return json.loads(j.read_text(encoding="utf-8"))
        raise RuntimeError("PyYAML required or use capability-map.json") from None
    data = yaml.safe_load(text)
    if not isinstance(data, dict):
        raise ValueError("capability map root must be mapping")
    return data


def _dump_yaml(data: dict[str, Any]) -> str:
    import yaml  # type: ignore

    return yaml.safe_dump(data, allow_unicode=True, sort_keys=False)


def load_capability_map(path: Path | None = None) -> dict[str, Any]:
    p = path or DEFAULT_MAP_PATH
    if p.is_file():
        return _load_struct(p)
    if DEFAULT_MAP_JSON.is_file():
        return json.loads(DEFAULT_MAP_JSON.read_text(encoding="utf-8"))
    raise FileNotFoundError(f"no capability map at {p}")


def save_capability_map(data: dict[str, Any], path: Path | None = None) -> None:
    p = path or DEFAULT_MAP_PATH
    data["updated"] = datetime.now(timezone.utc).strftime("%Y-%m-%d")
    DEFAULT_MAP_JSON.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    try:
        p.write_text(_dump_yaml(data), encoding="utf-8")
    except (ImportError, RuntimeError):
        pass


def capabilities_by_id(data: dict[str, Any]) -> dict[str, dict[str, Any]]:
    out: dict[str, dict[str, Any]] = {}
    for cap in data.get("capabilities") or []:
        cid = str(cap.get("id", ""))
        if cid:
            out[cid] = cap
    return out


def validate_capability_map(data: dict[str, Any]) -> list[str]:
    errors: list[str] = []
    ids: set[str] = set()
    for cap in data.get("capabilities") or []:
        cid = str(cap.get("id", ""))
        if not cid:
            errors.append("capability missing id")
            continue
        if cid in ids:
            errors.append(f"duplicate capability id {cid}")
        ids.add(cid)
        if not _ID_RE.match(cid):
            errors.append(f"invalid capability id format: {cid}")
        st = str(cap.get("status", "UNKNOWN"))
        if st not in VALID_EVIDENCE_STATUSES:
            errors.append(f"{cid}: invalid status {st}")
        if st in ("MEASURED", "FACT", "REJECTED") and not (cap.get("evidence") or []):
            errors.append(f"{cid}: {st} requires evidence entries")
    return errors


def unknown_capabilities(data: dict[str, Any]) -> list[dict[str, Any]]:
    return [c for c in data.get("capabilities") or [] if c.get("status") == "UNKNOWN"]


def find_by_open_question(data: dict[str, Any], question_id: str) -> list[dict[str, Any]]:
    return [
        c
        for c in data.get("capabilities") or []
        if str(c.get("open_question_id", "")) == question_id
    ]


def find_by_mission(data: dict[str, Any], mission_id: str) -> list[dict[str, Any]]:
    return [
        c
        for c in data.get("capabilities") or []
        if mission_id in (c.get("mission_ids") or [])
    ]


def propose_capability_updates(
    data: dict[str, Any],
    *,
    mission_id: str,
    outcome: str,
    bundle_rel: str,
    observation: str,
    capability_ids: list[str] | None = None,
) -> dict[str, Any]:
    """Proposed patches only — not applied unless caller uses apply_capability_patch."""
    new_status = capability_status_for_outcome(outcome)
    targets = capability_ids or [c["id"] for c in find_by_mission(data, mission_id)]
    by_id = capabilities_by_id(data)
    proposals: list[dict[str, Any]] = []
    for cid in targets:
        cap = by_id.get(cid)
        if not cap:
            continue
        if new_status is None:
            proposals.append(
                {
                    "capabilityId": cid,
                    "action": "no_change",
                    "reason": f"outcome={outcome} does not auto-update",
                },
            )
            continue
        if new_status == "MEASURED" and outcome != "BOTH_CONFIRMED":
            proposals.append(
                {
                    "capabilityId": cid,
                    "action": "rejected_autoupdate",
                    "reason": "MEASURED requires BOTH_CONFIRMED",
                },
            )
            continue
        entry = {
            "missionId": mission_id,
            "artifact": bundle_rel,
            "observation": observation,
            "outcome": outcome,
            "recordedUtc": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
        }
        proposals.append(
            {
                "capabilityId": cid,
                "action": "set_status",
                "previousStatus": cap.get("status"),
                "proposedStatus": new_status,
                "evidenceEntry": entry,
            },
        )
    return {
        "missionId": mission_id,
        "outcome": outcome,
        "proposals": proposals,
    }


def apply_capability_patch(data: dict[str, Any], patch: dict[str, Any]) -> dict[str, Any]:
    merged = deepcopy(data)
    by_id = capabilities_by_id(merged)
    for item in patch.get("proposals") or []:
        if item.get("action") != "set_status":
            continue
        cid = str(item.get("capabilityId", ""))
        cap = by_id.get(cid)
        if not cap:
            continue
        cap["status"] = item.get("proposedStatus")
        ev = item.get("evidenceEntry")
        if ev:
            cap.setdefault("evidence", []).append(ev)
    return merged