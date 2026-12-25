package lab.idrive.feature.rhmi

import org.json.JSONObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test

class RhmiId5ShellBindingsTest {
    private val id5AudioSnippet = """
        <root>
            <audioHmiState id="24"
                trackTextModel="447" artistTextModel="445"
                coverImageModel="456" albumImageModel="455" playListModel="458"/>
        </root>
    """.trimIndent().encodeToByteArray()

    @Test
    fun audioHmiStateMapsShellModels() {
        val models = RhmiDescriptionXml.audioHmiShellModels(id5AudioSnippet.decodeToString())
        assertEquals(447, models["title"])
        assertEquals(445, models["artist"])
        assertEquals(456, models["albumArtBig"])
        assertEquals(455, models["albumArtSmall"])
    }

    @Test
    fun bindingsResolveFromAudioHmiWhenModelsObjectEmpty() {
        val json = JSONObject(
            """
            {
              "enabled": true,
              "actions": {
                "prev": 272,
                "next": 334,
                "playPause": 315,
                "search": 298,
                "appSwitcher": 336,
                "entry": 100
              },
              "models": {}
            }
            """.trimIndent(),
        )
        val parsed = requireNotNull(RhmiShellBindings.fromJson(id5AudioSnippet, json))
        assertEquals(447, parsed.titleModelId)
        assertEquals(445, parsed.artistModelId)
        assertEquals(456, parsed.albumArtBigModelId)
        assertEquals(455, parsed.albumArtSmallModelId)
    }

    @Test
    fun bindingsPreferExplicitModelsInJson() {
        val json = JSONObject(
            """
            {
              "enabled": true,
              "actions": {
                "prev": 1,
                "next": 2,
                "playPause": 3,
                "search": 4,
                "appSwitcher": 5
              },
              "models": {
                "title": 999,
                "artist": 998,
                "albumArtBig": 997,
                "albumArtSmall": 996
              }
            }
            """.trimIndent(),
        )
        val parsed = requireNotNull(RhmiShellBindings.fromJson(id5AudioSnippet, json))
        assertEquals(999, parsed.titleModelId)
    }
}