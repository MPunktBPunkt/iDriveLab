from __future__ import annotations

import json
from datetime import datetime, timezone
from pathlib import Path
from typing import Any

from .client import RhmiDebugClient


def utc_now() -> str:
    return datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")


def load_mission_spec(path: Path) -> dict[str, Any]:
    text = path.read_text(encoding="utf-8")
    if path.suffix in (".yaml", ".yml"):
        try:
            import yaml  # type: ignore
        except ImportError as e:
            raise RuntimeError("PyYAML required for YAML missions") from e
        data = yaml.safe_load(text)
    else:
        data = json.loads(text)
    if not isinstance(data, dict):
        raise ValueError("mission spec must be a JSON object")
    return data


def drain_chat_since(
    client: RhmiDebugClient,
    mark: int,
    buf: list[dict[str, Any]],
) -> int:
    for msg in client.drain_events(mark):
        if msg.get("type") == "debug_chat_message" and msg.get("author") == "operator":
            buf.append(msg)
    return client.event_count()