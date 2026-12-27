from __future__ import annotations

from typing import Any


def probe_state23_imageid(model_id: int, image_id: int, state_id: int = 23) -> dict[str, Any]:
    """Built-in probe: READY → set state → IMAGEID on toolbar imageIdModel."""
    exp_id = f"EXP-STATE23-IMAGEID-{model_id}-{image_id}"
    return {
        "id": exp_id,
        "profile": "id5-basic-lab",
        "photo_required": f"Verify visible HU icon for model {model_id} (IMAGEID {image_id}) in state {state_id}.",
        "auto_before_after": True,
        "trace_diff": False,
        "preconditions": [
            {"field": "rhmiPhase", "eq": "READY"},
            {"field": "menuProfileId", "eq": "id5-basic-lab"},
        ],
        "steps": [
            {"command": "capture_diagnose", "label": "before"},
            {"command": "rhmi_set_state", "handle": "$handle", "stateId": str(state_id)},
            {
                "command": "wait",
                "wait_until": {
                    "kind": "trace_contains",
                    "contains": "rhmi_setState",
                    "timeout_s": 10,
                },
            },
            {"command": "raw_etch_imageid", "modelId": model_id, "imageId": image_id},
            {
                "command": "wait",
                "wait_until": {"kind": "last_command_ok", "timeout_s": 15},
            },
            {"command": "lab_logs_snapshot"},
            {"command": "capture_diagnose", "label": "after"},
        ],
        "assertions": [
            {"last_command_ok": True},
            {"trace_contains": {"operation": "rhmi_setData"}},
            {"menu_log_not_contains": "HU_EXCEPTION"},
        ],
        "classification": {
            "MEASURED": [
                f"state {state_id} requested via rhmi_set_state",
                f"IMAGEID {image_id} sent for model {model_id}",
            ],
            "UNKNOWN": ["whether HU rendered the icon visibly"],
        },
    }


PROBE_CATALOG: dict[str, Any] = {
    "state23-imageid": probe_state23_imageid,
}


def build_probe(name: str, args: list[str]) -> dict[str, Any]:
    key = name.lower().replace("_", "-")
    if key not in PROBE_CATALOG:
        raise KeyError(f"unknown probe {name!r}; known: {', '.join(PROBE_CATALOG)}")
    factory = PROBE_CATALOG[key]
    if key == "state23-imageid":
        if len(args) < 2:
            raise ValueError("usage: state23-imageid <modelId> <imageId> [stateId]")
        model = int(args[0])
        image = int(args[1])
        state = int(args[2]) if len(args) > 2 else 23
        return factory(model, image, state)
    return factory(*args)