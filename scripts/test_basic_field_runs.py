from pathlib import Path
import runpy
import unittest


tool = runpy.run_path(str(Path(__file__).with_name("compare-basic-field-runs.py")))
base = dict(profile="basic-minimal", version="0.2.6.3", category="Multimedia", iconSha256="icon",
            resourceSha256={"DESCRIPTION": "hash"}, amPhase="REGISTERED", rhmiPhase="READY",
            steps=[dict(operation="rhmi_checkResource", resource="DESCRIPTION", outcome="CACHED",
                        elapsedMs=42, sendOnly=False)], presses=1, observations={})
car = dict(base, launch="F20", number=1, startedAtMs=100)
sim = dict(base, launch="SIMULATOR", number=2, startedAtMs=200)


class BasicFieldComparisonTest(unittest.TestCase):
    def compare(self, *runs):
        reports = [{"schema": "idrive.basic.field-runs.v1", "runs": [run]} for run in runs]
        return tool["compare"](tool["latest"](reports)["basic-minimal"])

    def test_last_attempt_and_visible_results_are_independent(self):
        errors = [dict(atMs=301, operation="_result_rhmi_triggerEvent", text="focus failed")]
        newer = dict(car, number=3, startedAtMs=300, observations={"VIEW_OPENED": False}, errors=errors,
                     steps=[dict(car["steps"][0], elapsedMs=123),
                            dict(operation="rhmi_triggerEvent", outcome="SENT", sendOnly=True)])
        result = self.compare(newer, sim, car)
        self.assertEqual(3, result["F20"])
        self.assertEqual("SAME_PROTOCOL", result["status"])
        self.assertEqual([errors, None], result["errors"])
        self.assertEqual([False, None], result["observations"]["VIEW_OPENED"])

    def test_latest_comment_wins_on_resend_and_normal_is_not_a_vehicle_run(self):
        def report(at, run):
            return {"schema": "idrive.basic.field-runs.v1", "exportedAtMs": at, "runs": [run]}

        reports = [report(400, dict(car, comment="Gelber Kreis")), report(300, car),
                   report(500, dict(car, launch="NORMAL", profile="other"))]
        pairs = tool["latest"](reports)
        self.assertEqual({"basic-minimal"}, set(pairs))
        self.assertEqual(["Gelber Kreis", None], tool["compare"](pairs["basic-minimal"])["comments"])

    def test_bootstrap_divergence_keeps_resource_and_outcome(self):
        rejected = dict(car, rhmiPhase="FAILED", failure="setResource failed.",
                        steps=[dict(car["steps"][0], outcome="MISS"),
                               dict(operation="rhmi_setResource", resource="DESCRIPTION", outcome="HU_EXCEPTION", sendOnly=False)])
        result = self.compare(rejected, sim)
        self.assertEqual("DIFFERENT_PROTOCOL", result["status"])
        self.assertEqual(("rhmi_setResource", "DESCRIPTION", "HU_EXCEPTION"), result["differences"]["bootstrap"][0][-1])

    def test_no_parity_claim_for_incomplete_or_unmatched_runs(self):
        self.assertEqual("MISSING_PEER", self.compare(car)["status"])
        self.assertEqual("INCOMPLETE", self.compare(car, dict(sim, rhmiPhase="BOOTSTRAPPING"))["status"])
        self.assertEqual("DIFFERENT_INPUTS", self.compare(car, dict(sim, stateId=3))["status"])
        with self.assertRaises(ValueError):
            tool["latest"]([{"schema": "wrong", "runs": []}])


if __name__ == "__main__":
    unittest.main()
