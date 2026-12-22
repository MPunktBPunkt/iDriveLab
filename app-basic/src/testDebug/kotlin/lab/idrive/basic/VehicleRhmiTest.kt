package lab.idrive.basic

import lab.idrive.domain.CdsPropertyClassification
import lab.idrive.domain.CounterRate
import lab.idrive.feature.cds.CarTelemetry
import lab.idrive.feature.cds.withCdsEvent
import lab.idrive.feature.rhmi.BasicRhmiMinimal
import lab.idrive.runtime.CdsEvent
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class VehicleRhmiTest {
    private fun text(id: Int) = when (id) {
        R.string.value_unknown -> "—"
        R.string.unit_rpm -> "U/min"
        R.string.unit_kmh -> "km/h"
        R.string.gear_reverse_letter -> "R"
        R.string.menu_gear_code -> "Rohcode"
        else -> "Label"
    }

    @Test
    fun cdsEventsFeedFiveRowsWithoutLeakingOtherProperties() {
        val rate = CounterRate()
        val inputs = mapOf(
            "driving.speedActual" to """{"speedActual":0}""",
            "engine.RPMSpeed" to """{"RPMSpeed":850.6}""",
            "driving.gear" to """{"gear":2}""",
            "sensors.fuel" to """{"fuel":{"tanklevel":42,"range":709}}""",
        )
        val telemetry = inputs.entries.fold(CarTelemetry()) { current, (name, raw) ->
            current.withCdsEvent(CdsEvent(name, raw, CdsPropertyClassification.classify(raw)), rate, 0)
        }
        val rows = telemetry.vehicleRows(::text)
        assertEquals(
            mapOf(41 to "Label: 0 km/h", 42 to "Label: 851 U/min", 43 to "Label: R", 44 to "Label: 42 l", 45 to "Label: 709 km"),
            rows,
        )
        assertEquals(rows, telemetry.copy(gpsLongitude = 11.0, torqueNm = 200f).vehicleRows(::text))
        assertEquals("Label: Rohcode 0", telemetry.copy(gearCode = 0).vehicleRows(::text)[43])
        assertTrue(CarTelemetry(rpm = Float.NaN).vehicleRows(::text).values.all { it == "Label: —" })
    }

    @Test
    fun assetMatchesLiveModelsAndActions() {
        val xml = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File("src/main/assets/rhmi/rhmi_basic_vehicle_description.xml"))
        fun ids(tag: String, attr: String = "id"): List<Int> {
            val nodes = xml.getElementsByTagName(tag)
            return (0 until nodes.length).map { nodes.item(it).attributes.getNamedItem(attr).nodeValue.toInt() }
        }

        val rows = CarTelemetry().vehicleRows(::text)
        val open = BasicRhmiMinimal.OPEN_BEHAVIOR
        assertEquals(rows.keys.toList(), ids("label", "model"))
        assertEquals(listOf(open.labelModelId), ids("button", "model"))
        assertTrue(ids("raDataModel").containsAll(rows.keys + requireNotNull(open.labelModelId)))
        assertEquals(listOf(open.stateId), ids("hmiState"))
        assertEquals(listOf(open.focusEventId), ids("focusEvent"))
        assertEquals(listOf(BasicRhmiMinimal.ENTRY_ACTION_ID), ids("entryButton", "action"))
        assertEquals(listOf(VEHICLE_REFRESH_ACTION), ids("button", "action"))
        assertEquals(ids("entryButton", "action") + ids("button", "action"), ids("raAction"))
    }
}
