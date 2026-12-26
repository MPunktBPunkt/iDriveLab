package lab.idrive.basic

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import lab.idrive.domain.BasicFieldEvent
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class Id5LabMonitorLine(
    val atMs: Long,
    val direction: String,
    val operation: String,
    val summary: String,
)

data class Id5LastAction(
    val actionId: Int,
    val atMs: Long,
)

object Id5LabMonitor {
    private const val MAX_LINES = 120
    private val clock = DateTimeFormatter.ofPattern("HH:mm:ss.SSS").withZone(ZoneId.systemDefault())

    private val _lines = MutableStateFlow<List<Id5LabMonitorLine>>(emptyList())
    val lines: StateFlow<List<Id5LabMonitorLine>> = _lines.asStateFlow()

    private val _lastAction = MutableStateFlow<Id5LastAction?>(null)
    val lastAction: StateFlow<Id5LastAction?> = _lastAction.asStateFlow()

    private var toolbarOnly = false
    private var ackOnly = false

    fun setToolbarFilter(enabled: Boolean) {
        toolbarOnly = enabled
    }

    fun setAckFilter(enabled: Boolean) {
        ackOnly = enabled
    }

    fun clear() {
        _lines.value = emptyList()
        _lastAction.value = null
    }

    fun ingest(event: BasicFieldEvent) {
        val op = event.operation
        if (!interesting(op)) return
        val actionId = event.fields["actionId"]?.toIntOrNull()
        if (toolbarOnly && actionId != null && actionId !in TOOLBAR_PRESS && actionId !in TOOLBAR_SELECT) return
        if (ackOnly && !op.contains("ack", ignoreCase = true)) return
        val summary = buildString {
            event.fields["actionId"]?.let { append("actionId=$it ") }
            event.fields["confirmId"]?.let { append("confirmId=$it ") }
            event.fields["resultKind"]?.let { append("result=$it ") }
            event.fields["source"]?.let { append("src=$it ") }
            event.fields["modelId"]?.let { append("model=$it ") }
            event.fields["outcome"]?.let { append("outcome=$it ") }
        }.trim().ifEmpty { event.fields.values.take(3).joinToString(" ") }
        if (op == "rhmi_onActionEvent" && actionId != null) {
            _lastAction.value = Id5LastAction(actionId, event.atMs)
        }
        val line = Id5LabMonitorLine(
            atMs = event.atMs,
            direction = event.direction,
            operation = op,
            summary = summary,
        )
        _lines.value = (_lines.value + line).takeLast(MAX_LINES)
    }

    fun formatLine(line: Id5LabMonitorLine): String =
        "${clock.format(Instant.ofEpochMilli(line.atMs))} ${line.direction} ${line.operation} $line.summary".trim()

    private fun interesting(op: String): Boolean = when {
        op == "rhmi_onActionEvent" -> true
        op.contains("ack", ignoreCase = true) -> true
        op.startsWith("_result_rhmi_") -> true
        op == "DEBUG_WIRE" -> true
        else -> false
    }

    private val TOOLBAR_PRESS = setOf(198, 201, 204, 207, 210, 213)
    private val TOOLBAR_SELECT = setOf(238, 239, 240, 241, 242, 243)
}