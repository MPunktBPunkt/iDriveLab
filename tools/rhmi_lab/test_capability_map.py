"""Capability map tests: python3 -m unittest tools.rhmi_lab.test_capability_map"""
from __future__ import annotations

import unittest

from tools.rhmi_lab.capability_map import (
    load_capability_map,
    propose_capability_updates,
    validate_capability_map,
)
from tools.rhmi_lab.classification import (
    OUTCOME_BOTH_CONFIRMED,
    OUTCOME_HU_REJECTED,
    capability_status_for_outcome,
    derive_outcome,
)


class CapabilityMapSchemaTests(unittest.TestCase):
    def test_map_loads_and_validates(self) -> None:
        data = load_capability_map()
        errors = validate_capability_map(data)
        self.assertEqual(errors, [], msg="; ".join(errors))
        self.assertGreaterEqual(len(data.get("capabilities") or []), 10)

    def test_unknown_entries_exist(self) -> None:
        data = load_capability_map()
        unknown = [c for c in data.get("capabilities") or [] if c.get("status") == "UNKNOWN"]
        ids = {c["id"] for c in unknown}
        self.assertIn("rendering.model_616.imageid_154.runtime_visible", ids)


class ClassificationWireHumanTests(unittest.TestCase):
    def test_wire_ok_human_nein_not_measured(self) -> None:
        outcome, _ = derive_outcome(
            wire_ok=True,
            human="NEIN",
            stop_reason=None,
            requires_human=True,
        )
        self.assertEqual(outcome, OUTCOME_HU_REJECTED)
        self.assertNotEqual(capability_status_for_outcome(outcome), "MEASURED")

    def test_both_confirmed_measured(self) -> None:
        outcome, _ = derive_outcome(
            wire_ok=True,
            human="JA",
            stop_reason=None,
            requires_human=True,
        )
        self.assertEqual(outcome, OUTCOME_BOTH_CONFIRMED)
        self.assertEqual(capability_status_for_outcome(outcome), "MEASURED")

    def test_wire_only_no_human_inconclusive(self) -> None:
        outcome, _ = derive_outcome(
            wire_ok=True,
            human="",
            stop_reason=None,
            requires_human=True,
        )
        self.assertEqual(capability_status_for_outcome(outcome), None)


class CapabilityProposalTests(unittest.TestCase):
    def test_proposal_never_measured_on_hu_reject(self) -> None:
        data = load_capability_map()
        patch = propose_capability_updates(
            data,
            mission_id="RHMI-IMG-616-154",
            outcome=OUTCOME_HU_REJECTED,
            bundle_rel="mission-RHMI-IMG-616-154",
            observation="no visible change",
            capability_ids=["rendering.model_616.imageid_154.runtime_visible"],
        )
        for item in patch.get("proposals") or []:
            if item.get("action") == "set_status":
                self.assertEqual(item.get("proposedStatus"), "REJECTED")
                self.assertNotEqual(item.get("proposedStatus"), "MEASURED")


if __name__ == "__main__":
    unittest.main()