package lab.idrive.protocol.etch

import java.security.MessageDigest

/**
 * Client-side `rhmi_setResourceCached` sequence: create → per-type check/set → initialize → handlers.
 */
class RhmiInstallation(
    private val resources: Map<RhmiResourceType, ByteArray>,
    private val encoding: LinkEncoding,
    private val nextMessageId: () -> Long,
    private val meta: RhmiMeta = RhmiMeta.LAB,
) {
    private val resourceQueue = RhmiResourceType.entries
        .mapNotNull { type -> resources[type]?.let { type to it } }
        .toMutableList()

    var pendingId: Long? = null
        private set
    var operation: String = ""
        private set
    var ready: Boolean = false
        private set
    var failure: String? = null
        private set
    var handle: Int? = null
        private set
    var lastResourceType: RhmiResourceType? = null
        private set
    var lastCheckFlag: RhmiResourceCacheFlag? = null
        private set
    /** Resource type for the in-flight `rhmi_checkResource` (before [accept] clears it). */
    val pendingCheckResourceType: RhmiResourceType?
        get() = currentType

    private enum class Phase {
        CREATE,
        CHECK_RESOURCE,
        SET_RESOURCE,
        INITIALIZE,
        ADD_HMI_HANDLER,
        ADD_ACTION_HANDLER,
        DONE,
    }

    private var phase = Phase.CREATE
    private var currentType: RhmiResourceType? = null
    private var currentBytes: ByteArray? = null

    fun start(): ByteArray = outbound { id ->
        phase = Phase.CREATE
        operation = "rhmi_create"
        RhmiCalls.rhmiCreate(id, encoding = encoding, meta = meta)
    }

    fun abort(reason: String) {
        failure = reason
        pendingId = null
        operation = "aborted"
    }

    fun accept(eventName: String, semantic: Map<String, String>): ByteArray? {
        if (failure != null) return null
        return when (phase) {
            Phase.CREATE -> onCreateResult(eventName, semantic)
            Phase.CHECK_RESOURCE -> onCheckResult(eventName, semantic)
            Phase.SET_RESOURCE -> onSetResult(eventName, semantic)
            Phase.INITIALIZE -> onInitializeResult(eventName, semantic)
            Phase.ADD_HMI_HANDLER -> onHandlerResult(
                eventName,
                semantic,
                "_result_rhmi_addHmiEventHandler",
            ) {
                phase = Phase.ADD_ACTION_HANDLER
                operation = "rhmi_addActionEventHandler"
                outbound { id ->
                    RhmiCalls.rhmiAddActionEventHandler(
                        id,
                        checkNotNull(handle),
                        encoding = encoding,
                        ident = meta.eventIdent,
                    )
                }
            }
            Phase.ADD_ACTION_HANDLER -> onHandlerResult(
                eventName,
                semantic,
                "_result_rhmi_addActionEventHandler",
            ) {
                phase = Phase.DONE
                ready = true
                pendingId = null
                operation = "ready"
                null
            }
            Phase.DONE -> null
        }
    }

    private fun onCreateResult(eventName: String, semantic: Map<String, String>): ByteArray? {
        if (eventName != "_result_rhmi_create") return null
        val h = semantic["result"]?.toIntOrNull()?.takeIf { it > 0 }
            ?: run {
                fail(semantic["exceptionText"] ?: "rhmi_create ohne Handle")
                return null
            }
        handle = h
        return startNextResource()
    }

    private fun startNextResource(): ByteArray? {
        if (resourceQueue.isEmpty()) {
            return startInitialize()
        }
        val (type, data) = resourceQueue.removeAt(0)
        currentType = type
        currentBytes = data
        lastResourceType = type
        lastCheckFlag = null
        phase = Phase.CHECK_RESOURCE
        val md5 = MessageDigest.getInstance("MD5").digest(data)
        operation = "rhmi_checkResource(${type.name})"
        return outbound { id ->
            RhmiCalls.rhmiCheckResource(
                id,
                checkNotNull(handle),
                md5,
                data.size,
                type,
                encoding,
            )
        }
    }

    private fun onCheckResult(eventName: String, semantic: Map<String, String>): ByteArray? {
        if (eventName != "_result_rhmi_checkResource") return null
        val flag = parseRhmiResourceCacheFlag(semantic)
        lastCheckFlag = flag
        return when (flag) {
            RhmiResourceCacheFlag.ERROR -> {
                fail(semantic["exceptionText"] ?: "rhmi_checkResource failed")
                null
            }
            RhmiResourceCacheFlag.CACHED -> {
                currentType = null
                currentBytes = null
                startNextResource()
            }
            RhmiResourceCacheFlag.MISS -> sendCurrentResource()
            RhmiResourceCacheFlag.UNKNOWN -> {
                fail("rhmi_checkResource: unklares result=${semantic["result"]}")
                null
            }
            RhmiResourceCacheFlag.MALFORMED -> {
                fail("rhmi_checkResource: result nicht dekodierbar")
                null
            }
        }
    }

    private fun sendCurrentResource(): ByteArray {
        phase = Phase.SET_RESOURCE
        val type = checkNotNull(currentType)
        operation = "rhmi_setResource(${type.name})"
        val data = checkNotNull(currentBytes)
        return outbound { id ->
            RhmiCalls.rhmiSetResource(id, checkNotNull(handle), data, type, encoding)
        }
    }

    private fun onSetResult(eventName: String, semantic: Map<String, String>): ByteArray? {
        if (eventName != "_result_rhmi_setResource") return null
        semantic["exceptionText"]?.let { fail(it); return null }
        currentType = null
        currentBytes = null
        return startNextResource()
    }

    private fun startInitialize(): ByteArray {
        phase = Phase.INITIALIZE
        operation = "rhmi_initialize"
        return outbound { id ->
            RhmiCalls.rhmiInitialize(id, checkNotNull(handle), encoding)
        }
    }

    private fun onInitializeResult(eventName: String, semantic: Map<String, String>): ByteArray? {
        if (eventName != "_result_rhmi_initialize") return null
        semantic["exceptionText"]?.let { fail(it); return null }
        phase = Phase.ADD_HMI_HANDLER
        operation = "rhmi_addHmiEventHandler"
        return outbound { id ->
            RhmiCalls.rhmiAddHmiEventHandler(
                id,
                checkNotNull(handle),
                encoding = encoding,
                ident = meta.eventIdent,
            )
        }
    }

    private inline fun onHandlerResult(
        eventName: String,
        semantic: Map<String, String>,
        expected: String,
        next: () -> ByteArray?,
    ): ByteArray? {
        if (eventName != expected) return null
        semantic["exceptionText"]?.let { fail(it); return null }
        return next()
    }

    private inline fun outbound(block: (Long) -> ByteArray): ByteArray {
        val id = nextMessageId()
        pendingId = id
        return block(id)
    }

    private fun fail(reason: String) {
        failure = reason
        pendingId = null
    }

    companion object {
        fun maxBytes(encoding: LinkEncoding): Int = when (encoding) {
            LinkEncoding.TCP_ETCH -> 2 * 1024 * 1024
            LinkEncoding.BCL_RFCOMM -> 64 * 1024
        }
    }
}