from __future__ import annotations

import json
import os
import tempfile
from datetime import datetime, timezone
from pathlib import Path
from typing import Any

from .states import ConnectionState, MissionLifecycle, SessionState

DEFAULT_ROOT = Path(os.environ.get("RESEARCH_SESSION_DIR", "~/idrive-lab/tmp/research-sessions")).expanduser()
ACTIVE_POINTER = DEFAULT_ROOT / "active.json"


def new_session_id() -> str:
    day = datetime.now(timezone.utc).strftime("%Y-%m-%d")
    base = DEFAULT_ROOT
    base.mkdir(parents=True, exist_ok=True)
    n = 1
    for p in base.glob(f"RS-{day}-*"):
        try:
            n = max(n, int(p.name.split("-")[-1]) + 1)
        except ValueError:
            pass
    return f"RS-{day}-{n:03d}"


def session_dir(session_id: str) -> Path:
    return DEFAULT_ROOT / session_id


def atomic_write_json(path: Path, data: dict[str, Any]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    fd, tmp = tempfile.mkstemp(dir=path.parent, suffix=".tmp")
    try:
        with os.fdopen(fd, "w", encoding="utf-8") as f:
            json.dump(data, f, indent=2, ensure_ascii=False)
            f.write("\n")
        os.replace(tmp, path)
    except Exception:
        try:
            os.unlink(tmp)
        except OSError:
            pass
        raise


def load_session_doc(session_id: str) -> dict[str, Any] | None:
    p = session_dir(session_id) / "session.json"
    if not p.is_file():
        return None
    return json.loads(p.read_text(encoding="utf-8"))


def save_session_doc(session_id: str, doc: dict[str, Any]) -> None:
    atomic_write_json(session_dir(session_id) / "session.json", doc)


def default_session_doc(session_id: str) -> dict[str, Any]:
    return {
        "sessionId": session_id,
        "sessionState": SessionState.SESSION_STARTING.value,
        "connectionState": ConnectionState.DISCONNECTED.value,
        "missionLifecycle": MissionLifecycle.PROPOSED.value,
        "currentMissionId": "",
        "currentRunId": "",
        "currentStepId": "",
        "activeInstructionId": "",
        "paused": False,
        "updatedUtc": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
    }


def set_active_session(session_id: str) -> None:
    DEFAULT_ROOT.mkdir(parents=True, exist_ok=True)
    atomic_write_json(ACTIVE_POINTER, {"sessionId": session_id})


def get_active_session_id() -> str | None:
    if not ACTIVE_POINTER.is_file():
        return None
    data = json.loads(ACTIVE_POINTER.read_text(encoding="utf-8"))
    sid = data.get("sessionId")
    return str(sid) if sid else None


def new_run_id(mission_id: str, session_id: str) -> str:
    d = session_dir(session_id)
    n = 1
    for p in d.glob(f"run-{mission_id}-R*"):
        try:
            n = max(n, int(p.name.split("R")[-1]) + 1)
        except ValueError:
            pass
    return f"{mission_id}-R{n:02d}"


def write_state_transition(session_id: str, layer: str, from_state: str, to_state: str) -> None:
    p = session_dir(session_id) / "state-transitions.jsonl"
    p.parent.mkdir(parents=True, exist_ok=True)
    line = json.dumps(
        {
            "timestamp": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
            "layer": layer,
            "from": from_state,
            "to": to_state,
        },
        ensure_ascii=False,
    )
    with p.open("a", encoding="utf-8") as f:
        f.write(line + "\n")