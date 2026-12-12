package lab.idrive.session

import lab.idrive.domain.SessionEventRecord

object LayerState {
    const val SEEN = "SEEN"
    const val NOT_SEEN = "NOT_SEEN"
    const val FAULT = "FAULT"
}

object EventNames {
    const val BLUETOOTH_CONNECTED = "BLUETOOTH_CONNECTED"
    const val RFCOMM_OPEN = "RFCOMM_OPEN"
    const val TCP_TUNNEL_OPEN = "TCP_TUNNEL_OPEN"
    const val RFCOMM_CLOSED = "RFCOMM_CLOSED"
    const val LINK_FAULT = "LINK_FAULT"
    /** LOCAL auth/OEM diagnostics (not Etch wire). */
    const val SAS_AUTH = "SAS_AUTH"
    /** LOCAL connect / lab hints (not Etch wire). */
    const val LAB_DIAG = "LAB_DIAG"
    const val INIT = "INIT"
    const val KNOCK = "KNOCK"
    const val DECODER_FAULT = "DECODER_FAULT"

    val BCL = setOf(
        "OPEN",
        "DATA",
        "CLOSE",
        "HANDSHAKE",
        "SELECT_PROTO",
        "DATA_ACK",
        "ACK",
        "KNOCK",
        "LAUNCH",
        "HANGUP",
        "BROADCAST",
        "REGISTER",
        "INIT",
        "UNKNOWN",
    )
}

data class SessionSummary(
    val sessionId: String,
    val startedAt: String,
    val endedAt: String?,
    val state: String,
    val bluetooth: String,
    val rfcomm: String,
    val bcl: String,
    val etch: String,
    val eventCount: Int,
    val unknownCount: Int,
    /** Non-null when capabilities.json was decoded for this session. */
    val capabilityEntries: Int? = null,
)

object SessionReports {
    fun summarize(manifest: SessionManifest, events: List<SessionEventRecord>): SessionSummary {
        var bluetooth = LayerState.NOT_SEEN
        var rfcomm = LayerState.NOT_SEEN
        var bcl = LayerState.NOT_SEEN
        var etch = LayerState.NOT_SEEN
        for (event in events) {
            when (event.name) {
                EventNames.BLUETOOTH_CONNECTED -> bluetooth = LayerState.SEEN
                EventNames.RFCOMM_OPEN -> rfcomm = LayerState.SEEN
                EventNames.TCP_TUNNEL_OPEN -> {
                    if (rfcomm != LayerState.SEEN) {
                        rfcomm = LayerState.NOT_SEEN
                    }
                }
                EventNames.LINK_FAULT -> if (bluetooth == LayerState.NOT_SEEN) bluetooth = LayerState.FAULT
            }
            if (event.name == EventNames.DECODER_FAULT && event.protocol["layer"] == "BCL") {
                bcl = LayerState.FAULT
            } else if (event.name in EventNames.BCL || event.name == EventNames.KNOCK) {
                if (bcl != LayerState.FAULT) {
                    bcl = LayerState.SEEN
                }
            }
            if (event.name == EventNames.DECODER_FAULT && event.protocol["layer"] == "ETCH") {
                etch = LayerState.FAULT
            } else if (event.protocol["layer"] == "ETCH" || event.name == "ETCH") {
                if (etch != LayerState.FAULT) {
                    etch = LayerState.SEEN
                }
            }
        }
        return SessionSummary(
            sessionId = manifest.sessionId,
            startedAt = manifest.startedAt,
            endedAt = manifest.endedAt,
            state = manifest.state,
            bluetooth = bluetooth,
            rfcomm = rfcomm,
            bcl = bcl,
            etch = etch,
            eventCount = events.size,
            unknownCount = events.count { it.unknown },
        )
    }
}
