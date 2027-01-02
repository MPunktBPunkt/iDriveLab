package lab.idrive.basic.navi

import java.io.BufferedReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URI
import org.json.JSONArray
import org.json.JSONObject

data class RouteManeuver(val instruction: String, val distanceKm: Double, val durationSec: Int)
data class NaviRoutePlan(
    val distanceKm: Double,
    val durationSec: Int,
    val line: List<Pair<Double, Double>>,
    val maneuvers: List<RouteManeuver>,
)

object ValhallaRouteClient {
    const val DEFAULT_BASE = "https://valhalla1.openstreetmap.de"

    fun route(
        baseUrl: String,
        userAgent: String,
        startLat: Double,
        startLon: Double,
        endLat: Double,
        endLon: Double,
        timeoutMs: Int = 10_000,
    ): Result<NaviRoutePlan> = runCatching {
        val root = baseUrl.trimEnd('/')
        val url = URI("$root/route").toURL()
        val body = JSONObject()
            .put(
                "locations",
                JSONArray()
                    .put(JSONObject().put("lat", startLat).put("lon", startLon))
                    .put(JSONObject().put("lat", endLat).put("lon", endLon)),
            )
            .put("costing", "auto")
            .put("directions_options", JSONObject().put("language", "de-DE"))
            .put("units", "kilometers")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("User-Agent", userAgent)
            setRequestProperty("Accept", "application/json")
            doOutput = true
        }
        try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body.toString()) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream.bufferedReader().use(BufferedReader::readText)
            if (code !in 200..299 || text.isBlank()) {
                error("http_$code")
            }
            parseResponse(text)
        } finally {
            conn.disconnect()
        }
    }

    fun parseResponse(json: String): NaviRoutePlan {
        val trip = JSONObject(json).optJSONObject("trip") ?: error("no_trip")
        val summary = trip.getJSONObject("summary")
        val leg = trip.getJSONArray("legs").getJSONObject(0)
        val shape = leg.getString("shape")
        val line = PolylineDecoder.decode(shape, precision = 6)
        val maneuvers = buildList {
            val arr = leg.optJSONArray("maneuvers") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val m = arr.getJSONObject(i)
                add(
                    RouteManeuver(
                        instruction = m.optString("instruction", "—"),
                        distanceKm = m.optDouble("length", 0.0),
                        durationSec = m.optInt("time", 0),
                    ),
                )
            }
        }
        return NaviRoutePlan(
            distanceKm = summary.getDouble("length"),
            durationSec = summary.getInt("time"),
            line = line,
            maneuvers = maneuvers,
        )
    }
}

object PolylineDecoder {
    /** Decodes Google/Valhalla encoded polyline; [precision] 5 or 6. */
    fun decode(encoded: String, precision: Int = 6): List<Pair<Double, Double>> {
        val factor = Math.pow(10.0, precision.toDouble())
        var index = 0
        var lat = 0
        var lon = 0
        val out = mutableListOf<Pair<Double, Double>>()
        while (index < encoded.length) {
            var shift = 0
            var result = 0
            while (true) {
                val b = encoded[index++].code - 63
                result = result or ((b and 0x1f) shl shift)
                shift += 5
                if (b < 0x20) break
            }
            val dLat = if (result and 1 != 0) (result shr 1).inv() else result shr 1
            lat += dLat
            shift = 0
            result = 0
            while (true) {
                val b = encoded[index++].code - 63
                result = result or ((b and 0x1f) shl shift)
                shift += 5
                if (b < 0x20) break
            }
            val dLon = if (result and 1 != 0) (result shr 1).inv() else result shr 1
            lon += dLon
            out += (lat / factor) to (lon / factor)
        }
        return out
    }
}