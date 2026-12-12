package lab.idrive.protocol.etch

import lab.idrive.protocol.toHex

/**
 * Interprets `_result_sas_certificate` bodies from the HU.
 *
 * Success is **only** a well-formed Etch `TC_BYTES` result field of length 16.
 * On a real F20, a rejection often carries a human-readable exception string
 * (sometimes with non-challenge bytes before `TC_STRING`) — not a challenge.
 * Evidence: iDriveLab session 20261211-153600, iDriveSim F20-SAS-AUTHENTISIERUNG.md.
 */
object SasCertificateResult {
    fun decode(body: ByteArray): Map<String, String> {
        val semantic = linkedMapOf<String, String>()
        val errorText = findCertificateErrorText(body)

        val challenge = EtchFieldReader.bytesField(body, EtchFields.result)
        if (challenge != null && challenge.size == 16 && errorText == null) {
            semantic["challengeLength"] = "16"
            semantic["challengeHex"] = challenge.toHex()
            semantic["authOutcome"] = "challenge"
            semantic["resultKind"] = "challenge_bytes"
            return semantic
        }

        if (errorText != null) {
            semantic["certificateError"] = errorText.take(180)
            semantic["authOutcome"] = "rejected"
            semantic["resultKind"] = "exception"
            if (challenge != null) {
                semantic["challengeLength"] = challenge.size.toString()
            }
            return semantic
        }

        EtchFieldReader.stringField(body, EtchFields.result)?.let { text ->
            semantic["certificateError"] = text.take(180)
            semantic["authOutcome"] = "rejected"
            semantic["resultKind"] = "result_string"
            return semantic
        }
        EtchFieldReader.stringField(body, EtchFields.value)?.let { text ->
            semantic["certificateError"] = text.take(180)
            semantic["authOutcome"] = "rejected"
            semantic["resultKind"] = "value_string"
            return semantic
        }

        if (challenge != null) {
            semantic["challengeLength"] = challenge.size.toString()
            semantic["certificateError"] = "unexpected challenge length ${challenge.size}"
            semantic["authOutcome"] = "rejected"
            semantic["resultKind"] = "bad_bytes"
        }
        return semantic
    }

    private fun findCertificateErrorText(body: ByteArray): String? {
        val strings = EtchStrings.collectAll(body)
        val cert = strings.firstOrNull { text ->
            text.contains("Certificate", ignoreCase = true) ||
                text.contains("expired", ignoreCase = true) ||
                text.contains("invalid", ignoreCase = true)
        }
        if (cert != null) {
            return cert
        }
        strings.filter { it.length in 12..180 }
            .maxByOrNull { it.length }
            ?.let { return it }

        val latin = String(body, Charsets.ISO_8859_1)
        val match = CERT_ERROR_PATTERN.find(latin)
        return match?.value?.trim()
    }

    private val CERT_ERROR_PATTERN =
        Regex(
            """(Certificate[\x20-\x7e]{4,120}|Too many login attempts\.?)""",
            RegexOption.IGNORE_CASE,
        )
}