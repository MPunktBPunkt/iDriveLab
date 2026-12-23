package lab.idrive.protocol.etch

/** HU cache flag for `_result_rhmi_checkResource`. */
enum class RhmiResourceCacheFlag {
    /** HU cache hit — skip `setResource`. */
    CACHED,
    /** Cache miss — upload may be required. */
    MISS,
    UNKNOWN,
    /** `_result_*` carried `exceptionText`. */
    ERROR,
    /** `result` present but not decodable as bool/int. */
    MALFORMED,
}

fun parseRhmiResourceCacheFlag(semantic: Map<String, String>): RhmiResourceCacheFlag {
    semantic["exceptionText"]?.takeIf { it.isNotBlank() }?.let { return RhmiResourceCacheFlag.ERROR }
    when (semantic["resultKind"]) {
        null -> Unit
        "MISSING" -> return if ("result" in semantic) RhmiResourceCacheFlag.MALFORMED else RhmiResourceCacheFlag.UNKNOWN
        "INT" -> if (semantic["result"]?.toLongOrNull() == null) return RhmiResourceCacheFlag.MALFORMED
        "BOOL" -> if (semantic["result"]?.toBooleanStrictOrNull() == null) return RhmiResourceCacheFlag.MALFORMED
        else -> return RhmiResourceCacheFlag.MALFORMED
    }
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