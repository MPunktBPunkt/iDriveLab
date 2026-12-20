package lab.idrive.basic

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ExpertCdsScalarTest {
    @Test
    fun extractsTopLevelOrNestedScalar() {
        assertEquals(130.0, ExpertCdsScalar.firstNumber("""{"startStopStatus":130}"""))
        assertEquals(22.0, ExpertCdsScalar.firstNumber("""{"driverSettings":{"desiredTemperature":22.0}}"""))
        assertNull(ExpertCdsScalar.firstNumber("""{"note":"open"}"""))
    }
}