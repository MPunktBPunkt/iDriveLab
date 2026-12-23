#!/usr/bin/env python3
"""Compare latest F20 and iDriveSim attempts and summarize repeated trials with identical inputs."""
import argparse
from collections import Counter, defaultdict
from itertools import zip_longest
import json
from pathlib import Path
from statistics import median


MODES = ("F20", "SIMULATOR")
SETTINGS = ("version", "category", "iconSha256", "resourceSha256", "focusEventId", "stateId", "labelModelId")
MISSING_RESPONSE = {"TIMEOUT", "CLOSED", "MISSING_REPLY"}
NO_REPLY = MISSING_RESPONSE | {"NOT_SENT", "CANCELLED"}
ABORT_REASONS = {"CANCELLED", "MANUAL_RECONNECT", "EOF", "READ_ERROR", "DECODER_ERROR", "ABORTED"}


def distinct_runs(reports, include_normal=False):
    snapshots = {}
    for report in reports:
        if report["schema"] != "idrive.basic.field-runs.v1":
            raise ValueError("unsupported field-run schema")
        exported = report.get("exportedAtMs") or 0
        for run in report["runs"]:
            launch = run["launch"]
            if launch == "NORMAL":
                if not include_normal:
                    continue
            elif launch not in MODES:
                raise ValueError("unknown launch mode")
            key = (run["startedAtMs"], run["number"], run["profile"], launch)
            if key not in snapshots or exported > snapshots[key][0]:
                snapshots[key] = exported, run
    return [snapshots[key][1] for key in sorted(snapshots)]


def latest_pairs(runs):
    pairs = {}
    for run in runs:  # distinct_runs returns oldest first, independent of export order.
        if run["launch"] in MODES:
            pairs.setdefault(run["profile"], {})[run["launch"]] = run
    return pairs


def latest(reports):
    return latest_pairs(distinct_runs(reports))


def bootstrap(run, include_am=True):
    return [(s["operation"], s.get("resource"), s["outcome"]) for s in run["steps"]
            if not s["sendOnly"] and (include_am or not s["operation"].startswith("am_"))]


def interaction(event):
    # Compare ordered semantics only. Never copy arbitrary fields, message IDs, payloads or clocks.
    operation = event["operation"]
    fields = event.get("fields", {})
    keys = ("amEventCode", "actionId", "eventId", "componentId", "state", "modelId",
            "success", "resource", "resultKind")
    selected = {key: fields[key] for key in keys if key in fields}
    if event["direction"] == "RX" and operation == "UNKNOWN" and "typeHash" in fields:
        selected["typeHash"] = fields["typeHash"]
    # Both create results are session-specific handles. String/byte results can contain user data.
    result = fields.get("result", "")
    if (operation not in ("_result_am_create", "_result_rhmi_create", "am_create", "rhmi_create")
            and fields.get("resultKind") in (None, "INT", "BOOL")
            and (result in ("true", "false") or result.lstrip("-").isdigit())):
        selected["result"] = result
    if fields.get("exceptionText"):
        selected["exception"] = True
    return event["direction"], operation, tuple(selected.items())


def timeline(run):
    # LOCAL outcomes can race with incoming messages; they are not wire traffic.
    return tuple(interaction(event) for event in run.get("timeline", []) if event["direction"] in ("TX", "RX"))


def first_difference(left, right):
    def describe(event):
        if event is not None:
            direction, operation, fields = event
            return dict(direction=direction, operation=operation, fields=dict(fields))

    for index, (a, b) in enumerate(zip_longest(left, right)):
        if a != b:
            return dict(index=index, events=[describe(a), describe(b)])


def compare_interactions(car, sim):
    dropped = [run.get("droppedEvents", 0) for run in (car, sim)]
    if any(dropped):
        return dict(status="TRUNCATED", droppedEvents=dropped)
    left, right = timeline(car), timeline(sim)
    if not left or not right:
        return dict(status="UNAVAILABLE")
    difference = first_difference(left, right)
    if difference:
        return dict(status="DIFFERENT", firstDifference=difference)
    return dict(status="SAME")


def refresh_status(run):
    """Only the client can attest to action ownership; never infer it from a raw RX or TX."""
    if run["profile"] != "basic-vehicle":
        return "NOT_APPLICABLE"
    evidence = (run.get("analysis") or {}).get("interaction")
    if not evidence or run.get("droppedEvents"):
        return "UNAVAILABLE"
    if (evidence.get("actionId") != 101 or evidence.get("focusSent") is not True
            or not evidence.get("actionSequence") or evidence.get("handle") is None
            or evidence["handle"] != run.get("rhmiHandle")):
        return "NO_ACTION"
    if evidence.get("ackRequestId") is None or evidence.get("ackSent") is not True:
        return "ACK_OPEN"
    reply = evidence.get("ackReply")
    if reply is None:
        return "SENT_ONLY"
    return "REPLY_OK" if reply == "OK" else "REPLY_ERROR"


def run_status(run):
    """Distinguish terminal protocol failures from interrupted or still open trials."""
    if run.get("endReason") in ABORT_REASONS or any(
            step["outcome"] in ("CANCELLED", "CLOSED") for step in run["steps"]):
        return "ABORTED"
    analysis = run.get("analysis") or {}
    # Legacy exports without lifecycle fields only support a phase-based verdict.
    tracks_end = "endedAtMs" in run or "endReason" in run or run.get("analysis") is not None
    open_session = (tracks_end or run.get("launchSource")) and run.get("endedAtMs") is None and not run.get("endReason")
    if open_session or analysis.get("pendingReplies") or run.get("droppedEvents"):
        return "INCOMPLETE"
    am, rhmi = run.get("amPhase"), run.get("rhmiPhase")
    if am == "FAILED" or (am == "REGISTERED" and rhmi == "FAILED"):
        return "FAILED"
    if am != "REGISTERED" or (run["resourceSha256"] and rhmi != "READY") or analysis.get("missingReplies"):
        return "INCOMPLETE"
    refresh = refresh_status(run)
    if refresh in ("NO_ACTION", "ACK_OPEN", "SENT_ONLY"):
        return "INCOMPLETE"
    if refresh == "REPLY_ERROR":
        return "FAILED"
    return "COMPLETE"


def compare(pair):
    result = {"comments": [pair.get(mode, {}).get("comment") for mode in MODES],
              "errors": [pair.get(mode, {}).get("errors") for mode in MODES]}
    if "F20" not in pair or "SIMULATOR" not in pair:
        return dict(result, status="MISSING_PEER", available=sorted(pair))
    car, sim = pair["F20"], pair["SIMULATOR"]
    result.update(F20=car["number"], SIMULATOR=sim["number"])
    changed = [k for k in SETTINGS if car.get(k) != sim.get(k)]
    if changed:
        return dict(result, status="DIFFERENT_INPUTS", changed=changed)

    differences = {}
    for key in ("amPhase", "rhmiPhase", "failure"):
        if car.get(key) != sim.get(key):
            differences[key] = [car.get(key), sim.get(key)]
    # Legacy v1 exports only measured RHMI. Missing AM instrumentation is not a protocol difference.
    result["amStepsRecorded"] = [any(op.startswith("am_") for op, _, _ in bootstrap(run)) for run in (car, sim)]
    sequences = [bootstrap(run, all(result["amStepsRecorded"])) for run in (car, sim)]
    if sequences[0] != sequences[1]:
        differences["bootstrap"] = sequences
    if any(run_status(run) in ("INCOMPLETE", "ABORTED") for run in (car, sim)):
        result["status"] = "INCOMPLETE"
    else:
        result["status"] = "DIFFERENT_PROTOCOL" if differences else "SAME_PROTOCOL"
    result["differences"] = differences
    result["presses"] = [car["presses"], sim["presses"]]
    # Unknown and negative observations must never be conflated.
    keys = sorted(car["observations"].keys() | sim["observations"].keys())
    result["observations"] = {key: [run["observations"].get(key) for run in (car, sim)] for key in keys}
    result["interactions"] = compare_interactions(car, sim)
    return result


def step_stats(runs):
    groups = defaultdict(list)
    for run in runs:
        # Analysis can include a request interrupted before its step was recorded.
        # Reconcile per trial, retaining resource attribution from measured steps.
        missing = Counter((run.get("analysis") or {}).get("missingReplies", []))
        for step in run["steps"]:
            groups[step["operation"], step.get("resource"), step["sendOnly"]].append(step)
            if not step["sendOnly"] and step["outcome"] in MISSING_RESPONSE:
                missing[step["operation"]] -= 1
        for operation in missing.elements():
            groups[operation, None, False].append({"outcome": "MISSING_REPLY"})
    stats = []
    for (operation, resource, send_only), steps in groups.items():
        outcomes = Counter(s["outcome"] for s in steps)
        row = dict(operation=operation, resource=resource, sendOnly=send_only,
                   count=len(steps), outcomes=outcomes, variable=len(outcomes) > 1)
        if not send_only:
            row["missingResponses"] = sum(outcomes[key] for key in MISSING_RESPONSE)
            row["notSent"] = outcomes["NOT_SENT"]
            times = [s["elapsedMs"] for s in steps if s["outcome"] not in NO_REPLY and s.get("elapsedMs") is not None]
            row["replyMs"] = (dict(count=len(times), min=min(times), median=median(times), max=max(times))
                              if times else None)
        stats.append(row)
    return stats


def mode_stats(runs, observation_keys, patterns):
    stats = dict(count=len(runs), numbers=[r["number"] for r in runs], steps=step_stats(runs))
    stats["runStatus"] = [run_status(run) for run in runs]  # Parallel to numbers, including repeated numbers.
    stats["refreshStatus"] = [refresh_status(run) for run in runs]
    stats["launchSource"] = [run.get("launchSource") for run in runs]
    stats["unconfirmedWrites"] = Counter()
    for run in runs:
        stats["unconfirmedWrites"].update((run.get("analysis") or {}).get("unconfirmedWrites", {}))
    variable = []
    for key in ("amPhase", "rhmiPhase", "endReason"):
        stats[key] = Counter(r.get(key) or "UNKNOWN" for r in runs)
        if len(stats[key]) > 1:
            variable.append(key)
    stats["observations"] = {}
    for key in observation_keys:
        counts = Counter(r["observations"].get(key) for r in runs)
        stats["observations"][key] = {"true": counts[True], "false": counts[False], "unknown": counts[None]}
        if counts[True] and counts[False]:
            variable.append("observations." + key)
    if any(row["variable"] for row in stats["steps"]):
        variable.append("steps")
    # Pattern numbers are shared across modes for this input group only.
    frequencies = Counter()
    for run in runs:
        if run.get("droppedEvents"):
            frequencies["TRUNCATED"] += 1
        elif events := timeline(run):
            pattern = patterns.setdefault(events, str(len(patterns) + 1))
            frequencies[pattern] += 1
        else:
            frequencies["UNAVAILABLE"] += 1
    if sum(key.isdigit() for key in frequencies) > 1:
        variable.append("interactions")
    stats["interactionPatterns"] = frequencies
    stats["variable"] = variable
    return stats


def summarize_group(runs, modes=MODES):
    keys = sorted({key for run in runs for key in run["observations"]})
    group = {"inputs": {key: runs[0].get(key) for key in SETTINGS}}
    patterns = {}
    for mode in modes:
        group[mode] = mode_stats([r for r in runs if r["launch"] == mode], keys, patterns)
    group["interactionPatterns"] = {}
    for events, number in patterns.items():
        details = {"eventCount": len(events)}
        if number != "1":
            details["firstDifferenceFrom1"] = first_difference(next(iter(patterns)), events)
        group["interactionPatterns"][number] = details
    return group


def grouped_runs(runs):
    groups = defaultdict(lambda: defaultdict(list))
    for run in runs:
        # Resource hashes form a map; insertion order is not an input.
        key = json.dumps([run.get(k) for k in SETTINGS], sort_keys=True)
        groups[run["profile"]][key].append(run)
    return groups


def compare_reports(reports, include_normal=False):
    runs = distinct_runs(reports, include_normal)
    groups = grouped_runs(run for run in runs if run["launch"] in MODES)
    profiles = {}
    for name, pair in sorted(latest_pairs(runs).items()):
        profiles[name] = compare(pair)
        profiles[name]["groups"] = [summarize_group(group) for group in groups[name].values()]
    result = {"order": list(MODES), "profiles": profiles}
    if include_normal:
        # Independent inputs, observations and pattern IDs; no implied peer or parity.
        normal = grouped_runs(run for run in runs if run["launch"] == "NORMAL")
        result["normal"] = {
            name: {"groups": [summarize_group(group, ("NORMAL",)) for group in inputs.values()]}
            for name, inputs in sorted(normal.items())
        }
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--include-normal", action="store_true",
                        help="Summarize NORMAL launches separately under 'normal', never as F20 or simulator peers")
    parser.add_argument("reports", type=Path, nargs="+", help="Combined JSON exports from one or both devices")
    args = parser.parse_args()
    try:
        reports = (json.loads(path.read_text(encoding="utf-8")) for path in args.reports)
        result = compare_reports(reports, include_normal=args.include_normal)
    except (OSError, ValueError, KeyError, TypeError, AttributeError) as error:
        parser.error(f"invalid field report: {error}")
    print(json.dumps(result, indent=2, ensure_ascii=False))


if __name__ == "__main__":
    main()
