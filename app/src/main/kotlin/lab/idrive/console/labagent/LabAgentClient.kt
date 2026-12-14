package lab.idrive.console.labagent

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Steuerung der installierten **Lab Agent**-APK (`lab.mobile.agent`) auf Loopback.
 * Voraussetzung: Dienst läuft auf dem Gerät; vom Research-Host optional `adb forward tcp:18765 tcp:18765`
 * (nur für Cursor — die App spricht direkt 127.0.0.1 auf dem Telefon).
 */
object LabAgentClient {
    const val DEFAULT_PORT = 18765
    const val HU_MAC_BMW_38304 = "00:1A:7D:DA:71:02"
    private const val BASE = "http://127.0.0.1:$DEFAULT_PORT"

    data class Snapshot(
        val reachable: Boolean,
        val version: String = "",
        val detail: String = "",
    )

    fun health(): Snapshot {
        return runCatching {
            val body = get("/api/health") ?: return Snapshot(false, detail = "leere Antwort")
            val json = JSONObject(body)
            Snapshot(
                reachable = json.optBoolean("ok", false),
                version = json.optString("version", ""),
                detail = json.optString("packageName", "lab.mobile.agent"),
            )
        }.getOrElse { error ->
            Snapshot(false, detail = error.message ?: "Lab Agent nicht erreichbar")
        }
    }

    fun bondBmw(): Result<String> = post("/api/bt/bond-bmw", "{}").map { parseOkDetail(it) }

    fun confirmPairing(): Result<String> = post("/api/ui/confirm-pairing", "{}").map { parseOkDetail(it) }

    fun rfcommProbe(address: String = HU_MAC_BMW_38304, channel: Int = 6): Result<String> {
        val body = JSONObject().apply {
            put("address", address)
            put("channel", channel)
            put("timeoutMs", 8000)
        }.toString()
        return post("/api/bt/rfcomm-probe", body).map { raw ->
            val json = JSONObject(raw)
            val ok = json.optBoolean("ok", false)
            val err = json.optString("error", "")
            if (ok) "RFCOMM ch${json.optInt("channel")} OK (${json.optLong("elapsedMs")} ms)"
            else err.ifBlank { raw }
        }
    }

    private fun parseOkDetail(raw: String): String {
        val json = JSONObject(raw)
        val ok = json.optBoolean("ok", false)
        val detail = json.optString("detail", raw)
        return if (ok) detail else json.optString("error", detail)
    }

    private fun get(path: String): String? {
        val conn = open(path, "GET") ?: return null
        return conn.inputStream.bufferedReader().use { it.readText() }.also { conn.disconnect() }
    }

    private fun post(path: String, jsonBody: String): Result<String> = runCatching {
        val conn = open(path, "POST") ?: error("keine Verbindung")
        conn.doOutput = true
        conn.outputStream.use { it.write(jsonBody.toByteArray(Charsets.UTF_8)) }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
        conn.disconnect()
        if (code !in 200..299) error(text.ifBlank { "HTTP $code" })
        text
    }

    private fun open(path: String, method: String): HttpURLConnection? {
        val url = URL("$BASE$path")
        val conn = url.openConnection() as HttpURLConnection
        conn.requestMethod = method
        conn.connectTimeout = 4000
        conn.readTimeout = 20_000
        conn.setRequestProperty("Accept", "application/json")
        if (method == "POST") {
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        return conn
    }
}