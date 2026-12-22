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
import lab.idrive.domain.BasicFieldReport
import lab.idrive.domain.BasicFieldRun
import lab.idrive.domain.BasicFieldStep
import lab.idrive.domain.DomainJson
import lab.idrive.feature.rhmi.HuMenuEvent
import lab.idrive.feature.rhmi.HuMenuState
import lab.idrive.feature.rhmi.RhmiMenuProfile
import lab.idrive.protocol.etch.AmAppSpec
import java.io.File
import java.security.MessageDigest

internal const val FIELD_COMMENT_LIMIT = 1000

internal enum class HuObservation(val label: Int) {
    ENTRY_VISIBLE(R.string.field_entry),
    ICON_VISIBLE(R.string.field_icon),
    SPINNER(R.string.field_spinner),
    VIEW_OPENED(R.string.field_view),
    CONTROLS_WORK(R.string.field_controls),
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
        scope.launch {
            restore()
            for (change in changes) {
                val run = change() ?: continue
                val previous = history.value.runs
                val index = previous.indexOfLast { it.number == run.number }
                if (index >= 0 && previous[index] == run) continue
                val updated = previous.toMutableList()
                if (index < 0) updated.add(run) else updated[index] = run
                val saved = runCatching { save(run) }.isSuccess
                history.value = FieldHistory(updated, history.value.storageError || !saved)
            }
        }
    }

    private fun restore() {
        val files = directory.listFiles()
        var error = files == null && directory.exists()
        val restored = files.orEmpty().mapNotNull { file ->
            if (file.extension != "json") return@mapNotNull null
            val number = file.nameWithoutExtension.toLongOrNull() ?: return@mapNotNull null
            nextNumber = maxOf(nextNumber, number + 1)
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

    /** Wait behind any pending measurements or edits before taking the export snapshot. */
    suspend fun report(): BasicFieldReport {
        val result = CompletableDeferred<BasicFieldReport>()
        changes.send {
            result.complete(BasicFieldReport(history.value.runs))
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
    ): Recorder {
        require(launch == MenuLaunch.NORMAL || profile.id in BasicRhmiCatalog.PROTECTED_BUILTIN_IDS)
        val started = System.currentTimeMillis()
        val recorder = Recorder()
        changes.trySend {
            recorder.number = nextNumber++
            BasicFieldRun(
                number = recorder.number,
                startedAtMs = started,
                version = BuildConfig.VERSION_NAME,
                launch = launch.name,
                profile = profile.id,
                category = spec.category,
                iconSha256 = MessageDigest.getInstance("SHA-256").digest(spec.iconPng).joinToString("") { "%02x".format(it) },
                resourceSha256 = profile.sha256Hex.mapKeys { it.key.name },
                focusEventId = profile.openBehavior?.focusEventId,
                stateId = profile.openBehavior?.stateId,
                labelModelId = profile.openBehavior?.labelModelId,
            )
        }
        return recorder
    }

    inner class Recorder {
        internal var number = 0L

        fun record(
            event: HuMenuEvent,
            menu: HuMenuState,
        ) {
            // Do not persist arbitrary incoming fields, raw frames, or CDS samples.
            val error = (event as? HuMenuEvent.Incoming)?.exceptionText?.takeIf { it.isNotBlank() }?.let {
                BasicFieldError(event.atMs, event.name, it.take(160))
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
                    failure = (menu.rhmiFailure ?: menu.failure)?.take(160),
                    presses = menu.pressCount,
                    errors = if (error == null) run.errors else (run.errors + error).takeLast(HuMenuState.ERROR_SIZE),
                    events = if (name == null) run.events else (run.events + name).takeLast(HuMenuState.LOG_SIZE),
                    steps = menu.measurements.map {
                        BasicFieldStep(it.atMs, it.operation, it.resource?.name, it.outcome, it.elapsedMs, it.isSendOnly)
                    },
                )
            }
        }

        fun finish() {
            val end = System.currentTimeMillis()
            changes.trySend {
                history.value.runs.lastOrNull { it.number == number }?.copy(endedAtMs = end)
            }
        }
    }
}
