package lab.idrive.security

/**
 * High-level SAS login steps for UI or logging. No cert bytes, challenges, or signatures.
 */
enum class SasAuthPhase {
    START,
    STRATEGY,
    CERT_SENT,
    CHALLENGE,
    SIGNING,
    LOGIN_SENT,
    LOGIN_RESULT,
    COMPLETE,
    FAILED,
}

data class SasAuthEvent(
    val phase: SasAuthPhase,
    val fields: Map<String, String> = emptyMap(),
)

fun interface SasAuthListener {
    fun onEvent(event: SasAuthEvent)
}