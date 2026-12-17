package lab.idrive.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import lab.idrive.domain.CdsPropertyClassification.Quality

class CdsPropertyClassificationTest {
    @Test
    fun `classify matches reference heuristics`() {
        assertEquals(Quality.EMPTY, CdsPropertyClassification.classify(""))
        assertEquals(Quality.ERROR, CdsPropertyClassification.classify("""{"error":401}"""))
        assertEquals(Quality.ERROR, CdsPropertyClassification.classify("""{"child":{"error":400}}"""))
        assertEquals(Quality.SENTINEL, CdsPropertyClassification.classify("""{"a":[-1]}"""))
        assertEquals(Quality.SENTINEL, CdsPropertyClassification.classify("""{"laneBoundaries":{}}"""))
        assertEquals(Quality.VALUE, CdsPropertyClassification.classify("""{"speedActual":0}"""))
        assertEquals(CdsOutcome.PLACEHOLDER, CdsPropertyClassification.outcomeFor(Quality.VALUE, "0"))
        assertEquals(CdsOutcome.INVALID, CdsPropertyClassification.outcomeFor(Quality.ERROR, "605"))
    }
}