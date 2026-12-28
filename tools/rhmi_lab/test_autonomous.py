"""Autonomous measurement tests."""
from __future__ import annotations

import os
import tempfile
import unittest
from unittest.mock import patch

from tools.rhmi_lab.autonomous_measure import AutonomousMeasurementRun, MeasurementBudget, wire_only_mission_spec
from tools.rhmi_lab.classification import OUTCOME_HU_VISIBLE_UNKNOWN, derive_autonomous_outcome
from tools.rhmi_lab.fake_debug_client import FakeRhmiDebugClient
from tools.rhmi_lab.mission_spec import load_mission_spec
from tools.rhmi_lab.session_engine import SessionEngine
from pathlib import Path


class AutonomousClassificationTests(unittest.TestCase):
    def test_wire_only_defers_visibility(self) -> None:
        outcome, note = derive_autonomous_outcome(
            wire_ok=True,
            human="",
            stop_reason=None,
            requires_human=True,
            human_deferred=True,
            hu_event_seen=True,
        )
        self.assertIn(outcome, (OUTCOME_HU_VISIBLE_UNKNOWN, "HU_EVENT_CONFIRMED"))


class AutonomousDryRunTests(unittest.TestCase):
    def setUp(self) -> None:
        self._tmpdir = tempfile.TemporaryDirectory()
        os.environ["RESEARCH_SESSION_DIR"] = self._tmpdir.name

    def tearDown(self) -> None:
        self._tmpdir.cleanup()
        os.environ.pop("RESEARCH_SESSION_DIR", None)

    def test_autonomous_run_mock(self) -> None:
        fake = FakeRhmiDebugClient()
        eng = SessionEngine("127.0.0.1", 18765, "-", dry_run=True, client=fake, autonomous=True)
        budget = MeasurementBudget(max_missions=2, max_commands=40, max_duration_s=60)
        run = AutonomousMeasurementRun(eng, budget=budget)
        path = Path(__file__).parent / "missions" / "RHMI-IMG-616-154.json"
        spec = wire_only_mission_spec(load_mission_spec(path))
        with patch("tools.rhmi_lab.autonomous_measure.build_autonomous_task_list", return_value=[spec]):
            summary = run.run()
        self.assertEqual(summary["missionsAttempted"], 1)
        self.assertTrue(summary["results"][0].get("wireOk"))


if __name__ == "__main__":
    unittest.main()