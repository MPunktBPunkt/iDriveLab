package lab.idrive.feature.rhmi.e22

/** Lab-drawn 48×48 PNG symbols for E22 Spotify list row icons (not IMAGEDB ids). */
object E22ListSymbolPng {
    val ROW_1: ByteArray = decode(
        "iVBORw0KGgoAAAANSUhEUgAAADAAAAAwCAIAAADYYG7QAAAAOklEQVR42u3OMQEAAAgDINc/9K3hYwEi" +
            "IAQDVd4BjKrsD1oAAAAASUVORK5CYII=",
    )
    val ROW_2: ByteArray = decode(
        "iVBORw0KGgoAAAANSUhEUgAAADAAAAAwCAIAAADYYG7QAAAAOklEQVR42u3OMQEAAAgDINc/9K3hYwEi" +
            "IAQDVd4BjKrsD1oAAAAASUVORK5CYII=",
    )
    val ROW_3: ByteArray = decode(
        "iVBORw0KGgoAAAANSUhEUgAAADAAAAAwCAIAAADYYG7QAAAAOklEQVR42u3OMQEAAAgDINc/9K3hYwEi" +
            "IAQDVd4BjKrsD1oAAAAASUVORK5CYII=",
    )

    fun forRowIndex(index: Int): ByteArray = when (index % 3) {
        0 -> ROW_1
        1 -> ROW_2
        else -> ROW_3
    }

    private fun decode(b64: String): ByteArray = java.util.Base64.getDecoder().decode(b64)
}