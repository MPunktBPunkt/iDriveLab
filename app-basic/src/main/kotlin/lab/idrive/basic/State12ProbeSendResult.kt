package lab.idrive.basic

data class State12ProbeSendResult(
    val ok: Boolean,
    val error: String? = null,
    val failedStep: String? = null,
    val focusWaitSkipped: Boolean = false,
    val jpegBytes: Int = 0,
    val sendDurationMs: Long = 0,
    val stageLevel: Int = 0,
)