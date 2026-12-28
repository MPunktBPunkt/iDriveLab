from __future__ import annotations

import argparse
import os
import sys
from pathlib import Path

from .capability_map import load_capability_map, unknown_capabilities
from .planner import list_skipped_reasons, select_next_mission
from .research_session import ResearchSession, format_leglos_summary, load_mission_spec
from .research_state import load_state


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="RHMI Research Mission (single debug TCP session)")
    parser.add_argument("--host", default=os.environ.get("RHMI_DEBUG_HOST", "127.0.0.1"))
    parser.add_argument("--port", type=int, default=int(os.environ.get("RHMI_DEBUG_PORT", "18765")))
    parser.add_argument(
        "--token",
        default=os.environ.get("RHMI_DEBUG_TOKEN"),
        help="Lab often '-' when token not required",
    )
    parser.add_argument("--out", type=Path, default=None)
    parser.add_argument(
        "--apply-state",
        action="store_true",
        help="Write research-state.json/yaml after mission (completed_missions only)",
    )
    parser.add_argument(
        "--apply-capability-map",
        action="store_true",
        help="Apply capability-update-proposed to capability-map (default: propose only)",
    )
    parser.add_argument("--human-timeout", type=float, default=600.0)
    sub = parser.add_subparsers(dest="cmd", required=True)

    sub.add_parser("plan", help="Show next planned mission (no TCP)")

    p_run = sub.add_parser("run", help="Run one mission JSON/YAML file")
    p_run.add_argument("mission", type=Path)

    p_leg = sub.add_parser("leglos", help="Plan + run next mission from research-state.yaml")
    p_leg.add_argument("--dry-run", action="store_true")

    args = parser.parse_args(argv)

    if args.cmd == "plan":
        state = load_state()
        planned = select_next_mission(state)
        if not planned:
            print("No runnable mission.")
            for line in list_skipped_reasons(state):
                print(f"  skip: {line}")
            for q in state.get("open_questions") or []:
                if q.get("status") == "OPEN" and not any(
                    m.get("openQuestionId") == q.get("id")
                    for m in (__import__("json").loads(
                        (Path(__file__).parent / "missions" / "registry.json").read_text()
                    ).get("missions") or [])
                ):
                    print(f"  open without template: {q.get('id')}")
            return 1
        print(f"NEXT {planned.mission_id}")
        print(f"  question: {planned.question}")
        print(f"  file: {planned.mission_path}")
        print(f"  reason: {planned.reason}")
        try:
            cmap = load_capability_map()
            n_unk = len(unknown_capabilities(cmap))
            print(f"  capability_map: {n_unk} UNKNOWN entries")
        except OSError:
            pass
        return 0

    token = args.token if args.token is not None else ""
    dry = bool(getattr(args, "dry_run", False))
    session = ResearchSession(
        args.host,
        args.port,
        token,
        human_timeout_s=args.human_timeout,
        out_root=args.out,
        apply_state=args.apply_state,
        apply_capability_map=args.apply_capability_map,
        dry_run=dry,
    )

    if args.cmd == "run":
        if not args.mission.is_file():
            print(f"Missing mission file: {args.mission}", file=sys.stderr)
            return 2
        load_mission_spec(args.mission)  # validate early
        ev = session.run_mission_file(args.mission)
        bundle = session.out_root / f"mission-{ev.mission_id.replace('/', '-')}"
        print(f"RESULT: {ev.classification}")
        if ev.stop_reason:
            print(f"Stop: {ev.stop_reason}")
        print(f"Bundle: {bundle}")
        return 0 if ev.classification in ("MEASURED", "UNKNOWN") else 1

    if args.cmd == "leglos":
        state = load_state()
        planned = select_next_mission(state)
        if not planned:
            print("Leg los: keine Mission mit Template für offene Fragen.", file=sys.stderr)
            return 2
        print(f"LEGLOS → {planned.mission_id} ({planned.reason})")
        ev = session.run_mission_file(planned.mission_path)
        bundle = session.out_root / f"mission-{ev.mission_id.replace('/', '-')}"
        print(format_leglos_summary(planned, ev, bundle))
        return 0 if ev.classification in ("MEASURED", "UNKNOWN") else 1

    return 2


if __name__ == "__main__":
    raise SystemExit(main())