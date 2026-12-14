package lab.idrive.console.bluetooth

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LabRfcommPreflightTest {
    @Test
    fun sppConflictMessageWhenMyBmwRunning() {
        val msg = LabRfcommPreflight.sppConflictMessage(listOf(LabRfcommPreflight.MYBMW_PACKAGE))
        assertNotNull(msg)
        assertTrue(msg!!.contains("myBMW"))
        assertTrue(msg.contains("Kanal 6"))
    }

    @Test
    fun noConflictMessageWhenEmpty() {
        assertNull(LabRfcommPreflight.sppConflictMessage(emptyList()))
    }

    @Test
    fun idriveSimMacRecognized() {
        assertTrue(LabRfcommPreflight.isIdriveSimHu("00:1A:7D:DA:71:02"))
        assertEquals(false, LabRfcommPreflight.isIdriveSimHu("00:11:22:33:44:55"))
    }
}