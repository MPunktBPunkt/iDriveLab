package lab.idrive.protocol.etch

/**
 * RHMI lab shell (AAIdrive subset): create app, upload DESCRIPTION, initialize, handlers.
 */
object RhmiCalls {
    const val LAB_APP_ID = "lab.idrive.console.rhmi"
    const val LAB_VENDOR = "lab.idrive"
    const val LAB_NAME = "iDriveLab"
    const val LAB_EVENT_IDENT = "lab.idrive.console.rhmi.events"

    private val rhmiResourceType: UInt = EtchSdbm.bmwRemoting("RHMIResourceType")
    private val resourceDescription: UInt = EtchSdbm.hash("DESCRIPTION")

    fun rhmiCreate(
        messageId: Long,
        encoding: LinkEncoding = LinkEncoding.BCL_RFCOMM,
        token: String? = null,
    ): ByteArray = etchData(
        EtchStruct.encodeTop(
            EtchSdbm.bmwRemoting("rhmi_create"),
            listOf(
                EtchFields.messageId to EtchInts.encodeMessageId(messageId),
                field("token") to (token?.let { EtchStrings.encode(it) } ?: EtchNested.encodeNull()),
                field("metaData") to encodeMetaData(LAB_APP_ID, LAB_NAME, LAB_VENDOR),
            ),
        ),
        encoding,
    )

    fun rhmiSetResourceDescription(
        messageId: Long,
        rhmiHandle: Int,
        descriptionXml: ByteArray,
        encoding: LinkEncoding = LinkEncoding.BCL_RFCOMM,
    ): ByteArray = etchData(
        EtchStruct.encodeTop(
            EtchSdbm.bmwRemoting("rhmi_setResource"),
            listOf(
                EtchFields.messageId to EtchInts.encodeMessageId(messageId),
                EtchFields.handle to EtchInts.encode(rhmiHandle.toLong()),
                field("data") to EtchBytes.encode(descriptionXml),
                field("type") to EtchNested.encodeEnum(rhmiResourceType, resourceDescription),
            ),
        ),
        encoding,
    )

    fun rhmiInitialize(
        messageId: Long,
        rhmiHandle: Int,
        encoding: LinkEncoding = LinkEncoding.BCL_RFCOMM,
    ): ByteArray = etchData(
        EtchStruct.encodeTop(
            EtchSdbm.bmwRemoting("rhmi_initialize"),
            listOf(
                EtchFields.messageId to EtchInts.encodeMessageId(messageId),
                EtchFields.handle to EtchInts.encode(rhmiHandle.toLong()),
            ),
        ),
        encoding,
    )

    fun rhmiAddHmiEventHandler(
        messageId: Long,
        rhmiHandle: Int,
        encoding: LinkEncoding = LinkEncoding.BCL_RFCOMM,
        ident: String = LAB_EVENT_IDENT,
    ): ByteArray = etchData(
        EtchStruct.encodeTop(
            EtchSdbm.bmwRemoting("rhmi_addHmiEventHandler"),
            listOf(
                EtchFields.messageId to EtchInts.encodeMessageId(messageId),
                EtchFields.handle to EtchInts.encode(rhmiHandle.toLong()),
                EtchFields.ident to EtchStrings.encode(ident),
                field("componentId") to EtchInts.encode(-1),
                field("eventId") to EtchInts.encode(-1),
            ),
        ),
        encoding,
    )

    private fun encodeMetaData(id: String, name: String, vendor: String): ByteArray {
        val version = EtchNested.encodeCustom(
            EtchSdbm.bmwRemoting("VersionInfo"),
            listOf(
                field("major") to EtchInts.encode(0),
                field("minor") to EtchInts.encode(1),
                field("revision") to EtchInts.encode(0),
            ),
        )
        return EtchNested.encodeCustom(
            EtchSdbm.bmwRemoting("RHMIMetaData"),
            listOf(
                field("id") to EtchStrings.encode(id),
                field("version") to version,
                field("name") to EtchStrings.encode(name),
                field("vendor") to EtchStrings.encode(vendor),
            ),
        )
    }

    private fun field(name: String): UInt = EtchNested.fieldHash(name)

    private fun etchData(payload: ByteArray, encoding: LinkEncoding): ByteArray =
        wrapEtchWire(encoding, payload, MenuCalls.PHONE_SRC)
}