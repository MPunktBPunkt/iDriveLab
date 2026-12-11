package lab.idrive.console.security

/**
 * Forensic comparison of OEM getCertificates vs loadAppCert material (no raw certs in logs).
 */
data class CertMaterialCompare(
    val loadAppCertOutcome: String,
    val loadOrderNote: String,
    val getCertSha256Prefix: String,
    val loadCertSha256Prefix: String,
    val relationship: String,
) {
    fun toSemantic(): Map<String, String> = buildMap {
        put("loadAppCertOutcome", loadAppCertOutcome)
        if (loadOrderNote.isNotBlank()) put("loadOrderNote", loadOrderNote.take(240))
        put("getCertSha256Prefix", getCertSha256Prefix)
        if (loadCertSha256Prefix.isNotBlank()) put("loadCertSha256Prefix", loadCertSha256Prefix)
        put("materialRelationship", relationship)
    }
}

object CertMaterialRelations {
    const val NO_LOAD_MATERIAL = "NO_LOAD_MATERIAL"
    const val BYTE_IDENTICAL_TO_GET = "BYTE_IDENTICAL_TO_GET"
    const val LOAD_SUBSET_OF_GET = "LOAD_SUBSET_OF_GET"
    const val GET_SUBSET_OF_LOAD = "GET_SUBSET_OF_LOAD"
    const val PARTIAL_OVERLAP = "PARTIAL_OVERLAP"
    const val DISJOINT = "DISJOINT"

    fun relate(get: ByteArray, load: ByteArray?): String {
        if (load == null || load.isEmpty()) {
            return NO_LOAD_MATERIAL
        }
        if (get.contentHashCode() == load.contentHashCode() && get.size == load.size) {
            return BYTE_IDENTICAL_TO_GET
        }
        val getEnc = PemCertMerge.certificates(get).map { it.encoded.contentHashCode() }.toSet()
        val loadEnc = PemCertMerge.certificates(load).map { it.encoded.contentHashCode() }.toSet()
        if (getEnc.isEmpty() || loadEnc.isEmpty()) {
            return if (getEnc == loadEnc) BYTE_IDENTICAL_TO_GET else DISJOINT
        }
        return when {
            getEnc == loadEnc -> BYTE_IDENTICAL_TO_GET
            loadEnc.all { it in getEnc } -> LOAD_SUBSET_OF_GET
            getEnc.all { it in loadEnc } -> GET_SUBSET_OF_LOAD
            getEnc.intersect(loadEnc).isNotEmpty() -> PARTIAL_OVERLAP
            else -> DISJOINT
        }
    }
}