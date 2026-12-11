package lab.idrive.protocol.etch

import lab.idrive.protocol.bcl.BclCommand
import lab.idrive.protocol.bcl.BclConstants
import lab.idrive.protocol.bcl.BclEncoder
import lab.idrive.protocol.indexOfSubsequence
import lab.idrive.protocol.writeU32

/**
 * Field hashes are `EtchSdbm.hash` of the short name, the same function iDriveSim uses.
 * Method hashes stay on [EtchSdbm.bmwRemoting]. Evidence: SIMULATOR, until a phone session
 * shows the head unit accepted these frames.
 *
 * This builder does not produce `sas_certificate` or `sas_login`.
 */
object EtchFields {
    val messageId: UInt = EtchSdbm.hash("_messageId")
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
)

object EtchFieldReader {
    fun read(data: ByteArray): EtchCallFields {
        val propertyName = stringField(data, EtchFields.propertyName)
        val propertyValue = stringField(data, EtchFields.propertyValue)
        return EtchCallFields(
            result = intField(data, EtchFields.result),
            handle = intField(data, EtchFields.handle),
            modelId = intField(data, EtchFields.modelId),
            propertyName = propertyName,
            propertyValue = if (propertyName == "vehicle.VIN") null else propertyValue,
            ident = stringField(data, EtchFields.ident),
            text = stringField(data, EtchFields.value),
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

    fun amCreate(messageId: Long): ByteArray = etchData(
        EtchStruct.encodeTop(
            EtchSdbm.bmwRemoting("am_create"),
            listOf(EtchFields.messageId to EtchInts.encodeMessageId(messageId)),
        ),
    )

    fun amRegister(messageId: Long, amHandle: Int): ByteArray = etchData(
        EtchStruct.encodeTop(
            EtchSdbm.bmwRemoting("am_registerApp"),
            listOf(
                EtchFields.messageId to EtchInts.encodeMessageId(messageId),
                EtchFields.handle to EtchInts.encode(amHandle.toLong()),
                EtchFields.id to EtchStrings.encode(APP_PACKAGE),
                EtchFields.name to EtchStrings.encode(APP_NAME),
                EtchFields.category to EtchStrings.encode(CATEGORY),
                EtchFields.appId to EtchStrings.encode(APP_PACKAGE),
                EtchFields.appName to EtchStrings.encode(APP_NAME),
            ),
        ),
    )

    fun setLine(messageId: Long, modelId: Int, text: String): ByteArray = etchData(
        EtchStruct.encodeTop(
            EtchSdbm.bmwRemoting("rhmi_setData"),
            listOf(
                EtchFields.messageId to EtchInts.encodeMessageId(messageId),
                EtchFields.handle to EtchInts.encode(MUSIC_HANDLE.toLong()),
                EtchFields.modelId to EtchInts.encode(modelId.toLong()),
                EtchFields.value to EtchStrings.encode(text),
            ),
        ),
    )

    fun cdsCreate(messageId: Long): ByteArray = etchData(
        EtchStruct.encodeTop(
            EtchSdbm.bmwRemoting("cds_create"),
            listOf(EtchFields.messageId to EtchInts.encodeMessageId(messageId)),
        ),
    )

    fun cdsGet(messageId: Long, cdsHandle: Int, propertyName: String): ByteArray = etchData(
        EtchStruct.encodeTop(
            EtchSdbm.bmwRemoting("cds_getPropertyAsync"),
            listOf(
                EtchFields.messageId to EtchInts.encodeMessageId(messageId),
                EtchFields.handle to EtchInts.encode(cdsHandle.toLong()),
                EtchFields.propertyName to EtchStrings.encode(propertyName),
            ),
        ),
    )

    private fun etchData(payload: ByteArray): ByteArray {
        return BclEncoder.frame(BclCommand.DATA.code, PHONE_SRC, BclConstants.ETCH_PORT, payload)
    }
}

/**
 * SAS login before menu or CDS on a real head unit. Signing stays in myBMW; this module
 * only builds Etch frames. Evidence: SIMULATOR until a phone session matches field bytes.
 */
object SasCalls {
    fun sasCertificate(messageId: Long, certificateBundle: ByteArray): ByteArray =
        etchData(
            EtchStruct.encodeTop(
                EtchSdbm.bmwRemoting("sas_certificate"),
                listOf(
                    EtchFields.messageId to EtchInts.encodeMessageId(messageId),
                    EtchFields.data to EtchBytes.encode(certificateBundle),
                ),
            ),
        )

    fun sasLogin(messageId: Long, signature: ByteArray): ByteArray =
        etchData(
            EtchStruct.encodeTop(
                EtchSdbm.bmwRemoting("sas_login"),
                listOf(
                    EtchFields.messageId to EtchInts.encodeMessageId(messageId),
                    EtchFields.data to EtchBytes.encode(signature),
                ),
            ),
        )

    fun rhmiGetCapabilities(messageId: Long): ByteArray =
        etchData(
            EtchStruct.encodeTop(
                EtchSdbm.bmwRemoting("rhmi_getCapabilities"),
                listOf(EtchFields.messageId to EtchInts.encodeMessageId(messageId)),
            ),
        )

    private fun etchData(payload: ByteArray): ByteArray {
        return BclEncoder.frame(BclCommand.DATA.code, MenuCalls.PHONE_SRC, BclConstants.ETCH_PORT, payload)
    }
}

/**
 * Property names this app may ask for. The names come from the iDriveSim CDS notes
 * and the 10 December 2026 capture description. None of the values are stored here.
 * `vehicle.VIN` is omitted so a reply cannot put a VIN into the live view.
 */
object KnownRegisters {
    data class Register(val name: String, val source: String)

    val READ: List<Register> = listOf(
        Register(
            name = "vehicle.language",
            source = "iDriveSim capabilities.md: AAIdrive startet Musik und den App-Manager nicht ohne diese Eigenschaft.",
        ),
        Register(
            name = "vehicle.country",
            source = "Mitschnitt 10. Dezember 2026: als Abo genannt. Der Wert ist hier nicht hinterlegt.",
        ),
        Register(
            name = "driving.speedActual",
            source = "CDS-Katalogname. Die Beispielkennung 42 ist keine Messung dieser App.",
        ),
        Register(
            name = "sensors.temperatureExterior",
            source = "Im Journal vom 10. Dezember genannt. Kein hinterlegter Wert.",
        ),
    )
}

private fun u32(value: UInt): ByteArray {
    val raw = ByteArray(4)
    writeU32(raw, 0, value.toLong())
    return raw
}
