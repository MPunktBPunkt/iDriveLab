#!/usr/bin/env python3
"""Regression tests for compare-aaidrive-idrivelab-inbox SAS parsing (synthetic events)."""

from __future__ import annotations

import json
import tempfile
import unittest
from pathlib import Path

import importlib.util

_spec = importlib.util.spec_from_file_location(
    "compare_inbox",
    Path(__file__).resolve().parent / "compare-aaidrive-idrivelab-inbox.py",
)
assert _spec and _spec.loader
cmp = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(cmp)


class CompareInboxTests(unittest.TestCase):
    def _session_with_events(self, events: list[dict]) -> Path:
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        root = Path(tmp.name)
        session = root / "session-test"
        session.mkdir()
        (session / "metadata.json").write_text("{}", encoding="utf-8")
        (session / "manifest.json").write_text('{"appVersion":"0.3.46"}', encoding="utf-8")
        lines = [json.dumps(ev) for ev in events]
        (session / "events.jsonl").write_text("\n".join(lines) + "\n", encoding="utf-8")
        return session

    def test_idrivelab_hu_login_accepted(self):
        aid = "sas-1"
        session = self._session_with_events(
            [
                {
                    "name": "SAS_AUTH",
                    "semantic": {
                        "step": "cert_sent",
                        "attemptId": aid,
                        "wireCertBytes": "6774",
                        "strategyId": "kit_merge_external_app_p7b",
                    },
                },
                {
                    "name": "SAS_AUTH",
                    "semantic": {
                        "step": "hu_login_result",
                        "attemptId": aid,
                        "loginOutcome": "accepted",
                        "authOutcome": "accepted",
                    },
                },
            ]
        )
        summary = cmp.parse_idrivelab_session(session)
        self.assertEqual("kit_merge_external_app_p7b", summary["strategy"])
        self.assertEqual("6774", summary["cert_bytes"])
        self.assertTrue(summary["sas_authenticated"])

    def test_cert_probe_does_not_set_wire_bytes(self):
        aid = "sas-2"
        session = self._session_with_events(
            [
                {
                    "name": "SAS_AUTH",
                    "semantic": {"step": "cert_probe", "attemptId": aid, "certByteLength": "100"},
                },
                {
                    "name": "SAS_AUTH",
                    "semantic": {"step": "cert_prepare_failed", "attemptId": aid, "error": "local"},
                },
            ]
        )
        summary = cmp.parse_idrivelab_session(session)
        self.assertIsNone(summary["cert_bytes"])

    def test_cert_rejected_keeps_certificate_error(self):
        aid = "sas-3"
        session = self._session_with_events(
            [
                {
                    "name": "SAS_AUTH",
                    "semantic": {
                        "step": "cert_rejected",
                        "attemptId": aid,
                        "certificateError": "Certificate is invalid or expired.",
                    },
                },
            ]
        )
        summary = cmp.parse_idrivelab_session(session)
        self.assertIn("invalid", summary["cert_error"].lower())

    def test_required_missing_is_local_not_hu(self):
        aid = "sas-4"
        session = self._session_with_events(
            [
                {
                    "name": "SAS_AUTH",
                    "semantic": {
                        "step": "cert_prepare_failed",
                        "attemptId": aid,
                        "reason": "REQUIRED_MISSING",
                    },
                },
            ]
        )
        summary = cmp.parse_idrivelab_session(session)
        self.assertIn("LOCAL", summary["cert_error"])


if __name__ == "__main__":
    unittest.main()