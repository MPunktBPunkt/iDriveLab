package lab.idrive.basic.navi

import java.net.URLDecoder

/**
 * Parses `geo:` links. [android.net.Uri.getQueryParameter] must not be used here: `geo:` is an
 * opaque URI and the call throws. `geo:0,0?q=...` means "no position, see q".
 */
object NaviGeoUri {
    sealed interface Result {
        data class Target(val latitude: Double, val longitude: Double, val label: String?) : Result

        /** Only an address was shared; there is no address search yet. */
        data class AddressOnly(val text: String) : Result
        data object Invalid : Result
    }

    private val queryPoint = Regex("""^\s*(-?\d+(?:\.\d+)?)\s*,\s*(-?\d+(?:\.\d+)?)\s*(?:\((.*)\))?\s*$""")

    fun parse(raw: String?): Result {
        if (raw == null || !raw.startsWith("geo:", ignoreCase = true)) return Result.Invalid
        val body = raw.substring(4)
        val query = body.substringAfter('?', "").split('&')
            .firstOrNull { it.startsWith("q=") }?.substring(2)?.let(::decode)?.trim().orEmpty()
        queryPoint.matchEntire(query)?.let { m ->
            target(m.groupValues[1], m.groupValues[2], m.groupValues[3])?.let { return it }
        }
        val point = body.substringBefore('?').substringBefore(';').split(',')
        target(point.getOrNull(0), point.getOrNull(1), query)?.let { return it }
        return if (query.isNotEmpty()) Result.AddressOnly(query) else Result.Invalid
    }

    private fun target(lat: String?, lon: String?, label: String?): Result.Target? {
        val la = lat?.trim()?.toDoubleOrNull() ?: return null
        val lo = lon?.trim()?.toDoubleOrNull() ?: return null
        if (la !in -90.0..90.0 || lo !in -180.0..180.0 || (la == 0.0 && lo == 0.0)) return null
        return Result.Target(la, lo, label?.takeIf { it.isNotBlank() })
    }

    private fun decode(text: String): String =
        runCatching { URLDecoder.decode(text, "UTF-8") }.getOrDefault(text)
}