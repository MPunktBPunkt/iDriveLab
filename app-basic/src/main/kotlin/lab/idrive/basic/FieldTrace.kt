package lab.idrive.basic

import lab.idrive.domain.BasicFieldAnalysis
import lab.idrive.domain.BasicFieldEvent
import lab.idrive.domain.BasicFieldRun
import lab.idrive.domain.BasicFieldStep
import lab.idrive.domain.DomainJson
import java.io.File

/** One writer per run, confined to FieldJournal's IO queue. Retain wire evidence separately from UI state. */
internal class FieldTrace {
    private data class Request(val operation: String, val offset: Long, var written: Boolean = false)

    private val requests = mutableMapOf<Long, Request>()
    private val writes = mutableMapOf<Long, Request>()
    private val expired = mutableSetOf<Long>()
    private val interaction = FieldInteraction()
    private val unconfirmed = mutableMapOf<String, Int>()
    private var unknown = 0
    private var faults = 0
    private var lastStep: String? = null
    private var ended = false
    private var sequence = 0L
    private val handlerReplyMarkers = mutableMapOf<String, String>()

    fun append(file: File, run: BasicFieldRun, event: BasicFieldEvent): BasicFieldRun {
        if (ended) return run
        val row = interaction.accept(process(event).copy(sequence = ++sequence), run.profile)
        val saved = runCatching { file.appendText(DomainJson.json.encodeToString(row) + "\n") }.isSuccess
        val outcome = row.fields["outcome"]
        val steps = if (row.direction == "LOCAL" && row.operation.startsWith("am_") && outcome != null) {
            run.steps + BasicFieldStep(row.atMs, row.operation, null, outcome, checkNotNull(row.elapsedMs), false)
        } else {
            run.steps
        }
        return run.copy(
            steps = steps,
            droppedEvents = run.droppedEvents + if (saved) 0 else 1,
            analysis = summary(),
        )
    }

    private fun process(event: BasicFieldEvent): BasicFieldEvent {
        val id = event.requestId
        when (event.direction) {
            "TX" -> if (id != null) {
                lastStep = event.operation
                val group = if (event.operation in SEND_ONLY) writes else requests
                group[id] = Request(event.operation, event.offsetMs)
            }
            "RX" -> when (event.operation) {
                "UNKNOWN" -> unknown++
                "DECODER_FAULT" -> faults++
                "ServiceException", "SecurityException" -> return correlate(event, exception = true)
                else -> if (event.operation.startsWith("_result_")) {
                    noteHandlerReply(event)
                    return correlate(event)
                }
            }
            "LOCAL" -> {
                if (event.operation == "SESSION_END") ended = true
                if (id != null) complete(id, event.fields["outcome"])
            }
        }
        return event
    }

    private fun complete(id: Long, outcome: String?) {
        val request = requests[id] ?: writes[id] ?: return // A reply can precede local write completion.
        when (outcome) {
            "NOT_SENT" -> {
                requests.remove(id)
                writes.remove(id)
            }
            "TIMEOUT", "CLOSED" -> expired.add(id)
            "SENT" -> {
                request.written = true
                unconfirmed[request.operation] = unconfirmed.getOrDefault(request.operation, 0) + 1
            }
        }
    }

    private fun correlate(event: BasicFieldEvent, exception: Boolean = false): BasicFieldEvent {
        val operation = event.operation.removePrefix("_result_")
        // A no-ID runtime result cannot be safely attributed to a specific live model write.
        val id = event.inReplyTo ?: requests.entries.singleOrNull { (key, request) ->
            request.operation == operation && key !in expired
        }?.key
        val request = id?.let { requests[it] ?: writes[it] }
        if (id == null || request == null || (!exception && request.operation != operation)) {
            return event.copy(correlation = "UNMATCHED")
        }
        // A diagnostic name match is not a reply to the outstanding bootstrap ID.
        if (event.inReplyTo == null) return event.copy(correlation = "METHOD_ONLY")
        requests.remove(id)
        writes.remove(id)
        if (request.written) {
            val count = unconfirmed.getOrDefault(request.operation, 0)
            if (count > 1) unconfirmed[request.operation] = count - 1 else unconfirmed.remove(request.operation)
        }
        val correlation = if (expired.remove(id)) "LATE_BY_ID" else "BY_ID"
        return event.copy(requestId = id, correlation = correlation, elapsedMs = event.offsetMs - request.offset)
    }

    private fun noteHandlerReply(event: BasicFieldEvent) {
        when (event.operation) {
            "_result_rhmi_addActionEventHandler",
            "_result_rhmi_addHmiEventHandler",
            -> handlerReplyMarkers[event.operation] = classifyVoidHandlerReply(event.fields)
        }
    }

    private fun summary(): BasicFieldAnalysis {
        return BasicFieldAnalysis(
            lastStep,
            requests.filterKeys { ended || it in expired }.values.map { it.operation },
            requests.filterKeys { !ended && it !in expired }.values.map { it.operation },
            unconfirmed.toMap(),
            unknown,
            faults,
            interaction.latest,
            handlerReplyMarkers.toMap(),
        )
    }

    private companion object {
        val SEND_ONLY = setOf("rhmi_triggerEvent", "rhmi_setData", "rhmi_ackActionEvent")

        fun classifyVoidHandlerReply(fields: Map<String, String>): String {
            if (fields["exceptionText"]?.isNotBlank() == true) return "HU_EXCEPTION"
            val body = fields["bodyLength"]?.toIntOrNull()
            val kind = fields["resultKind"] ?: "?"
            return when {
                kind == "MISSING" && body == 28 -> "VOID_ACCEPT_28B"
                kind == "MALFORMED" && body != null && body >= 70 -> "HU_EXCEPTION_${body}B"
                body != null -> "${kind}_${body}B"
                else -> kind
            }
        }
    }
}

/** Only materialize the full timeline on explicit send/export, not on every comment edit. */
internal fun BasicFieldRun.withTrace(file: File): BasicFieldRun {
    if (analysis == null) return this // v1 report from before Deep Logging
    var dropped = droppedEvents
    val rows = mutableListOf<BasicFieldEvent>()
    runCatching {
        file.forEachLine { line ->
            runCatching { DomainJson.json.decodeFromString<BasicFieldEvent>(line) }
                .onSuccess { rows.add(it) }
                .onFailure { dropped++ }
        }
    }.onFailure { dropped++ }
    return copy(timeline = rows, droppedEvents = dropped)
}
