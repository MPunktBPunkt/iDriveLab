package lab.idrive.console.security

data class CertProbeRow(
    val appName: String,
    val handle: Int,
    val certByteLength: Int,
    val certSha256Prefix: String,
    val strategyId: String = "",
    val selected: Boolean = false,
) {
    fun toSemantic(): Map<String, String> = buildMap {
        put("appName", appName)
        put("securityHandle", handle.toString())
        put("certByteLength", certByteLength.toString())
        put("certSha256Prefix", certSha256Prefix)
        if (strategyId.isNotBlank()) put("strategyId", strategyId)
        put("selected", selected.toString())
    }
}