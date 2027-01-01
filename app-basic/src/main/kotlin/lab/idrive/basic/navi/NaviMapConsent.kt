package lab.idrive.basic.navi

import android.content.Context

object NaviMapConsent {
    private const val PREFS = "navi_map_consent"
    private const val KEY = "accepted"

    fun isGranted(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, false)

    fun grant(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, true).apply()
    }
}