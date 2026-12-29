package lab.idrive.basic

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import lab.idrive.domain.BasicFieldError
import lab.idrive.domain.BasicFieldEvent
import lab.idrive.domain.BasicFieldReport
import lab.idrive.domain.BasicFieldRun
import lab.idrive.domain.BasicFieldStep
import lab.idrive.domain.DomainJson
import lab.idrive.feature.rhmi.HuMenuEvent
import lab.idrive.feature.rhmi.HuMenuState
import lab.idrive.feature.rhmi.RhmiMenuProfile
import lab.idrive.protocol.etch.AmAppSpec
import lab.idrive.runtime.ConnectionState
import lab.idrive.runtime.SessionCloseInfo
import java.io.File
import java.security.MessageDigest

internal const val FIELD_COMMENT_LIMIT = 1000

/** Unknown free-form HU messages stay on screen, never in a field export. */
internal fun String.fieldReason(): String = when (this) {
    "setResource failed.", "Could not initialize application. Error: 204",
    "RHMI application was already connected", "RHMI application was already connected.",
    "param handle is invalid", "param handle is invalid.", "focus failed",
    "timeout", "closed", "not_sent", "no_handle", "reference_unavailable" -> this
    else -> when (val code = substringAfterLast(": ").uppercase()) {
        "ERROR", "UNKNOWN", "MALFORMED", "NO_HANDLE", "CLOSED", "NOT_SENT", "TIMEOUT", "UNMATCHED" -> code
        "UNKLARES RESULT (UNKNOWN)" -> "UNKNOWN"
        else -> "HU_EXCEPTION"
    }
}

internal enum class HuObservation(val label: Int) {
    ENTRY_VISIBLE(R.string.field_entry),
    ICON_VISIBLE(R.string.field_icon),
    SPINNER(R.string.field_spinner),
    VIEW_OPENED(R.string.field_view),
    CONTROLS_WORK(R.string.field_controls),
    ;

    companion object {
        /** UI chips in Feld-Assistent (legacy ENTRY/ICON keys remain in stored exports). */
        val FIELD_ASSISTANT = listOf(VIEW_OPENED, SPINNER, CONTROLS_WORK)
    }
}

internal data class FieldHistory(
    val runs: List<BasicFieldRun> = emptyList(),
    val storageError: Boolean = false,
)

/** Application-scoped writer: reconnecting or recreating the activity must not reorder writes. */
internal class FieldJournal(
    private val directory: File,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    private val changes = Channel<() -> BasicFieldRun?>(Channel.UNLIMITED)
    private val history = MutableStateFlow(FieldHistory())
    val state = history.asStateFlow()
    private var nextNumber = 1L

    init {
        restore()
        scope.launch {
            for (change in changes) {
                val run = change() ?: continue
                val previous = history.value.runs
                val index = previous.indexOfLast { it.number == run.number }
                if (index >= 0 && previous[index] == run) continue
                val updated = previous.toMutableList()
                if (index < 0) updated.add(run) else updated[index] = run
                val saved = runCatching { save(run) }.isSuccess
                history.value = FieldHistory(updated, history.value.storageError || !saved || run.droppedEvents > 0)
            }
        }
    }

    private fun restore() {
        val files = directory.listFiles()
        var error = files == null && directory.exists()
        val restored = files.orEmpty().mapNotNull { file ->
            if (file.extension !in setOf("json", "jsonl")) return@mapNotNull null
            val number = file.nameWithoutExtension.toLongOrNull() ?: return@mapNotNull null
            nextNumber = maxOf(nextNumber, number + 1)
            if (file.extension != "json") return@mapNotNull null
            runCatching {
                DomainJson.json.decodeFromString<BasicFieldRun>(file.readText()).also { require(it.number == number) }
            }.onFailure { error = true }.getOrNull()
        }
        history.value = FieldHistory(restored.sortedBy { it.number }, error)
    }

    private fun save(run: BasicFieldRun) {
        directory.mkdirs()
        val tmp = directory.resolve("${run.number}.tmp")
        tmp.writeText(DomainJson.json.encodeToString(run))
        check(tmp.renameTo(directory.resolve("${run.number}.json")))
    }

    /**
     * Close a run that was exported before **Feldtest beenden** so analysis gets a terminal reason.
     * Does not rewrite an already sealed run.
     */
    suspend fun sealForExport(
        number: Long,
        reason: String = "EXPORT_SNAPSHOT",
    ) {
        val done = CompletableDeferred<Unit>()
        changes.send {
            val run = history.value.runs.find { it.number == number }
            val sealed =
                if (run != null && run.endedAtMs == null) {
                    run.copy(endedAtMs = System.currentTimeMillis(), endReason = reason)
                } else {
                    run
                }
            done.complete(Unit)
            sealed
        }
        done.await()
    }

    /** Wait behind any pending measurements or edits before taking the export snapshot. */
    suspend fun report(number: Long? = null): BasicFieldReport {
        val result = CompletableDeferred<BasicFieldReport>()
        changes.send {
            val runs = history.value.runs.filter { number == null || it.number == number }
            result.complete(BasicFieldReport(runs.map { it.withTrace(directory.resolve("${it.number}.jsonl")) }))
            null
        }
        return result.await()
    }

    fun comment(
        number: Long,
        text: String,
    ) {
        changes.trySend {
            history.value.runs.find { it.number == number }?.copy(comment = text.take(FIELD_COMMENT_LIMIT))
        }
    }

    fun observe(
        number: Long,
        observation: HuObservation,
        value: Boolean?,
    ) {
        changes.trySend {
            history.value.runs.find { it.number == number }?.let { run ->
                val answers = run.observations.toMutableMap()
                if (value == null) answers.remove(observation.name) else answers[observation.name] = value
                run.copy(observations = answers)
            }
        }
    }

    /** One recorder per registration; even a late close can only update its own run. */
    fun begin(
        launch: MenuLaunch,
        profile: RhmiMenuProfile,
        spec: AmAppSpec,
        phone: Boolean = false,
    ): Recorder {
        require(!phone || launch == MenuLaunch.F20)
        require(launch == MenuLaunch.NORMAL || profile.id in BasicRhmiCatalog.PROTECTED_BUILTIN_IDS)
        val started = System.currentTimeMillis()
        val recorder = Recorder()
        val number = nextNumber++
        recorder.number = number
        changes.trySend {
            BasicFieldRun(
                number = number,
                startedAtMs = started,
                version = BuildConfig.VERSION_NAME,
                launch = launch.name,
                launchSource = when {
                    phone -> "PHONE"
                    launch == MenuLaunch.NORMAL -> "NORMAL"
                    else -> "ADB"
                },
                profile = profile.id,
                referencePolicy = profile.referencePolicy.name,
                category = spec.category,
                amAppId = spec.appId,
                amEventIdent = spec.eventIdent,
                rhmiEventIdent = profile.rhmiMeta.eventIdent,
                iconSha256 = MessageDigest.getInstance("SHA-256").digest(spec.iconPng).joinToString("") { "%02x".format(it) },
                resourceSha256 = profile.sha256Hex.mapKeys { it.key.name },
                resourceBytes = profile.resources.mapKeys { it.key.name }.mapValues { it.value.size },
                sasAppAsset = profile.sasAppAsset,
                rhmiMetaAppId = profile.rhmiMeta.appId,
                focusEventId = profile.openBehavior?.focusEventId,
                stateId = profile.openBehavior?.stateId,
                labelModelId = profile.openBehavior?.labelModelId,
            )
        }
        recorder.trace(BasicFieldEvent(started, "LOCAL", "SESSION_START"))
        if (profile.resources.isNotEmpty()) {
            val sizes = profile.resources.mapKeys { it.key.name }.mapValues { it.value.size.toString() }
            recorder.trace(
                BasicFieldEvent(
                    started,
                    "LOCAL",
                    "RHMI_RESOURCES",
                    sizes + mapOf(
                        "sasAppAsset" to profile.sasAppAsset,
                        "rhmiMetaAppId" to profile.rhmiMeta.appId,
                        "amAppId" to spec.appId,
                        "amEventIdent" to spec.eventIdent,
                        "rhmiEventIdent" to profile.rhmiMeta.eventIdent,
                    ),
                ),
            )
        }
        return recorder
    }

    inner class Recorder {
        internal var number = 0L
        private val startNs = System.nanoTime()
        private val timeline = FieldTrace()

        @Synchronized
        fun trace(event: BasicFieldEvent) {
            val row = event.copy(offsetMs = (System.nanoTime() - startNs) / 1_000_000L)
            changes.trySend {
                val run = history.value.runs.lastOrNull { it.number == number } ?: return@trySend null
                timeline.append(directory.resolve("$number.jsonl"), run, row)
            }
        }

        fun connection(state: ConnectionState) {
            trace(BasicFieldEvent(System.currentTimeMillis(), "LOCAL", "CONNECTION", mapOf("state" to state.name)))
        }

        fun record(
            event: HuMenuEvent,
            menu: HuMenuState,
        ) {
            // Do not persist arbitrary incoming fields, raw frames, or CDS samples.
            val error = (event as? HuMenuEvent.Incoming)?.exceptionText?.takeIf { it.isNotBlank() }?.let {
                BasicFieldError(event.atMs, event.name, it.fieldReason())
            }
            if (event is HuMenuEvent.Incoming && error == null && !event.name.startsWith("rhmi_on")) return
            if (event is HuMenuEvent.Closed) return
            changes.trySend {
                val run = history.value.runs.lastOrNull { it.number == number } ?: return@trySend null
                val name = when (event) {
                    is HuMenuEvent.Incoming -> event.name
                    is HuMenuEvent.Pressed -> "am_onAppEvent"
                    is HuMenuEvent.RhmiStep -> event.operation
                    is HuMenuEvent.Outgoing -> event.step.wire
                    else -> null
                }
                run.copy(
                    amPhase = menu.phase.name,
                    amHandle = menu.amHandle,
                    rhmiPhase = menu.rhmiPhase.name,
                    rhmiHandle = menu.rhmiHandle,
                    failure = (menu.rhmiFailure ?: menu.failure)?.fieldReason(),
                    presses = menu.pressCount,
                    errors = if (error == null) run.errors else (run.errors + error).takeLast(HuMenuState.ERROR_SIZE),
                    events = if (name == null) run.events else (run.events + name).takeLast(HuMenuState.LOG_SIZE),
                    steps = run.steps.takeWhile { it.operation.startsWith("am_") } + menu.measurements.map {
                        BasicFieldStep(it.atMs, it.operation, it.resource?.name, it.outcome, it.elapsedMs, it.isSendOnly)
                    },
                )
            }
        }

        fun finish(close: SessionCloseInfo? = null, reason: String = close?.reason ?: "UNKNOWN") {
            val end = close?.atMs ?: System.currentTimeMillis()
            val fields = buildMap {
                put("reason", reason)
                close?.let { put("transport", it.reason) }
            }
            trace(BasicFieldEvent(end, "LOCAL", "SESSION_END", fields))
            changes.trySend {
                history.value.runs.lastOrNull { it.number == number }?.copy(endedAtMs = end, endReason = reason)
            }
        }
    }
}
