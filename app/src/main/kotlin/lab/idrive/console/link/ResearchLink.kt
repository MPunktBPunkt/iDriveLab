package lab.idrive.console.link

import lab.idrive.capture.CapturePipeline

/**
 * Byte transport into [CapturePipeline] (RFCOMM or myBMW TCP tunnel).
 */
interface ResearchLink {
    val capture: CapturePipeline
    fun send(bytes: ByteArray): Boolean
    fun close()
}

enum class LinkTransport {
    /** Eigenes RFCOMM + BCL bootstrap in iDriveLab. */
    RFCOMM,
    /** Etch über TCP zu 127.0.0.1 (Proxy von myBMW / Connected). */
    MYBMW_TUNNEL,
}