package lab.idrive.console.security

import java.security.cert.X509Certificate
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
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
    private val UTC_DAY = DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneOffset.UTC)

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
        "kit_merge_external_app_p7b" ->
            "kit_style_merge_sas_app_p7b_plus_oem_connection"
        else -> strategyId
    }

    /** Offline validity per leaf — for cert_probe_validity (no keys, no raw PEM). */
    fun validitySemantic(bundle: ByteArray): Map<String, String> {
        val certs = PemCertMerge.certificates(bundle)
        if (certs.isEmpty()) {
            return mapOf("validityCount" to "0")
        }
        val now = Instant.now()
        val lines = certs.mapIndexed { index, cert ->
            val cn = extractCn(cert.subjectX500Principal).orEmpty().take(80)
            val notBefore = UTC_DAY.format(cert.notBefore.toInstant())
            val notAfter = UTC_DAY.format(cert.notAfter.toInstant())
            val expired = !now.isBefore(cert.notAfter.toInstant())
            val notYetValid = now.isBefore(cert.notBefore.toInstant())
            buildString {
                append(index + 1)
                append(':')
                append(cn.ifBlank { "?" })
                append('|')
                append(notBefore)
                append("..")
                append(notAfter)
                if (expired) append("|EXPIRED")
                if (notYetValid) append("|NOT_YET_VALID")
            }
        }
        val anyExpired = certs.any { !now.isBefore(it.notAfter.toInstant()) }
        val anyNotYet = certs.any { now.isBefore(it.notBefore.toInstant()) }
        return buildMap {
            put("validityCount", certs.size.toString())
            put("validityLines", lines.joinToString("; ").take(FIELD_LIMIT))
            put("anyLeafExpired", anyExpired.toString())
            put("anyLeafNotYetValid", anyNotYet.toString())
        }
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