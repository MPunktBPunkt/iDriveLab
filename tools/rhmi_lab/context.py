from __future__ import annotations

from dataclasses import dataclass, field
from typing import Any

from .client import CommandResult, RhmiDebugClient


@dataclass
class LabContext:
    """Mutable session state for one experiment run."""

    client: RhmiDebugClient
    vars: dict[str, str] = field(default_factory=dict)
    last_command: CommandResult | None = None
    lab_diagnose: dict[str, str] = field(default_factory=dict)
    rhmi_diagnose: dict[str, str] = field(default_factory=dict)
    logs_snapshot: dict[str, str] = field(default_factory=dict)
    trace_mark: int = 0
    labels: dict[str, dict[str, Any]] = field(default_factory=dict)

    def refresh_diagnose(self) -> None:
        r = self.client.command("lab_rhmi_diagnose")
        if r.ok:
            self.lab_diagnose = dict(r.data)
        r2 = self.client.command("rhmi_diagnose")
        if r2.data:
            self.rhmi_diagnose = dict(r2.data)

    def merged_diagnose(self) -> dict[str, str]:
        out = dict(self.rhmi_diagnose)
        out.update(self.lab_diagnose)
        return out

    def handle_or(self, default: str = "21") -> str:
        d = self.merged_diagnose()
        h = d.get("rhmiHandle") or self.vars.get("handle") or default
        if h in ("-", ""):
            return default
        return h

    def trace_since_mark(self) -> list[dict[str, Any]]:
        return self.client.drain_events(self.trace_mark)

    def trace_all_rhmi(self) -> list[dict[str, Any]]:
        return [e for e in self.client.drain_events() if e.get("type") == "rhmi_event"]

    def set_label(self, name: str, payload: dict[str, Any]) -> None:
        self.labels[name] = payload