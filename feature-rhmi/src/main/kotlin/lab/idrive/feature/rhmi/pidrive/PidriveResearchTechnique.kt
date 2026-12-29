package lab.idrive.feature.rhmi.pidrive

/** Primary RHMI research primitive per PiDrive menu area — desk catalog only. */
enum class ResearchTechnique {
    LIST_APP_SWITCHER,
    LIST_PHONE_MENU,
    LIST_CUSTOM_ACTIONS,
    LISTINDEX,
    FOCUS,
    ACTION,
    ACK_TARGET_STATE,
    POPUP,
    VISIBLE,
    STATUSBAR,
    MULTIMEDIA_INFO,
    IMAGEID,
    IMAGEDATA,
    FULLSCREEN_IMAGE,
    FRAME_UPDATE,
    STREAM,
    INSTRUMENT_CLUSTER_DIRECT,
    INSTRUMENT_CLUSTER_MULTIMEDIA,
    MAP,
    DEMO_ONLY,
    EVENT_EXPLORER,
}

enum class ActionResearchMode {
    ACK_TARGET_STATE,
    POPUP_A,
    POPUP_B,
    VISIBLE,
    STATUSBAR,
    MULTIMEDIA_INFO,
    INSTRUMENT_CLUSTER_A,
    INSTRUMENT_CLUSTER_B,
    FOCUS,
    LISTINDEX,
    DEMO_ONLY,
}

/** How a media row is encoded on the Medien list (layout-specific). */
enum class MediaRowPresentation {
    /** Authorized IMAGEDB icon + text ([PidriveListLayout.PHONE_MENU_ICON_MID]). */
    IMAGEID_TEXT,
    /** JPEG payload + text (IMAGEDATA column semantics where applicable). */
    IMAGEDATA_TEXT,
}