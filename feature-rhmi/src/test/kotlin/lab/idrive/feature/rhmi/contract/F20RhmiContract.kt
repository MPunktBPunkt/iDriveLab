package lab.idrive.feature.rhmi.contract

import org.json.JSONObject
import java.io.InputStream

/** Test-only parser for `fixtures/f20/f20-rhmi-contract.json`. */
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
        val propertyId: Int? = null,
        val valueType: String? = null,
        val intValue: Int? = null,
        val confirmId: Int? = null,
        val success: Boolean? = null,
        val virtualTable: Int? = null,
        val fromRow: Int? = null,
        val numRows: Int? = null,
        val totalRows: Int? = null,
        val numColumns: Int? = null,
        val totalColumns: Int? = null,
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
                    val valueRaw = s.opt("value")
                    val intValue = when (valueRaw) {
                        is Number -> valueRaw.toInt()
                        else -> null
                    }
                    steps += Step(
                        seq = s.getInt("seq"),
                        direction = s.getString("dir"),
                        method = s.getString("m"),
                        actionId = s.optInt("actionId", -1).takeIf { it >= 0 },
                        eventId = s.optInt("eventId", -1).takeIf { it >= 0 },
                        componentId = s.optInt("componentId", -1).takeIf { it >= 0 },
                        modelId = s.optInt("modelId", -1).takeIf { it >= 0 },
                        propertyId = s.optInt("propertyId", -1).takeIf { it >= 0 },
                        valueType = s.optString("type", null),
                        intValue = intValue,
                        confirmId = s.optInt("confirmId", -1).takeIf { it >= 0 },
                        success = when {
                            !s.has("success") -> null
                            else -> s.getBoolean("success")
                        },
                        virtualTable = s.optInt("virtualTable", -1).takeIf { it >= 0 },
                        fromRow = s.optInt("fromRow", -1).takeIf { it >= 0 },
                        numRows = s.optInt("numRows", -1).takeIf { it >= 0 },
                        totalRows = s.optInt("totalRows", -1).takeIf { it >= 0 },
                        numColumns = s.optInt("numColumns", -1).takeIf { it >= 0 },
                        totalColumns = s.optInt("totalColumns", -1).takeIf { it >= 0 },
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