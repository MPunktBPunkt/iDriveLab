package lab.idrive.console.security

/**
 * One certificate construction path for a given OEM [appName] and security handle.
 * Wire success is judged only by a 16-byte HU challenge, not by local byte availability.
 */
data class CertStrategy(
    val strategyId: String,
    val appName: String,
    val handle: Int,
    val certBytes: ByteArray,
) {
    val certSha256Prefix: String = sha256Prefix(certBytes)
    val certByteLength: Int = certBytes.size
    val inventory: CertBundleSummary by lazy(LazyThreadSafetyMode.NONE) {
        CertBundleInventory.summarize(certBytes)
    }

    fun toSemantic(extra: Map<String, String> = emptyMap()): Map<String, String> {
        val map = linkedMapOf(
            "strategyId" to strategyId,
            "strategyRole" to CertBundleInventory.strategyRoleHint(strategyId),
            "appName" to appName,
            "securityHandle" to handle.toString(),
            "certByteLength" to certByteLength.toString(),
            "certSha256Prefix" to certSha256Prefix,
        )
        map.putAll(inventory.toSemantic())
        map.putAll(extra)
        return map
    }
}