package lab.idrive.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AppStatusTest {
    @Test
    fun `status report round trips through json`() {
        val report = AppStatusReport(
            capturedAt = "2026-12-11T12:20:00Z",
            app = AppStatusApp("0.3.2", 5, "OnePlus", "CPH2581", 35),
            link = AppStatusLink(
                phase = "CONNECTING",
                socketActive = true,
                peerName = "iDriveSim",
                lastEvent = "RFCOMM_OPEN",
            ),
            probe = AppStatusProbe(
                filePresent = true,
                label = "Lab",
                customLines = false,
                customRegisters = true,
            ),
            server = AppStatusServer("192.168.1.1", 22, "martin", passwordSaved = true),
            oemPackages = listOf("de.bmw.connected.mobile20.eu"),
            notice = "Test",
            liveTail = listOf("12:20  LOCAL  RFCOMM_OPEN"),
        )
        val text = AppStatusReports.encode(report)
        assertTrue(text.contains("idrive-lab-app-status"))
        assertTrue(text.contains("de.bmw.connected.mobile20.eu"))
        val decoded = DomainJson.json.decodeFromString<AppStatusReport>(text)
        assertEquals(report.app.versionName, decoded.app.versionName)
        assertEquals(report.oemPackages, decoded.oemPackages)
    }
}