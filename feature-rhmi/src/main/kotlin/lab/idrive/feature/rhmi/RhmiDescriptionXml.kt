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

    private val ELEMENT = Regex("""<([^\s>/]+)([^>]*)>""")
    private val ATTR_ID = Regex("""\bid\s*=\s*["'](\d+)["']""")

    private fun MODEL_TAG(marker: String) = Regex(
        """<[^>]*$marker[^>]*(?:\bname\s*=\s*["']([^"']*)["'][^>]*)?\bid\s*=\s*["'](\d+)["']""",
        RegexOption.IGNORE_CASE,
    )
}