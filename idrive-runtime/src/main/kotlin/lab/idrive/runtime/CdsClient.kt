package lab.idrive.runtime

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicInteger
import lab.idrive.domain.CdsPropertyClassification
import lab.idrive.domain.CdsPropertyClassification.Quality
import lab.idrive.domain.CdsSubscribeCadence
import lab.idrive.protocol.etch.KnownRegisters
import lab.idrive.protocol.etch.LinkEncoding
import lab.idrive.protocol.etch.MenuCalls
import java.util.concurrent.atomic.AtomicBoolean

/** One CDS property change as sent by the HU. Error objects arrive with [Quality.ERROR]. */
data class CdsEvent(
    val property: String,
    val raw: String,
    val quality: Quality,
)

/** Pacing for CDS writes on a fresh tunnel login. */
data class CdsPolicy(
    val settleMs: Long = 400,
    val handleTimeoutMs: Long = 8_000,
    val spacingMs: Long = 60,
    val slowIntervalMs: Int = 1_000,
    val fastIntervalMs: Int = 300,
    /** Subscribed with [fastIntervalMs] regardless of [CdsSubscribeCadence]. */
    val fastProperties: Set<String> = emptySet(),
) {
    /** Interval limit for the change handler of [name]; null means read once without subscribing. */
    fun intervalFor(name: String): Int? = when {
        name in fastProperties -> fastIntervalMs
        CdsSubscribeCadence.subscribe(name) -> CdsSubscribeCadence.intervalLimitMs(name, slowIntervalMs, fastIntervalMs)
        else -> null
    }

    companion object {
        /** Values used in the F20 field runs of Basic 0.1.16. */
        val F20 = CdsPolicy()
    }
}

/** CDS reads on an authenticated [EtchSession]. Only the requested properties are written. */
class CdsClient(
    private val session: EtchSession,
    private val policy: CdsPolicy = CdsPolicy.F20,
    private val encoding: LinkEncoding = LinkEncoding.TCP_ETCH,
) {
    private val cdsHandle = AtomicInteger(-1)
    private val adHocRead = Mutex()
    /**
     * Creates a CDS handle, subscribes to [properties] and emits their change events
     * until the link closes. Names without a catalog ident are skipped.
     */
    fun subscribe(properties: Collection<String>): Flow<CdsEvent> = channelFlow {
        ConnectionDiagLog.event("cds", "start")
        val wanted = properties.filterTo(LinkedHashSet()) { name ->
            val known = KnownRegisters.identFor(name) != "0"
            if (!known) ConnectionDiagLog.event("cds", "unknown_property", mapOf("property" to name))
            known
        }
        if (wanted.isEmpty()) return@channelFlow
        delay(policy.settleMs)

        val waitingForFirst = AtomicBoolean(true)
        val forward = launch(start = CoroutineStart.UNDISPATCHED) {
            session.incoming.collect { item ->
                if (item.name != "cds_onPropertyChangedEvent") return@collect
                val name = item.semantic["propertyName"]?.takeIf { it in wanted } ?: return@collect
                val raw = item.semantic["propertyValue"].orEmpty()
                val quality = CdsPropertyClassification.classify(raw, item.semantic["ident"])
                if (quality == Quality.VALUE && waitingForFirst.compareAndSet(true, false)) {
                    ConnectionDiagLog.event("cds", "first_event", mapOf("property" to name))
                }
                send(CdsEvent(name, raw, quality))
            }
        }

        val handle = createHandle()
        if (handle == null) {
            forward.cancel()
            return@channelFlow
        }
        cdsHandle.set(handle)
        try {
            for (name in wanted) {
                val ident = KnownRegisters.identFor(name)
                val interval = policy.intervalFor(name)
                if (interval != null) {
                    val frame = MenuCalls.cdsAddPropertyChangedEventHandler(
                        session.nextId(),
                        handle,
                        name,
                        ident = ident,
                        intervalLimitMs = interval,
                        encoding = encoding,
                    )
                    if (!session.send(frame)) {
                        ConnectionDiagLog.event("cds", "subscribe_send_failed", mapOf("property" to name))
                    }
                }
                if (!session.send(MenuCalls.cdsGet(session.nextId(), handle, name, ident = ident, encoding = encoding))) {
                    ConnectionDiagLog.event("cds", "get_send_failed", mapOf("property" to name))
                }
                delay(policy.spacingMs)
            }
            ConnectionDiagLog.event("cds", "subscribed", mapOf("count" to wanted.size.toString()))

            session.awaitClosed()
            forward.cancel()
            if (waitingForFirst.get()) ConnectionDiagLog.event("cds", "ended_without_events")
        } finally {
            cdsHandle.set(-1)
        }
    }

    /**
     * One `cds_getPropertyAsync` on the active CDS handle (while [subscribe] is running).
     * Does not add a change handler; the dashboard subscription is unchanged.
     */
    suspend fun readProperty(name: String, responseTimeoutMs: Long = 8_000): CdsEvent? = adHocRead.withLock {
        val handle = cdsHandle.get().takeIf { it >= 0 } ?: return@withLock null
        val ident = KnownRegisters.identFor(name)
        if (ident == "0") {
            ConnectionDiagLog.event("cds", "unknown_property", mapOf("property" to name))
            return@withLock null
        }
        coroutineScope {
            val reply = async(start = CoroutineStart.UNDISPATCHED) {
                withTimeoutOrNull(responseTimeoutMs) {
                    session.incoming.first { item ->
                        item.name == "cds_onPropertyChangedEvent" &&
                            item.semantic["propertyName"] == name
                    }
                }
            }
            if (!session.send(MenuCalls.cdsGet(session.nextId(), handle, name, ident = ident, encoding = encoding))) {
                reply.cancel()
                ConnectionDiagLog.event("cds", "get_send_failed", mapOf("property" to name))
                return@coroutineScope null
            }
            val item = reply.await() ?: run {
                ConnectionDiagLog.event("cds", "read_timeout", mapOf("property" to name))
                return@coroutineScope null
            }
            val raw = item.semantic["propertyValue"].orEmpty()
            val quality = CdsPropertyClassification.classify(raw, item.semantic["ident"])
            ConnectionDiagLog.event(
                "cds",
                "expert_read",
                mapOf("property" to name, "quality" to quality.name),
            )
            CdsEvent(name, raw, quality)
        }
    }

    private suspend fun createHandle(): Int? {
        var waitEvents = 0
        val result = session.call(
            MenuCalls.cdsCreate(session.nextId(), encoding),
            resultName = "_result_cds_create",
            timeoutMs = policy.handleTimeoutMs,
        ) { other ->
            if (waitEvents < 5) {
                ConnectionDiagLog.event("cds", "while_waiting", mapOf("wire" to other.name))
                waitEvents++
            }
        }
        val reply = when (result) {
            CallResult.NotSent -> {
                ConnectionDiagLog.event("cds", "create_send_failed")
                return null
            }
            CallResult.TimedOut -> {
                ConnectionDiagLog.event("cds", "create_sent")
                ConnectionDiagLog.event("cds", "handle_timeout")
                return null
            }
            is CallResult.Reply -> result.item
        }
        ConnectionDiagLog.event("cds", "create_sent")
        val handle = reply.semantic["result"]?.toIntOrNull()
        if (handle != null) {
            ConnectionDiagLog.event("cds", "handle", mapOf("id" to handle.toString()))
        } else {
            val exception = reply.semantic["exceptionText"].orEmpty()
            ConnectionDiagLog.event("cds", "create_error", mapOf("text" to exception.take(120)))
        }
        return handle
    }
}
