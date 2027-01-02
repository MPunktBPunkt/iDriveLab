package lab.idrive.basic.navi

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ValhallaRouteClientTest {
    @Test
    fun parses_fixture_trip() {
        val json = """
            {"trip":{"summary":{"length":1.2,"time":180},"legs":[{"shape":"}_p~iF~ps|U_ulLnnqC_mqNvxq`@","maneuvers":[
            {"instruction":"Fahren Sie nach Norden.","length":0.5,"time":60},
            {"instruction":"Biegen Sie rechts ab.","length":0.7,"time":120}
            ]}]}}
        """.trimIndent()
        val plan = ValhallaRouteClient.parseResponse(json)
        assertEquals(1.2, plan.distanceKm, 0.01)
        assertEquals(180, plan.durationSec)
        assertTrue(plan.line.isNotEmpty())
        assertEquals(2, plan.maneuvers.size)
    }

    @Test
    fun polyline_decoder_roundtrip_grid() {
        val encoded = PolylineDecoder.decode("}_p~iF~ps|U_ulLnnqC_mqNvxq`@", precision = 5)
        assertTrue(encoded.size >= 2)
    }
}