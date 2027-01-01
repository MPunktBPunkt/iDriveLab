package lab.idrive.feature.rhmi.e22

/**
 * Structured DESCRIPTION-FACT layer for ID5 Spotify shell (`ui_description.xml`).
 * Answers catalog questions only — never sets observed HU state.
 */
object Id5DescriptionCatalog {
    const val STATUSBAR_TEXT_MODEL = 638
    const val SHELL_STATUS_BAR_IMAGE_MODEL = 461
    const val PLAYLIST_MODEL_458 = 458
    const val ENT_IC_PLAYLIST_MODEL = 535
    const val ENT_IC_DETAILS_MODEL = 534

    object MultimediaInfo {
        const val TITLE = 636
        const val ARTIST = 637
    }

    object InstrumentCluster {
        const val TITLE = 540
        const val ARTIST = 539
    }

    val knownHmiStateIds: Set<Int> = setOf(
        9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 24,
    )

    val listModelToHmiState: Map<Int, Int> = mapOf(
        515 to 11, 517 to 11, 519 to 11, 521 to 11, 523 to 11,
        554 to 16, 556 to 16,
        530 to 12,
        570 to 18,
        458 to 24,
    )

    fun resolveObservedStateId(componentId: Int?, semanticState: Int?): Int? {
        componentId?.let { if (it in knownHmiStateIds) return it }
        return semanticState
    }

    fun hmiStateForListModel(modelId: Int): Int? = listModelToHmiState[modelId]

    fun eventDescription(eventId: Int): String? = when (eventId) {
        1 -> "popupEvent→state13"
        2 -> "linkAction navigate→571"
        3 -> "linkAction call→572"
        4 -> "notificationIconEvent→643"
        5 -> "popupEvent→state19"
        6 -> "focusEvent→635"
        7 -> "multimediaInfoEvent→636/637"
        8 -> "statusbarEvent→638"
        11 -> "VISIBLE param23"
        else -> null
    }

    fun classifyEventType(eventId: Int): String = when (eventId) {
        1, 5 -> "POPUP_EVENT"
        2 -> "LINK_ACTION_NAVIGATE"
        3 -> "LINK_ACTION_CALL"
        4 -> "NOTIFICATION_ICON"
        6 -> "FOCUS_EVENT"
        7 -> "MULTIMEDIA_INFO"
        8 -> "STATUSBAR_EVENT"
        11 -> "VISIBLE"
        else -> "RHMI_EVENT_$eventId"
    }

    fun modelsAreDistinct(a1: Int, a2: Int): Boolean = a1 != a2

    val structuralLinkActionEventIds = setOf(2, 3)
}