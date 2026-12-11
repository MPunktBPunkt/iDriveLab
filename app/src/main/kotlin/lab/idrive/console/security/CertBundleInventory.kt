package lab.idrive.console.security

import java.security.cert.X509Certificate
import javax.security.auth.x500.X500Principal

/**
 * X.509 summary for SAS_AUTH `cert_probe` — no raw PEM/P7B or private keys.
 */
data class CertBundleSummary(
    val certificateCount: Int,
    val subjectDns: String,
    val issuerDns: String,
    val commonNames: String,
    val sasCertificateTypes: String,
) {
    fun toSemantic(): Map<String, String> = buildMap {
        put("certificateCount", certificateCount.toString())
        if (subjectDns.isNotBlank()) put("subjectDns", subjectDns)
        if (issuerDns.isNotBlank()) put("issuerDns", issuerDns)
        if (commonNames.isNotBlank()) put("commonNames", commonNames)
        if (sasCertificateTypes.isNotBlank()) put("sasCertificateTypes", sasCertificateTypes)
    }
}

object CertBundleInventory {
    private const val FIELD_LIMIT = 320

    fun summarize(bundle: ByteArray): CertBundleSummary {
        val certs = PemCertMerge.certificates(bundle)
        if (certs.isEmpty()) {
            return CertBundleSummary(
                certificateCount = 0,
                subjectDns = "",
                issuerDns = "",
                commonNames = "",
                sasCertificateTypes = "",
            )
        }
        val subjects = certs.map { trimDn(it.subjectX500Principal) }
        val issuers = certs.map { trimDn(it.issuerX500Principal) }
        val cns = certs.mapNotNull { extractCn(it.subjectX500Principal) }
        val types = certs.mapNotNull { sasCertificateType(it) }.distinct()
        return CertBundleSummary(
            certificateCount = certs.size,
            subjectDns = subjects.joinToString(" | ").take(FIELD_LIMIT),
            issuerDns = issuers.joinToString(" | ").take(FIELD_LIMIT),
            commonNames = cns.joinToString(" | ").take(FIELD_LIMIT),
            sasCertificateTypes = types.joinToString(",").take(120),
        )
    }

    fun strategyRoleHint(strategyId: String): String = when (strategyId) {
        "oem_getCertificates" ->
            "oem_getCertificates_output"
        "oem_loadAppCert" ->
            "loadAppCert_output_oem_candidate_not_kit_fetchBMWCerts"
        "oem_merge_bmw_cert" ->
            "kit_style_merge_getCertificates_plus_loadAppCert"
        "oem_merge_bmw_cert_rev" ->
            "control_merge_loadAppCert_plus_getCertificates_sha_differs"
        "oem_merge_split_get_cert" ->
            "kit_style_repack_app_plus_connection_from_getCertificates_only"
        else -> strategyId
    }

    private fun trimDn(principal: X500Principal): String {
        return principal.name.replace("\\s+".toRegex(), " ").trim()
    }

    private fun extractCn(principal: X500Principal): String? {
        val name = principal.name
        val match = Regex("""CN=([^,]+)""", RegexOption.IGNORE_CASE).find(name)
        return match?.groupValues?.get(1)?.trim()
    }

    private fun sasCertificateType(cert: X509Certificate): String? {
        val haystack = buildString {
            append(cert.subjectX500Principal.name)
            append(' ')
            append(cert.issuerX500Principal.name)
            for (oid in cert.nonCriticalExtensionOIDs.orEmpty()) {
                runCatching {
                    val raw = cert.getExtensionValue(oid) ?: return@runCatching
                    append(' ')
                    append(String(raw, Charsets.ISO_8859_1))
                }
            }
            for (oid in cert.criticalExtensionOIDs.orEmpty()) {
                runCatching {
                    val raw = cert.getExtensionValue(oid) ?: return@runCatching
                    append(' ')
                    append(String(raw, Charsets.ISO_8859_1))
                }
            }
        }
        val match = Regex("""SAS\.CertificateType[=:]([A-Za-z0-9_]+)""").find(haystack)
            ?: Regex("""CertificateType[=:](APP(?:_AUTH)?)""", RegexOption.IGNORE_CASE).find(haystack)
        return match?.groupValues?.get(1)?.uppercase()
    }
}