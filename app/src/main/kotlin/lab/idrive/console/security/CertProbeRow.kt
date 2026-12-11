package lab.idrive.console.security

data class CertProbeRow(
    val appName: String,
    val handle: Int,
    val certByteLength: Int,
    val certSha256Prefix: String,
    val selected: Boolean = false,
) {
    fun toSemantic(): Map<String, String> = mapOf(
        "appName" to appName,
        "securityHandle" to handle.toString(),
        "certByteLength" to certByteLength.toString(),
        "certSha256Prefix" to certSha256Prefix,
        "selected" to selected.toString(),
    )
}