#!/usr/bin/env python3
"""Synthetic fixtures only. No real PKCS#7."""

from __future__ import annotations

import hashlib
import importlib.util
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parent
SPEC = importlib.util.spec_from_file_location("rhmi_digest_matrix", ROOT / "rhmi-digest-matrix.py")
mod = importlib.util.module_from_spec(SPEC)
assert SPEC.loader is not None
import sys

sys.modules["rhmi_digest_matrix"] = mod
SPEC.loader.exec_module(mod)


def digest_of(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


class DigestMatrixTest(unittest.TestCase):
    def run_tool(self, cert: Path | None, description: Path | None) -> tuple[int, str]:
        args = ["--cert", str(cert or Path("/no/such/cert.p7b"))]
        if description is not None:
            args += ["--description", str(description)]
        from io import StringIO
        from contextlib import redirect_stdout

        buf = StringIO()
        with redirect_stdout(buf):
            code = mod.main(args)
        return code, buf.getvalue()

    def test_missing_cert_is_not_available(self) -> None:
        code, out = self.run_tool(None, None)
        self.assertEqual(mod.EXIT[mod.NOT_AVAILABLE], code)
        self.assertIn("NOT_AVAILABLE", out)

    def test_unreadable_cert_is_not_no_match(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            cert = Path(tmp) / "opaque.p7b"
            desc = Path(tmp) / "description.xml"
            cert.write_bytes(b"\x30\x82not-a-digest-list")
            desc.write_bytes(b"<pluginApps/>")
            code, out = self.run_tool(cert, desc)
        self.assertEqual(mod.EXIT[mod.UNREADABLE], code)
        self.assertIn("UNREADABLE", out)
        self.assertNotIn("NO_MATCH", out)

    def test_match_and_no_match(self) -> None:
        payload = b"<pluginApps>basic</pluginApps>"
        other = "ab" * 32
        with tempfile.TemporaryDirectory() as tmp:
            desc = Path(tmp) / "description.xml"
            desc.write_bytes(payload)
            match_cert = Path(tmp) / "match.p7b"
            miss_cert = Path(tmp) / "miss.p7b"
            match_cert.write_text(
                "SAS.Digests.RHMIDescriptions" + digest_of(payload),
                encoding="latin-1",
            )
            miss_cert.write_text(
                "SAS.Digests.RHMIDescriptions" + other,
                encoding="latin-1",
            )
            match_code, match_out = self.run_tool(match_cert, desc)
            miss_code, miss_out = self.run_tool(miss_cert, desc)
        self.assertEqual(0, match_code)
        self.assertIn("MATCH", match_out)
        self.assertEqual(mod.EXIT[mod.NO_MATCH], miss_code)
        self.assertIn("NO_MATCH", miss_out)

    def test_permission_without_digest_is_unreadable(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            cert = Path(tmp) / "named.p7b"
            desc = Path(tmp) / "description.xml"
            cert.write_text("SAS.Digests.RHMIDescriptions", encoding="latin-1")
            desc.write_bytes(b"xml")
            code, out = self.run_tool(cert, desc)
        self.assertEqual(mod.EXIT[mod.UNREADABLE], code)
        self.assertIn("UNREADABLE", out)


if __name__ == "__main__":
    unittest.main()
