package lab.idrive.protocol.etch

import lab.idrive.protocol.writeU32

/**
 * Nested Etch structs/enums/maps for BMWRemoting (AM values map, RHMI metadata, enums).
 * Shape matches iDriveSim `EtchCodec` / bt-analyzer `etch_codec.py`.
 */
object EtchNested {
    private val mapTypeHash: UInt = EtchSdbm.hash("_Etch_Map")
    private val keysAndValues: UInt = EtchSdbm.hash("keysAndValues")

    fun fieldHash(name: String): UInt = EtchSdbm.hash(name)

    fun encodeNull(): ByteArray = byteArrayOf(0x80.toByte())

    fun encodeBool(value: Boolean): ByteArray =
        byteArrayOf(if (value) EtchConstants.TC_BOOL_TRUE else EtchConstants.TC_BOOL_FALSE)

    fun encodeEnum(typeHash: UInt, memberFieldHash: UInt): ByteArray =
        encodeCustom(typeHash, listOf(memberFieldHash to encodeBool(true)))

    fun encodeCustom(typeHash: UInt, fields: List<Pair<UInt, ByteArray>>): ByteArray {
        val body = ArrayList<Byte>()
        body += EtchConstants.TC_CUSTOM
        body += EtchConstants.TC_INT
        body.addAll(u32(typeHash).asList())
        body.addAll(EtchInts.encode(fields.size.toLong()).asList())
        for ((hash, value) in fields) {
            body += EtchConstants.TC_INT
            body.addAll(u32(hash).asList())
            body.addAll(value.asList())
        }
        body += EtchConstants.TC_NONE
        return body.toByteArray()
    }

    /**
     * `_Etch_Map` with alternating int/string/bytes keys and arbitrary Etch values
     * (AAIdrive `am_registerApp` `values` map).
     */
    fun encodeIntKeyedMap(entries: Map<Int, ByteArray>): ByteArray {
        val flat = ArrayList<ByteArray>(entries.size * 2)
        for ((key, value) in entries.entries.sortedBy { it.key }) {
            flat += EtchInts.encode(key.toLong())
            flat += value
        }
        val arr = ArrayList<Byte>()
        arr += EtchConstants.TC_ARRAY
        arr += EtchConstants.TC_ANY
        arr.addAll(EtchInts.encode(1).asList())
        arr.addAll(EtchInts.encode(flat.size.toLong()).asList())
        for (part in flat) {
            arr.addAll(part.asList())
        }
        arr += EtchConstants.TC_NONE
        return encodeCustom(
            mapTypeHash,
            listOf(keysAndValues to arr.toByteArray()),
        )
    }

    private fun u32(value: UInt): ByteArray {
        val bytes = ByteArray(4)
        writeU32(bytes, 0, value.toLong())
        return bytes
    }
}