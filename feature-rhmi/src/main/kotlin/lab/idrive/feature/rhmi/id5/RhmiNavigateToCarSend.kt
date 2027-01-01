package lab.idrive.feature.rhmi.id5

import lab.idrive.feature.rhmi.RhmiDebugOp
import lab.idrive.feature.rhmi.RhmiDebugOpResult
import lab.idrive.protocol.etch.RhmiTriggerArg

object RhmiNavigateToCarSend {
    const val PROVENANCE = "NAVI_TAB"

    data class SendResult(
        val ok: Boolean,
        val error: String? = null,
        val setDataOutcome: String? = null,
        val triggerOutcome: String? = null,
        val addressTextLength: Int = 0,
    )

    suspend fun send(
        handle: Int,
        addressText: String,
        execute: suspend (RhmiDebugOp) -> RhmiDebugOpResult,
    ): SendResult {
        if (addressText.isEmpty()) return SendResult(false, "empty_address")
        if (RhmiAddressWire.semicolonCount(addressText) != 9) {
            return SendResult(false, "address_field_count")
        }
        val setData = execute(
            RhmiDebugOp.SetDataString(handle, RhmiAddressWire.MODEL_ID, addressText, PROVENANCE),
        )
        val setOutcome = setData.detail["huOutcome"]
        if (setOutcome != "OK" && !setData.ok) {
            return SendResult(
                false,
                setData.error ?: setOutcome,
                setDataOutcome = setOutcome,
                addressTextLength = addressText.length,
            )
        }
        val trigger = execute(
            RhmiDebugOp.TriggerEvent(
                handle = handle,
                eventId = RhmiAddressWire.NAVIGATE_LINK_EVENT_ID,
                args = mapOf(0 to RhmiTriggerArg.NullArg),
                provenance = PROVENANCE,
            ),
        )
        val triggerOutcome = trigger.detail["huOutcome"]
        val ok = triggerOutcome == "OK" || (triggerOutcome == null && trigger.ok)
        return SendResult(
            ok = ok,
            error = if (ok) null else trigger.error ?: triggerOutcome,
            setDataOutcome = setOutcome ?: if (setData.ok) "SENT" else "NOT_SENT",
            triggerOutcome = triggerOutcome ?: if (trigger.ok) "SENT" else "NOT_SENT",
            addressTextLength = addressText.length,
        )
    }
}