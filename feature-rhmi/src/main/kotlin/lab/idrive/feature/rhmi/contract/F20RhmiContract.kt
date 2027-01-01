package lab.idrive.feature.rhmi.contract

import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream

/** Parsed `fixtures/f20/f20-rhmi-contract.json` (F20-MEASURED capture steps). */
data class F20RhmiContract(
    val schema: Int,
    val actionCases: List<ActionCase>,
    val sourceSha256: Map<String, String>,
) {
    data class ActionCase(
        val capture: String,
        val time: String,
        val actionId: Int,
        val steps: List<Step>,
    )

    data class Step(
        val seq: Int,
        val direction: String,
        val method: String,
        val actionId: Int? = null,
        val eventId: Int? = null,
        val componentId: Int? = null,
        val modelId: Int? = null,
        val args: Map<String, Arg> = emptyMap(),
    )

    data class Arg(val type: String, val value: Any? = null, val length: Int? = null)

    val distinctActionIds: Set<Int> = actionCases.map { it.actionId }.toSet()

    companion object {
        const val EXPECTED_SHA256 = "bec1114974d4d712fa5dd4d29e28e486a9bbfcbcbfd573385189f98ef3984fad"

        fun parse(json: String): F20RhmiContract {
            val root = JSONObject(json)
            val cases = root.getJSONArray("cases")
            val list = ArrayList<ActionCase>(cases.length())
            for (i in 0 until cases.length()) {
                val c = cases.getJSONObject(i)
                val stepsArr = c.getJSONArray("steps")
                val steps = ArrayList<Step>(stepsArr.length())
                for (j in 0 until stepsArr.length()) {
                    val s = stepsArr.getJSONObject(j)
                    val argsObj = s.optJSONObject("args")
                    val args = linkedMapOf<String, Arg>()
                    if (argsObj != null) {
                        for (key in argsObj.keys()) {
                            val a = argsObj.getJSONObject(key)
                            val type = a.getString("type")
                            args[key] = when (type) {
                                "string" -> Arg(type, length = a.optInt("length", -1).takeIf { it >= 0 })
                                else -> Arg(type, value = a.opt("value"))
                            }
                        }
                    }
                    steps += Step(
                        seq = s.getInt("seq"),
                        direction = s.getString("dir"),
                        method = s.getString("m"),
                        actionId = s.optInt("actionId", -1).takeIf { it >= 0 },
                        eventId = s.optInt("eventId", -1).takeIf { it >= 0 },
                        componentId = s.optInt("componentId", -1).takeIf { it >= 0 },
                        modelId = s.optInt("modelId", -1).takeIf { it >= 0 },
                        args = args,
                    )
                }
                list += ActionCase(
                    capture = c.getString("capture"),
                    time = c.getString("time"),
                    actionId = c.getInt("actionId"),
                    steps = steps,
                )
            }
            val src = root.getJSONObject("sources")
            val sha = linkedMapOf<String, String>()
            for (key in src.keys()) {
                sha[key] = src.getString(key)
            }
            return F20RhmiContract(root.getInt("schema"), list, sha)
        }

        fun load(stream: InputStream): F20RhmiContract =
            stream.bufferedReader().use { parse(it.readText()) }

        fun loadClasspath(): F20RhmiContract =
            load(requireNotNull(F20RhmiContract::class.java.getResourceAsStream("/f20-rhmi-contract.json")))
    }
}