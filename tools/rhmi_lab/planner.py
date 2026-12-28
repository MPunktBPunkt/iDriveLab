from __future__ import annotations

import json
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any

from .capability_map import capabilities_by_id, find_by_mission, load_capability_map
from .research_state import completed_mission_ids, load_state, open_questions

MISSIONS_DIR = Path(__file__).resolve().parent / "missions"
REGISTRY_PATH = MISSIONS_DIR / "registry.json"

PRIORITY_SCORE = {"high": 100, "medium": 50, "low": 10}
P0_MISSIONS = frozenset({"RHMI-LIST-SELECT-STATE24"})


@dataclass
class PlannedMission:
    mission_id: str
    open_question_id: str
    question: str
    mission_path: Path
    reason: str
    score: int = 0
    registry_status: str = "AVAILABLE"


@dataclass
class PlannerDecision:
    selected: PlannedMission
    reasons: list[str] = field(default_factory=list)
    alternatives: list[str] = field(default_factory=list)
    skipped: list[str] = field(default_factory=list)

    def to_dict(self) -> dict[str, Any]:
        return {
            "selected": self.selected.mission_id,
            "openQuestionId": self.selected.open_question_id,
            "reasons": self.reasons,
            "alternatives": self.alternatives,
            "skipped": self.skipped,
            "score": self.selected.score,
        }


def load_registry() -> dict[str, Any]:
    return json.loads(REGISTRY_PATH.read_text(encoding="utf-8"))


def _registry_entries(registry: dict[str, Any]) -> list[dict[str, Any]]:
    return list(registry.get("missions") or [])


def _mission_file(entry: dict[str, Any]) -> Path | None:
    rel = str(entry.get("file", ""))
    if not rel:
        return None
    path = MISSIONS_DIR / rel
    return path if path.is_file() else None


def _linked_capabilities_measured(cmap: dict[str, Any], mission_id: str) -> bool:
    caps = find_by_mission(cmap, mission_id)
    if not caps:
        return False
    return all(c.get("status") == "MEASURED" for c in caps)


def _score_candidate(
    entry: dict[str, Any],
    question: dict[str, Any],
    *,
    done: set[str],
    cmap: dict[str, Any],
) -> tuple[int, list[str], str] | None:
    mission_id = str(entry.get("missionId", ""))
    qid = str(question.get("id", ""))
    if mission_id in done:
        return None
    path = _mission_file(entry)
    if not path:
        return None

    if _linked_capabilities_measured(cmap, mission_id):
        return None

    reasons: list[str] = []
    score = PRIORITY_SCORE.get(str(question.get("priority", "low")), 5)
    score += int(entry.get("priority", 0)) // 10
    if mission_id in P0_MISSIONS:
        score += 200
        reasons.append("P0 UNKNOWN")
    reasons.append(f"open_question={qid}")
    reasons.append("low risk")
    reasons.append("single variable")
    reasons.append("reversible")
    reasons.append("existing debug support")
    caps = find_by_mission(cmap, mission_id)
    if caps:
        reasons.append("direct capability impact")
    return score, reasons, "AVAILABLE"


def plan_next(
    state: dict[str, Any] | None = None,
    registry: dict[str, Any] | None = None,
    capability_map: dict[str, Any] | None = None,
) -> PlannerDecision | None:
    state = state or load_state()
    registry = registry or load_registry()
    cmap = capability_map or load_capability_map()
    done = completed_mission_ids(state)

    best: PlannedMission | None = None
    best_score = -1
    alternatives: list[str] = []
    skipped: list[str] = []
    reasons: list[str] = []

    questions_by_id = {str(q.get("id")): q for q in open_questions(state)}

    for entry in _registry_entries(registry):
        oid = str(entry.get("openQuestionId", ""))
        q = questions_by_id.get(oid)
        if not q:
            continue
        mission_id = str(entry.get("missionId", ""))
        path = _mission_file(entry)
        if not path:
            skipped.append(f"{mission_id}: BLOCKED (no template file)")
            continue
        if mission_id in done:
            skipped.append(f"{mission_id}: COMPLETED")
            continue
        if _linked_capabilities_measured(cmap, mission_id):
            skipped.append(f"{mission_id}: capabilities MEASURED")
            continue
        caps_linked = find_by_mission(cmap, mission_id)
        by_id = capabilities_by_id(cmap)
        if caps_linked and any(
            by_id.get(str(c.get("id")), {}).get("status") == "REJECTED" for c in caps_linked
        ):
            skipped.append(f"{mission_id}: capability REJECTED")
            continue

        scored = _score_candidate(entry, q, done=done, cmap=cmap)
        if scored is None:
            if mission_id in done:
                skipped.append(f"{mission_id}: COMPLETED")
            continue
        score, rsn, status = scored
        candidate = PlannedMission(
            mission_id=mission_id,
            open_question_id=oid,
            question=str(q.get("question", "")),
            mission_path=path,
            reason="; ".join(rsn),
            score=score,
            registry_status=status,
        )
        alternatives.append(mission_id)
        if score > best_score:
            if best:
                skipped.append(f"{best.mission_id}: lower priority than {mission_id}")
            best_score = score
            best = candidate
            reasons = rsn

    if not best:
        return None
    alternatives = [m for m in alternatives if m != best.mission_id]
    return PlannerDecision(selected=best, reasons=reasons, alternatives=alternatives, skipped=skipped)


def select_next_mission(
    state: dict[str, Any] | None = None,
    registry: dict[str, Any] | None = None,
) -> PlannedMission | None:
    decision = plan_next(state, registry)
    return decision.selected if decision else None


def list_skipped_reasons(state: dict[str, Any] | None = None) -> list[str]:
    decision = plan_next(state)
    if decision:
        return decision.skipped
    state = state or load_state()
    registry = load_registry()
    lines: list[str] = []
    done = completed_mission_ids(state)
    for q in open_questions(state):
        qid = str(q.get("id", ""))
        entry = next((e for e in _registry_entries(registry) if e.get("openQuestionId") == qid), None)
        if not entry:
            lines.append(f"{qid}: no mission template in registry")
            continue
        mid = str(entry.get("missionId", ""))
        if mid in done:
            lines.append(f"{qid}: mission {mid} already completed")
    return lines


def list_registry_status() -> list[dict[str, str]]:
    registry = load_registry()
    state = load_state()
    cmap = load_capability_map()
    done = completed_mission_ids(state)
    by_id = capabilities_by_id(cmap)
    out: list[dict[str, str]] = []
    for entry in _registry_entries(registry):
        mid = str(entry.get("missionId", ""))
        path = _mission_file(entry)
        if mid in done:
            st = "COMPLETED"
        elif not path:
            st = "BLOCKED"
        elif _linked_capabilities_measured(cmap, mid):
            st = "MEASURED"
        else:
            caps = find_by_mission(cmap, mid)
            if caps and any(by_id.get(c["id"], {}).get("status") == "REJECTED" for c in caps):
                st = "REJECTED"
            else:
                st = "AVAILABLE"
        out.append({"missionId": mid, "status": st, "file": str(entry.get("file", ""))})
    return out