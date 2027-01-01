package lab.idrive.basic.navi

import org.json.JSONArray
import org.json.JSONObject

object NaviSendJournal {
    data class Entry(
        val atMs: Long,
        val ok: Boolean,
        val addressTextLength: Int,
        val setDataOutcome: String?,
        val triggerOutcome: String?,
        val error: String?,
    )

    private val entries = ArrayList<Entry>(16)

    fun record(
        atMs: Long,
        ok: Boolean,
        addressTextLength: Int,
        setDataOutcome: String?,
        triggerOutcome: String?,
        error: String?,
    ) {
        entries.add(
            Entry(atMs, ok, addressTextLength, setDataOutcome, triggerOutcome, error),
        )
    }

    fun toJsonArray(): JSONArray {
        val arr = JSONArray()
        for (e in entries) {
            arr.put(
                JSONObject()
                    .put("atMs", e.atMs)
                    .put("ok", e.ok)
                    .put("addressTextLength", e.addressTextLength)
                    .put("setDataOutcome", e.setDataOutcome)
                    .put("triggerOutcome", e.triggerOutcome)
                    .put("error", e.error),
            )
        }
        return arr
    }
}