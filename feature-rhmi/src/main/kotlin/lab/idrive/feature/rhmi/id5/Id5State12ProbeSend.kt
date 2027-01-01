package lab.idrive.feature.rhmi.id5

import lab.idrive.feature.rhmi.RhmiDebugOp
import lab.idrive.feature.rhmi.RhmiDebugOpResult
import lab.idrive.protocol.etch.RhmiPropertyId

/**
 * State 12 probe: wait for HU focus (Event 1), hide chrome, resize component 71, JPEG on 528.
 * Operator opens State 12 with toolbar action **204** (176=12 + ACK) — no triggerEvent here.
 */
object Id5State12ProbeSend {
    const val HMI_STATE_ID = 12
    const val IMAGE_MODEL_ID = 528
    const val IMAGE_COMPONENT_ID = 71
    const val TITLE_MODEL_ID = 524
    const val LIST_COMPONENT_ID = 70
    val CHROME_COMPONENT_IDS = listOf(69, 70, 72, 73, 74)

    const val OFFSCREEN_X = -50_000
    const val DEFAULT_FOCUS_TIMEOUT_MS = 8_000L

    data class WireStep(
        val kind: String,
        val componentId: Int? = null,
        val propertyId: Int? = null,
        val modelId: Int? = null,
        val value: String? = null,
        val ok: Boolean,
        val wireRequestId: Long? = null,
        val error: String? = null,
        /** HU reply: OK, TIMEOUT, EXCEPTION, NOT_SENT, or legacy SENT when not awaited. */
        val huOutcome: String? = null,
    )

    data class ProbeResult(
        val ok: Boolean,
        val error: String? = null,
        val failedStep: Step? = null,
        val focusWaitSkipped: Boolean = false,
        val stage: Id5State12ProbeStage,
        val chromeVariant: Id5State12ChromeVariant,
        val wireSteps: List<WireStep> = emptyList(),
        val jpegBytes: Int = 0,
        val focusEvents: List<String> = emptyList(),
    )

    enum class Step { FOCUS_WAIT, CHROME, TITLE, IMAGE_LAYOUT, SET_DATA }

    suspend fun send(
        handle: Int,
        stage: Id5State12ProbeStage,
        chromeVariant: Id5State12ChromeVariant,
        jpeg: ByteArray,
        execute: suspend (RhmiDebugOp) -> RhmiDebugOpResult,
        waitStateFocus: suspend (stateId: Int, timeoutMs: Long) -> Boolean,
        focusEventLog: () -> List<String> = { emptyList() },
        unsafeWithoutFocus: Boolean,
        provenance: String = "STATE12_PROBE",
        focusTimeoutMs: Long = DEFAULT_FOCUS_TIMEOUT_MS,
    ): ProbeResult {
        if (jpeg.isEmpty()) {
            return ProbeResult(
                false,
                "empty_payload",
                Step.SET_DATA,
                stage = stage,
                chromeVariant = chromeVariant,
            )
        }

        var focusSkipped = false
        val focused = waitStateFocus(HMI_STATE_ID, focusTimeoutMs)
        if (!focused) {
            if (!unsafeWithoutFocus) {
                return ProbeResult(
                    false,
                    "state_focus_timeout",
                    Step.FOCUS_WAIT,
                    stage = stage,
                    chromeVariant = chromeVariant,
                    focusEvents = focusEventLog(),
                )
            }
            focusSkipped = true
        }

        val steps = mutableListOf<WireStep>()

        suspend fun runProperty(componentId: Int, propertyId: Int, value: String, kind: String): Boolean {
            val r = execute(
                RhmiDebugOp.SetProperty(
                    handle = handle,
                    componentId = componentId,
                    propertyId = propertyId,
                    value = value,
                    provenance = provenance,
                ),
            )
            val outcome = r.detail["huOutcome"]
            val stepOk = outcome == "OK" || (outcome == null && r.ok)
            steps += WireStep(
                kind = kind,
                componentId = componentId,
                propertyId = propertyId,
                value = value,
                ok = stepOk,
                wireRequestId = r.wireRequestId,
                error = r.error,
                huOutcome = outcome,
            )
            return stepOk
        }

        for (componentId in CHROME_COMPONENT_IDS) {
            if (componentId == LIST_COMPONENT_ID &&
                chromeVariant == Id5State12ChromeVariant.PUSH_TOOLBAR_LIST_OFFSCREEN
            ) {
                if (!runProperty(componentId, RhmiPropertyId.POSITION_X, OFFSCREEN_X.toString(), "chrome_push_list")) {
                    return fail(Step.CHROME, steps, stage, chromeVariant, focusSkipped, focusEventLog(), jpeg.size)
                }
                continue
            }
            if (!runProperty(componentId, RhmiPropertyId.VISIBLE, "false", "chrome_hide")) {
                return fail(Step.CHROME, steps, stage, chromeVariant, focusSkipped, focusEventLog(), jpeg.size)
            }
        }

        val title = execute(
            RhmiDebugOp.SetDataString(handle, TITLE_MODEL_ID, "", provenance),
        )
        val titleOutcome = title.detail["huOutcome"]
        val titleOk = titleOutcome == "OK" || (titleOutcome == null && title.ok)
        steps += WireStep(
            kind = "title_clear",
            modelId = TITLE_MODEL_ID,
            value = "",
            ok = titleOk,
            wireRequestId = title.wireRequestId,
            error = title.error,
            huOutcome = titleOutcome,
        )
        if (!titleOk) {
            return fail(Step.TITLE, steps, stage, chromeVariant, focusSkipped, focusEventLog(), jpeg.size)
        }

        val layoutProps = listOf(
            RhmiPropertyId.WIDTH to stage.layoutWidth,
            RhmiPropertyId.HEIGHT to stage.layoutHeight,
            RhmiPropertyId.POSITION_X to stage.positionX,
            RhmiPropertyId.POSITION_Y to stage.positionY,
        )
        for ((propId, intVal) in layoutProps) {
            if (!runProperty(IMAGE_COMPONENT_ID, propId, intVal.toString(), "image_layout")) {
                return fail(Step.IMAGE_LAYOUT, steps, stage, chromeVariant, focusSkipped, focusEventLog(), jpeg.size)
            }
        }
        if (!runProperty(IMAGE_COMPONENT_ID, RhmiPropertyId.VISIBLE, "true", "image_show")) {
            return fail(Step.IMAGE_LAYOUT, steps, stage, chromeVariant, focusSkipped, focusEventLog(), jpeg.size)
        }

        val data = execute(
            RhmiDebugOp.SetDataImage(handle, IMAGE_MODEL_ID, jpeg, provenance),
        )
        val dataOutcome = data.detail["huOutcome"]
        val dataOk = dataOutcome == "OK" || (dataOutcome == null && data.ok)
        steps += WireStep(
            kind = "set_data_image",
            modelId = IMAGE_MODEL_ID,
            ok = dataOk,
            wireRequestId = data.wireRequestId,
            error = data.error,
            huOutcome = dataOutcome,
        )
        return if (dataOk) {
            ProbeResult(
                true,
                focusWaitSkipped = focusSkipped,
                stage = stage,
                chromeVariant = chromeVariant,
                wireSteps = steps,
                jpegBytes = jpeg.size,
                focusEvents = focusEventLog(),
            )
        } else {
            ProbeResult(
                false,
                data.error,
                Step.SET_DATA,
                focusSkipped,
                stage,
                chromeVariant,
                steps,
                jpeg.size,
                focusEventLog(),
            )
        }
    }

    private fun fail(
        step: Step,
        steps: List<WireStep>,
        stage: Id5State12ProbeStage,
        variant: Id5State12ChromeVariant,
        focusSkipped: Boolean,
        focusEvents: List<String>,
        jpegBytes: Int,
    ): ProbeResult = ProbeResult(
        false,
        failedStep = step,
        focusWaitSkipped = focusSkipped,
        stage = stage,
        chromeVariant = variant,
        wireSteps = steps,
        jpegBytes = jpegBytes,
        focusEvents = focusEvents,
    )
}