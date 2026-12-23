package lab.idrive.protocol

import lab.idrive.protocol.etch.LinkEncoding
import lab.idrive.protocol.etch.RhmiInstallation
import lab.idrive.protocol.etch.RhmiResourceType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RhmiInstallationTest {
    private fun started(): RhmiInstallation {
        var id = 1L
        return RhmiInstallation(
            mapOf(RhmiResourceType.DESCRIPTION to byteArrayOf(1)),
            LinkEncoding.TCP_ETCH,
            nextMessageId = { id++ },
        ).also { it.start() }
    }

    @Test
    fun `create requires a valid positive handle and no error`() {
        for (reply in listOf(
            emptyMap(), mapOf("result" to "0"), mapOf("result" to "-1"),
            mapOf("result" to "21", "exceptionText" to "rejected"),
            mapOf("result" to "21", "resultKind" to "MALFORMED"),
            mapOf("result" to "21", "resultKind" to "STRING"),
        )) {
            val install = started()
            assertNull(install.accept("_result_rhmi_create", reply))
            assertNull(install.handle)
            assertNull(install.pendingId)
            assertNotNull(install.failure)
        }
    }

    @Test
    fun `each void step accepts missing values but stops on rejection or ambiguous results`() {
        val steps = listOf("setResource", "initialize", "addHmiEventHandler", "addActionEventHandler")
        for (failedStep in steps) {
            for ((reply, expected) in listOf(
                mapOf("exceptionText" to "rejected", "resultKind" to "MALFORMED") to "rejected",
                mapOf("resultKind" to "MALFORMED") to "MALFORMED",
                mapOf("resultKind" to "BOOL", "result" to "false") to "ERROR",
                mapOf("resultKind" to "INT", "result" to "0") to "ERROR",
                mapOf("resultKind" to "INT", "result" to "2") to "UNKNOWN",
                mapOf("resultKind" to "STRING", "result" to "true") to "MALFORMED",
                mapOf("resultKind" to "BYTES") to "MALFORMED",
                mapOf("resultKind" to "MISSING", "result" to "true") to "MALFORMED",
            )) {
                val install = started()
                install.accept("_result_rhmi_create", mapOf("result" to "21"))
                install.accept("_result_rhmi_checkResource", mapOf("result" to "false"))
                for (step in steps.takeWhile { it != failedStep }) {
                    val empty = mapOf("method" to step, "resultKind" to "MISSING", "exceptionText" to " ")
                    assertNotNull(install.accept("_result_rhmi_$step", empty))
                }
                assertNull(install.accept("_result_rhmi_$failedStep", reply))
                assertTrue(install.failure?.contains(expected) == true, "$failedStep: $reply")
                assertNull(install.pendingId)
                assertNull(install.accept("_result_rhmi_$failedStep", emptyMap()))
                assertFalse(install.ready)
            }
        }
    }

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