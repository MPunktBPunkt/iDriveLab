package lab.idrive.domain

import kotlinx.serialization.Serializable

@Serializable
data class AppStatusReport(
    val schema: String = Schemas.APP_STATUS,
    val version: Int = Schemas.VERSION,
    val capturedAt: String,
    val capturedAtLocal: String = "",
    val timeZoneId: String = "",
    val app: AppStatusApp,
    val link: AppStatusLink,
    val probe: AppStatusProbe,
    val server: AppStatusServer,
    val oemPackages: List<String> = emptyList(),
    /** Filenames present under files/secrets/ (no cert bytes). */
    val sasSecretsSummary: String = "",
    val notice: String = "",
    val liveTail: List<String> = emptyList(),
    val sessions: List<AppStatusSession> = emptyList(),
)

@Serializable
data class AppStatusApp(
    val versionName: String,
    val versionCode: Int,
    val manufacturer: String,
    val model: String,
    val sdkInt: Int,
)

@Serializable
data class AppStatusLink(
    val phase: String,
    val socketActive: Boolean,
    val btAclUp: Boolean = false,
    val bclHandshake: Boolean = false,
    val peerName: String = "",
    val peerAddress: String = "",
    val viaChannel: Boolean = true,
    val lastEvent: String = "",
    val authPhase: String = "",
    val authDetail: String = "",
    /** Compact OEM cert context (sha prefix, appName, oem package) for remote triage. */
    val sasTrace: String = "",
    val registerSummary: List<AppStatusRegister> = emptyList(),
)

@Serializable
data class AppStatusRegister(
    val name: String,
    val outcome: String,
    val reading: String,
)

@Serializable
data class AppStatusProbe(
    val filePresent: Boolean,
    val label: String = "",
    val minAppVersion: String = "",
    val customLines: Boolean,
    val customRegisters: Boolean,
)

@Serializable
data class AppStatusServer(
    val host: String,
    val port: Int,
    val username: String,
    val passwordSaved: Boolean,
)

@Serializable
data class AppStatusSession(
    val sessionId: String,
    val state: String,
    val startedAt: String,
    val bluetooth: String,
    val rfcomm: String,
    val bcl: String,
    val etch: String,
    val eventCount: Int,
    val unknownCount: Int,
    val capabilityEntries: Int? = null,
)

object AppStatusReports {
    fun encode(report: AppStatusReport): String = DomainJson.pretty.encodeToString(report)
}