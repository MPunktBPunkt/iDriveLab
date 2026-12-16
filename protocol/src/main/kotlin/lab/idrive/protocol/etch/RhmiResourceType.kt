package lab.idrive.protocol.etch

enum class RhmiResourceType {
    DESCRIPTION,
    TEXTDB,
    IMAGEDB,
    ;

    fun enumHash(): UInt = when (this) {
        DESCRIPTION -> EtchSdbm.hash("DESCRIPTION")
        TEXTDB -> EtchSdbm.hash("TEXTDB")
        IMAGEDB -> EtchSdbm.hash("IMAGEDB")
    }
}