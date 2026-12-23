from contextlib import redirect_stdout
from io import StringIO
import json
from pathlib import Path
import runpy
import unittest
from unittest.mock import patch
import xml.etree.ElementTree as ET


tool = runpy.run_path(str(Path(__file__).with_name("lab-basic-idrivesim-accept-vehicle.py")))


def evidence():
    rows = []

    def add(operation, direction="RX", **fields):
        rows.append(dict(seq=len(rows) + 1, session=2, handle=23, operation=operation,
                         direction=direction, **fields))

    for model in range(41, 46):
        add("rhmi_setData", modelId=model)
    add("rhmi_onActionEvent", direction="TX", actionId=101)
    add("rhmi_ackActionEvent", actionId=101, success=True)
    for model in range(41, 46):
        add("rhmi_setData", modelId=model)
    return dict(schema="basic.vehicle.sim-wire.v1", source="iDriveSim", simProfile="lab",
                profile="basic-vehicle", appId="lab.idrive.basic.rhmi", handle=23, complete=True, events=rows)


class BasicVehicleAcceptanceTest(unittest.TestCase):
    def test_acceptance_matches_the_shipped_vehicle_layout(self):
        assets = Path(__file__).resolve().parents[1] / "app-basic/src/main/assets/rhmi"
        app = ET.parse(assets / "rhmi_basic_vehicle_description.xml").getroot().find("pluginApp")
        self.assertEqual("100", app.find("entryButton").get("action"))
        self.assertEqual({"100", "101"}, {action.get("id") for action in app.findall("actions/raAction")})
        state, = app.findall("hmiStates/hmiState")
        self.assertEqual("1", state.get("id"))
        self.assertEqual("1", app.find("events/focusEvent").get("id"))
        button, = state.findall("components/button")
        self.assertEqual(("16", "101", "444"), tuple(button.get(key) for key in ("id", "action", "model")))
        self.assertEqual(tool["MODELS"], {int(label.get("model")) for label in state.findall("components/label")})

    def cli(self, content=None):
        out = StringIO()
        with redirect_stdout(out), patch.object(Path, "read_text", return_value=content):
            code = tool["main"]([] if content is None else ["redacted.json"])
        return code, out.getvalue()

    def test_complete_simulator_window(self):
        code, output = self.cli(json.dumps(evidence()))
        self.assertEqual(0, code)
        self.assertTrue(output.startswith("PASS:"))

    def test_only_explicit_complete_simulator_evidence_is_accepted(self):
        for change in ({"source": "phone"}, {"profile": "basic-minimal"}, {"simProfile": "f20-field"},
                       {"schema": "idrive.basic.field-runs.v1"}, {"appId": "other"}, {"handle": 24},
                       {"complete": False}, {"complete": 1}, {"raw": "private"}, {"events": None}):
            with self.subTest(change=change):
                self.assertIsNotNone(tool["check"](dict(evidence(), **change)))

    def test_each_event_must_be_in_order_and_bound_to_same_session_and_handle(self):
        for index in range(12):
            for change in ({"seq": 99}, {"session": 3}, {"handle": 24}, {"direction": "LOCAL"},
                           {"seq": True}, {"handle": 23.0}, {"session": None}):
                with self.subTest(index=index, change=change):
                    sample = evidence()
                    sample["events"][index].update(change)
                    self.assertIsNotNone(tool["check"](sample))

    def test_action_and_ack_are_directional_and_require_strict_boolean_success(self):
        for index, change in ((5, {"direction": "RX"}), (5, {"actionId": 100}), (5, {"actionId": 101.0}),
                              (5, {"operation": "am_onAppEvent"}), (6, {"direction": "TX"}),
                              (6, {"operation": "_result_rhmi_ackActionEvent"}), (6, {"actionId": 100}),
                              (6, {"success": False}), (6, {"success": "true"}), (6, {"success": 1})):
            with self.subTest(index=index, change=change):
                sample = evidence()
                sample["events"][index].update(change)
                self.assertIsNotNone(tool["check"](sample))
        sample = evidence()
        del sample["events"][6]["success"]
        self.assertIsNotNone(tool["check"](sample))

    def test_initial_and_renewed_models_must_be_complete_and_separated_by_ack(self):
        for index in (0, 7):
            for change in ({"modelId": 42}, {"modelId": 444}, {"modelId": 41.0},
                           {"operation": "rhmi_setProperty"}, {"direction": "TX"}):
                with self.subTest(index=index, change=change):
                    sample = evidence()
                    sample["events"][index].update(change)
                    self.assertIsNotNone(tool["check"](sample))
        for left, right in ((5, 6), (6, 7)):
            sample = evidence()
            rows = sample["events"]
            rows[left], rows[right] = rows[right], rows[left]
            for seq, row in enumerate(rows, 1):
                row["seq"] = seq
            self.assertIsNotNone(tool["check"](sample))

    def test_missing_ambiguous_or_malformed_evidence_stays_open_without_echo(self):
        sample = evidence()
        rows = sample["events"]
        private = json.dumps(sample).replace('"success": true', '"success": true, "text": "private"')
        duplicate = json.dumps(sample).replace('"success": true', '"success": false, "success": true')
        for content in (None, "", "private", '{"timeline":["rhmi/ack_sent success=true"]}', private, duplicate,
                        json.dumps(dict(sample, events=rows[:-1])), json.dumps(dict(sample, events=rows + rows)),
                        json.dumps(dict(sample, events=[None] * 12))):
            code, output = self.cli(content)
            self.assertEqual(2, code)
            self.assertTrue(output.startswith("OPEN:"))
            self.assertNotIn("private", output)


if __name__ == "__main__":
    unittest.main()
