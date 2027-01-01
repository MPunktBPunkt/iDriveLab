package lab.idrive.feature.rhmi

/** Fahrerprofil profile: toolbar press without multimedia shell navigation. */
fun interface FahrerprofilToolbarHandler {
    suspend fun onToolbarPress(actionId: Int): Boolean
}