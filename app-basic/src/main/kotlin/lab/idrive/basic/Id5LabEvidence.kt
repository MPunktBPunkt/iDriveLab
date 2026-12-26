package lab.idrive.basic

import android.content.Context
import lab.idrive.feature.rhmi.HuMenuState
import lab.idrive.feature.rhmi.RhmiDebugOpResult
import lab.idrive.feature.rhmi.RhmiMenuProfile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object Id5LabEvidence {
    fun newRunId(): String {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
        val seq = (System.nanoTime() % 1000).toString().padStart(3, '0')
        return "RHMI-LAB-$stamp-$seq"
    }

    fun writeExport(
        context: Context,
        runId: String,
        profile: RhmiMenuProfile,
        menu: HuMenuState,
        publish: RhmiDebugOpResult?,
        playlistLabels: List<String>,
        metadata: Map<String, String>,
    ): File {
        val root = File(context.filesDir, "id5-lab-evidence").apply { mkdirs() }
        val file = File(root, "$runId.json")
        val monitor = JSONArray().apply {
            Id5LabMonitor.lines.value.forEach { line ->
                put(
                    JSONObject()
                        .put("atMs", line.atMs)
                        .put("direction", line.direction)
                        .put("operation", line.operation)
                        .put("summary", line.summary),
                )
            }
        }
        val json = JSONObject()
            .put("runId", runId)
            .put("exportedAtMs", System.currentTimeMillis())
            .put("exportedAtUtc", utcNow())
            .put("profileId", profile.id)
            .put("referencePolicy", profile.referencePolicy.name)
            .put("appVersion", BuildConfig.VERSION_NAME)
            .put("versionCode", BuildConfig.VERSION_CODE)
            .put("rhmiPhase", menu.rhmiPhase.name)
            .put("rhmiHandle", menu.rhmiHandle ?: JSONObject.NULL)
            .put("resourceSha256", JSONObject(profile.sha256Hex.mapKeys { it.key.name }))
            .put("metadata", JSONObject(metadata))
            .put("playlistRows", JSONArray(playlistLabels))
            .put(
                "lastPublish",
                publish?.let {
                    JSONObject()
                        .put("ok", it.ok)
                        .put("error", it.error ?: JSONObject.NULL)
                        .put("detail", JSONObject(it.detail))
                } ?: JSONObject.NULL,
            )
            .put("actionMonitor", monitor)
            .put("imageJournal", Id5LabImageJournal.toJsonArray())
        file.writeText(json.toString(2))
        return file
    }

    private fun utcNow(): String =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(Date())
}