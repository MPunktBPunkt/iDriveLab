package lab.idrive.protocol.etch

import lab.idrive.domain.CdsPropertyCatalog

import lab.idrive.protocol.bcl.BclCommand
import lab.idrive.protocol.bcl.BclConstants
import lab.idrive.protocol.bcl.BclEncoder
import lab.idrive.protocol.indexOfSubsequence
import lab.idrive.protocol.writeU32

/** Whether Etch calls are wrapped in BCL DATA (RFCOMM) or sent raw on a TCP tunnel. */
enum class LinkEncoding {
    BCL_RFCOMM,
    TCP_ETCH,
}

/**
 * Field hashes are `EtchSdbm.hash` of the short name, the same function iDriveSim uses.
 * Method hashes stay on [EtchSdbm.bmwRemoting]. Evidence: SIMULATOR, until a phone session
 * shows the head unit accepted these frames.
 *
 * This builder does not produce `sas_certificate` or `sas_login`.
 */
object EtchFields {
    val messageId: UInt = EtchSdbm.hash("_messageId")
    val inReplyTo: UInt = EtchSdbm.hash("_inReplyTo")
    val handle: UInt = EtchSdbm.hash("handle")
    val result: UInt = EtchSdbm.hash("result")
    val data: UInt = EtchSdbm.hash("data")
    val id: UInt = EtchSdbm.hash("id")
    val name: UInt = EtchSdbm.hash("name")
    val category: UInt = EtchSdbm.hash("category")
    val appId: UInt = EtchSdbm.hash("appId")
    val appName: UInt = EtchSdbm.hash("appName")
    val modelId: UInt = EtchSdbm.hash("modelId")
    val value: UInt = EtchSdbm.hash("value")
    val propertyName: UInt = EtchSdbm.hash("propertyName")
    val propertyValue: UInt = EtchSdbm.hash("propertyValue")
    val ident: UInt = EtchSdbm.hash("ident")
    val deviceId: UInt = EtchSdbm.hash("deviceId")
    val bluetoothAddress: UInt = EtchSdbm.hash("bluetoothAddress")
    val values: UInt = EtchSdbm.hash("values")
    val actionId: UInt = EtchSdbm.hash("actionId")
    val confirmId: UInt = EtchSdbm.hash("confirmId")
    val success: UInt = EtchSdbm.hash("success")
    val state: UInt = EtchSdbm.hash("state")
    val eventId: UInt = EtchSdbm.hash("eventId")
    val componentId: UInt = EtchSdbm.hash("componentId")
    val args: UInt = EtchSdbm.hash("args")
}

object EtchStruct {
    fun encodeTop(typeHash: UInt, fields: List<Pair<UInt, ByteArray>>): ByteArray {
        val body = ArrayList<Byte>(16 + fields.size * 8)
        body += EtchConstants.VERSION
        body += EtchConstants.TC_INT
        body.addAll(u32(typeHash).asList())
        body.addAll(EtchInts.encode(fields.size.toLong()).asList())
        for ((hash, value) in fields) {
            body += EtchConstants.TC_INT
            body.addAll(u32(hash).asList())
            body.addAll(value.asList())
        }
        body += EtchConstants.TC_NONE
        return etchWrap(body.toByteArray())
    }
}

data class EtchCallFields(
    val result: Long? = null,
    val handle: Long? = null,
    val modelId: Long? = null,
    val propertyName: String? = null,
    val propertyValue: String? = null,
    val ident: String? = null,
    val text: String? = null,
    val state: Long? = null,
    val actionId: Long? = null,
    val eventId: Long? = null,
    val componentId: Long? = null,
    val appId: String? = null,
)

object EtchFieldReader {
    internal fun valueOffset(data: ByteArray, field: UInt): Int? = lastValue(data, field)

    fun read(data: ByteArray): EtchCallFields {
        val propertyName = stringField(data, EtchFields.propertyName)
        val propertyValue = stringField(data, EtchFields.propertyValue)
        val parsedResult = EtchResultField.read(data)
        val resultLong = when (parsedResult.kind) {
            EtchResultKind.INT -> parsedResult.text.toLongOrNull()
            EtchResultKind.BOOL -> if (parsedResult.text == "true") 1L else 0L
            else -> intField(data, EtchFields.result)
        }
        return EtchCallFields(
            result = resultLong,
            handle = intField(data, EtchFields.handle),
            modelId = intField(data, EtchFields.modelId),
            propertyName = propertyName,
            propertyValue = if (propertyName == "vehicle.VIN") null else propertyValue,
            ident = stringField(data, EtchFields.ident),
            text = stringField(data, EtchFields.value),
            state = intField(data, EtchFields.state),
            actionId = intField(data, EtchFields.actionId),
            eventId = intField(data, EtchFields.eventId),
            componentId = intField(data, EtchFields.componentId),
            appId = stringField(data, EtchFields.appId),
        )
    }

    fun intField(data: ByteArray, field: UInt): Long? {
        val at = lastValue(data, field) ?: return null
        return EtchInts.decode(data, at)?.value
    }

    fun stringField(data: ByteArray, field: UInt): String? {
        val at = lastValue(data, field) ?: return null
        return EtchStrings.decode(data, at)?.text
    }

    fun bytesField(data: ByteArray, field: UInt): ByteArray? {
        val at = lastValue(data, field) ?: return null
        return EtchBytes.decode(data, at)?.bytes
    }

    private fun lastValue(data: ByteArray, field: UInt): Int? {
        val needle = byteArrayOf(EtchConstants.TC_INT) + u32(field)
        var from = 0
        var found = -1
        while (true) {
            val at = indexOfSubsequence(data, needle, from)
            if (at < 0) {
                break
            }
            found = at
            from = at + 1
        }
        if (found < 0) {
            return null
        }
        return found + needle.size
    }
}

/**
 * Application messages after a login that myBMW already performed.
 *
 * `am_registerApp` field order follows the lab phone profile: handle, id, name,
 * category, appId, appName, plus `_messageId`. The four text lines use the
 * Handle-23 music models 444–447 from the B3 field spine. Writing them does not
 * upload an RHMI description. Acceptance on the F20 is UNVERIFIED.
 *
 * CDS reads use `cds_create`, then `cds_getPropertyAsync(handle, propertyName)`.
 * The ident is not sent; the head unit echoes it on `cds_onPropertyChangedEvent`.
 * `vehicle.VIN` is a known name and is not in the read list.
 */
internal fun wrapEtchWire(encoding: LinkEncoding, etchEnvelope: ByteArray, phoneSrc: Int = MenuCalls.PHONE_SRC): ByteArray =
    when (encoding) {
        LinkEncoding.BCL_RFCOMM -> BclEncoder.frame(
            BclCommand.DATA.code,
            phoneSrc,
            BclConstants.ETCH_PORT,
            etchEnvelope,
        )
        LinkEncoding.TCP_ETCH -> etchEnvelope
    }

/** Identity of one Application Manager entry on the HU (`am_registerApp`). */
class AmAppSpec(
    val appId: String,
    val name: String,
    val eventIdent: String,
    val category: String = MenuCalls.CATEGORY,
    val iconPng: ByteArray = MenuCalls.LAB_MULTIMEDIA_ICON_PNG,
) {
    companion object {
        /** iDriveLab entry; field-observed on the F20 (Dec 2026). */
        val LAB = AmAppSpec(MenuCalls.APP_PACKAGE, MenuCalls.APP_NAME, MenuCalls.AM_EVENT_HANDLER_IDENT)

        /** iDrive Basic entry; AM acceptance measured F20 2026-12-21 (Basic 0.2.1). */
        val BASIC = AmAppSpec("lab.idrive.basic", "iDrive Basic", "lab.idrive.basic.am")

        /** Vollbild-Tab — gleiches APK-Paket, eigener Listenname auf der HU. */
        val BASIC_MIRROR = AmAppSpec("lab.idrive.basic", "iDrive Basic Vollbild", "lab.idrive.basic.am")
    }
}

object MenuCalls {
    const val PHONE_SRC = 10
    const val APP_NAME = "iDriveLab"
    const val APP_PACKAGE = "lab.idrive.console"
    const val CATEGORY = "Multimedia"

    /** B3 field music handle. It belongs to the music description, not to a measured iDriveLab handle. */
    const val MUSIC_HANDLE = 23

    val LINES: List<Pair<Int, String>> = listOf(
        444 to APP_NAME,
        445 to "iDriveLab Menü",
        446 to "Messung",
        447 to "Register",
    )

    /** Connected / AAIdrive `am_create` second argument (`AMAppList.createAm`). */
    val AM_CREATE_BLUETOOTH_ADDRESS: ByteArray = byteArrayOf(0, 0, 0, 0, 0, 2, 0, 0)

    /** `am_addAppEventHandler` ident — one handler per iDriveLab console session. */
    const val AM_EVENT_HANDLER_IDENT = "lab.idrive.console.am"

    fun amCreate(messageId: Long, encoding: LinkEncoding = LinkEncoding.BCL_RFCOMM): ByteArray = etchData(
        EtchStruct.encodeTop(
            EtchSdbm.bmwRemoting("am_create"),
            listOf(
                EtchFields.messageId to EtchInts.encodeMessageId(messageId),
                EtchFields.deviceId to EtchStrings.encode("0"),
                EtchFields.bluetoothAddress to EtchBytes.encode(AM_CREATE_BLUETOOTH_ADDRESS),
            ),
        ),
        encoding,
    )

    fun amAddAppEventHandler(
        messageId: Long,
        amHandle: Int,
        ident: String = AM_EVENT_HANDLER_IDENT,
        encoding: LinkEncoding = LinkEncoding.BCL_RFCOMM,
    ): ByteArray = etchData(
        EtchStruct.encodeTop(
            EtchSdbm.bmwRemoting("am_addAppEventHandler"),
            listOf(
                EtchFields.messageId to EtchInts.encodeMessageId(messageId),
                EtchFields.handle to EtchInts.encode(amHandle.toLong()),
                EtchFields.ident to EtchStrings.encode(ident),
            ),
        ),
        encoding,
    )

    /** Minimal PNG (1×1) — sufficient for iDriveSim icon scan / AM wire shape. */
    val LAB_MULTIMEDIA_ICON_PNG: ByteArray = intArrayOf(
        0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 0x00, 0x00, 0x00, 0x0d, 0x49, 0x48, 0x44, 0x52,
        0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01, 0x08, 0x06, 0x00, 0x00, 0x00, 0x1f, 0x15, 0xc4,
        0x89, 0x00, 0x00, 0x00, 0x0a, 0x49, 0x44, 0x41, 0x54, 0x78, 0x9c, 0x63, 0x00, 0x01, 0x00, 0x00,
        0x05, 0x00, 0x01, 0x0d, 0x0a, 0x2d, 0xb4, 0x00, 0x00, 0x00, 0x00, 0x49, 0x45, 0x4e, 0x44, 0xae,
        0x42, 0x60, 0x82,
    ).map { it.toByte() }.toByteArray()

    private fun amRegisterValuesMap(spec: AmAppSpec): Map<Int, ByteArray> {
        val weight = 800 - amNameWeight(spec.name)
        val map = linkedMapOf<Int, ByteArray>(
            0 to EtchInts.encode(145),
            1 to EtchStrings.encode(spec.name),
            2 to EtchBytes.encode(spec.iconPng),
            3 to EtchStrings.encode(spec.category),
            4 to EtchNested.encodeBool(true),
            5 to EtchInts.encode(weight.toLong()),
            8 to EtchInts.encode(-1),
        )
        for (code in 101..123) {
            map[code] = EtchStrings.encode(spec.name)
        }
        return map
    }

    private fun amNameWeight(appName: String): Int {
        val letters = appName.lowercase().filter { it.isLetter() }
        if (letters.length < 2) {
            return 0
        }
        var score = minOf(letters[0].code - 'a'.code, 'z'.code - 'a'.code)
        score = score * 6 + (letters[1].code / 6)
        return score
    }

    fun amRegister(
        messageId: Long,
        amHandle: Int,
        encoding: LinkEncoding = LinkEncoding.BCL_RFCOMM,
        spec: AmAppSpec = AmAppSpec.LAB,
    ): ByteArray = etchData(
        EtchStruct.encodeTop(
            EtchSdbm.bmwRemoting("am_registerApp"),
            listOf(
                EtchFields.messageId to EtchInts.encodeMessageId(messageId),
                EtchFields.handle to EtchInts.encode(amHandle.toLong()),
                EtchFields.appId to EtchStrings.encode(spec.appId),
                EtchFields.values to EtchNested.encodeIntKeyedMap(amRegisterValuesMap(spec)),
            ),
        ),
        encoding,
    )

    fun setLine(messageId: Long, modelId: Int, text: String, encoding: LinkEncoding = LinkEncoding.BCL_RFCOMM): ByteArray = etchData(
        EtchStruct.encodeTop(
            EtchSdbm.bmwRemoting("rhmi_setData"),
            listOf(
                EtchFields.messageId to EtchInts.encodeMessageId(messageId),
                EtchFields.handle to EtchInts.encode(MUSIC_HANDLE.toLong()),
                EtchFields.modelId to EtchInts.encode(modelId.toLong()),
                EtchFields.value to EtchStrings.encode(text),
            ),
        ),
        encoding,
    )

    fun cdsCreate(messageId: Long, encoding: LinkEncoding = LinkEncoding.BCL_RFCOMM): ByteArray = etchData(
        EtchStruct.encodeTop(
            EtchSdbm.bmwRemoting("cds_create"),
            listOf(EtchFields.messageId to EtchInts.encodeMessageId(messageId)),
        ),
        encoding,
    )

    fun cdsGet(
        messageId: Long,
        cdsHandle: Int,
        propertyName: String,
        ident: String = KnownRegisters.identFor(propertyName),
        encoding: LinkEncoding = LinkEncoding.BCL_RFCOMM,
    ): ByteArray = etchData(
        EtchStruct.encodeTop(
            EtchSdbm.bmwRemoting("cds_getPropertyAsync"),
            listOf(
                EtchFields.messageId to EtchInts.encodeMessageId(messageId),
                EtchFields.handle to EtchInts.encode(cdsHandle.toLong()),
                EtchFields.ident to EtchStrings.encode(ident),
                EtchFields.propertyName to EtchStrings.encode(propertyName),
            ),
        ),
        encoding,
    )

    fun cdsAddPropertyChangedEventHandler(
        messageId: Long,
        cdsHandle: Int,
        propertyName: String,
        ident: String = KnownRegisters.identFor(propertyName),
        intervalLimitMs: Int = 300,
        encoding: LinkEncoding = LinkEncoding.BCL_RFCOMM,
    ): ByteArray = etchData(
        EtchStruct.encodeTop(
            EtchSdbm.bmwRemoting("cds_addPropertyChangedEventHandler"),
            listOf(
                EtchFields.messageId to EtchInts.encodeMessageId(messageId),
                EtchFields.handle to EtchInts.encode(cdsHandle.toLong()),
                EtchFields.ident to EtchStrings.encode(ident),
                EtchFields.propertyName to EtchStrings.encode(propertyName),
                EtchNested.fieldHash("intervalLimit") to EtchInts.encode(intervalLimitMs.toLong()),
            ),
        ),
        encoding,
    )

    private fun etchData(payload: ByteArray, encoding: LinkEncoding): ByteArray =
        wrapEtchWire(encoding, payload, PHONE_SRC)
}

/**
 * SAS login before menu or CDS on a real head unit. Signing stays in myBMW; this module
 * only builds Etch frames. Evidence: SIMULATOR until a phone session matches field bytes.
 */
object SasCalls {
    fun sasCertificate(
        messageId: Long,
        certificateBundle: ByteArray,
        encoding: LinkEncoding = LinkEncoding.BCL_RFCOMM,
    ): ByteArray =
        etchData(
            EtchStruct.encodeTop(
                EtchSdbm.bmwRemoting("sas_certificate"),
                listOf(
                    EtchFields.messageId to EtchInts.encodeMessageId(messageId),
                    EtchFields.data to EtchBytes.encode(certificateBundle),
                ),
            ),
            encoding,
        )

    fun sasLogin(
        messageId: Long,
        signature: ByteArray,
        encoding: LinkEncoding = LinkEncoding.BCL_RFCOMM,
    ): ByteArray =
        etchData(
            EtchStruct.encodeTop(
                EtchSdbm.bmwRemoting("sas_login"),
                listOf(
                    EtchFields.messageId to EtchInts.encodeMessageId(messageId),
                    EtchFields.data to EtchBytes.encode(signature),
                ),
            ),
            encoding,
        )

    fun rhmiGetCapabilities(messageId: Long, encoding: LinkEncoding = LinkEncoding.BCL_RFCOMM): ByteArray =
        etchData(
            EtchStruct.encodeTop(
                EtchSdbm.bmwRemoting("rhmi_getCapabilities"),
                listOf(EtchFields.messageId to EtchInts.encodeMessageId(messageId)),
            ),
            encoding,
        )

    private fun etchData(payload: ByteArray, encoding: LinkEncoding): ByteArray =
        wrapEtchWire(encoding, payload, MenuCalls.PHONE_SRC)
}

/**
 * Property names this app may ask for. The names come from the iDriveSim CDS notes
 * and the 10 December 2026 capture description. None of the values are stored here.
 * `vehicle.VIN` is omitted so a reply cannot put a VIN into the live view.
 */
object KnownRegisters {
    data class Register(val name: String, val ident: Int, val source: String)

    /** Fallback when no probe.json — four core F20 fields. */
    val READ: List<Register> = listOf(
        Register("vehicle.language", 83, "IDriveConnectKit CDSProperty"),
        Register("vehicle.country", 82, "IDriveConnectKit CDSProperty"),
        Register("driving.speedActual", 42, "IDriveConnectKit CDSProperty"),
        Register("sensors.temperatureExterior", 78, "IDriveConnectKit CDSProperty"),
    )

    fun identFor(propertyName: String, override: String? = null): String =
        CdsPropertyCatalog.identFor(propertyName, override)
}

private fun u32(value: UInt): ByteArray {
    val raw = ByteArray(4)
    writeU32(raw, 0, value.toLong())
    return raw
}
