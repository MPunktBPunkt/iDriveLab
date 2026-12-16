"""Offline checks for Basic; complementary to Android lint and JVM tests."""
import re
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "app-basic/src"
ANDROID = "{http://schemas.android.com/apk/res/android}"


def strings(directory):
    xml = ET.parse(SOURCE / "main/res" / directory / "strings.xml")
    return {e.attrib["name"]: e.text for e in xml.findall("string")}


class BasicContractTest(unittest.TestCase):
    def test_translations_and_format_arguments(self):
        default, english = strings("values"), strings("values-en")
        self.assertEqual(default.keys() - {"app_name"}, english.keys())
        for name, text in english.items():
            self.assertEqual(sorted(re.findall(r"%\d+\$[sd]", default[name])),
                             sorted(re.findall(r"%\d+\$[sd]", text)), name)
        for source in SOURCE.rglob("*.kt"):
            used = set(re.findall(r"\bR\.string\.(\w+)", source.read_text(encoding="utf-8")))
            self.assertFalse(used - default.keys(), source.name)

    def test_manifest_and_resources(self):
        for resource in SOURCE.rglob("*.xml"):
            ET.parse(resource)
        for module in ("app-basic", "idrive-runtime"):
            manifest = ET.parse(ROOT / module / "src/main/AndroidManifest.xml")
            for permission in manifest.findall("uses-permission"):
                self.assertNotIn(permission.get(ANDROID + "name"), {
                    "android.permission.REQUEST_INSTALL_PACKAGES",
                    "android.permission.ACCESS_FINE_LOCATION",
                    "android.permission.QUERY_ALL_PACKAGES",
                })
            for service in manifest.findall("application/service"):
                self.assertEqual("false", service.get(ANDROID + "exported"))

    def test_no_ssh_or_installer_in_production_sources(self):
        for variant in ("main", "release"):
            for source in (SOURCE / variant).rglob("*.kt"):
                self.assertNotRegex(source.read_text(encoding="utf-8"),
                                    r"com\.jcraft\.jsch|PackageInstaller|ACTION_INSTALL_PACKAGE")


if __name__ == "__main__":
    unittest.main()
