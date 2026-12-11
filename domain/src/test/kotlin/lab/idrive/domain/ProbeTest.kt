package lab.idrive.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class ProbeTest {
    @Test
    fun `a probe replaces lines and registers`() {
        val plan = ProbePlan.parse(
            """
            {
              "schema": "idrive-lab-probe",
              "version": 1,
              "lines": [{"modelId": 444, "text": "Zeile"}],
              "registers": ["vehicle.language"]
            }
            """.trimIndent(),
        )
        assertEquals(listOf(444 to "Zeile"), plan.lines)
        assertEquals(listOf("vehicle.language"), plan.registers)
    }

    @Test
    fun `minAppVersion is checked`() {
        val plan = ProbePlan.parse(
            """
            {
              "schema": "idrive-lab-probe",
              "version": 1,
              "minAppVersion": "0.3.0"
            }
            """.trimIndent(),
        )
        plan.requireCompatible("0.3.1")
        assertThrows(IllegalArgumentException::class.java) {
            plan.requireCompatible("0.2.9")
        }
    }

    @Test
    fun `vehicle VIN is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            ProbePlan.parse(
                """
                {"schema":"idrive-lab-probe","version":1,"registers":["vehicle.VIN"]}
                """.trimIndent(),
            )
        }
    }
}
