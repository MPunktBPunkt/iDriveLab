package lab.idrive.protocol.etch

/** HU cache flag for `_result_rhmi_checkResource`. */
enum class RhmiResourceCacheFlag {
    CACHED,
    MISS,
    UNKNOWN,
    ERROR,
}

fun parseRhmiResourceCacheFlag(semantic: Map<String, String>): RhmiResourceCacheFlag {
    semantic["exceptionText"]?.takeIf { it.isNotBlank() }?.let { return RhmiResourceCacheFlag.ERROR }
    val raw = semantic["result"]?.trim().orEmpty()
    if (raw.isEmpty()) return RhmiResourceCacheFlag.UNKNOWN
    raw.toLongOrNull()?.let { value ->
        return when (value) {
            1L -> RhmiResourceCacheFlag.CACHED
            0L -> RhmiResourceCacheFlag.MISS
            else -> RhmiResourceCacheFlag.UNKNOWN
        }
    }
    return when (raw.lowercase()) {
        "true", "1" -> RhmiResourceCacheFlag.CACHED
        "false", "0" -> RhmiResourceCacheFlag.MISS
        else -> RhmiResourceCacheFlag.UNKNOWN
    }
}