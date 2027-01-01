package lab.idrive.basic

import lab.idrive.feature.rhmi.id5.Id5RaImageSlot

/** Neutral fullscreen-image experiment; transport/target can change without UI rework. */
data class FullScreenImageRequest(
    val source: FullScreenImageSource,
    val payload: ByteArray,
    val target: Id5RaImageSlot = Id5RaImageSlot.CoverState24,
    val profile: FullScreenTestProfileId? = null,
    val originalFileName: String? = null,
    val unsafeWithoutVisible: Boolean = false,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is FullScreenImageRequest) return false
        return source == other.source &&
            payload.contentEquals(other.payload) &&
            target == other.target &&
            profile == other.profile &&
            originalFileName == other.originalFileName &&
            unsafeWithoutVisible == other.unsafeWithoutVisible
    }

    override fun hashCode(): Int {
        var result = source.hashCode()
        result = 31 * result + payload.contentHashCode()
        result = 31 * result + target.hashCode()
        result = 31 * result + (profile?.hashCode() ?: 0)
        result = 31 * result + (originalFileName?.hashCode() ?: 0)
        result = 31 * result + unsafeWithoutVisible.hashCode()
        return result
    }
}

enum class FullScreenImageSource {
    FILE,
    TEST_PATTERN,
}

enum class FullScreenTestProfileId(val width: Int, val height: Int) {
    STANDARD_512_288(512, 288),
    DISPLAY_800_480(800, 480),
    SMALL_256_144(256, 144),
    MINIMAL_128_72(128, 72),
}

data class FullScreenSendResult(
    val ok: Boolean,
    val error: String? = null,
    val wireRequestId: Long? = null,
    val jpegBytes: Int = 0,
    val sendDurationMs: Long = 0,
    val failedStep: String? = null,
    val visibleWaitSkipped: Boolean = false,
)