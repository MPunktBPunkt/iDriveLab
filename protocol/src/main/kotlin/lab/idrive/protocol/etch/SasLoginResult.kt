package lab.idrive.protocol.etch

import lab.idrive.protocol.indexOfSubsequence
import lab.idrive.protocol.writeU32

/**
 * Interprets `_result_sas_login` bodies from the HU.
 *
 * A bare outer method name is not proof of success: negative F20 captures embed
 * `SecurityException` inside the result envelope (FIELD_AUTH_PROBE 2026-11-18).
 */
object SasLoginResult {
    fun decode(body: ByteArray): Map<String, String> {
        val semantic = linkedMapOf<String, String>()
        val exceptionText = findLoginExceptionText(body)
        if (exceptionText != null) {
            semantic["authOutcome"] = "rejected"
            semantic["loginResultKind"] = "exception"
            semantic["exceptionText"] = exceptionText.take(180)
            return semantic
        }
        if (containsSecurityExceptionType(body)) {
            val text = EtchStrings.collectAll(body)
                .firstOrNull { it.length in 8..180 }
            semantic["authOutcome"] = "rejected"
            semantic["loginResultKind"] = "security_exception_type"
            text?.let { semantic["exceptionText"] = it.take(180) }
            return semantic
        }

        val strings = EtchStrings.collectAll(body)
        val failure = strings.firstOrNull { looksLikeLoginFailure(it) }
        if (failure != null) {
            semantic["authOutcome"] = "rejected"
            semantic["loginResultKind"] = "failure_string"
            semantic["exceptionText"] = failure.take(180)
            return semantic
        }

        if (looksLikeVoidSuccess(body, strings)) {
            semantic["authOutcome"] = "accepted"
            semantic["loginResultKind"] = "void_success"
            return semantic
        }

        semantic["authOutcome"] = "unknown"
        semantic["loginResultKind"] = "unclassified"
        if (strings.isNotEmpty()) {
            semantic["exceptionText"] = strings.maxBy { it.length }.take(180)
        }
        return semantic
    }

    private fun containsSecurityExceptionType(body: ByteArray): Boolean {
        val needle = byteArrayOf(EtchConstants.TC_INT) + u32(EtchSdbm.bmwRemoting("SecurityException"))
        return indexOfSubsequence(body, needle, 0) >= 0
    }

    private fun findLoginExceptionText(body: ByteArray): String? {
        val strings = EtchStrings.collectAll(body)
        strings.firstOrNull { it.contains("SecurityException", ignoreCase = true) }?.let { return it }
        strings.firstOrNull { it.contains("ServiceException", ignoreCase = true) }?.let { return it }
        EtchFieldReader.stringField(body, EtchFields.value)?.let { return it }
        EtchFieldReader.stringField(body, EtchFields.result)?.let { text ->
            if (looksLikeLoginFailure(text)) {
                return text
            }
        }
        return null
    }

    private fun looksLikeLoginFailure(text: String): Boolean {
        if (text.length < 8) {
            return false
        }
        return text.contains("Exception", ignoreCase = true) ||
            text.contains("denied", ignoreCase = true) ||
            text.contains("invalid", ignoreCase = true) ||
            text.contains("expired", ignoreCase = true) ||
            text.contains("login attempt", ignoreCase = true)
    }

    private fun looksLikeVoidSuccess(body: ByteArray, strings: List<String>): Boolean {
        if (strings.any { looksLikeLoginFailure(it) }) {
            return false
        }
        if (containsSecurityExceptionType(body)) {
            return false
        }
        return body.size <= 64 || strings.isEmpty()
    }
}

private fun u32(value: UInt): ByteArray {
    val out = ByteArray(4)
    writeU32(out, 0, value.toLong())
    return out
}