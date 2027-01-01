package lab.idrive.protocol.etch

/**
 * RHMI lab shell (AAIdrive subset): create app, upload DESCRIPTION, initialize, handlers.
 */
/** RHMI `rhmi_create` metadata and handler ident for one Android `applicationId`. */
data class RhmiMeta(
    val appId: String,
    val name: String,
    val vendor: String,
    val eventIdent: String,
) {
    companion object {
        val LAB = RhmiMeta(
            "lab.idrive.console.rhmi",
            "iDriveLab",
            "lab.idrive",
            "lab.idrive.console.rhmi.events",
        )
        val BASIC = RhmiMeta(
            "lab.idrive.basic.rhmi",
            "iDrive Basic",
            "lab.idrive",
            "lab.idrive.basic.rhmi.events",
        )

        /** Tab Vollbild — eigener RHMI-Leaf neben `lab.idrive.basic.rhmi`. */
        val MIRROR = RhmiMeta(
            "lab.idrive.basic.mirror.rhmi",
            "iDrive Basic Vollbild",
            "lab.idrive",
            "lab.idrive.basic.mirror.rhmi.events",
        )

        /** AAIdrive Musik-Car-App (ID5-Spotify-Shell; gleiche `rhmi_create`-Id wie am Wire). */
        val AAIDRIVE_MUSIC = RhmiMeta(
            "me.hufman.androidautoidrive.music",
            "me.hufman.androidautoidrive.music",
            "me.hufman",
            "me.hufman.androidautoidrive.music",
        )
    }
}

object RhmiCalls {
    /** AAIdrive registers all layout actions (`MusicApp`, ID5 shell). */
    const val RHMI_ACTION_HANDLER_WILDCARD = -1

    const val LAB_APP_ID = "lab.idrive.console.rhmi"
    const val LAB_VENDOR = "lab.idrive"
    const val LAB_NAME = "iDriveLab"
    const val LAB_EVENT_IDENT = "lab.idrive.console.rhmi.events"

    private val rhmiResourceType: UInt = EtchSdbm.bmwRemoting("RHMIResourceType")
    private val resourceDescription: UInt = EtchSdbm.hash("DESCRIPTION")
    private val resourceImageData: UInt = EtchSdbm.hash("IMAGEDATA")
    private val resourceImageId: UInt = EtchSdbm.hash("IMAGEID")
    private val rhmiResourceData: UInt = EtchSdbm.bmwRemoting("RHMIResourceData")
    private val rhmiResourceIdentifier: UInt = EtchSdbm.bmwRemoting("RHMIResourceIdentifier")

    fun rhmiCreate(
        messageId: Long,
        encoding: LinkEncoding = LinkEncoding.BCL_RFCOMM,
        token: String? = null,
        meta: RhmiMeta = RhmiMeta.LAB,
    ): ByteArray = etchData(
        EtchStruct.encodeTop(
            EtchSdbm.bmwRemoting("rhmi_create"),
            listOf(
                EtchFields.messageId to EtchInts.encodeMessageId(messageId),
                field("token") to (token?.let { EtchStrings.encode(it) } ?: EtchNested.encodeNull()),
                field("metaData") to encodeMetaData(meta.appId, meta.name, meta.vendor),
            ),
        ),
        encoding,
    )

    fun rhmiSetResourceDescription(
        messageId: Long,
        rhmiHandle: Int,
        descriptionXml: ByteArray,
        encoding: LinkEncoding = LinkEncoding.BCL_RFCOMM,
    ): ByteArray = rhmiSetResource(messageId, rhmiHandle, descriptionXml, RhmiResourceType.DESCRIPTION, encoding)

    fun rhmiCheckResource(
        messageId: Long,
        rhmiHandle: Int,
        md5Hash: ByteArray,
        size: Int,
        type: RhmiResourceType,
        encoding: LinkEncoding = LinkEncoding.BCL_RFCOMM,
    ): ByteArray = etchData(
        EtchStruct.encodeTop(
            EtchSdbm.bmwRemoting("rhmi_checkResource"),
            listOf(
                EtchFields.messageId to EtchInts.encodeMessageId(messageId),
                field("hash") to EtchBytes.encode(md5Hash),
                EtchFields.handle to EtchInts.encode(rhmiHandle.toLong()),
                field("size") to EtchInts.encode(size.toLong()),
                field("name") to EtchStrings.encode(""),
                field("type") to EtchNested.encodeEnum(rhmiResourceType, type.enumHash()),
            ),
        ),
        encoding,
    )

    fun rhmiSetResource(
        messageId: Long,
        rhmiHandle: Int,
        data: ByteArray,
        type: RhmiResourceType,
        encoding: LinkEncoding = LinkEncoding.BCL_RFCOMM,
    ): ByteArray = etchData(
        EtchStruct.encodeTop(
            EtchSdbm.bmwRemoting("rhmi_setResource"),
            listOf(
                EtchFields.messageId to EtchInts.encodeMessageId(messageId),
                EtchFields.handle to EtchInts.encode(rhmiHandle.toLong()),
                field("data") to EtchBytes.encode(data),
                field("type") to EtchNested.encodeEnum(rhmiResourceType, type.enumHash()),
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

    /**
     * AAIdrive `FocusEvent.triggerEvent`: arg **0** → target [stateId] (see Kit `RHMIApplicationEtch.triggerHMIEvent`).
     */
    fun rhmiTriggerEvent(
        messageId: Long,
        rhmiHandle: Int,
        eventId: Int,
        targetStateId: Int,
        encoding: LinkEncoding = LinkEncoding.BCL_RFCOMM,
    ): ByteArray = rhmiTriggerEventArgs(
        messageId,
        rhmiHandle,
        eventId,
        mapOf(0 to RhmiTriggerArg.State(targetStateId)),
        encoding,
    )

    fun rhmiTriggerEventArgs(
        messageId: Long,
        rhmiHandle: Int,
        eventId: Int,
        args: Map<Int, RhmiTriggerArg>,
        encoding: LinkEncoding = LinkEncoding.BCL_RFCOMM,
    ): ByteArray {
        val encoded = EtchNested.encodeIntKeyedMap(args.mapValues { (_, v) -> v.encode() })
        return etchData(
            EtchStruct.encodeTop(
                EtchSdbm.bmwRemoting("rhmi_triggerEvent"),
                listOf(
                    EtchFields.messageId to EtchInts.encodeMessageId(messageId),
                    EtchFields.handle to EtchInts.encode(rhmiHandle.toLong()),
                    EtchFields.eventId to EtchInts.encode(eventId.toLong()),
                    field("args") to encoded,
                ),
            ),
            encoding,
        )
    }

    /**
     * AAIdrive `RHMIApplicationEtch.setProperty`: `values` map with key **0** → property value.
     * Bool properties use [EtchNested.encodeBool]; strings (e.g. LIST_COLUMNWIDTH) use [EtchStrings.encode].
     */
    fun rhmiSetProperty(
        messageId: Long,
        rhmiHandle: Int,
        componentId: Int,
        propertyId: Int,
        value: String,
        encoding: LinkEncoding = LinkEncoding.BCL_RFCOMM,
    ): ByteArray {
        val encodedValue = when (propertyId) {
            RhmiPropertyId.ENABLED,
            RhmiPropertyId.SELECTABLE,
            RhmiPropertyId.VISIBLE,
            -> {
                val bool = value.equals("true", ignoreCase = true) || value == "1"
                EtchNested.encodeIntKeyedMap(mapOf(0 to EtchNested.encodeBool(bool)))
            }
            in RhmiPropertyId.numericLayoutPropertyIds -> {
                val intVal = value.toIntOrNull()
                    ?: error("rhmi_setProperty property $propertyId expects int, got: $value")
                EtchNested.encodeIntKeyedMap(mapOf(0 to EtchInts.encode(intVal.toLong())))
            }
            else -> EtchNested.encodeIntKeyedMap(mapOf(0 to EtchStrings.encode(value)))
        }
        return etchData(
            EtchStruct.encodeTop(
                EtchSdbm.bmwRemoting("rhmi_setProperty"),
                listOf(
                    EtchFields.messageId to EtchInts.encodeMessageId(messageId),
                    EtchFields.handle to EtchInts.encode(rhmiHandle.toLong()),
                    field("componentId") to EtchInts.encode(componentId.toLong()),
                    field("propertyId") to EtchInts.encode(propertyId.toLong()),
                    field("values") to encodedValue,
                ),
            ),
            encoding,
        )
    }

    fun rhmiSetState(
        messageId: Long,
        rhmiHandle: Int,
        stateId: Int,
        encoding: LinkEncoding = LinkEncoding.BCL_RFCOMM,
    ): ByteArray = etchData(
        EtchStruct.encodeTop(
            EtchSdbm.bmwRemoting("rhmi_setState"),
            listOf(
                EtchFields.messageId to EtchInts.encodeMessageId(messageId),
                EtchFields.handle to EtchInts.encode(rhmiHandle.toLong()),
                EtchFields.state to EtchInts.encode(stateId.toLong()),
            ),
        ),
        encoding,
    )

    fun rhmiSetDataInt(
        messageId: Long,
        rhmiHandle: Int,
        modelId: Int,
        value: Int,
        encoding: LinkEncoding = LinkEncoding.BCL_RFCOMM,
    ): ByteArray = etchData(
        EtchStruct.encodeTop(
            EtchSdbm.bmwRemoting("rhmi_setData"),
            listOf(
                EtchFields.messageId to EtchInts.encodeMessageId(messageId),
                EtchFields.handle to EtchInts.encode(rhmiHandle.toLong()),
                EtchFields.modelId to EtchInts.encode(modelId.toLong()),
                EtchFields.value to EtchInts.encode(value.toLong()),
            ),
        ),
        encoding,
    )

    fun rhmiSetDataString(
        messageId: Long,
        rhmiHandle: Int,
        modelId: Int,
        text: String,
        encoding: LinkEncoding = LinkEncoding.BCL_RFCOMM,
    ): ByteArray = etchData(
        EtchStruct.encodeTop(
            EtchSdbm.bmwRemoting("rhmi_setData"),
            listOf(
                EtchFields.messageId to EtchInts.encodeMessageId(messageId),
                EtchFields.handle to EtchInts.encode(rhmiHandle.toLong()),
                EtchFields.modelId to EtchInts.encode(modelId.toLong()),
                EtchFields.value to EtchStrings.encode(text),
            ),
        ),
        encoding,
    )

    fun rhmiSetDataImage(
        messageId: Long,
        rhmiHandle: Int,
        modelId: Int,
        imageBytes: ByteArray,
        encoding: LinkEncoding = LinkEncoding.BCL_RFCOMM,
    ): ByteArray {
        val resource = EtchNested.encodeCustom(
            rhmiResourceData,
            listOf(
                field("data") to EtchBytes.encode(imageBytes),
                field("type") to EtchNested.encodeEnum(rhmiResourceType, resourceImageData),
            ),
        )
        return etchData(
            EtchStruct.encodeTop(
                EtchSdbm.bmwRemoting("rhmi_setData"),
                listOf(
                    EtchFields.messageId to EtchInts.encodeMessageId(messageId),
                    EtchFields.handle to EtchInts.encode(rhmiHandle.toLong()),
                    EtchFields.modelId to EtchInts.encode(modelId.toLong()),
                    EtchFields.value to resource,
                ),
            ),
            encoding,
        )
    }

    fun rhmiSetDataValue(
        messageId: Long,
        rhmiHandle: Int,
        modelId: Int,
        value: ByteArray,
        encoding: LinkEncoding = LinkEncoding.BCL_RFCOMM,
    ): ByteArray = etchData(
        EtchStruct.encodeTop(
            EtchSdbm.bmwRemoting("rhmi_setData"),
            listOf(
                EtchFields.messageId to EtchInts.encodeMessageId(messageId),
                EtchFields.handle to EtchInts.encode(rhmiHandle.toLong()),
                EtchFields.modelId to EtchInts.encode(modelId.toLong()),
                EtchFields.value to value,
            ),
        ),
        encoding,
    )

    /** Restore [imageIdModel] toolbar icons from bundled IMAGEDB (not JPEG). */
    fun rhmiSetDataImageId(
        messageId: Long,
        rhmiHandle: Int,
        modelId: Int,
        imageId: Int,
        encoding: LinkEncoding = LinkEncoding.BCL_RFCOMM,
    ): ByteArray {
        val identifier = EtchNested.encodeCustom(
            rhmiResourceIdentifier,
            listOf(
                field("id") to EtchInts.encode(imageId.toLong()),
                field("type") to EtchNested.encodeEnum(rhmiResourceType, resourceImageId),
            ),
        )
        return etchData(
            EtchStruct.encodeTop(
                EtchSdbm.bmwRemoting("rhmi_setData"),
                listOf(
                    EtchFields.messageId to EtchInts.encodeMessageId(messageId),
                    EtchFields.handle to EtchInts.encode(rhmiHandle.toLong()),
                    EtchFields.modelId to EtchInts.encode(modelId.toLong()),
                    EtchFields.value to identifier,
                ),
            ),
            encoding,
        )
    }

    fun rhmiAddActionEventHandler(
        messageId: Long,
        rhmiHandle: Int,
        encoding: LinkEncoding = LinkEncoding.BCL_RFCOMM,
        ident: String = LAB_EVENT_IDENT,
        actionId: Int = RHMI_ACTION_HANDLER_WILDCARD,
    ): ByteArray = etchData(
        EtchStruct.encodeTop(
            EtchSdbm.bmwRemoting("rhmi_addActionEventHandler"),
            listOf(
                EtchFields.messageId to EtchInts.encodeMessageId(messageId),
                EtchFields.handle to EtchInts.encode(rhmiHandle.toLong()),
                EtchFields.ident to EtchStrings.encode(ident),
                EtchFields.actionId to EtchInts.encode(actionId.toLong()),
            ),
        ),
        encoding,
    )

    fun rhmiAckActionEvent(
        messageId: Long,
        rhmiHandle: Int,
        actionId: Int,
        success: Boolean = true,
        confirmId: Int? = null,
        encoding: LinkEncoding = LinkEncoding.BCL_RFCOMM,
    ): ByteArray = etchData(
        EtchStruct.encodeTop(
            EtchSdbm.bmwRemoting("rhmi_ackActionEvent"),
            buildList {
                add(EtchFields.messageId to EtchInts.encodeMessageId(messageId))
                add(EtchFields.handle to EtchInts.encode(rhmiHandle.toLong()))
                add(EtchFields.actionId to EtchInts.encode(actionId.toLong()))
                confirmId?.let { add(EtchFields.confirmId to EtchInts.encode(it.toLong())) }
                add(EtchFields.success to EtchNested.encodeBool(success))
            },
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