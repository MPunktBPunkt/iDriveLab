package lab.idrive.protocol.etch

/** SOURCE-DOCUMENTATION-FACT (RHMI PropertyId). F20 runtime behavior is not implied. */
object RhmiPropertyId {
    const val ENABLED = 1
    const val SELECTABLE = 2
    const val VISIBLE = 3
    const val LIST_COLUMNWIDTH = 6

    fun label(propertyId: Int): String = when (propertyId) {
        ENABLED -> "ENABLED"
        SELECTABLE -> "SELECTABLE"
        VISIBLE -> "VISIBLE"
        LIST_COLUMNWIDTH -> "LIST_COLUMNWIDTH"
        else -> "PROPERTY_$propertyId"
    }
}