from __future__ import annotations

import json
from dataclasses import dataclass
from pathlib import Path
from typing import Any

from .research_state import completed_mission_ids, load_state, open_questions

MISSIONS_DIR = Path(__file__).resolve().parent / "missions"
REGISTRY_PATH = MISSIONS_DIR / "registry.json"


@dataclass
class PlannedMission:
    mission_id: str
    open_question_id: str
    question: str
    mission_path: Path
    reason: str


def load_registry() -> dict[str, Any]:
    return json.loads(REGISTRY_PATH.read_text(encoding="utf-8"))


def _registry_by_question(registry: dict[str, Any]) -> dict[str, dict[str, Any]]:
    out: dict[str, dict[str, Any]] = {}
    for entry in registry.get("missions") or []:
        oid = entry.get("openQuestionId")
        if oid:
            out[str(oid)] = entry
    return out


def select_next_mission(
    state: dict[str, Any] | None = None,
    registry: dict[str, Any] | None = None,
) -> PlannedMission | None:
    state = state or load_state()
    registry = registry or load_registry()
    by_q = _registry_by_question(registry)
    done = completed_mission_ids(state)

    for q in open_questions(state):
        qid = str(q.get("id", ""))
        entry = by_q.get(qid)
        if not entry:
            continue
        mission_id = str(entry.get("missionId", ""))
        if mission_id in done:
            continue
        rel = str(entry.get("file", ""))
        path = MISSIONS_DIR / rel
        if not path.is_file():
            continue
        return PlannedMission(
            mission_id=mission_id,
            open_question_id=qid,
            question=str(q.get("question", "")),
            mission_path=path,
            reason=f"open_question={qid} priority={q.get('priority')}",
        )
    return None


def list_skipped_reasons(state: dict[str, Any] | None = None) -> list[str]:
    state = state or load_state()
    registry = load_registry()
    by_q = _registry_by_question(registry)
    done = completed_mission_ids(state)
    lines: list[str] = []
    for q in open_questions(state):
        qid = str(q.get("id", ""))
        entry = by_q.get(qid)
        if not entry:
            lines.append(f"{qid}: no mission template in registry")
            continue
        mid = str(entry.get("missionId", ""))
        if mid in done:
            lines.append(f"{qid}: mission {mid} already completed")
    return lines