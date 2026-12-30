package lab.idrive.feature.cds.vehicle

import lab.idrive.feature.cds.CarTelemetry
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TripRecorderTest {
  private val recorder = TripRecorder(minSampleIntervalMs = 0)

  private fun snap(speed: Float?, odo: Int? = null) = VehicleDataSnapshot(
    drive = CarTelemetry(speedKmh = speed, odometerKm = odo),
  )

  @Test
  fun startStopAndStatistics() {
    recorder.start(snapshot = snap(0f, odo = 100), nowMs = 0)
    recorder.onSnapshot(snap(60f, odo = 100), 60_000)
    recorder.onSnapshot(snap(80f, odo = 101), 120_000)
    val finished = recorder.stop(snap(0f, odo = 102), 180_000)!!
    val stats = TripStatistics.compute(finished)
    assertEquals(180_000, stats.durationMs)
    assertEquals(2f, stats.distanceKm)
    assertTrue(stats.maxSpeedKmh == 80f)
  }

  @Test
  fun consumptionSeriesIgnoresZero() {
    val trip = TripRecord(
      id = "t",
      startedMs = 0,
      endedMs = 10_000,
      samples = listOf(
        TripSample(0, speedKmh = 50f, consumptionL100 = 0f),
        TripSample(5_000, speedKmh = 50f, consumptionL100 = 5.2f),
      ),
    )
    val points = ConsumptionSeries.fromTrip(trip)
    assertTrue(points.isNotEmpty())
    assertEquals(5.2f, points.last().litersPer100Km)
  }

  @Test
  fun divisionByZeroSafeAverage() {
    val trip = TripRecord(id = "x", startedMs = 0, endedMs = 1, samples = emptyList())
    val stats = TripStatistics.compute(trip)
    assertNotNull(stats)
    assertEquals(null, stats.averageConsumptionL100)
  }
}