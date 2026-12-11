package lab.idrive.console.security

import java.security.MessageDigest

data class SasOemDiagnostics(
    val oemPackage: String = "",
    val securityClass: String = "",
    val securityHandle: Int = 0,
    val appNameUsed: String = "",
    val clientPackage: String = "",
    val contextAttempts: List<String> = emptyList(),
    val certSource: String = "",
    val certByteLength: Int = 0,
    val certSha256Prefix: String = "",
    val signatureByteLength: Int = 0,
    val certProbes: List<CertProbeRow> = emptyList(),
) {
    fun toSemantic(step: String): Map<String, String> {
        val map = linkedMapOf<String, String>()
        map["step"] = step
        if (oemPackage.isNotBlank()) map["oemPackage"] = oemPackage
        if (securityClass.isNotBlank()) map["securityClass"] = securityClass
        if (securityHandle > 0) map["securityHandle"] = securityHandle.toString()
        if (appNameUsed.isNotBlank()) map["appNameUsed"] = appNameUsed
        if (clientPackage.isNotBlank()) map["clientPackage"] = clientPackage
        if (contextAttempts.isNotEmpty()) {
            map["contextAttempts"] = contextAttempts.joinToString("; ").take(400)
        }
        if (certSource.isNotBlank()) map["certSource"] = certSource
        if (certByteLength > 0) map["certByteLength"] = certByteLength.toString()
        if (certSha256Prefix.isNotBlank()) map["certSha256Prefix"] = certSha256Prefix
        if (signatureByteLength > 0) map["signatureByteLength"] = signatureByteLength.toString()
        if (certProbes.isNotEmpty()) {
            map["certProbeCount"] = certProbes.size.toString()
            map["certProbes"] = certProbes.joinToString("; ") { probe ->
                "${probe.appName}=${probe.certSha256Prefix}@${probe.certByteLength}B"
            }.take(400)
        }
        return map
    }

    /** One-line hint for status.json / logcat without session upload. */
    fun traceLine(): String {
        val parts = mutableListOf<String>()
        if (certSource.isNotBlank()) parts += "cert=$certSource"
        if (certSha256Prefix.isNotBlank()) parts += "sha256=$certSha256Prefix"
        if (certByteLength > 0) parts += "${certByteLength}B"
        if (oemPackage.isNotBlank()) parts += "oem=$oemPackage"
        if (appNameUsed.isNotBlank()) parts += "appName=$appNameUsed"
        if (clientPackage.isNotBlank()) parts += "pkg=$clientPackage"
        if (signatureByteLength > 0) parts += "sig=${signatureByteLength}B"
        return parts.joinToString(" ")
    }
}

internal fun sha256Prefix(bytes: ByteArray): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
    return digest.take(8).joinToString("") { "%02x".format(it) }
}