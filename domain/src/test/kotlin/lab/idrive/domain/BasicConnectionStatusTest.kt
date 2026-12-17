package lab.idrive.domain

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BasicConnectionStatusTest {
    @Test
    fun encodesSchema() {
        val report = BasicConnectionStatusReport(
            capturedAt = "2026-12-17T08:00:00Z",
            app = AppStatusApp("0.1.10", 11, "OnePlus", "CPH2581", 36),
            connection = BasicConnectionSnapshot(
                phase = "CONNECTED",
                myBmwVisible = true,
                loginClientBound = true,
                telemetryLive = false,
            ),
            events = listOf(
                BasicDiagEvent("2026-12-17T08:00:01Z", "sas", "login_result", mapOf("outcome" to "rejected")),
            ),
        )
        val text = BasicConnectionStatusReports.encode(report)
        assertTrue(text.contains("idrive-basic-connection-status"))
        assertTrue(text.contains("CONNECTED"))
    }
}