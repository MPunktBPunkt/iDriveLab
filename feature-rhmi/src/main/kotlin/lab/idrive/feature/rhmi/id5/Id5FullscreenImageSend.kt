package lab.idrive.feature.rhmi.id5

import lab.idrive.feature.rhmi.RhmiDebugOp
import lab.idrive.feature.rhmi.RhmiDebugOpResult
import lab.idrive.feature.rhmi.pidrive.PidriveDescriptionIds

/** FS-2/FS-3 mirror tab wire sequence (focus → properties → IMAGEDATA). */
object Id5FullscreenImageSend {
    const val FOCUS_EVENT_ID = 6
    const val DEFAULT_VISIBLE_TIMEOUT_MS = 3_000L

    data class PipelineResult(
        val ok: Boolean,
        val error: String? = null,
        val wireRequestId: Long? = null,
        val failedStep: Step? = null,
        val visibleWaitSkipped: Boolean = false,
    )

    enum class Step { FOCUS_TRIGGER, VISIBLE_WAIT, SET_PROPERTY, SET_DATA }

    suspend fun send(
        handle: Int,
        slot: Id5RaImageSlot,
        jpeg: ByteArray,
        openStateId: Int,
        execute: suspend (RhmiDebugOp) -> RhmiDebugOpResult,
        waitFocusVisible: suspend (stateId: Int, timeoutMs: Long) -> Boolean,
        unsafeWithoutVisible: Boolean,
        provenance: String = "FULLSCREEN_TAB",
        visibleTimeoutMs: Long = DEFAULT_VISIBLE_TIMEOUT_MS,
    ): PipelineResult {
        if (jpeg.isEmpty()) return PipelineResult(false, "empty_payload", failedStep = Step.SET_DATA)

        if (slot.hmiStateId != openStateId) {
            val focus = execute(
                RhmiDebugOp.TriggerEvent(
                    handle = handle,
                    eventId = FOCUS_EVENT_ID,
                    targetStateId = slot.hmiStateId,
                    provenance = provenance,
                ),
            )
            if (!focus.ok) {
                return PipelineResult(false, focus.error, focus.wireRequestId, Step.FOCUS_TRIGGER)
            }
        }

        var visibleSkipped = false
        if (slot.hmiStateId != openStateId || slot != Id5RaImageSlot.CoverState24) {
            val visible = waitFocusVisible(slot.hmiStateId, visibleTimeoutMs)
            if (!visible) {
                if (!unsafeWithoutVisible) {
                    return PipelineResult(
                        false,
                        "focus_visible_timeout",
                        failedStep = Step.VISIBLE_WAIT,
                    )
                }
                visibleSkipped = true
            }
        }

        if (slot.requiresLayoutProperties) {
            val componentId = slot.componentId!!
            val props = listOf(
                9 to slot.layoutWidth.toString(),
                10 to slot.layoutHeight.toString(),
                20 to "0",
                21 to "0",
                3 to "true",
            )
            for ((propertyId, value) in props) {
                val r = execute(
                    RhmiDebugOp.SetProperty(
                        handle = handle,
                        componentId = componentId,
                        propertyId = propertyId,
                        value = value,
                        provenance = provenance,
                    ),
                )
                if (!r.ok) {
                    return PipelineResult(false, r.error, r.wireRequestId, Step.SET_PROPERTY)
                }
            }
        }

        val data = execute(
            RhmiDebugOp.SetDataImage(
                handle = handle,
                modelId = slot.modelId,
                imageJpeg = jpeg,
                provenance = provenance,
            ),
        )
        return if (data.ok) {
            PipelineResult(true, wireRequestId = data.wireRequestId, visibleWaitSkipped = visibleSkipped)
        } else {
            PipelineResult(false, data.error, data.wireRequestId, Step.SET_DATA)
        }
    }

    /** Re-export for tests / callers that correlate with Event 11 catalog. */
    val visibleEventId: Int = PidriveDescriptionIds.Events.HMI_VISIBLE
}