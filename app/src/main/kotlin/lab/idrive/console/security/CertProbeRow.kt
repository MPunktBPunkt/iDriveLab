package lab.idrive.console.security

data class CertProbeRow(
    val appName: String,
    val handle: Int,
    val certByteLength: Int,
    val certSha256Prefix: String,
    val strategyId: String = "",
    val strategyRole: String = "",
    val certificateCount: Int = 0,
    val commonNames: String = "",
    val sasCertificateTypes: String = "",
    val subjectDns: String = "",
    val issuerDns: String = "",
    val selected: Boolean = false,
) {
    fun toSemantic(): Map<String, String> = buildMap {
        put("appName", appName)
        put("securityHandle", handle.toString())
        put("certByteLength", certByteLength.toString())
        put("certSha256Prefix", certSha256Prefix)
        if (strategyId.isNotBlank()) put("strategyId", strategyId)
        if (strategyRole.isNotBlank()) put("strategyRole", strategyRole)
        if (certificateCount > 0) put("certificateCount", certificateCount.toString())
        if (commonNames.isNotBlank()) put("commonNames", commonNames)
        if (sasCertificateTypes.isNotBlank()) put("sasCertificateTypes", sasCertificateTypes)
        if (subjectDns.isNotBlank()) put("subjectDns", subjectDns)
        if (issuerDns.isNotBlank()) put("issuerDns", issuerDns)
        put("selected", selected.toString())
    }
}