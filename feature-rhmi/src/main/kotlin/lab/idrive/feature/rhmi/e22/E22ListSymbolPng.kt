package lab.idrive.feature.rhmi.e22

/** Lab-drawn 48×48 PNG symbols for E22 Spotify list row icons (not IMAGEDB ids). */
object E22ListSymbolPng {
    val ROW_1: ByteArray = decode(
        "iVBORw0KGgoAAAANSUhEUgAAADAAAAAwCAYAAABXAvmHAAAAmklEQVR42u2YQRLAIAgDJf//M31BO1NFgXH33pAA" +
            "PcgYAAAAkIftEHV3fy1oZiUDfJneGUZZ5le+C5tAhIHVaaiC+RU9VTC/oqvRHFXp/qy+KpmfqXPfCrUNcGp9/tZj" +
            "hQhAAAI0CRD9koqqxwq1CnBqjf7UUcZDPFL/zn9g1xRmdHX6ihCtZ5kXhYhGKLV7AVNsfxsFAABozQNypUQ2NND4" +
            "HAAAAABJRU5ErkJggg==",
    )
    val ROW_2: ByteArray = decode(
        "iVBORw0KGgoAAAANSUhEUgAAADAAAAAwCAYAAABXAvmHAAAARUlEQVR42u3RsQ0AIAwDwYT9dzYrEAokpLs6hV+p" +
            "AgC41pPjJHk2rPto2/r9AwIECBAgQIAAAQIECBAgQIAAAQIEAAAMbbhZBDaU+DN7AAAAAElFTkSuQmCC",
    )
    val ROW_3: ByteArray = decode(
        "iVBORw0KGgoAAAANSUhEUgAAADAAAAAwCAYAAABXAvmHAAAAkklEQVR42u2Y2xGAMAzDetl/5zBDHg6FSP84xWrv" +
            "CucAAAAIcXdX5tvE4pUvYV83bFNbR2UBA5GDq7CAgWjL3RYwkGm30wIGsq12WcBApc0OCxiotlh93s4Fd/1Kzt4t" +
            "1H0lyObtNKD6OMnk7jOg/ssQzd9lQN1+Zs4eA1PtR+ftMDDdfmTu/w281f4t8wEAAKQ8mquDuU/iyiAAAAAASUVO" +
            "RK5CYII=",
    )

    fun forRowIndex(index: Int): ByteArray = when (index % 3) {
        0 -> ROW_1
        1 -> ROW_2
        else -> ROW_3
    }

    private fun decode(b64: String): ByteArray = java.util.Base64.getDecoder().decode(b64)
}