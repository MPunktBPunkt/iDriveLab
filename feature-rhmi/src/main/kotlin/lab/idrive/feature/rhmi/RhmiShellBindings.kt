package lab.idrive.feature.rhmi

import org.json.JSONObject

/**
 * Maps ID5 Spotify-shell layout ids to Basic interaction handlers.
 * Explicit [models] win; otherwise [modelPatterns] match DESCRIPTION `name` attributes.
 */
data class RhmiShellBindings(
    val titleModelId: Int?,
    val artistModelId: Int?,
    val albumModelId: Int?,
    val albumArtBigModelId: Int?,
    val albumArtSmallModelId: Int?,
    val playListModelId: Int?,
    val prevActionId: Int,
    val nextActionId: Int,
    val playPauseActionId: Int,
    val searchActionId: Int,
    val appSwitcherActionId: Int,
    val entryActionId: Int = BasicRhmiMinimal.ENTRY_ACTION_ID,
    val searchEventIds: Set<Int> = emptySet(),
    val id5MenuLab: Boolean = false,
    val pidriveMenu: Boolean = false,
) {
    fun trackedActionIds(): Set<Int> = buildSet {
        add(entryActionId)
        add(prevActionId)
        add(nextActionId)
        add(playPauseActionId)
        add(searchActionId)
        add(appSwitcherActionId)
        if (id5MenuLab) addAll(RhmiId5MenuLab.allAckActionIds())
        if (pidriveMenu) addAll(RhmiPidriveLab.allAckActionIds())
    }

    companion object {
        fun fromJson(description: ByteArray, json: JSONObject): RhmiShellBindings? {
            if (!json.optBoolean("enabled", true)) return null
            val xml = description.decodeToString()
            val actions = json.getJSONObject("actions")
            val patterns = json.optJSONObject("modelPatterns")
            val explicit = json.optJSONObject("models")
            val id5MenuLab = json.optBoolean("id5MenuLab", false)
            val pidriveMenu = json.optBoolean("pidriveMenu", false)
            return RhmiShellBindings(
                titleModelId = resolveModel(xml, explicit, patterns, "title"),
                artistModelId = resolveModel(xml, explicit, patterns, "artist"),
                albumModelId = resolveModel(xml, explicit, patterns, "album"),
                albumArtBigModelId = resolveModel(xml, explicit, patterns, "albumArtBig"),
                albumArtSmallModelId = resolveModel(xml, explicit, patterns, "albumArtSmall"),
                playListModelId = explicit?.optInt("playList", 0)?.takeIf { it > 0 },
                prevActionId = actions.getInt("prev"),
                nextActionId = actions.getInt("next"),
                playPauseActionId = actions.getInt("playPause"),
                searchActionId = actions.getInt("search"),
                appSwitcherActionId = actions.getInt("appSwitcher"),
                entryActionId = actions.optInt("entry", BasicRhmiMinimal.ENTRY_ACTION_ID),
                searchEventIds = json.optJSONArray("searchEventIds")?.let { array ->
                    buildSet {
                        for (index in 0 until array.length()) add(array.getInt(index))
                    }
                }.orEmpty(),
                id5MenuLab = id5MenuLab,
                pidriveMenu = pidriveMenu,
            )
        }

        private fun resolveModel(
            xml: String,
            explicit: JSONObject?,
            patterns: JSONObject?,
            key: String,
        ): Int? {
            explicit?.optInt(key, 0)?.takeIf { it > 0 }?.let { return it }
            RhmiDescriptionXml.audioHmiShellModels(xml)[key]?.let { return it }
            val needles = patterns?.optJSONArray(key) ?: return null
            val candidates = RhmiDescriptionXml.modelIdsByTag(xml, "StringModel") +
                RhmiDescriptionXml.modelIdsByTag(xml, "ImageModel") +
                RhmiDescriptionXml.modelIdsByTag(xml, "raDataModel") +
                RhmiDescriptionXml.modelIdsByTag(xml, "raImageModel")
            for (index in 0 until needles.length()) {
                val needle = needles.getString(index).lowercase()
                candidates.firstOrNull { (_, name) ->
                    name?.lowercase()?.contains(needle) == true
                }?.first?.let { return it }
            }
            return null
        }
    }
}