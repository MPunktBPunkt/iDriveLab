package lab.idrive.feature.rhmi

data class FahrerprofilChartBytes(
    val coverBig: ByteArray,
    val coverSmall: ByteArray,
) {
    fun contentEquals(other: FahrerprofilChartBytes): Boolean =
        coverBig.contentEquals(other.coverBig) && coverSmall.contentEquals(other.coverSmall)
}

fun interface FahrerprofilChartRenderer {
    fun render(displayBrake: Boolean?, displayClutch: Boolean?, motionStale: Boolean): FahrerprofilChartBytes
}

data class Id5LiveScene(
    val strings: Map<Int, String> = emptyMap(),
    val motionSignature: Int = 0,
    val brakePressed: Boolean? = null,
    val clutchPressed: Boolean? = null,
    val lastCdsEventMs: Long? = null,
    val state24Visible: Boolean = true,
    val overlayRevision: Int = 0,
    val recordingToolbarImageId: Int? = null,
) {
    fun contentEquals(other: Id5LiveScene): Boolean =
        strings == other.strings &&
            motionSignature == other.motionSignature &&
            brakePressed == other.brakePressed &&
            clutchPressed == other.clutchPressed &&
            state24Visible == other.state24Visible &&
            overlayRevision == other.overlayRevision &&
            recordingToolbarImageId == other.recordingToolbarImageId
}

data class Id5LivePayload(
    val scene: Id5LiveScene,
    val renderChart: FahrerprofilChartRenderer,
) {
    fun contentEquals(other: Id5LivePayload): Boolean = scene.contentEquals(other.scene)
}

data class RhmiLiveSetDataResult(
    val sent: Boolean,
    val replyMs: Long?,
)

internal fun interface RhmiLiveSendFrame {
    suspend operator fun invoke(frame: RhmiNamedFrame, awaitHuReply: Boolean): RhmiLiveSetDataResult
}