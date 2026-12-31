package lab.idrive.domain

import kotlinx.serialization.Serializable

@Serializable
data class BasicConnectionStatusReport(
    val schema: String = Schemas.BASIC_CONNECTION_STATUS,
    val version: Int = Schemas.VERSION,
    val capturedAt: String,
    val capturedAtLocal: String = "",
    val timeZoneId: String = "",
    val app: AppStatusApp,
    val connection: BasicConnectionSnapshot,
    val sasTrace: String = "",
    val sasSecretsSummary: String = "",
    val oemPackages: List<String> = emptyList(),
    val server: BasicStatusServer = BasicStatusServer(),
    val events: List<BasicDiagEvent> = emptyList(),
    val menuHu: BasicMenuHuSnapshot? = null,
    /** Tab Vollbild — eigene `AmMenuClient`-Session (`id5-mirror-lab`). */
    val mirrorHu: BasicMenuHuSnapshot? = null,
)

@Serializable
data class BasicMenuHuSnapshot(
    val selectedProfileId: String = "",
    val selectedTitle: String = "",
    val profileSource: String = "",
    val profileVersion: String = "",
    val descriptionSha256: String = "",
    val descriptionBytes: Int = 0,
    val openBehavior: String = "",
    val amPhase: String = "",
    val amHandle: Int? = null,
    val rhmiPhase: String = "",
    val rhmiHandle: Int? = null,
    val lastCheckResource: String = "",
    val setResourceOutcome: String = "",
    val setResourceElapsedMs: Long? = null,
    val vehicleRelease: String = "ungeklärt",
    val rhmiSteps: List<BasicMenuRhmiStep> = emptyList(),
    val pressCount: Int = 0,
)

@Serializable
data class BasicMenuRhmiStep(
    val id: String,
    val label: String,
    val status: String,
    val detail: String = "",
)

@Serializable
data class BasicConnectionSnapshot(
    val phase: String,
    val myBmwVisible: Boolean,
    val loginClientBound: Boolean,
    val telemetryLive: Boolean,
)

@Serializable
data class BasicStatusServer(
    val host: String = "",
    val port: String = "",
    val username: String = "",
)

@Serializable
data class BasicDiagEvent(
    val at: String,
    val tag: String,
    val message: String,
    val fields: Map<String, String> = emptyMap(),
)

object BasicConnectionStatusReports {
    fun encode(report: BasicConnectionStatusReport): String = DomainJson.pretty.encodeToString(report)
}