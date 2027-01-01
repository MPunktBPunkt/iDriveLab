package lab.idrive.basic.driver

/** Fahrerprofil-only HU toolbar: ACK without shell navigation (336 handled elsewhere). */
class DriverHuController(
    private val onToggleView: () -> Unit,
    private val onTripToggle: () -> Unit,
    private val onZeroG: () -> Unit,
    private val onClearPeak: () -> Unit,
) {
    fun handles(actionId: Int): Boolean = actionId in HANDLED

    fun onPress(actionId: Int): Boolean {
        when (actionId) {
            198, 204 -> Unit
            201 -> onToggleView()
            207 -> onTripToggle()
            210 -> onZeroG()
            213 -> onClearPeak()
            else -> return false
        }
        return true
    }

    companion object {
        private val HANDLED = setOf(198, 201, 204, 207, 210, 213)
    }
}