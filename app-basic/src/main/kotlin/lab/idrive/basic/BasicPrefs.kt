package lab.idrive.basic

import android.content.Context

internal object BasicPrefs {
    private const val FILE = "basic_prefs"

    fun expertMode(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getBoolean("expert_mode", false)

    fun setExpertMode(context: Context, enabled: Boolean) {
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("expert_mode", enabled)
            .apply()
    }

    fun menuProfileId(context: Context): String =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getString("menu_profile_id", BasicRhmiCatalog.E22_FIELD_PROFILE_ID)
            ?: BasicRhmiCatalog.E22_FIELD_PROFILE_ID

    fun setMenuProfileId(context: Context, id: String) {
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit()
            .putString("menu_profile_id", id)
            .apply()
    }

    fun driverInvertLateral(context: Context): Boolean =
        prefs(context).getBoolean("driver_g_invert_lat", false)

    fun setDriverInvertLateral(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean("driver_g_invert_lat", value).apply()
    }

    fun driverInvertLongitudinal(context: Context): Boolean =
        prefs(context).getBoolean("driver_g_invert_long", false)

    fun setDriverInvertLongitudinal(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean("driver_g_invert_long", value).apply()
    }

    fun valhallaBaseUrl(context: Context): String =
        prefs(context).getString("valhalla_base_url", lab.idrive.basic.navi.ValhallaRouteClient.DEFAULT_BASE)
            ?: lab.idrive.basic.navi.ValhallaRouteClient.DEFAULT_BASE

    fun setValhallaBaseUrl(context: Context, url: String) {
        prefs(context).edit().putString("valhalla_base_url", url.trim()).apply()
    }

    fun naviSimulation(context: Context): Boolean =
        prefs(context).getBoolean("navi_simulation", false)

    fun setNaviSimulation(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("navi_simulation", enabled).apply()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}