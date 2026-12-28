from __future__ import annotations

from enum import Enum


class SessionState(str, Enum):
    SESSION_STARTING = "SESSION_STARTING"
    CONNECTED = "CONNECTED"
    READING_RESEARCH_STATE = "READING_RESEARCH_STATE"
    MISSION_SELECTED = "MISSION_SELECTED"
    PREPARING = "PREPARING"
    EXECUTING = "EXECUTING"
    WAITING_FOR_OPERATOR = "WAITING_FOR_OPERATOR"
    WAITING_FOR_HU_OBSERVATION = "WAITING_FOR_HU_OBSERVATION"
    CLASSIFYING = "CLASSIFYING"
    EVIDENCE_COMMIT = "EVIDENCE_COMMIT"
    CAPABILITY_UPDATE_PROPOSED = "CAPABILITY_UPDATE_PROPOSED"
    MISSION_COMPLETE = "MISSION_COMPLETE"
    NEXT_MISSION = "NEXT_MISSION"
    PAUSED = "PAUSED"
    RESUME_REVIEW_REQUIRED = "RESUME_REVIEW_REQUIRED"
    CHANNEL_LOST = "CHANNEL_LOST"
    RECONNECTING = "RECONNECTING"
    ABORTED = "ABORTED"
    CLOSED = "CLOSED"


class MissionLifecycle(str, Enum):
    PROPOSED = "PROPOSED"
    READY = "READY"
    SELECTED = "SELECTED"
    PREPARING = "PREPARING"
    RUNNING = "RUNNING"
    WAITING_OBSERVATION = "WAITING_OBSERVATION"
    CLASSIFYING = "CLASSIFYING"
    EVIDENCE_READY = "EVIDENCE_READY"
    REVIEW_REQUIRED = "REVIEW_REQUIRED"
    APPLIED = "APPLIED"
    ABORTED = "ABORTED"
    FAILED = "FAILED"
    BLOCKED = "BLOCKED"


class ConnectionState(str, Enum):
    DISCONNECTED = "DISCONNECTED"
    CONNECTING = "CONNECTING"
    AUTHENTICATING = "AUTHENTICATING"
    AUTHENTICATED = "AUTHENTICATED"
    READY = "READY"
    COMMAND_PENDING = "COMMAND_PENDING"
    WAITING_OPERATOR = "WAITING_OPERATOR"
    STREAMING_EVENTS = "STREAMING_EVENTS"
    RECONNECTING = "RECONNECTING"
    DEGRADED = "DEGRADED"
    CLOSED = "CLOSED"


SESSION_TRANSITIONS: dict[SessionState, set[SessionState]] = {
    SessionState.SESSION_STARTING: {
        SessionState.READING_RESEARCH_STATE,
        SessionState.CONNECTED,
        SessionState.ABORTED,
        SessionState.CLOSED,
    },
    SessionState.READING_RESEARCH_STATE: {
        SessionState.MISSION_SELECTED,
        SessionState.ABORTED,
        SessionState.PAUSED,
    },
    SessionState.MISSION_SELECTED: {SessionState.PREPARING, SessionState.ABORTED},
    SessionState.PREPARING: {SessionState.EXECUTING, SessionState.ABORTED},
    SessionState.EXECUTING: {
        SessionState.WAITING_FOR_OPERATOR,
        SessionState.WAITING_FOR_HU_OBSERVATION,
        SessionState.CLASSIFYING,
        SessionState.CHANNEL_LOST,
        SessionState.ABORTED,
    },
    SessionState.WAITING_FOR_OPERATOR: {
        SessionState.EXECUTING,
        SessionState.WAITING_FOR_HU_OBSERVATION,
        SessionState.CLASSIFYING,
        SessionState.CHANNEL_LOST,
        SessionState.ABORTED,
    },
    SessionState.WAITING_FOR_HU_OBSERVATION: {
        SessionState.CLASSIFYING,
        SessionState.CHANNEL_LOST,
        SessionState.ABORTED,
    },
    SessionState.CLASSIFYING: {SessionState.EVIDENCE_COMMIT, SessionState.ABORTED},
    SessionState.EVIDENCE_COMMIT: {SessionState.CAPABILITY_UPDATE_PROPOSED},
    SessionState.CAPABILITY_UPDATE_PROPOSED: {SessionState.MISSION_COMPLETE},
    SessionState.MISSION_COMPLETE: {SessionState.NEXT_MISSION, SessionState.CLOSED},
    SessionState.NEXT_MISSION: {SessionState.MISSION_SELECTED, SessionState.CLOSED, SessionState.PAUSED},
    SessionState.CHANNEL_LOST: {SessionState.RECONNECTING, SessionState.RESUME_REVIEW_REQUIRED, SessionState.ABORTED},
    SessionState.RECONNECTING: {SessionState.CONNECTED, SessionState.RESUME_REVIEW_REQUIRED, SessionState.ABORTED},
    SessionState.PAUSED: {SessionState.EXECUTING, SessionState.MISSION_SELECTED, SessionState.ABORTED},
    SessionState.RESUME_REVIEW_REQUIRED: {SessionState.ABORTED, SessionState.PAUSED},
    SessionState.CONNECTED: {SessionState.READING_RESEARCH_STATE, SessionState.ABORTED},
    SessionState.ABORTED: {SessionState.CLOSED},
}


def assert_session_transition(from_state: SessionState, to_state: SessionState) -> None:
    allowed = SESSION_TRANSITIONS.get(from_state, set())
    if to_state not in allowed and from_state != to_state:
        raise ValueError(f"invalid session transition {from_state.value} -> {to_state.value}")


def transition_session(current: SessionState, target: SessionState, *, strict: bool = False) -> SessionState:
    if strict:
        assert_session_transition(current, target)
    return target