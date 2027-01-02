package lab.idrive.basic.navi

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Up to ten favourites; stored outside backup/diagnostic export. */
object NaviSavedDestinations {
    private const val FILE = "navi_private_destinations"
    private const val KEY = "items"
    private const val MAX = 10
    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    data class Entry(val name: String, val latitude: Double, val longitude: Double)

    fun load(context: Context): List<Entry> {
        val raw = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<Entry>>(raw) }.getOrDefault(emptyList())
    }

    fun save(context: Context, items: List<Entry>) {
        val trimmed = items.take(MAX)
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, json.encodeToString(trimmed))
            .apply()
    }

    fun add(context: Context, entry: Entry): List<Entry> {
        val next = (load(context).filterNot {
            it.latitude == entry.latitude && it.longitude == entry.longitude
        } + entry).takeLast(MAX)
        save(context, next)
        return next
    }
}