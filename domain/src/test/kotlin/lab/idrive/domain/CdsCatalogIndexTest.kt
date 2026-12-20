package lab.idrive.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class CdsCatalogIndexTest {
    @Test
    fun `groups and leaves follow propertyName dots`() {
        val index = CdsCatalogIndex.fromCatalogJson(
            """
            {"properties":[
              {"propertyName":"controls.startStopStatus"},
              {"propertyName":"climate.seatHeatDriver"},
              {"propertyName":"climate.seatHeatPassenger"}
            ]}
            """.trimIndent(),
        )
        assertEquals(listOf("climate", "controls"), index.groups)
        assertEquals(listOf("startStopStatus"), index.leaves("controls"))
        assertEquals("controls.startStopStatus", index.resolve("controls", "startStopStatus"))
        assertNull(index.resolve("controls", "missing"))
    }
}