package lab.idrive.runtime

import android.util.Log
import java.time.Instant
import java.util.ArrayDeque

/** In-memory connection/SAS trail for remote triage. No secrets, no payloads. */
object ConnectionDiagLog {
    private const val CAPACITY = 80
    private val lock = Any()
    private val entries = ArrayDeque<Entry>(CAPACITY)

    data class Entry(
        val epochMillis: Long,
        val tag: String,
        val message: String,
        val fields: Map<String, String>,
    )

    fun event(tag: String, message: String, fields: Map<String, String> = emptyMap()) {
        val row = Entry(System.currentTimeMillis(), tag, message, fields)
        synchronized(lock) {
            if (entries.size >= CAPACITY) entries.removeFirst()
            entries.addLast(row)
        }
        val extra = if (fields.isEmpty()) "" else " $fields"
        runCatching {
            Log.i("ConnectionDiag", "${tag}/${message}$extra")
        }
    }

    fun snapshot(): List<Entry> = synchronized(lock) { entries.toList() }

    fun isoTime(epochMillis: Long): String = Instant.ofEpochMilli(epochMillis).toString()
}