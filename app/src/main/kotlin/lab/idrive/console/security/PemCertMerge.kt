package lab.idrive.console.security

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.Base64
import org.bouncycastle.asn1.ASN1ObjectIdentifier
import org.bouncycastle.asn1.x509.CertificateList
import org.bouncycastle.cert.X509CRLHolder
import org.bouncycastle.cert.X509CertificateHolder
import org.bouncycastle.cms.CMSAbsentContent
import org.bouncycastle.cms.CMSSignedData
import org.bouncycastle.cms.CMSSignedDataGenerator
import org.bouncycastle.openssl.PEMReader
import org.bouncycastle.openssl.PEMWriter
import org.bouncycastle.util.CollectionStore
import org.bouncycastle.util.Selector
import org.bouncycastle.util.io.pem.PemObject

/**
 * Kit-aligned SAS wire bundle merge ([IDriveConnectKit `CertMangling.mergeBMWCert`](https://github.com/BimmerGestalt/IDriveConnectKitAndroid)).
 * CMS certificate replacement on the APP PKCS#7 is preferred; PEM re-wrap is fallback only.
 */
object PemCertMerge {
    fun mergeBmwCert(appCert: ByteArray, bmwCert: ByteArray): ByteArray? {
        val cms = mergeBmwCertCms(appCert, bmwCert)
        if (cms != null && cms.isNotEmpty()) {
            return cms
        }
        return mergeBmwCertPemFallback(appCert, bmwCert)
    }

    private fun mergeBmwCertPemFallback(appCert: ByteArray, bmwCert: ByteArray): ByteArray? {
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

    private class SelectAllCerts : Selector {
        override fun clone(): Any = this
        override fun match(obj: Any): Boolean = true
    }

    private fun loadCertCms(p7b: ByteArray): CMSSignedData? {
        return runCatching {
            val pem = PEMReader(InputStreamReader(ByteArrayInputStream(p7b))).use { it.readPemObject() }
            CMSSignedData(pem.content)
        }.getOrNull()
    }

    private fun loadCertsBc(p7b: ByteArray): Collection<X509CertificateHolder>? {
        val cms = loadCertCms(p7b) ?: return null
        return cms.certificates.getMatches(SelectAllCerts()).filterIsInstance<X509CertificateHolder>()
    }

    private fun certCn(cert: X509CertificateHolder?): String? {
        val cnId = ASN1ObjectIdentifier("2.5.4.3")
        if (cert == null) {
            return null
        }
        return cert.subject.rdNs.firstOrNull { it.first.type == cnId }?.first?.value?.toString()
    }

    private fun outputCertCms(cert: CMSSignedData): ByteArray {
        val pem = ByteArrayOutputStream()
        PEMWriter(OutputStreamWriter(pem)).use { writer ->
            writer.writeObject(PemObject("PKCS7", cert.encoded))
        }
        return pem.toByteArray()
    }

    private fun mergeBmwCertCms(appCert: ByteArray, bmwCert: ByteArray): ByteArray? {
        val appCerts = loadCertsBc(appCert) ?: return null
        val bmwCerts = loadCertsBc(bmwCert) ?: return null
        val filteredCerts = appCerts.filter { certCn(it) != "a4a_root-ca" }
        val bmwTouchCert = bmwCerts.filter { cert ->
            certCn(cert)?.contains("connection", ignoreCase = true) ?: false
        }
        if (bmwTouchCert.isEmpty()) {
            return null
        }
        val combinedCerts = CollectionStore(filteredCerts + bmwTouchCert)
        val oldCertCMS = loadCertCms(appCert) ?: return null
        val crls = CollectionStore(
            oldCertCMS.crLs.getMatches(SelectAllCerts()).mapNotNull {
                when (it) {
                    is X509CRLHolder -> it
                    is CertificateList -> X509CRLHolder(it)
                    else -> null
                }
            },
        )
        val newCertCMS = CMSSignedData.replaceCertificatesAndCRLs(
            oldCertCMS,
            combinedCerts,
            oldCertCMS.attributeCertificates,
            crls,
        )
        return outputCertCms(newCertCMS)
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
                appendLine(Base64.getEncoder().encodeToString(cert.encoded))
                appendLine("-----END CERTIFICATE-----")
            }
            appendLine("-----END PKCS7-----")
        }
        return body.toByteArray(Charsets.US_ASCII)
    }
}