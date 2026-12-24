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
}