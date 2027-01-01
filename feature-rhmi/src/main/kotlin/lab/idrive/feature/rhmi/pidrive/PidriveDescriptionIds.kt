package lab.idrive.feature.rhmi.pidrive

/**
 * F20 Spotify ID5 DESCRIPTION-FACT (`ui_description.xml`).
 * Shell focus remains [AUDIO_HMI_STATE] while many list models belong to other `hmiState`s.
 */
object PidriveDescriptionIds {
    const val AUDIO_HMI_STATE = 24
    const val FOCUS_EVENT_TO_STATE = 6
    const val FOCUS_TARGET_MODEL = 635

    object Toolbar {
        const val TOOLTIP_FIRST = 464
        const val IMAGE_FIRST = 465
        val imageModels = 465..475 step 2
        val tooltipModels = 464..474 step 2
    }

    object ShellNowPlaying {
        const val TRACK = 447
        const val ARTIST = 445
        const val ALBUM = 446
        const val COVER_BIG = 456
        const val COVER_SMALL = 455
        const val PLAYLIST = 458
        const val STATUS_BAR_IMAGE_IN_SHELL = 461
        /** F20-MEASURED on Spotify shell (wire); reused for telemetry bars in Fahrerprofil lab. */
        const val CURRENT_TIME = 451
        const val ELAPSING_TIME = 452
        const val PLAYBACK_PROGRESS = 462
        const val DOWNLOAD_PROGRESS = 463
        const val PROVIDER_LOGO = 457
    }

    object PopupOverlay {
        const val TITLE = 531
        const val LIST_PRIMARY = 532
        const val LIST_SECONDARY = 533
        const val HMI_STATE = 13
    }

    object Events {
        const val POPUP_STATE_13 = 1
        const val LINK_NAVIGATE = 2
        const val LINK_CALL = 3
        const val NOTIFICATION_ICON = 4
        const val POPUP_STATE_19 = 5
        const val FOCUS = 6
        const val MULTIMEDIA_INFO = 7
        const val STATUSBAR = 8
        const val HMI_VISIBLE = 11
        const val HMIEVENT_PARAM_VISIBLE = 23
        const val HMIEVENT_PARAM_LIST_INDEX = 41
    }

    object MultimediaInfoPath {
        const val TEXT1 = 636
        const val TEXT2 = 637
    }

    object StatusbarPath {
        const val TEXT = 638
        const val NOTIFICATION_ICON_MODEL = 643
    }

    object InstrumentCluster {
        const val CLUSTER_ID = 146
        const val PLAYLIST_ENT_IC = 535
        const val DETAILS_ENT_IC = 534
        const val USE_CASE = 536
        const val TEXT = 540
        const val ADDITIONAL_TEXT = 539
    }

    object LinkAction {
        const val NAVIGATE_MODEL = 571
        const val CALL_MODEL = 572
    }

    /** List model → owning hmiState (DESCRIPTION-FACT). */
    val listModelToHmiState: Map<Int, Int> = mapOf(
        515 to 11,
        517 to 11,
        519 to 11,
        521 to 11,
        523 to 11,
        554 to 16,
        530 to 12,
        570 to 18,
        PopupOverlay.LIST_PRIMARY to PopupOverlay.HMI_STATE,
        PopupOverlay.LIST_SECONDARY to PopupOverlay.HMI_STATE,
    )

    fun hmiStateForListModel(modelId: Int): Int? = listModelToHmiState[modelId]

    fun state24ContainsListModel(modelId: Int): Boolean = modelId == ShellNowPlaying.PLAYLIST
}