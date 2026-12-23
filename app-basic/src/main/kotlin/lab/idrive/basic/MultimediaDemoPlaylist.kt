package lab.idrive.basic

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import lab.idrive.feature.rhmi.RhmiMultimediaTrack
import org.json.JSONArray
import java.io.ByteArrayOutputStream

internal object MultimediaDemoPlaylist {
    fun load(context: Context): List<RhmiMultimediaTrack> = runCatching {
        val entries = context.assets.open("multimedia-demo-playlist.json").bufferedReader().use { text ->
            JSONArray(text.readText())
        }
        buildList {
            for (index in 0 until entries.length()) {
                val item = entries.getJSONObject(index)
                val title = item.getString("title")
                val artist = item.getString("artist")
                val color = Color.parseColor(item.optString("color", "#607D8B"))
                add(RhmiMultimediaTrack(title, artist, jpeg(color)))
            }
        }
    }.getOrDefault(emptyList())

    private fun jpeg(color: Int): ByteArray {
        val bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.RGB_565)
        bitmap.eraseColor(color)
        return ByteArrayOutputStream().use { stream ->
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 85, stream))
            stream.toByteArray()
        }
    }
}