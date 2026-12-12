package lab.idrive.console.security

import java.io.File

/**
 * Optional offline golden cert at [referenceFileName] (e.g. B3 Gate B wire PKCS#7).
 * No raw certs in git — deploy extracted PEM via SFTP/adb.
 */
object CertReferenceCompare {
    const val REFERENCE_FILE = "secrets/sas-reference.p7b"

    fun referenceBytes(filesDir: File): ByteArray? {
        val file = File(filesDir, REFERENCE_FILE)
        if (!file.isFile || file.length() == 0L) {
            return null
        }
        return runCatching { file.readBytes() }.getOrNull()
    }

    fun compare(candidate: ByteArray, reference: ByteArray): Map<String, String> {
        val identical = candidate.contentEquals(reference)
        return mapOf(
            "referenceByteLength" to reference.size.toString(),
            "candidateByteLength" to candidate.size.toString(),
            "referenceSha256Prefix" to sha256Prefix(reference),
            "candidateSha256Prefix" to sha256Prefix(candidate),
            "byteIdentical" to identical.toString(),
            "materialRelationship" to CertMaterialRelations.relate(reference, candidate),
        )
    }
}