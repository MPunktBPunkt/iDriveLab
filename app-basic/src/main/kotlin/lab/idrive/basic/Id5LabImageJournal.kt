package lab.idrive.basic

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import android.os.SystemClock
import lab.idrive.feature.rhmi.RhmiDebugOp
import lab.idrive.feature.rhmi.RhmiDebugOpResult
import org.json.JSONArray
import org.json.JSONObject

/** Forensic log for mirror-lab `rhmi_setData` IMAGEDATA frames (model 456/455, …). */
object Id5LabImageJournal {
    data class Entry(
        val frameId: Int,
        val atMs: Long,
        val modelId: Int,
        val width: Int,
        val height: Int,
        val jpegQuality: Int,
        val jpegBytes: Int,
        val sendDurationMs: Long,
        val setDataOk: Boolean,
        val wireRequestId: Long?,
        /** Operator observation; absence means unrecorded, not false. */
        val huVisible: Boolean? = null,
    )

    private val _entries = MutableStateFlow<List<Entry>>(emptyList())
    val entries: StateFlow<List<Entry>> = _entries.asStateFlow()

    const val DEFAULT_WIDTH = 512
    const val DEFAULT_HEIGHT = 288
    const val DEFAULT_QUALITY = 88

    fun clear() {
        _entries.value = emptyList()
    }

    suspend fun sendTestFrame(
        onExecute: suspend (RhmiDebugOp) -> RhmiDebugOpResult,
        handle: Int,
        frameId: Int,
        modelId: Int,
        width: Int = DEFAULT_WIDTH,
        height: Int = DEFAULT_HEIGHT,
        quality: Int = DEFAULT_QUALITY,
        huVisible: Boolean? = null,
    ): RhmiDebugOpResult {
        val jpeg = Id5LabTestPattern.jpeg(frameId, width, height, quality, modelId)
        val started = SystemClock.elapsedRealtime()
        val result = onExecute(
            RhmiDebugOp.SetDataImage(handle, modelId, jpeg, provenance = "ID5_LAB"),
        )
        val elapsed = (SystemClock.elapsedRealtime() - started).coerceAtLeast(0L)
        record(
            frameId = frameId,
            modelId = modelId,
            width = width,
            height = height,
            jpegQuality = quality,
            jpegBytes = jpeg.size,
            sendDurationMs = elapsed,
            result = result,
            huVisible = huVisible,
        )
        return result
    }

    fun record(
        frameId: Int,
        modelId: Int,
        width: Int,
        height: Int,
        jpegQuality: Int,
        jpegBytes: Int,
        sendDurationMs: Long,
        result: RhmiDebugOpResult,
        huVisible: Boolean? = null,
    ) {
        _entries.update { list ->
            list + Entry(
                frameId = frameId,
                atMs = System.currentTimeMillis(),
                modelId = modelId,
                width = width,
                height = height,
                jpegQuality = jpegQuality,
                jpegBytes = jpegBytes,
                sendDurationMs = sendDurationMs,
                setDataOk = result.ok,
                wireRequestId = result.wireRequestId,
                huVisible = huVisible,
            )
        }
    }

    fun toJsonArray(): JSONArray = JSONArray().apply {
        _entries.value.forEach { e ->
            put(
                JSONObject()
                    .put("frameId", e.frameId)
                    .put("atMs", e.atMs)
                    .put("modelId", e.modelId)
                    .put("width", e.width)
                    .put("height", e.height)
                    .put("jpegQuality", e.jpegQuality)
                    .put("jpegBytes", e.jpegBytes)
                    .put("sendDurationMs", e.sendDurationMs)
                    .put("setDataOk", e.setDataOk)
                    .put(
                        "wireRequestId",
                        e.wireRequestId ?: JSONObject.NULL,
                    )
                    .put(
                        "huVisible",
                        if (e.huVisible == null) JSONObject.NULL else e.huVisible,
                    ),
            )
        }
    }
}