package lab.idrive.protocol.etch

import java.security.MessageDigest

enum class MenuReplyOutcome { OK, HU_EXCEPTION, NO_HANDLE, ERROR, UNKNOWN, MALFORMED }

/** AM/RHMI create and acknowledgement replies. A cache flag has different semantics. */
fun menuReplyOutcome(semantic: Map<String, String>, expectHandle: Boolean): MenuReplyOutcome {
    if (!semantic["exceptionText"].isNullOrBlank()) return MenuReplyOutcome.HU_EXCEPTION
    val kind = semantic["resultKind"]
    val result = semantic["result"]
    if (result == null && (kind == null || kind == "MISSING")) {
        return if (expectHandle) MenuReplyOutcome.NO_HANDLE else MenuReplyOutcome.OK
    }
    if (expectHandle) {
        if (kind != null && kind != "INT") return MenuReplyOutcome.MALFORMED
        return if ((result?.toIntOrNull() ?: 0) > 0) MenuReplyOutcome.OK else MenuReplyOutcome.NO_HANDLE
    }
    return when (parseRhmiResourceCacheFlag(semantic)) {
        RhmiResourceCacheFlag.CACHED -> MenuReplyOutcome.OK
        RhmiResourceCacheFlag.MISS -> MenuReplyOutcome.ERROR
        RhmiResourceCacheFlag.MALFORMED -> MenuReplyOutcome.MALFORMED
        RhmiResourceCacheFlag.UNKNOWN -> MenuReplyOutcome.UNKNOWN
        RhmiResourceCacheFlag.ERROR -> MenuReplyOutcome.HU_EXCEPTION
    }
}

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

    val eventIdent: String
        get() = meta.eventIdent

    /** Safe timeline fields for the outbound [operation] (F20 export, no payload). */
    fun transmitTraceFields(): Map<String, String> = buildMap {
        handle?.let { put("handle", it.toString()) }
        when (operation) {
            "rhmi_addActionEventHandler" -> {
                put("ident", meta.eventIdent)
                put("actionId", RhmiCalls.RHMI_ACTION_HANDLER_WILDCARD.toString())
            }
            "rhmi_addHmiEventHandler" -> {
                put("ident", meta.eventIdent)
                put("componentId", RhmiCalls.RHMI_ACTION_HANDLER_WILDCARD.toString())
                put("eventId", RhmiCalls.RHMI_ACTION_HANDLER_WILDCARD.toString())
            }
        }
    }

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
        if (pendingId == null || eventName != "_result_${operation.substringBefore('(')}") return null
        if (phase == Phase.CHECK_RESOURCE) return onCheckResult(semantic)
        val outcome = menuReplyOutcome(semantic, expectHandle = phase == Phase.CREATE)
        if (outcome != MenuReplyOutcome.OK) {
            fail(semantic["exceptionText"]?.takeIf { it.isNotBlank() } ?: "$operation: ${outcome.name}")
            return null
        }
        return when (phase) {
            Phase.CREATE -> {
                handle = semantic.getValue("result").toInt()
                startNextResource()
            }
            Phase.SET_RESOURCE -> finishResource()
            Phase.INITIALIZE -> startHmiHandler()
            Phase.ADD_HMI_HANDLER -> {
                phase = Phase.ADD_ACTION_HANDLER
                operation = "rhmi_addActionEventHandler"
                outbound { id ->
                    RhmiCalls.rhmiAddActionEventHandler(
                        id,
                        checkNotNull(handle),
                        encoding = encoding,
                        ident = meta.eventIdent,
                        actionId = RhmiCalls.RHMI_ACTION_HANDLER_WILDCARD,
                    )
                }
            }
            Phase.ADD_ACTION_HANDLER -> {
                phase = Phase.DONE
                ready = true
                pendingId = null
                operation = "ready"
                null
            }
            Phase.CHECK_RESOURCE, Phase.DONE -> null
        }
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

    private fun onCheckResult(semantic: Map<String, String>): ByteArray? {
        val flag = parseRhmiResourceCacheFlag(semantic)
        lastCheckFlag = flag
        return when (flag) {
            RhmiResourceCacheFlag.ERROR -> {
                fail(semantic["exceptionText"] ?: "rhmi_checkResource failed")
                null
            }
            RhmiResourceCacheFlag.CACHED -> finishResource()
            RhmiResourceCacheFlag.MISS -> sendCurrentResource()
            RhmiResourceCacheFlag.UNKNOWN -> {
                fail("$operation: unklares result (UNKNOWN)")
                null
            }
            RhmiResourceCacheFlag.MALFORMED -> {
                fail("$operation: MALFORMED")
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

    private fun finishResource(): ByteArray? {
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

    private fun startHmiHandler(): ByteArray {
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