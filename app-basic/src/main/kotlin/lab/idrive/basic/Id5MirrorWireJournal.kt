package lab.idrive.basic

import lab.idrive.domain.BasicFieldEvent
import org.json.JSONArray
import org.json.JSONObject

/** Mirror-session RHMI wire trace (`TX` / `LOCAL` outcomes) for Vollbild diagnose export. */
object Id5MirrorWireJournal {
    private val lock = Any()
    private val events = ArrayList<BasicFieldEvent>(256)
    private const val MAX = 400

    fun reset() {
        synchronized(lock) {
            events.clear()
        }
    }

    fun ingest(event: BasicFieldEvent) {
        synchronized(lock) {
            if (events.size >= MAX) events.removeAt(0)
            events.add(event)
        }
    }

    fun toJsonArray(): JSONArray {
        val arr = JSONArray()
        synchronized(lock) {
            for (e in events) {
                arr.put(
                    JSONObject()
                        .put("atMs", e.atMs)
                        .put("direction", e.direction)
                        .put("operation", e.operation)
                        .put("requestId", e.requestId)
                        .put("elapsedMs", e.elapsedMs)
                        .put("fields", JSONObject(e.fields)),
                )
            }
        }
        return arr
    }
}