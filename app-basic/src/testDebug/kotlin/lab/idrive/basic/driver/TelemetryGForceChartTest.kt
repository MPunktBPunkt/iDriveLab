package lab.idrive.basic.driver

import lab.idrive.feature.rhmi.telemetry.TelemetryGForceChart
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TelemetryGForceChartTest {
    @Test
    fun renderJpegNonEmptyForGForceSample() {
        val jpeg = TelemetryGForceChart.renderJpeg(0.1f, -0.2f)
        assertTrue(jpeg.size > 200)
    }
}