package lab.idrive.protocol.stream

/**
 * How bytes on the research socket are framed before Etch.
 * [BCL_RFCOMM] — Bluetooth BCL DATA to port 4004 (iDriveLab direct RFCOMM).
 * [TCP_ETCH] — raw Etch envelopes on TCP (myBMW / Connected localhost proxy).
 */
enum class StreamMode {
    BCL_RFCOMM,
    TCP_ETCH,
}