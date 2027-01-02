package lab.idrive.basic.navi

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class NaviGeoUriTest {
    private fun target(lat: Double, lon: Double, label: String? = null) =
        NaviGeoUri.Result.Target(lat, lon, label)

    @Test
    fun parses_common_geo_links() {
        assertEquals(target(54.12, 11.25), NaviGeoUri.parse("geo:54.12,11.25"))
        assertEquals(target(54.12, 11.25), NaviGeoUri.parse("geo:54.12,11.25?z=15"))
        assertEquals(target(54.12, 11.25, "LabTest"), NaviGeoUri.parse("geo:54.12,11.25?q=LabTest"))
        assertEquals(target(54.12, 11.25, "Am Hafen"), NaviGeoUri.parse("geo:0,0?q=54.12,11.25(Am+Hafen)"))
        assertEquals(target(54.12, 11.25), NaviGeoUri.parse("geo:54.12,11.25;u=35"))
    }

    @Test
    fun address_only_is_not_null_island() {
        assertEquals(NaviGeoUri.Result.AddressOnly("Hafenstr. 1, Musterort"), NaviGeoUri.parse("geo:0,0?q=Hafenstr.%201%2C%20Musterort"))
        assertEquals(NaviGeoUri.Result.Invalid, NaviGeoUri.parse("geo:0,0"))
        assertEquals(NaviGeoUri.Result.Invalid, NaviGeoUri.parse("geo:200,11"))
        assertEquals(NaviGeoUri.Result.Invalid, NaviGeoUri.parse(null))
    }
}