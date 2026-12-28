"""Session engine tests: python3 -m unittest tools.rhmi_lab.test_session_engine"""
from __future__ import annotations

import json
import os
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

from tools.rhmi_lab.classification import OUTCOME_BOTH_CONFIRMED, derive_outcome
from tools.rhmi_lab.delivery import DeliveryStatus
from tools.rhmi_lab.fake_debug_client import FakeRhmiDebugClient
from tools.rhmi_lab.operator_guard import check_duplicate_instruction, validate_operator_response
from tools.rhmi_lab.planner import plan_next
from tools.rhmi_lab.session_engine import SessionEngine
from tools.rhmi_lab.states import SessionState, assert_session_transition, transition_session


class StateMachineTests(unittest.TestCase):
    def test_valid_transition(self) -> None:
        assert_session_transition(SessionState.SESSION_STARTING, SessionState.CONNECTED)

    def test_invalid_transition_raises(self) -> None:
        with self.assertRaises(ValueError):
            assert_session_transition(SessionState.CLOSED, SessionState.EXECUTING)

    def test_transition_session_non_strict(self) -> None:
        self.assertEqual(
            transition_session(SessionState.CLOSED, SessionState.EXECUTING, strict=False),
            SessionState.EXECUTING,
        )


class OperatorGuardTests(unittest.TestCase):
    def test_stale_instruction(self) -> None:
        ok, reason = validate_operator_response(
            {"instructionId": "old", "experimentId": "M1", "stepId": "s1"},
            active_instruction_id="new",
            active_mission_id="M1",
            active_step_id="s1",
        )
        self.assertFalse(ok)
        self.assertEqual(reason, "stale_instruction_id")

    def test_duplicate_instruction(self) -> None:
        seen: set[str] = set()
        self.assertTrue(check_duplicate_instruction(seen, "i1")[0])
        seen.add("i1")
        self.assertFalse(check_duplicate_instruction(seen, "i1")[0])


class PlannerPriorityTests(unittest.TestCase):
    def test_p0_before_1000(self) -> None:
        state = {
            "open_questions": [
                {"id": "RHMI-IMG-616", "status": "OPEN", "priority": "high", "question": "q"},
                {"id": "RHMI-IMG-1000", "status": "OPEN", "priority": "medium", "question": "q2"},
            ],
            "completed_missions": [],
        }
        reg = json.loads((Path(__file__).parent / "missions" / "registry.json").read_text())
        state["open_questions"] = [
            {"id": "RHMI-LIST-SELECT", "status": "OPEN", "priority": "high", "question": "q"},
            {"id": "RHMI-IMG-616", "status": "OPEN", "priority": "high", "question": "q0"},
        ]
        decision = plan_next(state, reg)
        self.assertIsNotNone(decision)
        assert decision is not None
        self.assertEqual(decision.selected.mission_id, "RHMI-LIST-SELECT-STATE24")


class ClassificationExtendedTests(unittest.TestCase):
    def test_wire_failed_human_ja(self) -> None:
        outcome, _ = derive_outcome(wire_ok=False, human="JA", stop_reason=None, requires_human=True)
        self.assertNotEqual(outcome, OUTCOME_BOTH_CONFIRMED)

    def test_inconclusive_stop(self) -> None:
        outcome, _ = derive_outcome(wire_ok=True, human="", stop_reason="human_timeout", requires_human=True)
        self.assertEqual(outcome, "INCONCLUSIVE")


class SessionEngineDryRunTests(unittest.TestCase):
    def setUp(self) -> None:
        self._tmpdir = tempfile.TemporaryDirectory()
        os.environ["RESEARCH_SESSION_DIR"] = self._tmpdir.name

    def tearDown(self) -> None:
        self._tmpdir.cleanup()
        os.environ.pop("RESEARCH_SESSION_DIR", None)

    def test_list_select_state24_dry_run(self) -> None:
        state = {
            "open_questions": [
                {"id": "RHMI-LIST-SELECT", "status": "OPEN", "priority": "high", "question": "list select?"},
            ],
            "completed_missions": [],
        }
        mission_path = Path(__file__).parent / "missions" / "RHMI-LIST-SELECT-STATE24.json"
        eng = SessionEngine("127.0.0.1", 18765, "-", dry_run=True)
        decision = plan_next(
            state,
            capability_map=__import__(
                "tools.rhmi_lab.capability_map",
                fromlist=["load_capability_map"],
            ).load_capability_map(),
        )
        self.assertIsNotNone(decision)
        assert decision is not None
        spec = json.loads(mission_path.read_text())
        with patch("tools.rhmi_lab.wire.export_phone_menu_b64", return_value="ZmFrZQ=="):
            ev = eng.execute_mission(spec, planner_decision=decision)
        self.assertEqual(ev.mission_id, "RHMI-LIST-SELECT-STATE24")
        self.assertEqual(ev.outcome_label, OUTCOME_BOTH_CONFIRMED)
        self.assertTrue(ev.wire_ok)
        bundle = eng.out_root / "mission-RHMI-LIST-SELECT-STATE24"
        self.assertTrue((bundle / "events.jsonl").is_file())
        self.assertTrue((bundle / "session.json").is_file())

    def test_delivery_unknown_on_disconnect(self) -> None:
        fake = FakeRhmiDebugClient()
        fake._sim_disconnect_after = 2
        eng = SessionEngine("127.0.0.1", 18765, "-", dry_run=True, client=fake)
        spec = {
            "missionId": "DISC-TEST",
            "openQuestionId": "",
            "profile": "id5-basic-lab",
            "steps": [
                {"id": "a", "command": "lab_rhmi_diagnose"},
                {"id": "b", "command": "rhmi_diagnose"},
            ],
            "classification": {},
        }
        with self.assertRaises(ConnectionError):
            eng.execute_mission(spec)
        self.assertEqual(eng.doc.get("sessionState"), SessionState.RESUME_REVIEW_REQUIRED.value)
        self.assertEqual(eng.delivery.get("b"), DeliveryStatus.DELIVERY_UNKNOWN)


if __name__ == "__main__":
    unittest.main()