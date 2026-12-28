from __future__ import annotations

import json
import logging
import time
from dataclasses import dataclass, field
from datetime import datetime, timezone
from pathlib import Path
from typing import Any

from .capability_map import load_capability_map, unknown_capabilities
from .classification import derive_autonomous_outcome
from .mission_spec import load_mission_spec
from .planner import MISSIONS_DIR, load_registry, plan_next
from .probes import build_probe
from .research_state import load_state
from .session_engine import SessionEngine
from .session_persist import session_dir

log = logging.getLogger("rhmi_lab.autonomous")

AUTO_LOG = "[AUTO]"


@dataclass
class MeasurementBudget:
    max_missions: int = 24
    max_commands: int = 120
    max_duration_s: float = 5400.0  # 90 min default field window
    commands_used: int = 0
    missions_used: int = 0
    started: float = field(default_factory=time.time)

    def exhausted(self) -> bool:
        if self.missions_used >= self.max_missions:
            return True
        if self.commands_used >= self.max_commands:
            return True
        if time.time() - self.started >= self.max_duration_s:
            return True
        return False

    def reason_stop(self) -> str:
        if self.missions_used >= self.max_missions:
            return "MEASUREMENT_BUDGET_EXHAUSTED:max_missions"
        if self.commands_used >= self.max_commands:
            return "MEASUREMENT_BUDGET_EXHAUSTED:max_commands"
        if time.time() - self.started >= self.max_duration_s:
            return "MEASUREMENT_BUDGET_EXHAUSTED:time"
        return ""


@dataclass
class HumanRequiredItem:
    mission_id: str
    reason: str
    wire_ok: bool
    note: str

    def to_dict(self) -> dict[str, Any]:
        return {
            "missionId": self.mission_id,
            "reason": self.reason,
            "wireOk": self.wire_ok,
            "note": self.note,
        }


def wire_only_mission_spec(spec: dict[str, Any]) -> dict[str, Any]:
    steps = [s for s in (spec.get("steps") or []) if s.get("kind") != "human_checkpoint"]
    out = dict(spec)
    out["steps"] = steps
    class_cfg = dict(spec.get("classification") or {})
    class_cfg["requires_human"] = False
    out["classification"] = class_cfg
    out["autonomousRun"] = True
    return out


def probe_as_mission(probe: dict[str, Any]) -> dict[str, Any]:
    return {
        "missionId": probe.get("id", "PROBE-UNKNOWN"),
        "openQuestionId": "",
        "question": probe.get("photo_required", "wire probe"),
        "profile": probe.get("profile", "id5-basic-lab"),
        "preconditions": probe.get("preconditions") or [],
        "steps": probe.get("steps") or [],
        "classification": {"requires_human": False},
        "autonomousRun": True,
        "capability_ids": [],
    }


# Adjacent toolbar IMAGEIDs — one variable at a time vs 154 baseline
IMAGE_SWEEP_616 = [154, 155, 156, 157, 158, 159, 1000]
STATE_SWEEP = [10, 15, 23, 24]


def build_autonomous_task_list(
    *,
    include_image_sweep: bool = True,
    include_state_probe: bool = True,
) -> list[dict[str, Any]]:
    tasks: list[dict[str, Any]] = []
    state = load_state()
    cmap = load_capability_map()
    done_missions = set(state.get("completed_missions") or [])

    decision = plan_next(state, capability_map=cmap)
    if decision:
        try:
            full = load_mission_spec(decision.selected.mission_path)
            tasks.append(wire_only_mission_spec(full))
        except OSError:
            pass

    registry = load_registry()
    for entry in registry.get("missions") or []:
        mid = str(entry.get("missionId", ""))
        if mid in done_missions or mid == (decision.selected.mission_id if decision else ""):
            continue
        path = MISSIONS_DIR / str(entry.get("file", ""))
        if path.is_file():
            tasks.append(wire_only_mission_spec(load_mission_spec(path)))
            break  # one extra registry mission per pass

    if include_image_sweep:
        for image_id in IMAGE_SWEEP_616:
            pid = f"AUTO-WIRE-616-{image_id}"
            tasks.append(probe_as_mission(build_probe("state23-imageid", ["616", str(image_id)])))

    if include_state_probe:
        for st in STATE_SWEEP:
            pid = f"AUTO-WIRE-STATE-{st}"
            tasks.append(
                {
                    "missionId": pid,
                    "openQuestionId": "",
                    "question": f"Wire: reach RHMI state {st}?",
                    "profile": "id5-basic-lab",
                    "preconditions": [{"field": "rhmiPhase", "eq": "READY"}],
                    "steps": [
                        {"id": "diag", "command": "lab_rhmi_diagnose"},
                        {"id": "rhmi", "command": "rhmi_diagnose"},
                        {
                            "id": f"state_{st}",
                            "command": "rhmi_set_state",
                            "handle": "$handle",
                            "stateId": str(st),
                        },
                        {
                            "id": "wait",
                            "command": "wait",
                            "wait_until": {"kind": "last_command_ok", "timeout_s": 12},
                        },
                        {"id": "logs", "command": "lab_logs_snapshot"},
                    ],
                    "classification": {"requires_human": False},
                    "autonomousRun": True,
                },
            )

    return tasks


class AutonomousMeasurementRun:
    def __init__(
        self,
        engine: SessionEngine,
        budget: MeasurementBudget | None = None,
    ):
        self.engine = engine
        self.budget = budget or MeasurementBudget()
        self.human_queue: list[HumanRequiredItem] = []
        self.results: list[dict[str, Any]] = []
        self.errors: list[str] = []

    def _log(self, msg: str) -> None:
        line = f"{AUTO_LOG} {msg}"
        print(line, flush=True)
        log.info(line)

    def run(self) -> dict[str, Any]:
        self._log("Research session starting (autonomous)")
        if not self.engine.dry_run:
            self.engine.start()
        else:
            self.engine.connect()
        self._log(f"DebugChannel connected session={self.engine.session_id}")

        n_unk = len(unknown_capabilities(load_capability_map()))
        self._log(f"Research state loaded; {n_unk} UNKNOWN capabilities in map")

        tasks = build_autonomous_task_list()
        self._log(f"{len(tasks)} autonomous wire tasks queued")

        for spec in tasks:
            if self.budget.exhausted():
                self._log(self.budget.reason_stop())
                break
            mid = str(spec.get("missionId", "TASK"))
            self._log(f"Selected {mid}")
            try:
                ev = self.engine.execute_mission_autonomous(spec)
            except (OSError, ConnectionError) as exc:
                self.errors.append(f"{mid}: {exc}")
                self._log(f"CHANNEL error on {mid}: {exc}")
                if self.engine.doc.get("sessionState") == "RESUME_REVIEW_REQUIRED":
                    self._log("DELIVERY_UNKNOWN — stopping autonomous loop")
                    break
                continue

            self.budget.missions_used += 1
            self.budget.commands_used += len([s for s in ev.steps if s.kind == "rpc"])

            outcome = ev.outcome_label
            self._log(f"Mission {mid} outcome={outcome} wire_ok={ev.wire_ok}")

            vis_mission = mid.startswith("RHMI-IMG-") or "IMAGEID" in mid
            if outcome in ("HUMAN_REQUIRED", "HU_VISIBLE_UNKNOWN", "HU_EVENT_CONFIRMED") or (
                vis_mission and ev.wire_ok and outcome == "WIRE_CONFIRMED"
            ):
                item = HumanRequiredItem(
                    mission_id=mid,
                    reason="visibility_not_observable_remotely",
                    wire_ok=ev.wire_ok,
                    note=(
                        ev.classification_note
                        if outcome != "WIRE_CONFIRMED"
                        else "wire confirmed; HU visibility HUMAN_REQUIRED"
                    ),
                )
                self.human_queue.append(item)
                self._log("HU VISIBILITY: HUMAN_REQUIRED (queued, continuing)")

            self.results.append(
                {
                    "missionId": mid,
                    "outcome": outcome,
                    "wireOk": ev.wire_ok,
                    "evidenceStatus": ev.evidence_status,
                    "note": ev.classification_note,
                },
            )

        summary = self._finalize_summary()
        return summary

    def _finalize_summary(self) -> dict[str, Any]:
        ended = datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")
        duration_s = time.time() - self.budget.started
        summary = {
            "sessionId": self.engine.session_id,
            "mode": "AUTONOMOUS_FIELD_MEASUREMENT",
            "endedUtc": ended,
            "durationSeconds": round(duration_s, 1),
            "missionsAttempted": len(self.results),
            "budget": {
                "maxMissions": self.budget.max_missions,
                "maxCommands": self.budget.max_commands,
                "commandsUsed": self.budget.commands_used,
            },
            "results": self.results,
            "humanRequiredQueue": [h.to_dict() for h in self.human_queue],
            "errors": self.errors,
            "topFindings": _top_findings(self.results),
            "remainingUnknowns": [c.get("id") for c in unknown_capabilities(load_capability_map())[:10]],
        }
        sd = session_dir(self.engine.session_id)
        sd.mkdir(parents=True, exist_ok=True)
        (sd / "autonomous-summary.json").write_text(
            json.dumps(summary, indent=2, ensure_ascii=False) + "\n",
            encoding="utf-8",
        )
        (sd / "human-required-queue.json").write_text(
            json.dumps(summary["humanRequiredQueue"], indent=2) + "\n",
            encoding="utf-8",
        )
        self._log("Session summary written")
        if not self.engine.dry_run:
            self.engine.close()
        return summary


def _top_findings(results: list[dict[str, Any]]) -> list[str]:
    lines: list[str] = []
    for r in results:
        if r.get("wireOk"):
            lines.append(f"{r['missionId']}: wire confirmed — {r.get('note', '')[:80]}")
        elif r.get("outcome") == "WIRE_FAILED":
            lines.append(f"{r['missionId']}: wire failed — informative rejection")
    return lines[:10]