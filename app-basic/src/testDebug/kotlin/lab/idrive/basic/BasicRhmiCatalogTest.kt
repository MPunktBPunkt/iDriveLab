package lab.idrive.basic

import lab.idrive.feature.rhmi.BasicRhmiMinimal
import lab.idrive.feature.rhmi.RhmiMenuMode
import lab.idrive.feature.rhmi.RhmiMenuProfile
import lab.idrive.feature.rhmi.RhmiOpenBehavior
import lab.idrive.protocol.etch.RhmiResourceType
import org.json.JSONObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.security.MessageDigest

class BasicRhmiCatalogTest {
    @Test
    fun syncedProfilesCannotReplaceBuiltins(@TempDir tmp: java.nio.file.Path) {
        val manifest = tmp.resolve("menu.json").toFile()
        for (id in listOf("am-only", "basic-minimal", "basic-vehicle", "multimedia-reference")) {
            manifest.writeText("""{"id":"$id","title":"Remote","mode":"am_only"}""")
            assertTrue(BasicRhmiCatalog.validateProfileDir(tmp.toFile()).isFailure)
        }
    }

    @Test
    fun onlyCompleteVerifiedReferenceCanRegister(@TempDir tmp: java.nio.file.Path) {
        val dir = tmp.toFile()
        val profile = RhmiMenuProfile("multimedia-reference", "ID5", "1", RhmiMenuMode.RHMI_REFERENCE)
        assertFalse(profile.canRegister())
        val inventory = JSONObject()
        for (type in RhmiResourceType.entries) {
            val bytes = type.name.encodeToByteArray()
            File(dir, type.name).writeBytes(bytes)
            val sha = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
            inventory.put(type.name, JSONObject().put("size", bytes.size).put("sha256", sha))
        }
        File(dir, "focus.json").writeText("""{"focusEventId":7,"stateId":123}""")
        val ready = loadReferenceBundle(dir, inventory, profile)
        assertTrue(ready.canRegister())
        assertEquals(RhmiOpenBehavior(7, 123), ready.openBehavior)
        assertEquals(RhmiResourceType.entries.toSet(), ready.sha256Hex.keys)
        File(dir, "TEXTDB").writeText("abcdef")
        assertThrows(IllegalArgumentException::class.java) { loadReferenceBundle(dir, inventory, profile) }
        File(dir, "TEXTDB").writeText("TEXTDB")
        File(dir, "IMAGEDB").delete()
        assertThrows(IllegalArgumentException::class.java) { loadReferenceBundle(dir, inventory, profile) }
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