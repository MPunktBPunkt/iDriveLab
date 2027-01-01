package lab.idrive.basic.driver

import android.graphics.Color
import lab.idrive.feature.rhmi.telemetry.DriverGForcePanel
import lab.idrive.feature.rhmi.telemetry.DriverGForcePanelState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DriverGForcePanelTest {
    private fun gLat(g: Double) = (g * 9.80665).toFloat()
    private fun gLon(g: Double) = (g * 9.80665).toFloat()

    private fun assertColor(hex: Int, actual: Int, tolerance: Int = 8) {
        val expectedRgb = hex and 0xFFFFFF
        val actualRgb = actual and 0xFFFFFF
        val er = (expectedRgb shr 16) and 0xFF
        val eg = (expectedRgb shr 8) and 0xFF
        val eb = expectedRgb and 0xFF
        val ar = (actualRgb shr 16) and 0xFF
        val ag = (actualRgb shr 8) and 0xFF
        val ab = actualRgb and 0xFF
        assertTrue(kotlin.math.abs(er - ar) <= tolerance)
        assertTrue(kotlin.math.abs(eg - ag) <= tolerance)
        assertTrue(kotlin.math.abs(eb - ab) <= tolerance)
    }

    @Test
    fun step3_state_A_colors() {
        val panel = DriverGForcePanel.renderArgb(
            DriverGForcePanelState(
                lateralMps2 = gLat(0.02),
                longitudinalMps2 = gLon(0.01),
                gasPercent = 0f,
                clutchPressed = true,
                brakePressed = true,
            ),
        )
        assertColor(0x101317, panel.pixel(3, 160))
        assertColor(0x2E86DE, panel.pixel(14, 27))
        assertColor(0xE03131, panel.pixel(172, 27))
        assertColor(0x00C8FF, panel.pixel(132, 173))
        assertColor(0x22272D, panel.pixel(287, 274))
    }

    @Test
    fun step3_state_B_colors() {
        val panel = DriverGForcePanel.renderArgb(
            DriverGForcePanelState(
                lateralMps2 = gLat(0.06),
                longitudinalMps2 = gLon(0.32),
                gasPercent = 65f,
            ),
        )
        assertColor(0x2FB35A, panel.pixel(287, 274))
        assertColor(0xF2C900, panel.pixel(287, 154))
        assertColor(0x00C8FF, panel.pixel(136, 207))
    }

    @Test
    fun step3_state_C_brake_only() {
        val panel = DriverGForcePanel.renderArgb(
            DriverGForcePanelState(
                lateralMps2 = gLat(-0.38),
                longitudinalMps2 = gLon(-0.45),
                brakePressed = true,
            ),
        )
        assertColor(0xE03131, panel.pixel(172, 27))
        assertColor(0x00C8FF, panel.pixel(89, 123))
    }

    @Test
    fun step3_gas_segments_and_g_format() {
        assertEquals(0, DriverGForcePanel.litGasSegments(0f))
        assertEquals(1, DriverGForcePanel.litGasSegments(1f))
        assertEquals(1, DriverGForcePanel.litGasSegments(10f))
        assertEquals(2, DriverGForcePanel.litGasSegments(11f))
        assertEquals(10, DriverGForcePanel.litGasSegments(100f))
        val panel = DriverGForcePanel.renderArgb(
            DriverGForcePanelState(
                lateralMps2 = gLat(0.02),
                longitudinalMps2 = gLon(0.24),
            ),
        )
        val jpeg = DriverGForcePanel.renderJpeg(
            DriverGForcePanelState(
                lateralMps2 = gLat(0.02),
                longitudinalMps2 = gLon(0.24),
            ),
        )
        assertTrue(jpeg.size > 4_000)
        assertColor(Color.rgb(0x10, 0x13, 0x17), panel.pixel(3, 160))
    }
}