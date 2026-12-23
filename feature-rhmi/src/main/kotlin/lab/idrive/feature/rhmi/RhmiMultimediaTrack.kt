package lab.idrive.feature.rhmi

data class RhmiMultimediaTrack(
    val title: String,
    val artist: String,
    val coverJpeg: ByteArray,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is RhmiMultimediaTrack) return false
        return title == other.title && artist == other.artist && coverJpeg.contentEquals(other.coverJpeg)
    }

    override fun hashCode(): Int {
        var result = title.hashCode()
        result = 31 * result + artist.hashCode()
        result = 31 * result + coverJpeg.contentHashCode()
        return result
    }
}