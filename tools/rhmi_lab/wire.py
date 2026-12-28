from __future__ import annotations

import os
import re
import subprocess
from pathlib import Path


def repo_root() -> Path:
    return Path(__file__).resolve().parents[2]


def _run_protocol_wire_test(test_method: str, env: dict[str, str], tag: str) -> str:
    proc = subprocess.run(
        [
            str(repo_root() / "gradlew"),
            ":protocol:test",
            "--tests",
            f"lab.idrive.protocol.RhmiImageIdWireTest.{test_method}",
            "--rerun-tasks",
        ],
        cwd=repo_root(),
        env={**os.environ, **env},
        capture_output=True,
        text=True,
        timeout=180,
        check=False,
    )
    text = (proc.stdout or "") + (proc.stderr or "")
    m = re.search(rf"{tag}\t(\S+)", text)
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
            m = re.search(rf"{tag}\t(\S+)", xml_text)
    if not m:
        raise RuntimeError(f"{tag} export failed (exit {proc.returncode}): {text[-800:]}")
    return m.group(1)


def export_imageid_b64(handle: int, model_id: int, image_id: int) -> str:
    env = {
        **os.environ,
        "RHMI_HANDLE": str(handle),
        "RHMI_MODEL": str(model_id),
        "RHMI_IMAGE_ID": str(image_id),
    }
    line = _run_protocol_wire_test(
        "exportImageIdFromEnv",
        env,
        f"IMAGEID_B64\\t{handle}\\t{model_id}\\t{image_id}",
    )
    return line


def export_phone_menu_b64(handle: int, model_id: int, labels: list[str]) -> str:
    env = {
        "RHMI_HANDLE": str(handle),
        "RHMI_MODEL": str(model_id),
        "RHMI_LABELS": "|".join(labels),
    }
    return _run_protocol_wire_test(
        "exportPhoneMenuFromEnv",
        env,
        f"PHONE_MENU_B64\\t{handle}\\t{model_id}",
    )


def export_audio_playlist_b64(
    handle: int,
    model_id: int,
    *,
    center_title: str,
    skip_back: str = "Zurück",
    skip_next: str = "Weiter",
) -> str:
    env = {
        "RHMI_HANDLE": str(handle),
        "RHMI_MODEL": str(model_id),
        "RHMI_CENTER_TITLE": center_title,
        "RHMI_SKIP_BACK": skip_back,
        "RHMI_SKIP_NEXT": skip_next,
    }
    return _run_protocol_wire_test(
        "exportAudioPlaylistFromEnv",
        env,
        f"PLAYLIST_B64\\t{handle}\\t{model_id}",
    )