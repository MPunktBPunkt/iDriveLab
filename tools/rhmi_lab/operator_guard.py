from __future__ import annotations

from typing import Any


def validate_operator_response(
    msg: dict[str, Any],
    *,
    active_instruction_id: str,
    active_mission_id: str,
    active_step_id: str,
) -> tuple[bool, str]:
    if not msg:
        return False, "missing_response"
    if msg.get("rejected"):
        return False, str(msg.get("rejected"))
    iid = str(msg.get("instructionId", ""))
    if active_instruction_id and iid != active_instruction_id:
        return False, "stale_instruction_id"
    mid = str(msg.get("experimentId", ""))
    if active_mission_id and mid and mid != active_mission_id:
        return False, "stale_mission_id"
    sid = str(msg.get("stepId", ""))
    if active_step_id and sid and sid != active_step_id:
        return False, "stale_step_id"
    return True, "ok"


def check_duplicate_instruction(processed: set[str], instruction_id: str) -> tuple[bool, str]:
    if instruction_id in processed:
        return False, "duplicate_response"
    return True, "ok"