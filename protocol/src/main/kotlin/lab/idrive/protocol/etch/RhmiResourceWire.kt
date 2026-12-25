package lab.idrive.protocol.etch

/** Etch `RHMIResourceData` / `RHMIResourceIdentifier` cells for list rows and image models. */
object RhmiResourceWire {
    private val rhmiResourceType: UInt = EtchSdbm.bmwRemoting("RHMIResourceType")
    private val resourceImageData: UInt = EtchSdbm.hash("IMAGEDATA")
    private val resourceImageId: UInt = EtchSdbm.hash("IMAGEID")
    private val rhmiResourceData: UInt = EtchSdbm.bmwRemoting("RHMIResourceData")
    private val rhmiResourceIdentifier: UInt = EtchSdbm.bmwRemoting("RHMIResourceIdentifier")

    fun encodeImageData(imageBytes: ByteArray): ByteArray =
        EtchNested.encodeCustom(
            rhmiResourceData,
            listOf(
                EtchNested.fieldHash("data") to EtchBytes.encode(imageBytes),
                EtchNested.fieldHash("type") to EtchNested.encodeEnum(rhmiResourceType, resourceImageData),
            ),
        )

    fun encodeImageId(imageId: Int): ByteArray =
        EtchNested.encodeCustom(
            rhmiResourceIdentifier,
            listOf(
                EtchNested.fieldHash("id") to EtchInts.encode(imageId.toLong()),
                EtchNested.fieldHash("type") to EtchNested.encodeEnum(rhmiResourceType, resourceImageId),
            ),
        )
}