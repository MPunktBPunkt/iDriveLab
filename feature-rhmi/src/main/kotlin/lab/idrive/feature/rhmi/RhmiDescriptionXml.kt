package lab.idrive.feature.rhmi

/** Parses focus/open targets from an RHMI DESCRIPTION without loading external entities. */
object RhmiDescriptionXml {
    /** Same rules as the field ZIP validator: first focus event; prefer audio/playback state. */
    fun openBehaviorFromDescription(description: ByteArray): RhmiOpenBehavior {
        val xml = description.decodeToString()
        var focus: Int? = null
        var first: Int? = null
        var playback: Int? = null
        for (match in ELEMENT.findAll(xml)) {
            val tag = match.groupValues[1].lowercase()
            val attrs = match.groupValues[2]
            val id = ATTR_ID.find(attrs)?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it > 0 } ?: continue
            if (tag == "focusevent" && focus == null) focus = id
            if (!tag.endsWith("state")) continue
            if (first == null) first = id
            if (playback == null && ("audio" in tag || "playback" in tag)) playback = id
        }
        return RhmiOpenBehavior(
            requireNotNull(focus) { "focusEvent fehlt" },
            requireNotNull(playback ?: first) { "hmiState fehlt" },
        )
    }

    fun modelIdsByTag(xml: String, tagMarker: String): List<Pair<Int, String?>> =
        MODEL_TAG(tagMarker).findAll(xml).mapNotNull { match ->
            val name = match.groupValues[1].takeIf { it.isNotBlank() }
            val id = match.groupValues[2].toIntOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
            id to name
        }.toList()

    /** IDs from the first `audioHmiState` element (ID5 Spotify shell). */
    fun audioHmiShellModels(xml: String): Map<String, Int> {
        val match = AUDIO_HMI_STATE.find(xml) ?: return emptyMap()
        val attrs = match.groupValues[1]
        return buildMap {
            for ((key, attr) in AUDIO_HMI_ATTRS) {
                ATTR_VALUE(attr).find(attrs)?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it > 0 }?.let { put(key, it) }
            }
        }
    }

    private val AUDIO_HMI_ATTRS = listOf(
        "title" to "trackTextModel",
        "artist" to "artistTextModel",
        "albumArtBig" to "coverImageModel",
        "albumArtSmall" to "albumImageModel",
    )

    private val ELEMENT = Regex("""<([^\s>/]+)([^>]*)>""")
    private val ATTR_ID = Regex("""\bid\s*=\s*["'](\d+)["']""")

    private fun MODEL_TAG(marker: String) = Regex(
        """<[^>]*$marker[^>]*(?:\bname\s*=\s*["']([^"']*)["'][^>]*)?\bid\s*=\s*["'](\d+)["']""",
        RegexOption.IGNORE_CASE,
    )

    private val AUDIO_HMI_STATE = Regex(
        """<audioHmiState\s+([^>]+)>""",
        RegexOption.IGNORE_CASE,
    )
    private val ATTR_VALUE = { name: String ->
        Regex("""\b$name\s*=\s*["'](\d+)["']""", RegexOption.IGNORE_CASE)
    }
}