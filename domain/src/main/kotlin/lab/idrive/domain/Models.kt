package lab.idrive.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

object Schemas {
    const val SESSION = "idrive-lab-session"
    const val SESSION_METADATA = "idrive-lab-session-metadata"
    const val CAPABILITIES = "idrive-lab-capabilities"
    const val RHMI_RESOURCES = "idrive-lab-rhmi-resources"
    const val JOB = "idrive-lab-job"
    const val JOB_STATUS = "idrive-lab-status"
    const val JOB_RESULT = "idrive-lab-result"
    const val EVIDENCE = "idrive-lab-evidence"
    const val EXPERIMENT = "idrive-lab-experiment"
    const val PROBE = "idrive-lab-probe"
    const val APP_STATUS = "idrive-lab-app-status"
    const val BASIC_CONNECTION_STATUS = "idrive-basic-connection-status"
    const val CDS_OBSERVATION = "idrive-lab-cds-observation"
    const val VERSION = 1
}

object Direction {
    const val PHONE_TO_HU = "PHONE_TO_HU"
    const val HU_TO_PHONE = "HU_TO_PHONE"
    const val LOCAL = "LOCAL"
}

object CdsOutcome {
    const val RESPONSE = "RESPONSE"
    const val NO_RESPONSE = "NO_RESPONSE"
    const val REJECTED = "REJECTED"
    const val INVALID = "INVALID"
    const val PLACEHOLDER = "PLACEHOLDER"
    const val UNKNOWN = "UNKNOWN"

    val ALL = listOf(RESPONSE, NO_RESPONSE, REJECTED, INVALID, PLACEHOLDER, UNKNOWN)
}

@Serializable
data class PhoneInfo(
    val manufacturer: String,
    val model: String,
    val sdkInt: Int,
)

@Serializable
data class BluetoothEndpoint(
    val name: String,
    val address: String,
    val channel: Int? = null,
)

@Serializable
data class HeadUnitInfo(
    val model: String = "UNKNOWN",
    val evidence: String = "UNKNOWN",
)

@Serializable
data class CapabilityEntry(
    val key: String,
    val value: String,
)

@Serializable
data class CapabilitiesDocument(
    val schema: String = Schemas.CAPABILITIES,
    val schemaVersion: Int = Schemas.VERSION,
    /** `OBSERVED` when this map was received on the wire in this session. */
    val evidence: String = "UNKNOWN",
    val linkProfile: String = "unknown",
    val note: String = "",
    val capturedAt: String? = null,
    val entryCount: Int = 0,
    val items: List<CapabilityEntry> = emptyList(),
)

@Serializable
data class SessionEventRecord(
    val seq: Long,
    val timestamp: String,
    val direction: String,
    val name: String,
    val unknown: Boolean,
    val evidence: String,
    val protocol: Map<String, String> = emptyMap(),
    val semantic: Map<String, String> = emptyMap(),
    val rawHex: String? = null,
    val packetSeq: Long? = null,
)

@Serializable
data class PacketIndexRecord(
    val seq: Long,
    val offset: Long,
    val length: Int,
    val direction: String,
    val timestamp: String,
)

@Serializable
enum class ResearchJobType {
    @SerialName("analyze_session") ANALYZE_SESSION,
    @SerialName("compare_sessions") COMPARE_SESSIONS,
    @SerialName("decode_unknown") DECODE_UNKNOWN,
    @SerialName("inspect_rhmi") INSPECT_RHMI,
    @SerialName("inspect_cds") INSPECT_CDS,
    @SerialName("generate_report") GENERATE_REPORT,
    @SerialName("run_tests") RUN_TESTS,
}

@Serializable
enum class ResearchJobState {
    QUEUED,
    RUNNING,
    COMPLETED,
    FAILED,
}

@Serializable
data class ResearchJob(
    val protocol: String = Schemas.JOB,
    val version: Int = Schemas.VERSION,
    val jobId: String,
    val sessionId: String,
    val type: ResearchJobType,
    val createdAt: String,
    val requestedBy: String = "android",
)

@Serializable
data class ResearchJobStatus(
    val protocol: String = Schemas.JOB_STATUS,
    val version: Int = Schemas.VERSION,
    val jobId: String,
    val sessionId: String,
    val state: ResearchJobState,
    val updatedAt: String,
)

@Serializable
data class ResearchArtifact(
    val path: String,
    val mediaType: String? = null,
)

@Serializable
data class ResearchDifference(
    val path: String,
    val detail: String,
)

@Serializable
data class EvidenceObservation(
    val observationId: String,
    val status: String,
    val claim: String,
    val sessionId: String? = null,
    val evidence: List<String> = emptyList(),
    val timestamp: String? = null,
    val reproduction: String? = null,
    val notes: String? = null,
)

@Serializable
data class ResearchJobResult(
    val protocol: String = Schemas.JOB_RESULT,
    val version: Int = Schemas.VERSION,
    val jobId: String,
    val sessionId: String,
    val status: String,
    val summary: String = "",
    val observations: List<EvidenceObservation> = emptyList(),
    val differences: List<ResearchDifference> = emptyList(),
    val artifacts: List<ResearchArtifact> = emptyList(),
)

@Serializable
data class EvidenceDocument(
    val schema: String = Schemas.EVIDENCE,
    val schemaVersion: Int = Schemas.VERSION,
    val observations: List<EvidenceObservation>,
)

@Serializable
data class ExperimentPlan(
    val schema: String = Schemas.EXPERIMENT,
    val schemaVersion: Int = Schemas.VERSION,
    val name: String,
    val setup: List<String>,
    val expected: List<String>,
    val status: String = "NOT_RUN",
)

@Serializable
data class CdsObservation(
    val schema: String = Schemas.CDS_OBSERVATION,
    val schemaVersion: Int = Schemas.VERSION,
    val timestamp: String,
    val ident: String,
    val propertyName: String,
    val outcome: String,
    val evidence: String,
    val rawEventSeq: Long? = null,
)

object DomainJson {
    val json = Json {
        encodeDefaults = true
        explicitNulls = false
        ignoreUnknownKeys = true
    }

    val pretty = Json {
        encodeDefaults = true
        explicitNulls = false
        ignoreUnknownKeys = true
        prettyPrint = true
    }
}

object JobProtocol {
    fun encode(job: ResearchJob): String = DomainJson.json.encodeToString(job)

    fun decodeJob(text: String): ResearchJob {
        val job = DomainJson.json.decodeFromString<ResearchJob>(text)
        require(job.protocol == Schemas.JOB) { "unexpected job protocol: ${job.protocol}" }
        require(job.version == Schemas.VERSION) { "unsupported job version: ${job.version}" }
        return job
    }

    fun encode(result: ResearchJobResult): String = DomainJson.json.encodeToString(result)

    fun decodeResult(text: String): ResearchJobResult {
        val result = DomainJson.json.decodeFromString<ResearchJobResult>(text)
        require(result.protocol == Schemas.JOB_RESULT) { "unexpected result protocol: ${result.protocol}" }
        require(result.version == Schemas.VERSION) { "unsupported result version: ${result.version}" }
        return result
    }
}

/**
 * Replaces configured secrets in text fields. Raw packet bytes are not scanned:
 * altering them would destroy evidence, and the password is not part of the vehicle stream.
 * Secrets shorter than 8 characters are ignored so a short token cannot punch holes in ordinary text.
 */
object SensitiveText {
    const val REDACTED = "[REDACTED]"

    fun redact(value: String, secrets: Collection<String>): String {
        var text = value
        for (secret in secrets) {
            if (secret.length >= 8 && secret in text) {
                text = text.replace(secret, REDACTED)
            }
        }
        return text
    }

    fun redactFields(fields: Map<String, String>, secrets: Collection<String>): Map<String, String> {
        if (secrets.none { it.length >= 8 }) {
            return fields
        }
        return fields.mapValues { (_, value) -> redact(value, secrets) }
    }
}
