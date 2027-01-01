package lab.idrive.feature.rhmi

/** Fahrerprofil profile: toolbar press without multimedia shell navigation. */
interface FahrerprofilToolbarHandler {
    suspend fun onToolbarPress(actionId: Int): Boolean

    /** Shell image model **471** (recording icon). */
    fun recordingToolbarImageId(): Int = 1002

    /** Shell tooltip model **470**. */
    fun recordingToolbarTooltip(): String = "Aufnahme starten"
}