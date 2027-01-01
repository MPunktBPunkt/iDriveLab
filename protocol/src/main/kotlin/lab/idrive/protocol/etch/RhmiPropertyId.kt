package lab.idrive.protocol.etch

/** SOURCE-DOCUMENTATION-FACT (RHMI PropertyId). F20 runtime behavior is not implied. */
object RhmiPropertyId {
    const val ENABLED = 1
    const val SELECTABLE = 2
    const val VISIBLE = 3
    const val LIST_COLUMNWIDTH = 6
    const val WIDTH = 9
    const val HEIGHT = 10
    const val POSITION_X = 20
    const val POSITION_Y = 21

    val numericLayoutPropertyIds: Set<Int> = setOf(WIDTH, HEIGHT, POSITION_X, POSITION_Y)

    fun label(propertyId: Int): String = when (propertyId) {
        ENABLED -> "ENABLED"
        SELECTABLE -> "SELECTABLE"
        VISIBLE -> "VISIBLE"
        LIST_COLUMNWIDTH -> "LIST_COLUMNWIDTH"
        WIDTH -> "WIDTH"
        HEIGHT -> "HEIGHT"
        POSITION_X -> "POSITION_X"
        POSITION_Y -> "POSITION_Y"
        else -> "PROPERTY_$propertyId"
    }
}