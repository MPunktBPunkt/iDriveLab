"""Research mission layer tests: python3 -m unittest tools.rhmi_lab.test_research"""
from __future__ import annotations

import json
import unittest
from pathlib import Path

from tools.rhmi_lab.planner import select_next_mission
from tools.rhmi_lab.classification import OUTCOME_BOTH_CONFIRMED, derive_outcome
from tools.rhmi_lab.research_state import apply_state_patch, completed_mission_ids


class ResearchPlannerTests(unittest.TestCase):
    def test_select_next_mission_skips_completed(self) -> None:
        state = {
            "open_questions": [
                {
                    "id": "RHMI-IMG-616",
                    "status": "OPEN",
                    "priority": "high",
                    "question": "q",
                }
            ],
            "completed_missions": ["RHMI-IMG-616-154"],
        }
        reg = json.loads(
            (Path(__file__).parent / "missions" / "registry.json").read_text(encoding="utf-8"),
        )
        planned = select_next_mission(state, reg)
        self.assertIsNone(planned)

    def test_select_next_mission_picks_template(self) -> None:
        state = {
            "open_questions": [
                {
                    "id": "RHMI-LIST-SELECT",
                    "status": "OPEN",
                    "priority": "high",
                    "question": "list select updates title?",
                }
            ],
            "completed_missions": [],
        }
        reg = json.loads(
            (Path(__file__).parent / "missions" / "registry.json").read_text(encoding="utf-8"),
        )
        planned = select_next_mission(state, reg)
        self.assertIsNotNone(planned)
        assert planned is not None
        self.assertEqual(planned.mission_id, "RHMI-LIST-SELECT-STATE24")

    def test_apply_state_patch_marks_completed(self) -> None:
        state = {"completed_missions": [], "capabilities": {"images": {}}}
        patch = {
            "missionId": "RHMI-IMG-616-154",
            "capability_updates": {"states.state_23_toolbar_models": "MEASURED"},
        }
        merged = apply_state_patch(state, patch)
        self.assertIn("RHMI-IMG-616-154", completed_mission_ids(merged))


class ClassificationTests(unittest.TestCase):
    def test_wire_ok_human_ja(self) -> None:
        outcome, _ = derive_outcome(
            wire_ok=True, human="JA", stop_reason=None, requires_human=True,
        )
        self.assertEqual(outcome, OUTCOME_BOTH_CONFIRMED)

    def test_wire_ok_human_nein(self) -> None:
        outcome, note = derive_outcome(
            wire_ok=True, human="NEIN", stop_reason=None, requires_human=True,
        )
        self.assertEqual(outcome, "HU_REJECTED")
        self.assertIn("no visible", note)


if __name__ == "__main__":
    unittest.main()