package lab.idrive.feature.rhmi

import lab.idrive.feature.rhmi.hu.HuActionMap
import lab.idrive.feature.rhmi.hu.HuMenuNavigation
import org.json.JSONObject

sealed class ShellBindingsLoad {
    data class Ok(val bindings: RhmiShellBindings) : ShellBindingsLoad()
    data class Invalid(val reason: String) : ShellBindingsLoad()
}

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
    val prevActionId: Int? = null,
    val nextActionId: Int? = null,
    val playPauseActionId: Int? = null,
    val searchActionId: Int,
    val appSwitcherActionId: Int,
    val entryActionId: Int = BasicRhmiMinimal.ENTRY_ACTION_ID,
    val searchEventIds: Set<Int> = emptySet(),
    val id5MenuLab: Boolean = false,
    val pidriveMenu: Boolean = false,
    val huActionMap: HuActionMap,
    val huNavigation: HuMenuNavigation,
) {
    fun trackedActionIds(): Set<Int> = buildSet {
        add(entryActionId)
        add(searchActionId)
        add(appSwitcherActionId)
        prevActionId?.let { add(it) }
        nextActionId?.let { add(it) }
        playPauseActionId?.let { add(it) }
        addAll(huActionMap.trackedActionIds(setOf(298, 336, 100)))
        if (id5MenuLab) {
            add(HuActionMap.TOOLBAR_SHUFFLE_PRESS)
            add(HuActionMap.TOOLBAR_REPEAT_PRESS)
        }
    }

    companion object {
        fun load(description: ByteArray, json: JSONObject, profileId: String): ShellBindingsLoad {
            if (!json.optBoolean("enabled", true)) {
                return ShellBindingsLoad.Invalid("bindings_disabled")
            }
            return try {
                val xml = description.decodeToString()
                val actionMap = HuActionMap.fromDescriptionXml(xml)
                val navigation = HuActionMap.navigationForProfileId(profileId)
                val actions = json.getJSONObject("actions")
                val patterns = json.optJSONObject("modelPatterns")
                val explicit = json.optJSONObject("models")
                val id5MenuLab = json.optBoolean("id5MenuLab", false)
                val pidriveMenu = json.optBoolean("pidriveMenu", false)
                val prev = actions.optInt("prev", -1).takeIf { it > 0 }
                val next = actions.optInt("next", -1).takeIf { it > 0 }
                val playPause = actions.optInt("playPause", -1).takeIf { it > 0 }
                ShellBindingsLoad.Ok(
                    RhmiShellBindings(
                        titleModelId = resolveModel(xml, explicit, patterns, "title"),
                        artistModelId = resolveModel(xml, explicit, patterns, "artist"),
                        albumModelId = resolveModel(xml, explicit, patterns, "album"),
                        albumArtBigModelId = resolveModel(xml, explicit, patterns, "albumArtBig"),
                        albumArtSmallModelId = resolveModel(xml, explicit, patterns, "albumArtSmall"),
                        playListModelId = explicit?.optInt("playList", 0)?.takeIf { it > 0 },
                        prevActionId = prev,
                        nextActionId = next,
                        playPauseActionId = playPause,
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
                        huActionMap = actionMap,
                        huNavigation = navigation,
                    ),
                )
            } catch (e: Exception) {
                ShellBindingsLoad.Invalid(e.message ?: e.javaClass.simpleName)
            }
        }

        /** @deprecated use [load] */
        fun fromJson(description: ByteArray, json: JSONObject): RhmiShellBindings? =
            when (val result = load(description, json, HuActionMap.PROFILE_PIDRIVE_BASIC_RHMI)) {
                is ShellBindingsLoad.Ok -> result.bindings
                is ShellBindingsLoad.Invalid -> null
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