from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

from .capture import default_inbox
from .client import RhmiDebugClient
from .context import LabContext
from .probes import build_probe
from .runner import run_experiment, run_sweep
from .trace_diff import compare_trace_lists


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="RHMI Lab Executor (host-side experiment runner)")
    parser.add_argument("--host", default="127.0.0.1")
    parser.add_argument("--port", type=int, default=18765)
    parser.add_argument("--token", default=None, help="or RHMI_DEBUG_TOKEN env")
    parser.add_argument("--out", type=Path, default=None, help="inbox root (default ~/idrive-lab/inbox/basic-debug-probes)")
    sub = parser.add_subparsers(dest="cmd", required=True)

    p_run = sub.add_parser("run", help="run experiment JSON/YAML file")
    p_run.add_argument("spec", type=Path)

    p_probe = sub.add_parser("probe", help="run built-in probe")
    p_probe.add_argument("name")
    p_probe.add_argument("args", nargs="*")

    p_diff = sub.add_parser("trace-diff", help="diff two rhmi-trace.jsonl files")
    p_diff.add_argument("baseline", type=Path)
    p_diff.add_argument("test", type=Path)

    args = parser.parse_args(argv)
    token = args.token or __import__("os").environ.get("RHMI_DEBUG_TOKEN")
    if args.cmd in ("run", "probe") and not token:
        print("Set --token or RHMI_DEBUG_TOKEN", file=sys.stderr)
        return 2

    if args.cmd == "trace-diff":
        def load_trace(p: Path) -> list[dict]:
            out = []
            for line in p.read_text().splitlines():
                if line.strip():
                    out.append(json.loads(line))
            return out

        diff = compare_trace_lists(load_trace(args.baseline), load_trace(args.test))
        print(json.dumps(diff, indent=2))
        return 0

    client = RhmiDebugClient(args.host, args.port, token)
    ctx = LabContext(client=client)
    try:
        client.connect()
        out_root = args.out or default_inbox()
        if args.cmd == "run":
            text = args.spec.read_text()
            if args.spec.suffix in (".yaml", ".yml"):
                try:
                    import yaml  # type: ignore
                except ImportError:
                    print("PyYAML required for YAML specs: pip install pyyaml", file=sys.stderr)
                    return 2
                spec = yaml.safe_load(text)
            else:
                spec = json.loads(text)
            if spec.get("sweep"):
                caps = run_sweep(ctx, spec["sweep"], out_root)
                for c in caps:
                    print(f"{c.result}\t{c.experiment_id}\t{c.write_bundle(out_root)}")
                return 0 if all(c.result == "PASS" for c in caps) else 1
            cap = run_experiment(ctx, spec, out_root)
        else:
            spec = build_probe(args.name, args.args)
            cap = run_experiment(ctx, spec, out_root)
        bundle = cap.write_bundle(out_root)
        print(f"RESULT: {cap.result}")
        if cap.fail_reason:
            print(f"Reason: {cap.fail_reason}")
        if cap.photo_required:
            print(f"PHOTO_REQUIRED: {cap.photo_required}")
        print(f"Bundle: {bundle}")
        return 0 if cap.result == "PASS" else 1
    finally:
        client.close()


if __name__ == "__main__":
    raise SystemExit(main())