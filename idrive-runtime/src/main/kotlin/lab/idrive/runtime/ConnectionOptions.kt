package lab.idrive.runtime

/**
 * Tunables for [TunnelLoop] / [IdriveConnection]. Defaults match Basic **0.2.0** F20 lab
 * (accessory-first scan, 2.5 s connect, 15 s SAS budget).
 */
data class ConnectionOptions(
    val retryMs: Long = 3_000,
    val connectTimeoutMs: Int = 2_500,
    val loginTimeoutMs: Long = 15_000,
    /** Use the dedicated adb-reverse endpoint exclusively, even if a car is announced. */
    val simulatorOnly: Boolean = false,
) {
    companion object {
        const val SIMULATOR_PORT = 43804
    }
}