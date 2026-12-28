from __future__ import annotations

import argparse
import json
import os
import sys
from pathlib import Path

from .planner import list_registry_status, list_skipped_reasons, plan_next
from .research_session import format_leglos_summary, load_mission_spec
from .research_state import load_state
from .session_engine import SessionEngine
from .session_persist import get_active_session_id, load_session_doc
from .states import SessionState


def _engine_from_args(args: argparse.Namespace) -> SessionEngine:
    token = args.token if args.token is not None else ""
    dry = bool(getattr(args, "dry_run", False))
    return SessionEngine(
        args.host,
        args.port,
        token,
        session_id=getattr(args, "session_id", None),
        dry_run=dry,
        human_timeout_s=args.human_timeout,
        out_root=args.out,
        apply_state=args.apply_state,
        apply_capability_map=args.apply_capability_map,
    )


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="RHMI Research Session Engine (host)")
    parser.add_argument("--host", default=os.environ.get("RHMI_DEBUG_HOST", "127.0.0.1"))
    parser.add_argument("--port", type=int, default=int(os.environ.get("RHMI_DEBUG_PORT", "18765")))
    parser.add_argument("--token", default=os.environ.get("RHMI_DEBUG_TOKEN"))
    parser.add_argument("--out", type=Path, default=None)
    parser.add_argument("--human-timeout", type=float, default=600.0)
    parser.add_argument("--apply-state", action="store_true")
    parser.add_argument("--apply-capability-map", action="store_true")
    sub = parser.add_subparsers(dest="cmd", required=True)

    p_start = sub.add_parser("start", help="Open session + TCP (or fake in dry-run)")
    p_start.add_argument("--dry-run", action="store_true")

    sub.add_parser("status", help="Session + planner snapshot (no new TCP)")

    p_leg = sub.add_parser("leg-los", help="Connect, plan, run next mission(s)")
    p_leg.add_argument("--max-missions", type=int, default=1)
    p_leg.add_argument("--dry-run", action="store_true", help="Fake debug channel + auto operator JA")

    sub.add_parser("pause", help="Pause current session")
    sub.add_parser("resume", help="Resume paused session")
    sub.add_parser("abort", help="Abort current session")
    sub.add_parser("current", help="Show active session document")
    sub.add_parser("missions", help="List registry mission statuses")

    p_plan = sub.add_parser("dry-run-plan", help="Planner + step preview only")
    p_plan.add_argument("--json", action="store_true")

    p_auto = sub.add_parser(
        "automatisch-messen",
        aliases=["auto-measure"],
        help="Autonomous wire-only field measurement (skips human checkpoints)",
    )
    p_auto.add_argument("--dry-run", action="store_true")
    p_auto.add_argument("--max-missions", type=int, default=24)
    p_auto.add_argument("--max-commands", type=int, default=120)
    p_auto.add_argument("--max-duration-min", type=float, default=90.0)

    args = parser.parse_args(argv)

    if args.cmd == "missions":
        for row in list_registry_status():
            print(f"{row['status']:10} {row['missionId']}")
        return 0

    if args.cmd == "status":
        sid = get_active_session_id()
        decision = plan_next()
        print(f"activeSession: {sid or '-'}")
        if decision:
            print(f"plannerNext: {decision.selected.mission_id}")
            for r in decision.reasons:
                print(f"  reason: {r}")
        else:
            print("plannerNext: (none)")
            for line in list_skipped_reasons():
                print(f"  skip: {line}")
        if sid:
            doc = load_session_doc(sid)
            if doc:
                print(json.dumps(doc, indent=2))
        return 0

    if args.cmd == "current":
        sid = get_active_session_id()
        if not sid:
            print("No active session.")
            return 1
        doc = load_session_doc(sid)
        print(json.dumps(doc or {}, indent=2))
        return 0

    eng = _engine_from_args(args)

    if args.cmd == "dry-run-plan":
        eng.dry_run = True
        eng.start()
        decision = eng.dry_run_plan()
        if args.json and decision:
            print(json.dumps(decision.to_dict(), indent=2))
        elif decision:
            print(f"SELECT {decision.selected.mission_id}")
            for r in decision.reasons:
                print(f"  {r}")
        else:
            print("No mission selected.")
            return 1
        return 0

    if args.cmd == "start":
        if getattr(args, "dry_run", False):
            eng.dry_run = True
        sid = eng.start()
        print(f"SESSION {sid}")
        print(json.dumps(eng.status(), indent=2))
        if not getattr(args, "dry_run", False):
            print("(connection open — use leg-los or pause/abort)")
        else:
            eng.close()
        return 0

    if args.cmd == "leg-los":
        if getattr(args, "dry_run", False):
            eng.dry_run = True
        try:
            pairs = eng.leg_los(max_missions=args.max_missions)
        except RuntimeError as exc:
            print(str(exc), file=sys.stderr)
            return 3
        if not pairs:
            print("Leg los: keine ausführbare Mission.", file=sys.stderr)
            return 2
        rc = 0
        for decision, ev in pairs:
            bundle = eng.out_root / f"mission-{ev.mission_id.replace('/', '-')}"
            print(format_leglos_summary(decision.selected, ev, bundle))
            print(f"Session: {eng.session_id}")
            if ev.classification not in ("MEASURED", "UNKNOWN"):
                rc = 1
        if not getattr(args, "dry_run", False):
            eng.close()
        return rc

    if args.cmd == "pause":
        sid = get_active_session_id()
        if not sid:
            print("No active session.", file=sys.stderr)
            return 1
        eng.session_id = sid
        eng.doc = load_session_doc(sid) or eng.doc
        eng.pause()
        print(f"Paused {sid}")
        return 0

    if args.cmd == "resume":
        sid = get_active_session_id()
        if not sid:
            print("No active session.", file=sys.stderr)
            return 1
        doc = load_session_doc(sid) or {}
        if doc.get("sessionState") == SessionState.RESUME_REVIEW_REQUIRED.value:
            print("RESUME_REVIEW_REQUIRED — delivery state ambiguous; inspect session bundle.", file=sys.stderr)
            return 4
        eng.session_id = sid
        eng.doc = doc
        try:
            eng.resume()
        except RuntimeError as exc:
            print(str(exc), file=sys.stderr)
            return 4
        print(f"Resumed {sid} at {eng.doc.get('sessionState')}")
        return 0

    if args.cmd in ("automatisch-messen", "auto-measure"):
        from .autonomous_measure import AutonomousMeasurementRun, MeasurementBudget

        if getattr(args, "dry_run", False):
            eng.dry_run = True
            eng.autonomous = True
        budget = MeasurementBudget(
            max_missions=args.max_missions,
            max_commands=args.max_commands,
            max_duration_s=args.max_duration_min * 60.0,
        )
        run = AutonomousMeasurementRun(eng, budget=budget)
        try:
            summary = run.run()
        except (OSError, ConnectionError) as exc:
            print(f"[AUTO] FAILED connect: {exc}", file=sys.stderr)
            return 3
        print(json.dumps(summary, indent=2))
        return 0 if not summary.get("errors") else 1

    if args.cmd == "abort":
        sid = get_active_session_id()
        if sid:
            eng.session_id = sid
            eng.doc = load_session_doc(sid) or eng.doc
        eng.abort()
        eng.close()
        print(f"Aborted {eng.session_id}")
        return 0

    return 2


if __name__ == "__main__":
    raise SystemExit(main())