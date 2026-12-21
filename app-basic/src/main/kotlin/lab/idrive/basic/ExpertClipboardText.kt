package lab.idrive.basic

import lab.idrive.runtime.CdsEvent

/** Plain-text export for analysis (clipboard, notes, spreadsheets). */
internal object ExpertClipboardText {

    fun build(
        mode: ExpertReadMode,
        selectionLabel: String,
        intervalMs: Long?,
        state: ExpertCdsReadState,
    ): String? {
        if (state.batch.isNotEmpty()) {
            return formatBatch(selectionLabel, state.batch)
        }
        if (mode == ExpertReadMode.INTERVAL && state.samples.isNotEmpty()) {
            return formatInterval(selectionLabel, intervalMs, state.samples, state.last)
        }
        return state.last?.let { formatSingle(selectionLabel, it) }
    }

    fun formatSingle(selectionLabel: String, event: CdsEvent): String = buildString {
        header(selectionLabel)
        appendLine("kind=single")
        appendEventBlock(event)
    }.trimEnd()

    fun formatBatch(selectionLabel: String, entries: List<ExpertBatchEntry>): String = buildString {
        header(selectionLabel)
        appendLine("kind=batch")
        appendLine("count=${entries.size}")
        appendLine()
        for (entry in entries) {
            appendLine("### ${entry.propertyName}")
            val event = entry.event
            if (event == null) {
                appendLine("error=no_response")
            } else {
                appendEventLines(event)
            }
            appendLine()
        }
    }.trimEnd()

    fun formatInterval(
        selectionLabel: String,
        intervalMs: Long?,
        samples: List<ExpertChartPoint>,
        last: CdsEvent?,
    ): String = buildString {
        header(selectionLabel)
        appendLine("kind=interval")
        intervalMs?.let { appendLine("interval_ms=$it") }
        last?.property?.let { appendLine("property=$it") }
        appendLine("samples=${samples.size}")
        appendLine()
        appendLine("elapsed_ms\tscalar")
        for (point in samples) {
            append(point.elapsedMs)
            append('\t')
            append(point.numeric?.let(::formatNum) ?: "")
            appendLine()
        }
        last?.let { event ->
            appendLine()
            appendLine("### last_read")
            appendEventLines(event)
        }
    }.trimEnd()

    private fun StringBuilder.header(selectionLabel: String) {
        appendLine("# idrive-basic-expert")
        appendLine("selection=$selectionLabel")
    }

    private fun StringBuilder.appendEventBlock(event: CdsEvent) {
        appendEventLines(event)
    }

    private fun StringBuilder.appendEventLines(event: CdsEvent) {
        appendLine("property=${event.property}")
        appendLine("quality=${event.quality.name}")
        ExpertCdsScalar.firstNumber(event.raw)?.let { appendLine("scalar=${formatNum(it)}") }
        appendLine("raw=${event.raw}")
    }

    private fun formatNum(value: Double): String =
        if (value == value.toLong().toDouble()) value.toLong().toString() else "%.4f".format(value)
}