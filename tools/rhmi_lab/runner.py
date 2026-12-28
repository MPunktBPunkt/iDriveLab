from __future__ import annotations

import json
import time
from datetime import datetime, timezone
from pathlib import Path
from typing import Any

from .assertions import evaluate_all
from .capture import (
    ExperimentCapture,
    StepRecord,
    compare_before_after,
    snapshot_diagnose,
    write_trace_jsonl,
)
from .context import LabContext
from .trace_diff import compare_trace_lists
from .wait_until import wait_until
from .wire import export_imageid_b64

KNOWN_COMMANDS = frozenset(
    {
        "rhmi_ack_action",
        "rhmi_trigger_event",
        "rhmi_set_state",
        "rhmi_set_data",
        "rhmi_set_data_image",
        "rhmi_shell_apply",
        "rhmi_shell_publish",
        "rhmi_set_phone_menu",
        "rhmi_reregister_handlers",
        "rhmi_diagnose",
        "lab_profile_list",
        "lab_profile_select",
        "lab_profile_sync",
        "lab_menu_register",
        "lab_logs_snapshot",
        "fullscreen_send",
        "lab_rhmi_diagnose",
        "raw_etch_send",
    },
)


def _utc() -> str:
    return datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")


def _substitute_args(args: dict[str, Any], ctx: LabContext) -> dict[str, str]:
    out: dict[str, str] = {}
    for k, v in args.items():
        s = str(v)
        if s == "$handle":
            s = ctx.handle_or()
        out[k] = s
    return out


def run_recover_session(ctx: LabContext) -> tuple[bool, str]:
    steps = [
        ("lab_profile_select", {"profileId": ctx.vars.get("profile", "id5-basic-lab")}),
        ("lab_menu_register", {"profileId": ctx.vars.get("profile", "id5-basic-lab")}),
    ]
    for cmd, args in steps:
        r = ctx.client.command(cmd, args)
        ctx.last_command = r
        if not r.ok:
            return False, f"{cmd}: {r.error}"
    w = wait_until(ctx, {"kind": "diagnose", "field": "rhmiPhase", "eq": "READY", "timeout_s": 120})
    return w.ok, w.reason


def execute_step(ctx: LabContext, step: dict[str, Any], index: int) -> StepRecord:
    at = _utc()

    if "sleep_s" in step:
        time.sleep(float(step["sleep_s"]))
        return StepRecord(index, step, True, f"slept {step['sleep_s']}s", at)

    if step.get("command") == "wait" or "wait_until" in step:
        spec = step.get("wait_until") or step.get("condition") or step
        if isinstance(spec, str):
            spec = {"kind": "diagnose", "field": "rhmiPhase", "eq": spec.replace("rhmi_phase=", "").strip()}
        outcome = wait_until(ctx, spec if isinstance(spec, dict) else step)
        return StepRecord(index, step, outcome.ok, outcome.reason, at)

    if step.get("command") == "assert" or "assert" in step:
        specs = step.get("assert") or step.get("assertions") or []
        if isinstance(specs, dict):
            specs = [specs]
        ok, outcomes = evaluate_all(ctx, specs)
        detail = "; ".join(o.detail for o in outcomes if not o.passed) or "all passed"
        return StepRecord(index, step, ok, detail, at)

    if step.get("command") == "capture_diagnose":
        label = step.get("label", f"diagnose-{index}")
        snap = snapshot_diagnose(ctx)
        ctx.set_label(label, snap)
        return StepRecord(index, step, True, f"captured {label}", at)

    if step.get("command") == "raw_etch_imageid":
        model = int(step["modelId"])
        image_id = int(step["imageId"])
        handle = int(step.get("handle") or ctx.handle_or())
        from .fake_debug_client import FakeRhmiDebugClient

        if isinstance(ctx.client, FakeRhmiDebugClient):
            b64 = "ZmFrZQ=="
        else:
            b64 = export_imageid_b64(handle, model, image_id)
        r = ctx.client.command("raw_etch_send", {"frameBase64": b64})
        ctx.last_command = r
        return StepRecord(
            index,
            step,
            r.ok,
            r.error or f"imageId {image_id} model {model}",
            at,
        )

    if step.get("command") == "raw_etch_phone_menu":
        from .fake_debug_client import FakeRhmiDebugClient
        from .wire import export_audio_playlist_b64, export_phone_menu_b64

        handle = int(step.get("handle") or ctx.handle_or())
        model = int(step["modelId"])
        labels = step.get("labels") or []
        if isinstance(labels, str):
            labels = [labels]
        if step.get("kind") == "audio_playlist":
            center = str(step.get("centerTitle") or labels[0] if labels else "Lab")
            b64 = (
                "ZmFrZQ=="
                if isinstance(ctx.client, FakeRhmiDebugClient)
                else export_audio_playlist_b64(
                    handle,
                    model,
                    center_title=center,
                    skip_back=str(step.get("skipBack") or "Zurück LAB"),
                    skip_next=str(step.get("skipNext") or "Weiter LAB"),
                )
            )
        else:
            b64 = (
                "ZmFrZQ=="
                if isinstance(ctx.client, FakeRhmiDebugClient)
                else export_phone_menu_b64(handle, model, [str(x) for x in labels])
            )
        r = ctx.client.command("raw_etch_send", {"frameBase64": b64})
        ctx.last_command = r
        detail = f"phone_menu model {model} ({len(labels)} rows)" if labels else f"playlist model {model}"
        return StepRecord(index, step, r.ok, r.error or detail, at)

    cmd = step.get("command") or step.get("rpc")
    if not cmd:
        return StepRecord(index, step, False, "missing command", at)

    if cmd not in KNOWN_COMMANDS:
        return StepRecord(index, step, False, f"unknown command {cmd}", at)

    skip = {
        "command",
        "rpc",
        "source",
        "wait_until",
        "condition",
        "label",
        "assert",
        "assertions",
        "kind",
        "timeout_s",
        "timeout",
        "sleep_s",
        "labels",
        "centerTitle",
        "skipBack",
        "skipNext",
    }
    args = _substitute_args(step.get("args") or {k: v for k, v in step.items() if k not in skip}, ctx)
    r = ctx.client.command(cmd, args, source=str(step.get("source", "RHMI_LAB_EXECUTOR")))
    ctx.last_command = r
    if cmd == "rhmi_diagnose" and r.data:
        ctx.rhmi_diagnose = dict(r.data)
    if cmd == "lab_rhmi_diagnose" and r.data:
        ctx.lab_diagnose = dict(r.data)
    if cmd == "lab_logs_snapshot" and r.data:
        ctx.logs_snapshot = dict(r.data)
    detail = r.error or "ok"
    return StepRecord(index, step, r.ok, detail, at)


def run_experiment(
    ctx: LabContext,
    spec: dict[str, Any],
    out_root: Path | None = None,
) -> ExperimentCapture:
    exp_id = spec.get("id") or f"EXP-{datetime.now(timezone.utc).strftime('%Y%m%d-%H%M%S')}"
    profile = spec.get("profile") or "id5-basic-lab"
    ctx.vars["profile"] = profile
    cap = ExperimentCapture(
        experiment_id=exp_id,
        host=ctx.client.host,
        port=ctx.client.port,
        profile=profile,
        photo_required=spec.get("photo_required"),
        classification=dict(spec.get("classification") or {}),
    )
    cap.debug_session_id = ctx.client.debug_session_id
    ctx.trace_mark = ctx.client.event_count()

    pre = spec.get("preconditions") or spec.get("precondition_assert") or []
    if pre:
        ctx.refresh_diagnose()
        ok, outcomes = evaluate_all(ctx, pre)
        cap.add_assert_outcomes(outcomes)
        if not ok:
            cap.result = "FAIL"
            cap.fail_reason = "preconditions"
            cap.write_bundle(out_root)
            return cap

    before_label = spec.get("capture_before")
    after_label = spec.get("capture_after", "after")
    steps = spec.get("steps") or []
    trace_before: list[dict[str, Any]] = []
    if before_label or spec.get("auto_before_after"):
        ctx.set_label("before", snapshot_diagnose(ctx))
        trace_before = ctx.trace_all_rhmi()

    for i, step in enumerate(steps):
        if step.get("command") == "recover_session":
            ok, msg = run_recover_session(ctx)
            rec = StepRecord(i, step, ok, msg, _utc())
            cap.step_records.append(rec)
            if not ok and spec.get("on_failure") == "recover_session":
                cap.result = "FAIL"
                cap.fail_reason = msg
                break
            continue
        rec = execute_step(ctx, step, i)
        cap.step_records.append(rec)
        if not rec.ok and spec.get("stop_on_fail", True):
            if spec.get("on_failure") == "recover_session":
                run_recover_session(ctx)
            cap.result = "FAIL"
            cap.fail_reason = rec.detail
            break

    post = spec.get("assertions") or spec.get("postconditions") or []
    if post:
        ok, outcomes = evaluate_all(ctx, post)
        cap.add_assert_outcomes(outcomes)
        if cap.result != "FAIL" and not ok:
            cap.result = "FAIL"
            cap.fail_reason = "; ".join(o.detail for o in outcomes if not o.passed)

    if before_label or spec.get("auto_before_after"):
        ctx.set_label(after_label, snapshot_diagnose(ctx))
        cap.labels["compare"] = compare_before_after(ctx.labels.get("before", {}), ctx.labels.get(after_label, {}))
        if spec.get("trace_diff"):
            cap.trace_diff = compare_trace_lists(trace_before, ctx.trace_all_rhmi())

    cap.labels.update(ctx.labels)
    if cap.result == "UNKNOWN":
        cap.result = "PASS"

    bundle = cap.write_bundle(out_root)
    write_trace_jsonl(ctx, bundle / "rhmi-trace.jsonl")
    if "before" in cap.labels:
        (bundle / "diagnosis-before.json").write_text(
            json.dumps(cap.labels["before"], indent=2, ensure_ascii=False) + "\n",
        )
    if after_label in cap.labels:
        (bundle / "diagnosis-after.json").write_text(
            json.dumps(cap.labels[after_label], indent=2, ensure_ascii=False) + "\n",
        )
    if ctx.logs_snapshot:
        (bundle / "logs.json").write_text(json.dumps(ctx.logs_snapshot, indent=2) + "\n")

    return cap


def run_sweep(ctx: LabContext, sweep: dict[str, Any], out_root: Path | None = None) -> list[ExperimentCapture]:
    """Repeat an experiment template with isolation (fresh id + trace mark per shot)."""
    template = sweep.get("template") or {}
    matrix = sweep.get("matrix") or {}
    keys = list(matrix.keys())
    if not keys:
        return [run_experiment(ctx, template, out_root)]

    captures: list[ExperimentCapture] = []
    from itertools import product

    values = [matrix[k] if isinstance(matrix[k], list) else [matrix[k]] for k in keys]
    for combo in product(*values):
        vars_dict = dict(zip(keys, combo))
        spec = json.loads(json.dumps(template))
        suffix = "-".join(f"{k}-{v}" for k, v in vars_dict.items())
        spec["id"] = f"{template.get('id', 'SWEEP')}-{suffix}"
        steps = spec.get("steps") or []
        for step in steps:
            if isinstance(step.get("args"), dict):
                for ak, av in list(step["args"].items()):
                    if isinstance(av, str) and av.startswith("$") and av[1:] in vars_dict:
                        step["args"][ak] = str(vars_dict[av[1:]])
            for vk, vv in vars_dict.items():
                if step.get(vk) is not None and step.get(vk) == f"${vk}":
                    step[vk] = vv
        ctx.trace_mark = ctx.client.event_count()
        cap = run_experiment(ctx, spec, out_root)
        captures.append(cap)
        if sweep.get("pause_s"):
            time.sleep(float(sweep["pause_s"]))
    return captures