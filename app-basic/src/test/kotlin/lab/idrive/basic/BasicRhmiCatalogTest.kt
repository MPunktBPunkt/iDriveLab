package lab.idrive.basic

import lab.idrive.feature.rhmi.BasicRhmiMinimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class BasicRhmiCatalogTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun parsesOpenBehaviorFromMenuJson() {
        val dir = tmp.newFolder("prof")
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
    fun rejectsShaMismatch() {
        val dir = tmp.newFolder("bad")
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
    fun defaultOpenBehaviorMatchesMinimalWhenOmitted() {
        val dir = tmp.newFolder("def")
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