package lab.idrive.feature.rhmi

import lab.idrive.domain.BasicFieldEvent
import lab.idrive.protocol.stream.StreamItem
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class MenuTraceTest {
    @Test
    fun `redaction never turns an ambiguous result into an empty acknowledgement`() {
        val events = mutableListOf<BasicFieldEvent>()
        val trace = MenuTrace({ 0 }) { events += it }
        for (fields in listOf(
            mapOf("resultKind" to "private"),
            mapOf("result" to "private"),
            mapOf("result" to "true", "resultKind" to "MISSING"),
            mapOf("result" to "false"),
            emptyMap(),
        )) {
            trace.receive(StreamItem("_result_rhmi_ackActionEvent", null, emptyMap(), fields, "TEST", false))
        }
        assertEquals(
            listOf("MALFORMED", "MALFORMED", "MALFORMED", "BOOL", "MISSING"),
            events.map { it.fields["resultKind"] },
        )
        assertEquals("false", events[3].fields["result"])
    }

    @Test
    fun `only identifiers and classified metadata reach the export`() {
        val events = mutableListOf<BasicFieldEvent>()
        val trace = MenuTrace({ 0 }) { events += it }
        val fields = mapOf(
            "handle" to "21", "resource" to "DESCRIPTION", "modelId" to "private-label",
            "ident" to "private-ident", "text" to "private-text", "payload" to "private-data",
            "exceptionText" to "private-error", "resultKind" to "STRING", "result" to "123456",
        )
        trace.transmit("rhmi_setResource", 6, fields)
        trace.transmit(
            "rhmi_addActionEventHandler",
            9,
            mapOf("handle" to "22", "ident" to "lab.idrive.basic.rhmi.events", "actionId" to "-1", "payload" to "x"),
        )
        trace.receive(
            StreamItem(
                "_result_rhmi_setResource", byteArrayOf(1, 2, 3),
                mapOf("messageId" to "90", "inReplyTo" to "6"), fields, "TEST", false,
            ),
        )
        assertEquals(
            listOf(
                BasicFieldEvent(0, "TX", "rhmi_setResource", mapOf("handle" to "21", "resource" to "DESCRIPTION"), requestId = 6),
                BasicFieldEvent(
                    0,
                    "TX",
                    "rhmi_addActionEventHandler",
                    mapOf("handle" to "22", "ident" to "lab.idrive.basic.rhmi.events", "actionId" to "-1"),
                    requestId = 9,
                ),
                BasicFieldEvent(
                    0, "RX", "_result_rhmi_setResource",
                    mapOf("handle" to "21", "resultKind" to "STRING", "exceptionText" to "HU_EXCEPTION"),
                    messageId = 90, inReplyTo = 6,
                ),
            ),
            events,
        )
    }
}
