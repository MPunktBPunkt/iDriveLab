package lab.idrive.feature.rhmi

import lab.idrive.protocol.etch.LinkEncoding
import lab.idrive.protocol.etch.RhmiMeta
import lab.idrive.runtime.EtchSession

/** Layout ids from `app-basic` asset `rhmi/rhmi_basic_minimal_description.xml`. */
object BasicRhmiMinimal {
    const val ENTRY_ACTION_ID = 100
    const val FOCUS_EVENT_ID = 1
    const val STATE_MENU = 1
    const val MODEL_LABEL = 444
    val META: RhmiMeta = RhmiMeta.BASIC

    val OPEN_BEHAVIOR = RhmiOpenBehavior(
        FOCUS_EVENT_ID,
        STATE_MENU,
        MODEL_LABEL,
        "iDrive Basic",
    )

    fun openOnMenuPress(
        session: EtchSession,
        rhmiHandle: Int,
        encoding: LinkEncoding = LinkEncoding.TCP_ETCH,
    ): List<ByteArray> = rhmiOpenOnPressFrames(session, rhmiHandle, OPEN_BEHAVIOR, encoding).map { it.bytes }
}