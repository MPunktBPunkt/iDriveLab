package lab.idrive.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CdsGroupTest {
    @Test
    fun `every grouped property has a catalog ident`() {
        for (group in CdsGroup.entries) {
            for (name in group.properties) {
                assertTrue(name in CdsPropertyCatalog.identsByName, "$group: $name")
            }
        }
    }

    @Test
    fun `no property belongs to two groups`() {
        val all = CdsGroup.entries.flatMap { it.properties }
        assertEquals(all.size, all.toSet().size)
    }

    @Test
    fun `union keeps declaration order without duplicates`() {
        val union = CdsGroup.propertiesOf(listOf(CdsGroup.MILEAGE, CdsGroup.FUEL, CdsGroup.MILEAGE))
        assertEquals(
            listOf("driving.odometer", "sensors.fuel", "driving.averageConsumption", "engine.consumption"),
            union.toList(),
        )
    }
}
