package lab.idrive.console.security

import java.io.ByteArrayInputStream
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate

/**
 * Minimal port of IDriveConnectKit `CertMangling.mergeBMWCert` rules for SAS wire bundles.
 * Evidence: technology-audit idriveconnectkit-securityaccess-2026-11-19 SECURITY-PATH.md.
 */
object PemCertMerge {
    fun mergeBmwCert(appCert: ByteArray, bmwCert: ByteArray): ByteArray? {
        val appFiltered = certificates(appCert).filter { cert ->
            !subjectCnContains(cert, "a4a_root-ca")
        }
        val bmwFiltered = certificates(bmwCert).filter { cert ->
            subjectCnContains(cert, "connection")
        }
        if (bmwFiltered.isEmpty()) {
            return null
        }
        val merged = (appFiltered + bmwFiltered).distinctBy { it.encoded.contentHashCode() }
        return encodePkcs7Pem(merged)
    }

    fun certificates(bundle: ByteArray): List<X509Certificate> {
        if (bundle.isEmpty()) {
            return emptyList()
        }
        return runCatching {
            val factory = CertificateFactory.getInstance("X.509")
            @Suppress("UNCHECKED_CAST")
            factory.generateCertificates(ByteArrayInputStream(bundle))
                .mapNotNull { it as? X509Certificate }
        }.getOrDefault(emptyList())
    }

    fun subjectCnContains(cert: X509Certificate, needle: String): Boolean {
        return cert.subjectX500Principal.name.contains(needle, ignoreCase = true)
    }

    /**
     * Re-pack a getCertificates bundle into Kit order (APP leafs + connection leafs)
     * when loadAppCert is unavailable on SecurityModule.
     */
    /** Connection / APP_AUTH leaves only — input for Kit merge when loadAppCert is empty. */
    fun extractConnectionBundle(bundle: ByteArray): ByteArray? {
        val connection = certificates(bundle).filter { cert ->
            subjectCnContains(cert, "connection")
        }
        if (connection.isEmpty()) {
            return null
        }
        return encodePkcs7Pem(connection.distinctBy { it.encoded.contentHashCode() })
    }

    fun splitKitMergeFromGet(bundle: ByteArray): ByteArray? {
        val certs = certificates(bundle)
        if (certs.isEmpty()) {
            return null
        }
        val appFiltered = certs.filter { cert ->
            !subjectCnContains(cert, "a4a_root-ca")
        }
        val connection = appFiltered.filter { cert ->
            subjectCnContains(cert, "connection")
        }
        val appSide = appFiltered.filter { cert ->
            !subjectCnContains(cert, "connection")
        }
        if (connection.isEmpty() || appSide.isEmpty()) {
            return null
        }
        val merged = (appSide + connection).distinctBy { it.encoded.contentHashCode() }
        return encodePkcs7Pem(merged)
    }

    fun encodePkcs7Pem(certs: List<X509Certificate>): ByteArray {
        val body = buildString {
            appendLine("-----BEGIN PKCS7-----")
            for (cert in certs) {
                appendLine("-----BEGIN CERTIFICATE-----")
                appendLine(
                    android.util.Base64.encodeToString(
                        cert.encoded,
                        android.util.Base64.NO_WRAP,
                    ),
                )
                appendLine("-----END CERTIFICATE-----")
            }
            appendLine("-----END PKCS7-----")
        }
        return body.toByteArray(Charsets.US_ASCII)
    }
}