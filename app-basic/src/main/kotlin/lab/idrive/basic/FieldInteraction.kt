package lab.idrive.basic

import lab.idrive.domain.BasicFieldEvent
import lab.idrive.domain.BasicFieldInteraction
import lab.idrive.protocol.etch.menuReplyOutcome

/** One instance per recorder. Only the client knows whether an incoming action addressed us. */
internal class FieldInteraction {
    var latest = BasicFieldInteraction()
        private set

    private var focusHandle: Int? = null

    fun accept(row: BasicFieldEvent, profile: String): BasicFieldEvent {
        val handle = row.fields["handle"]?.toIntOrNull()
        val action = row.fields["actionId"]?.toIntOrNull()
        val request = row.requestId
        when (row.direction) {
            "LOCAL" -> when (row.operation) {
                "ACTION_ACCEPTED" -> if (profile == BasicRhmiCatalog.PROFILE_VEHICLE &&
                    handle != null && handle == focusHandle &&
                    action == VEHICLE_REFRESH_ACTION && latest.focusSent
                ) {
                    latest = latest.copy(
                        actionSequence = row.sequence, handle = handle, actionId = action,
                        ackRequestId = null, ackSent = false, ackReply = null,
                    )
                }
                "rhmi_triggerEvent" -> if (request != null && request == latest.focusRequestId) {
                    latest = latest.copy(focusSent = row.fields["outcome"] == "SENT")
                }
                "rhmi_ackActionEvent" -> if (row.fields["outcome"] == "SENT") {
                    latest = latest.copy(
                        ackSent = true,
                        actionId = action ?: latest.actionId,
                        handle = handle ?: latest.handle,
                        ackRequestId = request ?: latest.ackRequestId,
                    )
                }
            }
            "TX" -> when (row.operation) {
                "rhmi_triggerEvent" -> {
                    focusHandle = handle
                    latest = BasicFieldInteraction(focusRequestId = request)
                }
                "rhmi_ackActionEvent" -> {
                    val sequence = latest.actionSequence ?: return row
                    if (request != null && latest.ackRequestId == null && handle == latest.handle &&
                        action == latest.actionId && row.fields["success"] == "true" && sequence < row.sequence
                    ) {
                        latest = latest.copy(ackRequestId = request)
                        return row.copy(fields = row.fields + ("actionSequence" to sequence.toString()))
                    }
                }
            }
            "RX" -> {
                if (row.operation == "rhmi_onActionEvent" && action != null) {
                    latest = latest.copy(actionId = action, handle = handle ?: latest.handle)
                }
                if (request != null && row.correlation == "BY_ID") {
                // A fast HU can reply before the local SENT event. Record the two facts independently.
                val outcome = when (row.operation) {
                    "ServiceException", "SecurityException" -> "HU_EXCEPTION"
                    else -> menuReplyOutcome(row.fields, expectHandle = false).name
                }
                // FieldTrace already matched the method and ID (exceptions only carry the ID).
                when (request) {
                    latest.focusRequestId -> latest = latest.copy(focusReply = outcome)
                    latest.ackRequestId -> latest = latest.copy(ackReply = outcome)
                }
                }
            }
        }
        return row
    }
}
