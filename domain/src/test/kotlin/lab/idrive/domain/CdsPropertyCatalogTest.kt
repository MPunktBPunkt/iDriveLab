package lab.idrive.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CdsPropertyCatalogTest {
    @Test
    fun `catalog loads Kit idents and excludes VIN`() {
        val names = CdsPropertyCatalog.propertyNames
        assertTrue(names.size >= 260)
        assertTrue("driving.speedActual" in names)
        assertTrue("vehicle.VIN" !in names)
        assertEquals("42", CdsPropertyCatalog.identFor("driving.speedActual"))
        assertEquals("71", CdsPropertyCatalog.identFor("sensors.fuel"))
    }

    @Test
    fun `probe expands full catalog`() {
        val json = """
            {
              "schema": "idrive-lab-probe",
              "version": 1,
              "cdsUseFullCatalog": true,
              "registers": [],
              "registerIdents": {}
            }
        """.trimIndent()
        val plan = ProbePlan.parse(json)
        assertEquals(CdsPropertyCatalog.propertyNames.size, plan.registers.size)
        assertEquals("83", plan.registerIdent("vehicle.language"))
    }
}