import json
import runpy
import unittest
from pathlib import Path


sync = runpy.run_path(str(Path(__file__).with_name("sync-cds-catalog-from-kit.py")))


class CdsReferenceTest(unittest.TestCase):
    def test_classification_and_privacy(self):
        example = sync["example"]
        for raw, expected in (
            (0, "VALUE"), (False, "VALUE"), ("", "EMPTY"), (None, "EMPTY"),
            ('{"error":401}', "ERROR"), ('{"child":{"error":400}}', "ERROR"),
            ('{"a":[-1]}', "SENTINEL"), ('{"a":255}', "SENTINEL"), ("[]", "SENTINEL"),
        ):
            self.assertEqual(expected, example("engine.test", raw)[0])
        for name, value in (("navigation.GPSPosition", '{"latitude":1}'),
                            ("entertainment.title", '"secret"'), ("vehicle.name", '{"text":"secret"}')):
            self.assertEqual("[redigiert]", example(name, value)[1])

    def test_reference_overlap_and_order(self):
        root = sync["REFERENCES"]
        earlier = root / "session-20261216-075256"
        later = root / "session-20261216-080626"
        load = sync["load_measured"]
        first, second = load(earlier), load(later)
        self.assertEqual((4, 179), (len(first), len(second)))
        self.assertEqual({"vehicle.language"}, first.keys() - second.keys())
        self.assertEqual({**first, **second}, load(later, earlier))

    def test_dec17_extends_reference(self):
        root = sync["REFERENCES"]
        load = sync["load_measured"]
        subscribe = root / "session-20261216-080626"
        oneshot = root / "session-20261217-074424"
        base = load(subscribe)
        merged = load(subscribe, oneshot)
        self.assertEqual(180, len(merged))
        self.assertEqual({"vehicle.fasStatus"}, merged.keys() - base.keys())

    def test_generated_catalogs(self):
        data = sync["OUT_JSON"].read_bytes()
        self.assertEqual(data, sync["DOMAIN_RES"].read_bytes())
        catalog = json.loads(data)
        ids = {p["propertyName"]: p["ident"] for p in catalog["properties"]}
        self.assertEqual(264, len(ids))
        self.assertFalse(ids.keys() & sync["SKIP_NAMES"])
        self.assertEqual(catalog, sync["build_catalog"](ids, sync["load_measured"](sync["REFERENCES"])))
        self.assertNotIn("session-20261212-135440", data.decode())


if __name__ == "__main__":
    unittest.main()
