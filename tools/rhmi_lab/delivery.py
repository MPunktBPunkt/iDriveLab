from __future__ import annotations

from enum import Enum


class DeliveryStatus(str, Enum):
    NOT_SENT = "NOT_SENT"
    SENT_CONFIRMED = "SENT_CONFIRMED"
    RESULT_RECEIVED = "RESULT_RECEIVED"
    DELIVERY_UNKNOWN = "DELIVERY_UNKNOWN"
    FAILED = "FAILED"