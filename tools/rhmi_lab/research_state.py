from __future__ import annotations

import json
from copy import deepcopy
from datetime import datetime, timezone
from pathlib import Path
from typing import Any

STATE_DIR = Path(__file__).resolve().parents[2] / "docs" / "basic"
DEFAULT_STATE_PATH = STATE_DIR / "research-state.yaml"
DEFAULT_STATE_JSON = STATE_DIR / "research-state.json"

PRIORITY_ORDER = {"high": 0, "medium": 1, "low": 2}


def _load_yaml(text: str) -> dict[str, Any]:
    try:
        import yaml  # type: ignore
    except ImportError as e:
        raise RuntimeError("PyYAML required: pip install pyyaml") from e
    data = yaml.safe_load(text)
    if not isinstance(data, dict):
        raise ValueError("research state root must be a mapping")
    return data


def _dump_yaml(data: dict[str, Any]) -> str:
    try:
        import yaml  # type: ignore
    except ImportError as e:
        raise RuntimeError("PyYAML required: pip install pyyaml") from e
    return yaml.safe_dump(data, allow_unicode=True, sort_keys=False)


def load_state(path: Path | None = None) -> dict[str, Any]:
    p = path or DEFAULT_STATE_PATH
    if p.suffix == ".json" or str(p).endswith(".json"):
        return json.loads(p.read_text(encoding="utf-8"))
    try:
        return _load_yaml(p.read_text(encoding="utf-8"))
    except RuntimeError:
        j = p.with_suffix(".json")
        if j.is_file():
            return json.loads(j.read_text(encoding="utf-8"))
        raise


def save_state(data: dict[str, Any], path: Path | None = None) -> None:
    p = path or DEFAULT_STATE_PATH
    data["updated"] = datetime.now(timezone.utc).strftime("%Y-%m-%d")
    j = p.with_suffix(".json") if p.suffix in (".yaml", ".yml") else DEFAULT_STATE_JSON
    j.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    try:
        p.write_text(_dump_yaml(data), encoding="utf-8")
    except RuntimeError:
        pass


def open_questions(state: dict[str, Any]) -> list[dict[str, Any]]:
    out = [q for q in state.get("open_questions") or [] if q.get("status") == "OPEN"]
    out.sort(key=lambda q: PRIORITY_ORDER.get(str(q.get("priority", "low")), 9))
    return out


def completed_mission_ids(state: dict[str, Any]) -> set[str]:
    return {str(x) for x in state.get("completed_missions") or []}


def set_capability_status(
    state: dict[str, Any],
    dotted_key: str,
    status: str,
) -> None:
    caps = state.setdefault("capabilities", {})
    parts = dotted_key.split(".")
    cur: Any = caps
    for part in parts[:-1]:
        if part not in cur or not isinstance(cur[part], dict):
            cur[part] = {}
        cur = cur[part]
    leaf = parts[-1]
    if leaf not in cur or not isinstance(cur[leaf], dict):
        cur[leaf] = {}
    cur[leaf]["status"] = status
    cur[leaf]["updated"] = datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")


def apply_state_patch(state: dict[str, Any], patch: dict[str, Any]) -> dict[str, Any]:
    """Return new state dict; does not write disk unless caller saves."""
    merged = deepcopy(state)
    mid = patch.get("missionId")
    if mid:
        completed = list(merged.get("completed_missions") or [])
        if mid not in completed:
            completed.append(mid)
        merged["completed_missions"] = completed

    for cap_key, status in (patch.get("capability_updates") or {}).items():
        set_capability_status(merged, str(cap_key), str(status))

    measured_add = patch.get("measured_add") or []
    if measured_add:
        merged.setdefault("measured", []).extend(measured_add)

    return merged


def patch_from_mission_result(
    mission_id: str,
    open_question_id: str,
    classification: str,
    note: str,
    capability_updates: dict[str, str] | None,
) -> dict[str, Any]:
    return {
        "missionId": mission_id,
        "openQuestionId": open_question_id,
        "classification": classification,
        "note": note,
        "capability_updates": capability_updates or {},
        "proposed_utc": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
    }


def write_patch_json(patch: dict[str, Any], out_dir: Path) -> Path:
    path = out_dir / "state-update-proposed.json"
    path.write_text(json.dumps(patch, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    return path