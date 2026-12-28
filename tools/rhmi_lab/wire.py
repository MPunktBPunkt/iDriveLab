from __future__ import annotations

import os
import re
import subprocess
from pathlib import Path


def repo_root() -> Path:
    return Path(__file__).resolve().parents[2]


def export_imageid_b64(handle: int, model_id: int, image_id: int) -> str:
    env = {
        **os.environ,
        "RHMI_HANDLE": str(handle),
        "RHMI_MODEL": str(model_id),
        "RHMI_IMAGE_ID": str(image_id),
    }
    proc = subprocess.run(
        [
            str(repo_root() / "gradlew"),
            ":protocol:test",
            "--tests",
            "lab.idrive.protocol.RhmiImageIdWireTest.exportImageIdFromEnv",
            "--rerun-tasks",
        ],
        cwd=repo_root(),
        env=env,
        capture_output=True,
        text=True,
        timeout=180,
        check=False,
    )
    text = (proc.stdout or "") + (proc.stderr or "")
    m = re.search(r"IMAGEID_B64\t\d+\t\d+\t\d+\t(\S+)", text)
    if not m:
        report = (
            repo_root()
            / "protocol"
            / "build"
            / "test-results"
            / "test"
            / "TEST-lab.idrive.protocol.RhmiImageIdWireTest.xml"
        )
        if report.is_file():
            xml_text = report.read_text(encoding="utf-8", errors="replace")
            m = re.search(r"IMAGEID_B64\t\d+\t\d+\t\d+\t(\S+)", xml_text)
    if not m:
        raise RuntimeError(f"IMAGEID export failed (exit {proc.returncode}): {text[-800:]}")
    return m.group(1)