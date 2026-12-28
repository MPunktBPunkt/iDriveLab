from __future__ import annotations

from typing import Any

VALID_EVIDENCE_STATUSES = frozenset({"FACT", "MEASURED", "INFERENCE", "UNKNOWN", "REJECTED"})

OUTCOME_BOTH_CONFIRMED = "BOTH_CONFIRMED"
OUTCOME_HU_REJECTED = "HU_REJECTED"
OUTCOME_WIRE_CONFIRMED = "WIRE_CONFIRMED"
OUTCOME_WIRE_FAILED = "WIRE_FAILED"
OUTCOME_INCONCLUSIVE = "INCONCLUSIVE"
OUTCOME_ABORTED = "ABORTED"
OUTCOME_HUMAN_REQUIRED = "HUMAN_REQUIRED"
OUTCOME_HU_VISIBLE_UNKNOWN = "HU_VISIBLE_UNKNOWN"
OUTCOME_HU_EVENT_CONFIRMED = "HU_EVENT_CONFIRMED"


def derive_outcome(
    *,
    wire_ok: bool,
    human: str,
    stop_reason: str | None,
    requires_human: bool,
) -> tuple[str, str]:
    """Return (outcome_label, short_note). Never maps wire-only success to HU confirmation."""
    if stop_reason in ("operator_abort",) or human == "BEENDEN":
        return OUTCOME_ABORTED, "operator ended mission"
    if stop_reason in ("preconditions_failed",):
        return OUTCOME_WIRE_FAILED, stop_reason
    if stop_reason in ("human_timeout", "stale_instruction"):
        return OUTCOME_INCONCLUSIVE, stop_reason or "inconclusive"
    if not wire_ok:
        return OUTCOME_WIRE_FAILED, "one or more wire steps failed"
    if requires_human:
        if human == "JA":
            return OUTCOME_BOTH_CONFIRMED, "wire ok and operator confirms visible HU change"
        if human == "NEIN":
            return OUTCOME_HU_REJECTED, "wire ok but operator reports no visible change"
        if human == "KOMMENTAR":
            return OUTCOME_INCONCLUSIVE, "wire ok; human comment requires manual review"
        return OUTCOME_INCONCLUSIVE, "wire ok without definitive human JA/NEIN"
    return OUTCOME_WIRE_CONFIRMED, "wire steps ok (no human checkpoint required)"


def derive_autonomous_outcome(
    *,
    wire_ok: bool,
    human: str,
    stop_reason: str | None,
    requires_human: bool,
    human_deferred: bool,
    hu_event_seen: bool = False,
) -> tuple[str, str]:
    """Autonomous field mode: never wait for operator; wire ≠ visible."""
    if stop_reason in ("operator_abort",) or human == "BEENDEN":
        return OUTCOME_ABORTED, "operator ended mission"
    if stop_reason in ("preconditions_failed",):
        return OUTCOME_WIRE_FAILED, stop_reason
    if not wire_ok:
        return OUTCOME_WIRE_FAILED, "one or more wire steps failed"
    if hu_event_seen and wire_ok:
        if human_deferred or (requires_human and not human):
            return (
                OUTCOME_HU_EVENT_CONFIRMED,
                "wire ok with RHMI trace events; HU visibility not remotely observed",
            )
    if human_deferred or (requires_human and not human):
        return (
            OUTCOME_HU_VISIBLE_UNKNOWN,
            "wire confirmed; actual HU rendering requires human observation (queued)",
        )
    return derive_outcome(
        wire_ok=wire_ok,
        human=human,
        stop_reason=stop_reason,
        requires_human=requires_human,
    )


def capability_status_for_outcome(outcome: str) -> str | None:
    """Evidence status for capability map updates. None = do not auto-update."""
    if outcome == OUTCOME_BOTH_CONFIRMED:
        return "MEASURED"
    if outcome == OUTCOME_HU_REJECTED:
        return "REJECTED"
    if outcome == OUTCOME_WIRE_FAILED:
        return "UNKNOWN"
    if outcome in (OUTCOME_HU_VISIBLE_UNKNOWN, OUTCOME_HUMAN_REQUIRED):
        return None
    if outcome == OUTCOME_HU_EVENT_CONFIRMED:
        return "INFERENCE"
    return None


def legacy_classification_label(outcome: str, evidence_status: str | None) -> str:
    if outcome == OUTCOME_ABORTED:
        return "ABORTED"
    if evidence_status == "MEASURED":
        return "MEASURED"
    if outcome == OUTCOME_WIRE_FAILED:
        return "FAIL"
    return "UNKNOWN"


def interpret_operator_answer(response: str, *, expects_visibility: bool) -> str:
    """Normalize operator button to observation class."""
    r = response.strip().upper()
    if r in ("JA", "NEIN", "KOMMENTAR", "BEENDEN", "NÄCHSTES", "NACHSTES", "ZURÜCK", "ZURUCK", "ERLEDIGT"):
        return r.replace("NACHSTES", "NÄCHSTES").replace("ZURUCK", "ZURÜCK")
    return "INCONCLUSIVE"


def human_observation_for_checkpoint(response: str, comment: str) -> dict[str, Any]:
    return {
        "source": "human",
        "answer": response,
        "comment": comment,
        "visibility_answer": response if response in ("JA", "NEIN") else None,
    }


def rule_must_not_promote_wire_only(rule: dict[str, Any], human: str) -> bool:
    """True if rule would incorrectly mark MEASURED without human JA."""
    when = rule.get("when") or {}
    if when.get("human") not in (None, "JA", ""):
        return False
    return str(rule.get("result")) == "MEASURED" and when.get("wire_ok") is True and not human