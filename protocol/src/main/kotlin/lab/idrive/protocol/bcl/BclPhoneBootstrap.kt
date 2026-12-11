package lab.idrive.protocol.bcl

import lab.idrive.protocol.readU16
import lab.idrive.protocol.writeU16

/**
 * Phone-side BCL session after the head unit has sent HANDSHAKE.
 * Sequence follows iDriveSim `bt_host_fake_phone.py` profile `etch` (src=10).
 * Evidence: SIMULATOR.
 */
object BclPhoneBootstrap {
    const val PHONE_SRC = 10
    const val WATCHDOG_INTERVAL_MS = 2_500L

    fun phoneHandshakeFrame(): ByteArray {
        return BclEncoder.frame(
            BclCommand.HANDSHAKE.code,
            0,
            0,
            BclEncoder.handshakePayload(version = 5, instanceId = 14, bufferSize = 0x4000),
        )
    }

    /** Phone HS → SELECT_PROTO 4 → OPEN WD → WD ping → OPEN Etch. */
    fun framesAfterHeadUnitHandshake(): List<ByteArray> {
        val proto = ByteArray(2)
        writeU16(proto, 0, 4)
        return listOf(
            phoneHandshakeFrame(),
            BclEncoder.frame(BclCommand.SELECT_PROTO.code, PHONE_SRC, 0, proto),
            BclEncoder.frame(BclCommand.OPEN.code, PHONE_SRC, BclConstants.WATCHDOG_PORT, ByteArray(0)),
            BclEncoder.frame(BclCommand.DATA.code, PHONE_SRC, BclConstants.WATCHDOG_PORT, BclConstants.WATCHDOG_PING),
            BclEncoder.frame(BclCommand.OPEN.code, PHONE_SRC, BclConstants.ETCH_PORT, ByteArray(0)),
        )
    }

    fun watchdogPingFrame(): ByteArray {
        return BclEncoder.frame(
            BclCommand.DATA.code,
            PHONE_SRC,
            BclConstants.WATCHDOG_PORT,
            BclConstants.WATCHDOG_PING,
        )
    }

    fun echoWatchdogIfPing(payload: ByteArray): ByteArray? {
        return if (payload.contentEquals(BclConstants.WATCHDOG_PING)) {
            watchdogPingFrame()
        } else {
            null
        }
    }

    /** Etch calls must not run before the bootstrap OPEN on port 4004. */
    fun isGatedEtchFrame(frame: ByteArray): Boolean {
        if (frame.size < BclConstants.HEADER_SIZE) {
            return false
        }
        val command = readU16(frame, 0)
        if (command != BclCommand.DATA.code) {
            return false
        }
        val dest = readU16(frame, 4)
        return dest == BclConstants.ETCH_PORT
    }
}