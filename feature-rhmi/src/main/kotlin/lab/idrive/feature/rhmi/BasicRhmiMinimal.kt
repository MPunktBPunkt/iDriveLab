package lab.idrive.feature.rhmi

import lab.idrive.protocol.etch.LinkEncoding
import lab.idrive.protocol.etch.RhmiCalls
import lab.idrive.protocol.etch.RhmiMeta
import lab.idrive.runtime.EtchSession

/** Layout ids from `app-basic` asset `rhmi/rhmi_basic_minimal_description.xml`. */
object BasicRhmiMinimal {
    const val FOCUS_EVENT_ID = 1
    const val STATE_MENU = 1
    const val MODEL_LABEL = 444
    val META: RhmiMeta = RhmiMeta.BASIC

    fun openOnMenuPress(
        session: EtchSession,
        rhmiHandle: Int,
        encoding: LinkEncoding = LinkEncoding.TCP_ETCH,
    ): List<ByteArray> {
        val frames = ArrayList<ByteArray>(2)
        frames += RhmiCalls.rhmiTriggerEvent(
            session.nextId(),
            rhmiHandle,
            FOCUS_EVENT_ID,
            STATE_MENU,
            encoding,
        )
        frames += RhmiCalls.rhmiSetDataString(
            session.nextId(),
            rhmiHandle,
            MODEL_LABEL,
            "iDrive Basic",
            encoding,
        )
        return frames
    }
}