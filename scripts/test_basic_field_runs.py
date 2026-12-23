import json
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


def report(*runs, exported=None):
    return {"schema": "idrive.basic.field-runs.v1", "runs": runs, "exportedAtMs": exported}


def event(operation, direction="RX", at=1, **fields):
    return dict(atMs=at, direction=direction, operation=operation, fields=fields)


class BasicFieldComparisonTest(unittest.TestCase):
    def compare(self, *runs):
        return tool["compare"](tool["latest"]([report(*runs)])["basic-minimal"])

    def profile(self, *reports):
        result = json.loads(json.dumps(tool["compare_reports"](reports)))
        self.assertEqual(["F20", "SIMULATOR"], result["order"])
        return result["profiles"]["basic-minimal"]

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
        reports = [report(dict(car, comment="Gelber Kreis"), exported=400), report(car, exported=300),
                   report(dict(car, launch="NORMAL", profile="other"), exported=500)]
        pairs = tool["latest"](reports)
        self.assertEqual({"basic-minimal"}, set(pairs))
        self.assertEqual(["Gelber Kreis", None], tool["compare"](pairs["basic-minimal"])["comments"])

    def test_normal_is_opt_in_and_never_creates_a_peer(self):
        normal = dict(car, launch="NORMAL", comment="private", errors=[{"text": "private"}])
        self.assertEqual({"order": ["F20", "SIMULATOR"], "profiles": {}},
                         tool["compare_reports"]([report(normal)]))
        result = tool["compare_reports"]([report(normal, sim)], include_normal=True)
        self.assertEqual(tool["compare_reports"]([report(sim)])["profiles"], result["profiles"])
        self.assertEqual(["SIMULATOR"], result["profiles"]["basic-minimal"]["available"])
        group, = result["normal"]["basic-minimal"]["groups"]
        self.assertEqual([1], group["NORMAL"]["numbers"])
        self.assertNotIn("F20", group)
        self.assertNotIn("SIMULATOR", group)
        self.assertNotIn("private", json.dumps(result))

    def test_normal_reexports_groups_and_patterns_are_isolated(self):
        normal = dict(car, launch="NORMAL", timeline=[event("am_registerApp")])
        revised = dict(normal, observations={"SPINNER": False}, endReason="READ_ERROR")
        other = dict(normal, stateId=3, number=3)
        reports = [report(revised, exported=300), report(car, sim, normal, other, exported=200)]
        result = tool["compare_reports"](iter(reports), include_normal=True)
        self.assertEqual(tool["compare_reports"]([report(car, sim)])["profiles"], result["profiles"])
        first, second = result["normal"]["basic-minimal"]["groups"]
        self.assertEqual([1], first["NORMAL"]["numbers"])
        self.assertEqual(["ABORTED"], first["NORMAL"]["runStatus"])
        self.assertEqual(1, first["NORMAL"]["observations"]["SPINNER"]["false"])
        self.assertEqual({"1": 1}, first["NORMAL"]["interactionPatterns"])
        self.assertEqual([3], second["NORMAL"]["numbers"])
        self.assertEqual(3, second["inputs"]["stateId"])

    def test_status_per_attempt_distinguishes_failures_from_partial_and_cancelled_trials(self):
        runs = [
            car, dict(car, number=2, rhmiPhase="FAILED", endReason="MENU_ENDED"),
            dict(car, number=3, rhmiPhase="BOOTSTRAPPING"),
            dict(car, number=4, amPhase="REGISTERING", endReason="MANUAL_RECONNECT"),
            dict(car, number=5, analysis={"pendingReplies": ["am_create"]}, endedAtMs=400),
            dict(car, number=6, analysis={"missingReplies": ["am_create"]}, endReason="LOCAL_CLOSE"),
            dict(car, number=7, analysis={"pendingReplies": []}, endedAtMs=400),
        ]
        group, = self.profile(report(*runs))["groups"]
        self.assertEqual(["COMPLETE", "FAILED", "INCOMPLETE", "ABORTED", "INCOMPLETE", "INCOMPLETE", "COMPLETE"],
                         group["F20"]["runStatus"])
        self.assertEqual("COMPLETE", tool["run_status"](dict(car, resourceSha256={}, rhmiPhase="OFF")))

    def test_ready_does_not_hide_interrupted_or_open_exports(self):
        for reason in ("MANUAL_RECONNECT", "CANCELLED", "EOF", "READ_ERROR", "DECODER_ERROR"):
            with self.subTest(reason=reason):
                aborted = dict(car, endReason=reason)
                self.assertEqual("INCOMPLETE", self.compare(aborted, sim)["status"])
                self.assertEqual("ABORTED", tool["run_status"](aborted))
        for outcome in ("CLOSED", "CANCELLED"):
            self.assertEqual("ABORTED", tool["run_status"](dict(car, steps=[dict(car["steps"][0], outcome=outcome)])))
        for run in (dict(car, endedAtMs=None), dict(car, analysis={"pendingReplies": []}),
                    dict(car, endReason="MENU_ENDED", droppedEvents=1)):
            self.assertEqual("INCOMPLETE", self.compare(run, sim)["status"])

    def test_vehicle_refresh_needs_client_correlation_and_separate_hu_reply(self):
        vehicle = dict(car, profile="basic-vehicle", launchSource="PHONE", rhmiHandle=21, endReason="MENU_ENDED")
        ack = dict(focusSent=True, handle=21, actionSequence=8, actionId=101, ackRequestId=9, ackSent=True)
        cases = [
            (None, "UNAVAILABLE"),
            (dict(ack, handle=22), "NO_ACTION"),
            (dict(ack, actionId=100), "NO_ACTION"),
            (dict(ack, ackSent=False, ackReply="OK"), "ACK_OPEN"),
            (ack, "SENT_ONLY"),
            (dict(ack, ackReply="HU_EXCEPTION"), "REPLY_ERROR"),
            (dict(ack, ackReply="OK"), "REPLY_OK"),
        ]
        runs = [dict(vehicle, number=i, analysis={"interaction": item}) for i, (item, _) in enumerate(cases)]
        group, = tool["compare_reports"]([report(*runs)])["profiles"]["basic-vehicle"]["groups"]
        self.assertEqual([status for _, status in cases], group["F20"]["refreshStatus"])
        self.assertEqual(["COMPLETE"] + ["INCOMPLETE"] * 4 + ["FAILED", "COMPLETE"], group["F20"]["runStatus"])
        self.assertEqual(["PHONE"] * len(cases), group["F20"]["launchSource"])
        self.assertEqual({}, group["F20"]["observations"])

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

    def test_grouping_uses_all_identity_fields_and_latest_export_before_inputs(self):
        hashes = dict(DESCRIPTION="hash", TEXTDB="text")
        revised = dict(car, resourceSha256=hashes, observations={"VIEW_OPENED": False})
        peer = dict(revised, launch="SIMULATOR", resourceSha256=dict(reversed(list(hashes.items()))))
        result = self.profile(
            report(revised, exported=600),
            report(car, peer, dict(revised, profile="other"), dict(revised, launch="NORMAL"),
                   dict(revised, number=2), dict(revised, startedAtMs=200),
                   dict(revised, number=3, startedAtMs=300, stateId=3), exported=500))
        self.assertEqual("DIFFERENT_INPUTS", result["status"])
        self.assertEqual(["stateId"], result["changed"])
        old, new = result["groups"]
        self.assertEqual(hashes, old["inputs"]["resourceSha256"])
        self.assertEqual([1, 2, 1], old["F20"]["numbers"])
        self.assertEqual(3, old["F20"]["count"])
        self.assertEqual([1], old["SIMULATOR"]["numbers"])
        self.assertEqual([3], new["F20"]["numbers"])
        self.assertEqual(0, new["SIMULATOR"]["count"])

    def test_per_mode_observations_end_reasons_and_variability(self):
        yes = dict(car, number=3, observations={"SPINNER": True}, endReason="CLOSED")
        no = dict(car, number=4, observations={"SPINNER": False}, endReason="CLOSED")
        group, = self.profile(report(car, yes, no, sim))["groups"]
        f20 = group["F20"]
        self.assertEqual({"true": 1, "false": 1, "unknown": 1}, f20["observations"]["SPINNER"])
        self.assertEqual({"CLOSED": 2, "UNKNOWN": 1}, f20["endReason"])
        self.assertIn("observations.SPINNER", f20["variable"])
        self.assertIn("endReason", f20["variable"])
        self.assertEqual({"true": 0, "false": 0, "unknown": 1}, group["SIMULATOR"]["observations"]["SPINNER"])
        self.assertEqual([], group["SIMULATOR"]["variable"])

    def test_response_stats_include_error_replies_but_not_timeouts_or_local_writes(self):
        runs = []
        outcomes = [("OK", 9), ("OK", 0), ("HU_EXCEPTION", 3), ("TIMEOUT", 8000), ("CLOSED", 2000), ("NOT_SENT", 1)]
        for number, (outcome, elapsed) in enumerate(outcomes):
            steps = [dict(operation="am_create", outcome=outcome, elapsedMs=elapsed, sendOnly=False)]
            if outcome == "OK":
                steps.extend([dict(car["steps"][0], elapsedMs=9 + number, outcome=("CACHED", "MISS")[number]),
                              dict(car["steps"][0], resource="TEXTDB", elapsedMs=18),
                              dict(operation="rhmi_triggerEvent", outcome="SENT", elapsedMs=99, sendOnly=True)])
            runs.append(dict(car, number=number, steps=steps))
        group, = self.profile(report(*runs, sim))["groups"]
        am, desc, text, local = group["F20"]["steps"]
        self.assertEqual("am_create", am["operation"])
        self.assertEqual(6, am["count"])
        self.assertEqual(2, am["missingResponses"])
        self.assertEqual(1, am["notSent"])
        self.assertEqual(dict(count=3, min=0, median=3, max=9), am["replyMs"])
        self.assertEqual({"CACHED": 1, "MISS": 1}, desc["outcomes"])
        self.assertTrue(desc["variable"])
        self.assertIn("steps", group["F20"]["variable"])
        self.assertEqual(dict(count=2, min=9, median=9.5, max=10), desc["replyMs"])
        self.assertEqual("TEXTDB", text["resource"])
        self.assertEqual(18, text["replyMs"]["median"])
        self.assertEqual({"SENT": 2}, local["outcomes"])
        self.assertNotIn("replyMs", local)
        self.assertNotIn("missingResponses", local)
        self.assertEqual(42, group["SIMULATOR"]["steps"][0]["replyMs"]["min"])

    def test_analysis_reconciles_missing_replies_per_trial_and_separates_unconfirmed_writes(self):
        timeout = dict(car["steps"][0], outcome="TIMEOUT", elapsedMs=8000)
        measured = dict(car, steps=[timeout], analysis=dict(missingReplies=["rhmi_checkResource"],
                                                           unconfirmedWrites={"rhmi_setData": 3}))
        interrupted = dict(car, number=2, steps=[],
                           analysis=dict(missingReplies=["am_registerApp", "rhmi_checkResource"],
                                         pendingReplies=["am_create"], unconfirmedWrites={"rhmi_setData": 2}))
        group, = self.profile(report(measured, interrupted, dict(sim, analysis=None)))["groups"]
        rows = {(row["operation"], row["resource"]): row for row in group["F20"]["steps"]}
        self.assertEqual({("rhmi_checkResource", "DESCRIPTION"), ("rhmi_checkResource", None),
                          ("am_registerApp", None)}, set(rows))
        for row in rows.values():
            self.assertEqual(1, row["missingResponses"])
            self.assertIsNone(row["replyMs"])
        self.assertEqual({"rhmi_setData": 5}, group["F20"]["unconfirmedWrites"])
        self.assertEqual({}, group["SIMULATOR"]["unconfirmedWrites"])

    def test_am_bootstrap_compared_only_when_both_record_it(self):
        step = dict(operation="am_create", outcome="OK", elapsedMs=20, sendOnly=False)
        measured = dict(car, steps=[step] + car["steps"])
        self.assertEqual("SAME_PROTOCOL", self.compare(measured, sim)["status"])
        failed = dict(sim, steps=[dict(step, outcome="TIMEOUT")], amPhase="FAILED")
        result = self.profile(report(measured, failed))
        self.assertEqual("DIFFERENT_PROTOCOL", result["status"])
        self.assertEqual(["am_create", None, "TIMEOUT"], result["differences"]["bootstrap"][1][0])
        self.assertIsNone(result["groups"][0]["SIMULATOR"]["steps"][0]["replyMs"])

    def test_interactions_ignore_handles_clocks_and_unselected_data(self):
        def trace(handle):
            return [event("_result_am_create", at=int(handle), resultKind="INT", result=handle),
                    event("_result_rhmi_create", resultKind="INT", result=handle),
                    event("rhmi_onActionEvent", actionId="100", handle=handle, timestamp=handle, raw=handle),
                    event("rhmi_ackActionEvent", "TX", success="true", actionId="100", handle=handle)]

        result = self.profile(report(dict(car, timeline=trace("19")), dict(sim, timeline=trace("42"))))
        self.assertEqual("SAME", result["interactions"]["status"])
        group, = result["groups"]
        self.assertEqual({"1": 1}, group["F20"]["interactionPatterns"])
        self.assertEqual({"1": 1}, group["SIMULATOR"]["interactionPatterns"])

    def test_interaction_variants_across_trials_and_first_semantic_divergence(self):
        start = event("am_onAppEvent", amEventCode="1")
        ack = event("rhmi_ackActionEvent", "TX", actionId="101", success="true")
        reject = event("rhmi_ackActionEvent", "TX", actionId="101", success="false",
                       raw="sensitive", resultKind="STRING", result="sensitive", exceptionText="sensitive")
        result = self.profile(report(dict(car, timeline=[start, ack]), dict(car, number=3, timeline=[start, reject]),
                                     dict(sim, timeline=[start, ack])))
        self.assertEqual("SAME_PROTOCOL", result["status"])
        self.assertEqual("DIFFERENT", result["interactions"]["status"])
        difference = result["interactions"]["firstDifference"]
        self.assertEqual(1, difference["index"])
        self.assertEqual(["false", "true"], [e["fields"]["success"] for e in difference["events"]])
        self.assertNotIn("sensitive", json.dumps(result))
        group, = result["groups"]
        self.assertEqual({"1": 1, "2": 1}, group["F20"]["interactionPatterns"])
        self.assertEqual({"1": 1}, group["SIMULATOR"]["interactionPatterns"])
        self.assertIn("interactions", group["F20"]["variable"])
        self.assertEqual(1, group["interactionPatterns"]["2"]["firstDifferenceFrom1"]["index"])

    def test_interaction_fields_direction_order_and_missing_tail(self):
        for key in ("actionId", "eventId", "componentId", "state", "modelId", "success", "resultKind", "result"):
            with self.subTest(key=key):
                a = event("rhmi_onHmiEvent", **{key: "1"})
                b = event("rhmi_onHmiEvent", **{key: "2"})
                result = self.compare(dict(car, timeline=[a]), dict(sim, timeline=[b]))
                self.assertEqual("DIFFERENT", result["interactions"]["status"])
        a = event("rhmi_setData", "TX")
        b = event("rhmi_setData", "RX")
        for peer in ([b, a], [a]):
            result = self.compare(dict(car, timeline=[a, b]), dict(sim, timeline=peer))
            self.assertEqual("DIFFERENT", result["interactions"]["status"])

    def test_local_markers_do_not_affect_wire_patterns_but_unknown_type_hashes_do(self):
        local = event("am_create", "LOCAL", outcome="OK")
        unknown = event("UNKNOWN", typeHash="0x01000000")
        car_run = dict(car, timeline=[local, unknown])
        peer = dict(sim, timeline=[unknown, local, event("closed", "LOCAL")])
        result = self.profile(report(car_run, peer))
        self.assertEqual("SAME", result["interactions"]["status"])
        self.assertEqual({"1": {"eventCount": 1}}, result["groups"][0]["interactionPatterns"])
        other = dict(sim, timeline=[event("UNKNOWN", typeHash="0x02000000")])
        diff = self.compare(car_run, other)["interactions"]["firstDifference"]
        self.assertEqual("0x01000000", diff["events"][0]["fields"]["typeHash"])
        self.assertEqual("UNAVAILABLE", self.compare(dict(car, timeline=[local]), peer)["interactions"]["status"])

    def test_unavailable_and_dropped_timelines_do_not_vote_for_any_pattern(self):
        self.assertEqual("UNAVAILABLE", self.compare(car, sim)["interactions"]["status"])
        partial = dict(car, number=3, timeline=[event("am_create")], droppedEvents=7)
        result = self.profile(report(car, partial, dict(sim, timeline=[event("rhmi_onHmiEvent")])))
        self.assertEqual(dict(status="TRUNCATED", droppedEvents=[7, 0]), result["interactions"])
        group, = result["groups"]
        self.assertEqual({"UNAVAILABLE": 1, "TRUNCATED": 1}, group["F20"]["interactionPatterns"])
        self.assertNotIn("interactions", group["F20"]["variable"])


if __name__ == "__main__":
    unittest.main()
