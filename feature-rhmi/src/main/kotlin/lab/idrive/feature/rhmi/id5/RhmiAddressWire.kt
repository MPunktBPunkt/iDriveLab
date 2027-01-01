package lab.idrive.feature.rhmi.id5

import kotlin.math.roundToInt

/** BMW RHMI Address model **571** (`modelType=Address`) — ten semicolon-separated fields. */
object RhmiAddressWire {
    const val MODEL_ID = 571
    const val NAVIGATE_LINK_EVENT_ID = 2

    fun rhmiCoord(degrees: Double): Int =
        (degrees / 360.0 * 2_147_483_647.0).roundToInt()

    fun formatAddress(
        latitude: Double,
        longitude: Double,
        displayName: String,
        lastName: String = "",
        firstName: String = "",
        street: String = "",
        houseNumber: String = "",
        zip: String = "",
        city: String = "",
        country: String = "",
    ): String {
        fun clean(value: String): String = value.replace(';', ',').replace('\n', ' ').trim()
        return listOf(
            clean(lastName),
            clean(firstName),
            clean(street),
            clean(houseNumber),
            clean(zip),
            clean(city),
            clean(country),
            rhmiCoord(latitude).toString(),
            rhmiCoord(longitude).toString(),
            clean(displayName),
        ).joinToString(";")
    }

    fun semicolonCount(text: String): Int = text.count { it == ';' }
}