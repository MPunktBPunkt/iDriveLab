package lab.idrive.feature.cds.vehicle

import lab.idrive.domain.CdsPropertyClassification.Quality
import lab.idrive.runtime.CdsEvent
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class VehicleDataProviderTest {
    private val provider = VehicleDataProvider()

    @Test
    fun initialSnapshotEmpty() {
        assertNull(provider.snapshot.drive.speedKmh)
        assertTrue(provider.subscriptionProperties().contains("engine.temperature"))
    }

    @Test
    fun appliesSpeedAndTracksObservation() {
        val event = CdsEvent(
            property = "driving.speedActual",
            raw = """{"speedActual":73}""",
            quality = Quality.VALUE,
        )
        provider.onEvent(event, 1_000)
        assertEquals(73f, provider.snapshot.drive.speedKmh)
        val obs = provider.observation("driving.speedActual")!!
        assertEquals(1, obs.updateCount)
        assertEquals(1_000, obs.firstSeenMs)
    }

    @Test
    fun unknownValueNotCoercedToZero() {
        provider.onEvent(
            CdsEvent("driving.gear", """{"gear":0}""", Quality.VALUE),
            2_000,
        )
        assertEquals(0, provider.snapshot.drive.gearCode)
        provider.onEvent(
            CdsEvent("driving.gear", "", Quality.EMPTY),
            3_000,
        )
        assertEquals(0, provider.snapshot.drive.gearCode)
    }

    @Test
    fun engineTemperatureParsed() {
        provider.onEvent(
            CdsEvent(
                "engine.temperature",
                """{"temperature":{"engine":43,"oil":92}}""",
                Quality.VALUE,
            ),
            4_000,
        )
        assertEquals(43, provider.snapshot.engineTempC)
        assertEquals(92, provider.snapshot.oilTempC)
    }
}