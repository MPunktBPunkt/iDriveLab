package lab.idrive.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class JobProtocolTest {
    @Test
    fun `job and result roundtrip the versioned protocol`() {
        val job = ResearchJob(
            jobId = "job-1",
            sessionId = "20261210-194102",
            type = ResearchJobType.ANALYZE_SESSION,
            createdAt = "2026-12-10T18:41:02Z",
        )
        val encoded = JobProtocol.encode(job)
        assertTrue(encoded.contains("\"protocol\":\"idrive-lab-job\""))
        assertTrue(encoded.contains("\"type\":\"analyze_session\""))
        assertEquals(job, JobProtocol.decodeJob(encoded))

        val result = ResearchJobResult(
            jobId = job.jobId,
            sessionId = job.sessionId,
            status = ResearchJobState.COMPLETED.name,
            summary = "no analyzer ran",
            observations = listOf(
                EvidenceObservation(
                    observationId = "OBS-2026-12-10-0001",
                    status = "OBSERVED",
                    claim = "synthetic claim",
                    sessionId = job.sessionId,
                    evidence = listOf("packet-1"),
                ),
            ),
        )
        assertEquals(result, JobProtocol.decodeResult(JobProtocol.encode(result)))
    }

    @Test
    fun `a different protocol name is rejected`() {
        val text = """
            {"protocol":"idrive-research-job","version":1,"jobId":"j","sessionId":"s","type":"analyze_session","createdAt":"t","requestedBy":"android"}
        """.trimIndent()
        assertThrows(IllegalArgumentException::class.java) {
            JobProtocol.decodeJob(text)
        }
    }

    @Test
    fun `every planned job type has a stable wire name`() {
        val names = ResearchJobType.entries.associateWith { type ->
            DomainJson.json.encodeToString(type).trim('"')
        }
        assertEquals(
            setOf(
                "analyze_session",
                "compare_sessions",
                "decode_unknown",
                "inspect_rhmi",
                "inspect_cds",
                "generate_report",
                "run_tests",
            ),
            names.values.toSet(),
        )
    }
}

class EvidenceAndCdsTest {
    @Test
    fun `evidence document and experiment plan roundtrip`() {
        val document = EvidenceDocument(
            observations = listOf(
                EvidenceObservation(
                    observationId = "OBS-1",
                    status = "UNKNOWN",
                    claim = "not yet claimed",
                ),
            ),
        )
        val text = DomainJson.pretty.encodeToString(document)
        assertEquals(document, DomainJson.json.decodeFromString<EvidenceDocument>(text))

        val plan = ExperimentPlan(
            name = "CDS speed placeholder",
            setup = listOf("new session", "authenticate"),
            expected = listOf("property changed events"),
        )
        assertEquals("NOT_RUN", DomainJson.json.decodeFromString<ExperimentPlan>(DomainJson.json.encodeToString(plan)).status)
    }

    @Test
    fun `cds outcomes stay distinct and idents are not invented`() {
        assertEquals(6, CdsOutcome.ALL.distinct().size)
        val observation = CdsObservation(
            timestamp = "2026-12-10T18:41:02Z",
            ident = "UNKNOWN",
            propertyName = "UNKNOWN",
            outcome = CdsOutcome.UNKNOWN,
            evidence = "UNKNOWN",
        )
        val text = DomainJson.json.encodeToString(observation)
        assertFalse(text.contains("speedActual"))
        assertEquals(observation, DomainJson.json.decodeFromString<CdsObservation>(text))
    }
}

class SensitiveTextTest {
    @Test
    fun `password text is removed from fields and short tokens are left alone`() {
        val secret = "hunter2hunter2"
        assertEquals("see [REDACTED] here", SensitiveText.redact("see $secret here", listOf(secret)))
        assertEquals("aa", SensitiveText.redact("aa", listOf("aa")))
        val fields = SensitiveText.redactFields(mapOf("note" to secret, "channel" to "6"), listOf(secret))
        assertEquals("[REDACTED]", fields["note"])
        assertEquals("6", fields["channel"])
    }
}
