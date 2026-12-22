package lab.idrive.basic

import lab.idrive.feature.rhmi.BasicRhmiMinimal
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class BasicRhmiCatalogTest {
    @Test
    fun syncedProfilesCannotReplaceBuiltins(@TempDir tmp: java.nio.file.Path) {
        val manifest = tmp.resolve("menu.json").toFile()
        for (id in listOf("am-only", "basic-minimal", "basic-vehicle")) {
            manifest.writeText("""{"id":"$id","title":"Remote","mode":"am_only"}""")
            assertTrue(BasicRhmiCatalog.validateProfileDir(tmp.toFile()).isFailure)
        }
    }

    @Test
    fun parsesOpenBehaviorFromMenuJson(@TempDir tmp: java.nio.file.Path) {
        val dir = tmp.resolve("prof").also { java.nio.file.Files.createDirectories(it) }.toFile()
        File(dir, "menu.json").writeText(
            """
            {
              "id": "lab-test",
              "title": "Test",
              "version": "2",
              "mode": "rhmi_minimal",
              "resources": { "DESCRIPTION": "d.xml" },
              "openBehavior": {
                "focusEventId": 9,
                "stateId": 8,
                "labelModelId": 7,
                "labelText": "Hallo"
              }
            }
            """.trimIndent(),
        )
        File(dir, "d.xml").writeText("<rhmi/>")
        val profile = BasicRhmiCatalog.validateProfileDir(dir).getOrThrow()
        assertEquals("lab-test", profile.id)
        assertEquals(9, profile.openBehavior?.focusEventId)
        assertEquals("Hallo", profile.openBehavior?.labelText)
    }

    @Test
    fun rejectsShaMismatch(@TempDir tmp: java.nio.file.Path) {
        val dir = tmp.resolve("bad").also { java.nio.file.Files.createDirectories(it) }.toFile()
        File(dir, "menu.json").writeText(
            """
            {
              "id": "bad-sha",
              "title": "Bad",
              "version": "1",
              "mode": "rhmi_minimal",
              "resources": { "DESCRIPTION": "d.xml" },
              "sha256": { "DESCRIPTION": "00" }
            }
            """.trimIndent(),
        )
        File(dir, "d.xml").writeText("<rhmi/>")
        assertTrue(BasicRhmiCatalog.validateProfileDir(dir).isFailure)
    }

    @Test
    fun defaultOpenBehaviorMatchesMinimalWhenOmitted(@TempDir tmp: java.nio.file.Path) {
        val dir = tmp.resolve("def").also { java.nio.file.Files.createDirectories(it) }.toFile()
        File(dir, "menu.json").writeText(
            """
            {
              "id": "def-ob",
              "title": "Def",
              "version": "1",
              "mode": "rhmi_minimal",
              "resources": { "DESCRIPTION": "d.xml" }
            }
            """.trimIndent(),
        )
        File(dir, "d.xml").writeText("<rhmi/>")
        val profile = BasicRhmiCatalog.validateProfileDir(dir).getOrThrow()
        assertEquals(BasicRhmiMinimal.OPEN_BEHAVIOR, profile.openBehavior)
    }
}