package lab.idrive.basic

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import lab.idrive.feature.rhmi.id5.Id5State12ProbeSend
import org.json.JSONArray
import org.json.JSONObject

object Id5State12ProbeJournal {
    data class Entry(
        val atMs: Long,
        val stageLevel: Int,
        val chromeVariant: String,
        val ok: Boolean,
        val error: String?,
        val failedStep: String?,
        val focusWaitSkipped: Boolean,
        val jpegBytes: Int,
        val sendDurationMs: Long,
        val focusEvents: List<String>,
        val wireSteps: List<Id5State12ProbeSend.WireStep>,
    )

    private val _entries = MutableStateFlow<List<Entry>>(emptyList())
    val entries: StateFlow<List<Entry>> = _entries.asStateFlow()

    fun clear() {
        _entries.value = emptyList()
    }

    fun record(
        result: Id5State12ProbeSend.ProbeResult,
        sendDurationMs: Long,
    ) {
        val entry = Entry(
            atMs = System.currentTimeMillis(),
            stageLevel = result.stage.level,
            chromeVariant = result.chromeVariant.name,
            ok = result.ok,
            error = result.error,
            failedStep = result.failedStep?.name,
            focusWaitSkipped = result.focusWaitSkipped,
            jpegBytes = result.jpegBytes,
            sendDurationMs = sendDurationMs,
            focusEvents = result.focusEvents,
            wireSteps = result.wireSteps,
        )
        _entries.value = _entries.value + entry
    }

    fun toJsonArray(): JSONArray {
        val arr = JSONArray()
        for (e in _entries.value) {
            arr.put(
                JSONObject()
                    .put("atMs", e.atMs)
                    .put("stage", e.stageLevel)
                    .put("chromeVariant", e.chromeVariant)
                    .put("ok", e.ok)
                    .put("error", e.error)
                    .put("failedStep", e.failedStep)
                    .put("focusWaitSkipped", e.focusWaitSkipped)
                    .put("jpegBytes", e.jpegBytes)
                    .put("sendDurationMs", e.sendDurationMs)
                    .put("focusEvents", JSONArray(e.focusEvents))
                    .put("wireSteps", wireStepsJson(e.wireSteps)),
            )
        }
        return arr
    }

    private fun wireStepsJson(steps: List<Id5State12ProbeSend.WireStep>): JSONArray {
        val arr = JSONArray()
        for (s in steps) {
            arr.put(
                JSONObject()
                    .put("kind", s.kind)
                    .put("componentId", s.componentId)
                    .put("propertyId", s.propertyId)
                    .put("modelId", s.modelId)
                    .put("value", s.value)
                    .put("ok", s.ok)
                    .put("wireRequestId", s.wireRequestId)
                    .put("error", s.error)
                    .put("huOutcome", s.huOutcome),
            )
        }
        return arr
    }
}