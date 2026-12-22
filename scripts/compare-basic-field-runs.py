#!/usr/bin/env python3
"""Compare the latest F20 and iDriveSim attempts per profile, without treating latency as a verdict."""
import argparse
import json
from pathlib import Path


def latest(reports):
    pairs = {}
    timestamps = {}
    for report in reports:
        if report["schema"] != "idrive.basic.field-runs.v1":
            raise ValueError("unsupported field-run schema")
        for run in report["runs"]:
            launch = run["launch"]
            if launch == "NORMAL":
                continue  # Normal myBMW routing is not evidence of an F20 field launch.
            if launch not in ("F20", "SIMULATOR"):
                raise ValueError("unknown launch mode")
            pair = pairs.setdefault(run["profile"], {})
            key = (run["startedAtMs"], run["number"], report.get("exportedAtMs") or 0)
            slot = (run["profile"], launch)
            if launch not in pair or key > timestamps[slot]:
                pair[launch] = run
                timestamps[slot] = key
    return pairs


def compare(pair):
    modes = ("F20", "SIMULATOR")
    result = {"comments": [pair.get(mode, {}).get("comment") for mode in modes],
              "errors": [pair.get(mode, {}).get("errors") for mode in modes]}
    if "F20" not in pair or "SIMULATOR" not in pair:
        return dict(result, status="MISSING_PEER", available=sorted(pair))
    car, sim = pair["F20"], pair["SIMULATOR"]
    result.update(F20=car["number"], SIMULATOR=sim["number"])
    settings = ("version", "category", "iconSha256", "resourceSha256", "focusEventId", "stateId", "labelModelId")
    changed = [k for k in settings if car.get(k) != sim.get(k)]
    if changed:
        return dict(result, status="DIFFERENT_INPUTS", changed=changed)

    def bootstrap(run):
        return [(s["operation"], s.get("resource"), s["outcome"]) for s in run["steps"] if not s["sendOnly"]]

    def complete(run):
        return run["amPhase"] == "FAILED" or (
            run["amPhase"] == "REGISTERED" and
            (not run["resourceSha256"] or run["rhmiPhase"] in ("READY", "FAILED"))
        )

    differences = {}
    for key in ("amPhase", "rhmiPhase", "failure"):
        if car.get(key) != sim.get(key):
            differences[key] = [car.get(key), sim.get(key)]
    if bootstrap(car) != bootstrap(sim):
        differences["bootstrap"] = [bootstrap(car), bootstrap(sim)]
    if not (complete(car) and complete(sim)):
        result["status"] = "INCOMPLETE"
    else:
        result["status"] = "DIFFERENT_PROTOCOL" if differences else "SAME_PROTOCOL"
    result["differences"] = differences
    result["presses"] = [car["presses"], sim["presses"]]
    # Unknown and negative observations must never be conflated.
    keys = sorted(car["observations"].keys() | sim["observations"].keys())
    result["observations"] = {key: [run["observations"].get(key) for run in (car, sim)] for key in keys}
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("reports", type=Path, nargs="+", help="Combined JSON exports from one or both devices")
    args = parser.parse_args()
    try:
        pairs = latest(json.loads(path.read_text(encoding="utf-8")) for path in args.reports)
        result = {name: compare(pair) for name, pair in sorted(pairs.items())}
    except (OSError, ValueError, KeyError, TypeError, AttributeError) as error:
        parser.error(f"invalid field report: {error}")
    print(json.dumps({"order": ["F20", "SIMULATOR"], "profiles": result}, indent=2, ensure_ascii=False))


if __name__ == "__main__":
    main()
