package lab.idrive.feature.rhmi

import org.json.JSONObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RhmiMultimediaShellTest {
    private val bindings = TestShellBindings.id5Lab().copy(
        titleModelId = 10,
        artistModelId = 11,
        albumModelId = 14,
        albumArtBigModelId = 12,
        albumArtSmallModelId = 13,
        playListModelId = 458,
        prevActionId = 1,
        nextActionId = 2,
        playPauseActionId = 3,
        id5MenuLab = false,
        pidriveMenu = false,
    )

  private val tracks = listOf(
      RhmiMultimediaTrack("A", "One", MinimalJpeg.ONE_BY_ONE),
      RhmiMultimediaTrack("B", "Two", MinimalJpeg.ONE_BY_ONE),
  )

  @Test
  fun nextAndPrevUpdateMetadata() {
    val shell = RhmiMultimediaShell(bindings, tracks)
    assertEquals("A", shell.currentTrack().title)
    shell.onAction(requireNotNull(bindings.nextActionId))
    assertEquals("B", shell.currentTrack().title)
    shell.onAction(requireNotNull(bindings.prevActionId))
    assertEquals("A", shell.currentTrack().title)
  }

  @Test
  fun searchSelectsMatchingTrack() {
    val shell = RhmiMultimediaShell(bindings, tracks)
    shell.onSearchText("Two")
    assertEquals("B", shell.currentTrack().title)
  }

  @Test
  fun customMetadataOverridesPlaylist() {
    val shell = RhmiMultimediaShell(bindings, tracks)
    shell.setMetadata("Custom", "Artist", MinimalJpeg.ONE_BY_ONE)
    assertEquals("Custom", shell.currentTrack().title)
    val snap = shell.currentSnapshot()
    assertEquals("Custom", snap.strings[bindings.titleModelId])
    assertEquals("Artist", snap.strings[bindings.artistModelId])
  }

  @Test
  fun bindingsParseFromJson() {
    val description = """
      <root>
        <raStringModel id="501" name="trackTitle"/>
        <raStringModel id="502" name="artistName"/>
        <raImageModel id="503" name="albumArtBig"/>
        <raImageModel id="504" name="albumArtSmall"/>
      </root>
    """.trimIndent().encodeToByteArray()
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
            "title": 501,
            "artist": 502,
            "albumArtBig": 503,
            "albumArtSmall": 504
          }
        }
        """.trimIndent(),
    )
    val parsed = requireNotNull(RhmiShellBindings.fromJson(description, json))
    assertEquals(501, parsed.titleModelId)
    assertEquals(502, parsed.artistModelId)
    assertEquals(503, parsed.albumArtBigModelId)
    assertEquals(504, parsed.albumArtSmallModelId)
    assertTrue(parsed.trackedActionIds().contains(272).not())
  }
}