package lab.idrive.protocol

import lab.idrive.protocol.etch.LinkEncoding
import lab.idrive.protocol.etch.RhmiInstallation
import lab.idrive.protocol.etch.RhmiResourceType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RhmiInstallationTest {
    @Test
    fun `cached resource skips setResource`() {
        var id = 1L
        val xml = "<pluginApps/>".encodeToByteArray()
        val install = RhmiInstallation(
            mapOf(RhmiResourceType.DESCRIPTION to xml),
            LinkEncoding.TCP_ETCH,
            nextMessageId = { id++ },
        )
        install.start()
        assertNotNull(install.pendingId)
        var next = install.accept("_result_rhmi_create", mapOf("result" to "21"))
        assertNotNull(next)
        next = install.accept("_result_rhmi_checkResource", mapOf("result" to "1"))
        assertNotNull(next)
        assertEquals("rhmi_initialize", install.operation)
        install.accept("_result_rhmi_initialize", emptyMap())
        install.accept("_result_rhmi_addHmiEventHandler", emptyMap())
        install.accept("_result_rhmi_addActionEventHandler", emptyMap())
        assertTrue(install.ready)
        assertEquals(21, install.handle)
    }

    @Test
    fun `setResource failure aborts`() {
        var id = 1L
        val install = RhmiInstallation(
            mapOf(RhmiResourceType.DESCRIPTION to byteArrayOf(1, 2, 3)),
            LinkEncoding.TCP_ETCH,
            nextMessageId = { id++ },
        )
        install.start()
        install.accept("_result_rhmi_create", mapOf("result" to "5"))
        install.accept("_result_rhmi_checkResource", mapOf("result" to "0"))
        install.accept("_result_rhmi_setResource", mapOf("exceptionText" to "setResource failed."))
        assertEquals("setResource failed.", install.failure)
    }

    @Test
    fun `boolean true check skips setResource`() {
        var id = 1L
        val install = RhmiInstallation(
            mapOf(RhmiResourceType.DESCRIPTION to byteArrayOf(7)),
            LinkEncoding.TCP_ETCH,
            nextMessageId = { id++ },
        )
        install.start()
        install.accept("_result_rhmi_create", mapOf("result" to "9"))
        val next = install.accept(
            "_result_rhmi_checkResource",
            mapOf("result" to "true", "resultKind" to "BOOL"),
        )
        assertNotNull(next)
        assertEquals("rhmi_initialize", install.operation)
    }

    @Test
    fun `ambiguous checkResource fails closed`() {
        var id = 1L
        val install = RhmiInstallation(
            mapOf(RhmiResourceType.DESCRIPTION to byteArrayOf(9)),
            LinkEncoding.TCP_ETCH,
            nextMessageId = { id++ },
        )
        install.start()
        install.accept("_result_rhmi_create", mapOf("result" to "3"))
        install.accept("_result_rhmi_checkResource", emptyMap())
        assertTrue(install.failure?.contains("unklares result") == true)
    }
}