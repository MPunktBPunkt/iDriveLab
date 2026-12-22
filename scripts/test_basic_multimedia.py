import hashlib
import io
import json
from pathlib import Path
import runpy
import subprocess
import tempfile
import unittest
from unittest.mock import patch


helper = runpy.run_path(str(Path(__file__).with_name("lab-basic-multimedia.py")))
XML = b"""<pluginApp xmlns="urn:test">
<hmiStates><hmiState id="7"/><audioHmiState id="82"/></hmiStates>
<events><focusEvent id="4"/><focusEvent id="5"/></events>
</pluginApp>"""


class BasicMultimediaTest(unittest.TestCase):
    def test_focus_is_derived_from_layout(self):
        target = helper["focus_target"]
        self.assertEqual({"focusEventId": 4, "stateId": 82}, target(XML))
        self.assertEqual({"focusEventId": 5, "stateId": 7}, target(XML, 7, 5))
        for args in [(XML, 1), (XML, 7, 1), (b"<pluginApp/>",)]:
            with self.assertRaises(ValueError):
                target(*args)

    def test_inventory_and_local_files(self):
        inventory = json.loads(helper["INVENTORY"].read_text())
        self.assertEqual({"DESCRIPTION", "TEXTDB", "IMAGEDB"}, inventory.keys())
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root / "bmw").mkdir()
            for kind, meta in inventory.items():
                self.assertRegex(meta["sha256"], r"^[0-9a-f]{64}$")
                data = XML if kind == "DESCRIPTION" else kind.encode()
                (root / meta["path"]).write_bytes(data)
                meta.update(size=len(data), sha256=hashlib.sha256(data).hexdigest())
            self.assertEqual(XML, helper["load_bundle"](root, inventory)["DESCRIPTION"])
            (root / "bmw/texts.zip").write_bytes(b"broken")
            with self.assertRaisesRegex(ValueError, "SHA-256"):
                helper["load_bundle"](root, inventory)

    @patch("urllib.request.urlopen")
    @patch("subprocess.check_output", return_value="")
    @patch("subprocess.run")
    def test_arms_simulator_only_after_complete_transfer(self, run, mappings, state):
        state.return_value = io.BytesIO(b'{"navigation":{}, "media":{}}')
        files = {"DESCRIPTION": XML, "TEXTDB": b"text", "IMAGEDB": b"images"}
        helper["launch"](files, {"focusEventId": 4, "stateId": 82}, "lab")
        commands = [call.args[0] for call in run.call_args_list]
        self.assertTrue(all(cmd[:3] == ["adb", "-s", "lab"] for cmd in commands))
        self.assertEqual(["reverse", "--no-rebind", "tcp:43804", "tcp:4004"], commands[2][3:])
        self.assertEqual([XML, b"text", b"images"], [call.kwargs["input"] for call in run.call_args_list[3:6]])
        self.assertEqual("of=cache/rhmi-reference/focus.json", commands[-3][-1])
        self.assertEqual(["touch", "cache/rhmi-reference/launch"], commands[-2][-2:])
        self.assertEqual("lab.idrive.basic/.MainActivity", commands[-1][-1])

    @patch("urllib.request.urlopen")
    @patch("subprocess.check_output", return_value="UsbFfs tcp:43804 tcp:4004\n")
    @patch("subprocess.run")
    def test_field_launch_never_sets_up_simulator(self, run, mappings, state):
        files = {"DESCRIPTION": XML, "TEXTDB": b"text", "IMAGEDB": b"images"}
        helper["launch"](files, {"focusEventId": 4, "stateId": 82}, "car", f20=True)
        state.assert_not_called()
        commands = [call.args[0] for call in run.call_args_list]
        self.assertTrue(all("reverse" not in cmd for cmd in commands))
        self.assertEqual(["rm", "-f", "cache/rhmi-reference/launch", "cache/rhmi-reference/launch-f20"], commands[1][-4:])
        self.assertEqual("of=cache/rhmi-reference/focus.json", commands[-3][-1])
        self.assertEqual(["touch", "cache/rhmi-reference/launch-f20"], commands[-2][-2:])
        self.assertEqual("lab.idrive.basic/.MainActivity", commands[-1][-1])

        run.reset_mock()
        mappings.return_value = "UsbFfs tcp:4004 tcp:4004\n"
        with self.assertRaisesRegex(ValueError, "myBMW port"):
            helper["launch"](files, {}, "car", f20=True)
        self.assertFalse(any("touch" in call.args[0] for call in run.call_args_list))

    @patch("subprocess.check_output", return_value="")
    @patch("subprocess.run")
    def test_no_reference_disarms_cached_bundle_before_field_launch(self, run, mappings):
        with patch("sys.argv", ["lab-basic-multimedia.py", "--without-reference", "--f20"]):
            helper["main"]()
        commands = [call.args[0] for call in run.call_args_list]
        self.assertFalse(any("dd" in cmd or "reverse" in cmd for cmd in commands))
        self.assertEqual(["rm", "-f", "cache/rhmi-reference/focus.json"], commands[-3][-3:])
        self.assertEqual(["touch", "cache/rhmi-reference/launch-f20"], commands[-2][-2:])

    @patch("subprocess.check_output", return_value="")
    @patch("subprocess.run")
    def test_failed_start_disarms_field_marker(self, run, mappings):
        def fail_start(cmd, **kwargs):
            if "start" in cmd:
                raise subprocess.CalledProcessError(1, cmd)

        run.side_effect = fail_start
        files = {"DESCRIPTION": XML, "TEXTDB": b"text", "IMAGEDB": b"images"}
        with self.assertRaises(subprocess.CalledProcessError):
            helper["launch"](files, {}, "car", f20=True)
        self.assertEqual(["rm", "-f", "cache/rhmi-reference/launch-f20"], run.call_args.args[0][-3:])


if __name__ == "__main__":
    unittest.main()
