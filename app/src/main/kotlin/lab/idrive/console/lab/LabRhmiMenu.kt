package lab.idrive.console.lab

import lab.idrive.console.RegisterRow
import lab.idrive.domain.CdsOutcome
import lab.idrive.protocol.etch.RhmiCalls

/** Model / state ids from `assets/lab/rhmi_lab_menu_description.xml`. */
object LabRhmiIds {
    const val STATE_MENU = 100
    const val STATE_LOGO = 101
    const val STATE_VALUES = 102
    const val STATE_FIXED = 103
    const val STATE_CONTROL = 104

    const val MODEL_TITLE = 10
    const val MODEL_BTN_LOGO = 11
    const val MODEL_BTN_VALUES = 12
    const val MODEL_BTN_FIXED = 13
    const val MODEL_BTN_CONTROL = 14
    const val MODEL_LOGO_IMAGE = 30
    const val MODEL_VALUE_1 = 41
    const val MODEL_VALUE_2 = 42
    const val MODEL_VALUE_3 = 43
    const val MODEL_VALUE_4 = 44
    const val MODEL_FIXED_1 = 51
    const val MODEL_FIXED_2 = 52
    const val MODEL_CTRL_A = 61
    const val MODEL_CTRL_B = 62
    const val MODEL_CTRL_REPLY = 70

    const val ACTION_RA_LOGO = 101
    const val ACTION_RA_VALUES = 102
    const val ACTION_RA_FIXED = 103
    const val ACTION_RA_CONTROL = 104
    const val ACTION_RA_CTRL_A = 201
    const val ACTION_RA_CTRL_B = 202

    /** Matches `<focusEvent id="1" …>` in [LabRhmiMenu.DESCRIPTION_ASSET]. */
    const val FOCUS_EVENT_ID = 1

    /** Entry / combined open — `raAction` id=100 in DESCRIPTION. */
    const val ACTION_RA_ENTRY = 100
}

object LabRhmiMenu {
    const val DESCRIPTION_ASSET = "lab/rhmi_lab_menu_description.xml"
    const val LOGO_ASSET = "lab/lab_logo.png"

    val AM_LINES: List<Pair<Int, String>> = listOf(
        444 to "iDriveLab",
        445 to "Logo",
        446 to "Values",
        447 to "Control",
    )

    fun registerReading(registers: List<RegisterRow>, name: String): String {
        val row = registers.find { it.name == name } ?: return "—"
        if (row.outcome != CdsOutcome.RESPONSE && row.reading.isBlank()) {
            return "—"
        }
        return row.reading.take(120).ifBlank { row.outcome }
    }

    fun formatValuesBlock(registers: List<RegisterRow>): List<Pair<Int, String>> {
        return listOf(
            LabRhmiIds.MODEL_VALUE_1 to line(
                "Geschwindigkeit",
                registerReading(registers, "driving.speedActual"),
            ),
            LabRhmiIds.MODEL_VALUE_2 to line(
                "Drehzahl",
                registerReading(registers, "engine.RPMSpeed"),
            ),
            LabRhmiIds.MODEL_VALUE_3 to line(
                "Tank",
                registerReading(registers, "sensors.fuel"),
            ),
            LabRhmiIds.MODEL_VALUE_4 to line(
                "Außentemp.",
                registerReading(registers, "sensors.temperatureExterior"),
            ),
        )
    }

    private fun line(label: String, value: String): String = "$label: $value"

    fun initialContentFrames(
        rhmiHandle: Int,
        logoPng: ByteArray,
        registers: List<RegisterRow>,
        nextId: () -> Long,
        encoding: lab.idrive.protocol.etch.LinkEncoding,
    ): List<ByteArray> {
        val frames = ArrayList<ByteArray>()
        fun text(modelId: Int, value: String) {
            frames += RhmiCalls.rhmiSetDataString(nextId(), rhmiHandle, modelId, value, encoding)
        }
        text(LabRhmiIds.MODEL_TITLE, RhmiCalls.LAB_NAME)
        text(LabRhmiIds.MODEL_BTN_LOGO, "Logo")
        text(LabRhmiIds.MODEL_BTN_VALUES, "Values")
        text(LabRhmiIds.MODEL_BTN_FIXED, "Festwerte")
        text(LabRhmiIds.MODEL_BTN_CONTROL, "Control")
        text(LabRhmiIds.MODEL_FIXED_1, "F20 Lab Build 0.4.x")
        text(LabRhmiIds.MODEL_FIXED_2, "Research / iDriveLab")
        text(LabRhmiIds.MODEL_CTRL_A, "Ping App")
        text(LabRhmiIds.MODEL_CTRL_B, "Lab OK")
        text(LabRhmiIds.MODEL_CTRL_REPLY, "Wähle eine Control-Zeile.")
        formatValuesBlock(registers).forEach { (model, line) -> text(model, line) }
        frames += RhmiCalls.rhmiSetDataImage(
            nextId(),
            rhmiHandle,
            LabRhmiIds.MODEL_LOGO_IMAGE,
            logoPng,
            encoding,
        )
        frames += RhmiCalls.rhmiSetState(nextId(), rhmiHandle, LabRhmiIds.STATE_MENU, encoding)
        return frames
    }
}