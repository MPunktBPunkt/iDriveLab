package lab.idrive.feature.rhmi.id5

/** Layout stages for State-12 fullscreen probe (model 528 / component 71). */
enum class Id5State12ProbeStage(
    val level: Int,
    val layoutWidth: Int,
    val layoutHeight: Int,
    val positionX: Int,
    val positionY: Int,
) {
    STAGE_1(1, 180, 180, 10, 10),
    STAGE_2(2, 400, 240, 0, 0),
    STAGE_3(3, 700, 400, 0, 0),
    STAGE_4(4, 800, 480, 0, 0),
    STAGE_5(5, 800, 480, -40, -60),
    ;

    companion object {
        fun fromLevel(level: Int): Id5State12ProbeStage? = entries.find { it.level == level }
    }
}

enum class Id5State12ChromeVariant {
    /** Hide list component 70 like other chrome (VISIBLE=false). */
    HIDE_TOOLBAR_LIST,

    /** Keep list visible but push off-screen (AAIdrive map pattern). */
    PUSH_TOOLBAR_LIST_OFFSCREEN,
}