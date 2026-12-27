"""Offline unit tests: python3 -m unittest tools.rhmi_lab.test_offline"""
from __future__ import annotations

import unittest

from tools.rhmi_lab.assertions import evaluate_assertion
from tools.rhmi_lab.client import CommandResult, RhmiDebugClient
from tools.rhmi_lab.context import LabContext
from tools.rhmi_lab.trace_diff import compare_trace_lists


class FakeClient(RhmiDebugClient):
    def __init__(self) -> None:
        super().__init__("127.0.0.1", 1, "t")


class OfflineTests(unittest.TestCase):
    def test_field_assert(self) -> None:
        ctx = LabContext(client=FakeClient())
        ctx.lab_diagnose = {"rhmiPhase": "READY", "menuProfileId": "id5-basic-lab"}
        out = evaluate_assertion(ctx, {"field": "rhmiPhase", "eq": "READY"})
        self.assertTrue(out.passed)

    def test_last_command(self) -> None:
        ctx = LabContext(client=FakeClient())
        ctx.last_command = CommandResult(True, None, {}, {}, "x", 1)
        o = evaluate_assertion(ctx, {"last_command_ok": True})
        self.assertTrue(o.passed)

    def test_trace_diff(self) -> None:
        b = [{"type": "rhmi_event", "operation": "rhmi_setData", "direction": "TX", "fields": {"modelId": "616"}}]
        t = [{"type": "rhmi_event", "operation": "rhmi_setData", "direction": "TX", "fields": {"modelId": "617"}}]
        d = compare_trace_lists(b, t)
        self.assertEqual(d["baseline_count"], 1)
        self.assertTrue(d["only_in_baseline"] or d["only_in_test"])


if __name__ == "__main__":
    unittest.main()