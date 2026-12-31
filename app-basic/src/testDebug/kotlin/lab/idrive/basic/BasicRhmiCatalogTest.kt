package lab.idrive.basic

import lab.idrive.feature.rhmi.BasicRhmiMinimal
import lab.idrive.feature.rhmi.RhmiMenuMode
import lab.idrive.feature.rhmi.RhmiMenuProfile
import lab.idrive.feature.rhmi.RhmiOpenBehavior
import lab.idrive.feature.rhmi.descriptionBytes
import lab.idrive.protocol.etch.AmAppSpec
import lab.idrive.protocol.etch.RhmiResourceType
import org.json.JSONObject
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.security.MessageDigest
import javax.imageio.ImageIO
import javax.xml.parsers.DocumentBuilderFactory

class BasicRhmiCatalogTest {
    private val phoneRhmiIds = listOf("am-only", "basic-minimal", "basic-vehicle", "id5-fahrerprofil-basic-rhmi")
    private val simRhmiIds = listOf(
        "am-only",
        "am-custom-icon",
        "am-alternative-category",
        "basic-minimal",
        "basic-static",
        "basic-focus-only",
        "basic-vehicle",
        "multimedia-reference",
        "id5-fahrerprofil-basic-rhmi",
    )
    private val placeholder = RhmiMenuProfile("multimedia-reference", "ID5", "1", RhmiMenuMode.RHMI_REFERENCE)

    private fun profiles(
        launch: MenuLaunch,
        reference: RhmiMenuProfile? = placeholder,
        synced: () -> List<RhmiMenuProfile> = { emptyList() },
    ) = BasicRhmiCatalog.profilesForLaunch(
        context = null,
        launch,
        reference,
        text = { it.toString() },
        description = { filename ->
            val main = File("src/main/assets/rhmi", filename)
            val file = if (main.exists()) main else File("src/debug/assets/rhmi", filename)
            file.readBytes()
        },
        synced = synced,
    )

    @Test
    fun debugLaunchesShowAllEightProfilesInOrder() {
        val release = listOf("am-only", "basic-minimal", "basic-vehicle", "id5-fahrerprofil-basic-rhmi")
        val standard = if (BuildConfig.DEBUG) phoneRhmiIds else release
        assertEquals(standard, profiles(MenuLaunch.NORMAL, reference = null).map { it.id })
        val normal = profiles(MenuLaunch.NORMAL) { listOf(BasicRhmiCatalog.profileAmOnly().copy(id = "synced")) }
        assertEquals(standard + listOf("synced"), normal.map { it.id })
        val f20 = profiles(MenuLaunch.F20) { error("Experiment must not read synced profiles") }
        assertEquals(phoneRhmiIds, f20.map { it.id })
        assertTrue(f20.all { it.canRegister() })
        val sim = profiles(MenuLaunch.SIMULATOR) { error("Experiment must not read synced profiles") }
        assertEquals(simRhmiIds, sim.map { it.id })
        assertEquals(simRhmiIds.size, sim.map { it.title }.distinct().size)
        assertEquals("id5-fahrerprofil-basic-rhmi", sim.last().id)
        assertTrue(sim.last().canRegister())
        assertFalse(sim.single { it.id == placeholder.id }.canRegister())
        assertTrue(sim.filter { it.id !in setOf(placeholder.id, "id5-fahrerprofil-basic-rhmi") }.all { it.canRegister() })
    }

    @Test
    fun phoneCatalogDoesNotFallBackToBuiltInRhmiOrSyncedProfiles() {
        val source = profiles(MenuLaunch.SIMULATOR) + BasicRhmiCatalog.profileAmOnly().copy(id = "remote")
        val locked = BasicRhmiCatalog.phoneCatalog(source) { null }
        assertEquals(
            listOf(
                "am-only",
                "am-custom-icon",
                "am-alternative-category",
                "basic-vehicle",
                "multimedia-reference",
                "id5-fahrerprofil-basic-rhmi",
            ),
            locked.map { it.id },
        )
        assertTrue(locked.take(3).all { it.canRegister() })
        assertTrue(locked.single { it.id == "id5-fahrerprofil-basic-rhmi" }.canRegister())
        assertFalse(locked.single { it.id == "multimedia-reference" }.canRegister())
        val allowed = BasicRhmiCatalog.phoneCatalog(source) { it.takeIf { p -> p.id == "basic-vehicle" } }
        assertTrue(allowed.single { it.id == "basic-vehicle" }.canRegister())
        assertFalse(allowed.single { it.id == "multimedia-reference" }.canRegister())
    }

    @Test
    fun amExperimentsChangeOnlyOneFieldAndKeepBasicIdentity() {
        val basic = AmAppSpec.BASIC
        for (profile in profiles(MenuLaunch.F20)) {
            val spec = profile.basicAmSpec { File("src/debug/assets", it).readBytes() }
            assertEquals(basic.appId, spec.appId)
            assertEquals(basic.name, spec.name)
            assertEquals(basic.eventIdent, spec.eventIdent)
            if (profile.id.startsWith("am-")) {
                assertEquals(RhmiMenuMode.AM_ONLY, profile.mode)
                assertTrue(profile.resources.isEmpty())
                assertNull(profile.openBehavior)
            }
            when (profile.id) {
                "am-custom-icon" -> {
                    assertEquals(basic.category, spec.category)
                    val image = ImageIO.read(spec.iconPng.inputStream())
                    assertEquals(48, image.width)
                    assertEquals(48, image.height)
                    assertNotEquals(image.getRGB(0, 0), image.getRGB(24, 24))
                }
                "am-alternative-category" -> {
                    assertEquals("VehicleInformation", spec.category)
                    assertArrayEquals(basic.iconPng, spec.iconPng)
                }
                else -> assertSame(basic, spec)
            }
        }
    }

    @Test
    fun focusOnlyReusesMinimalDescriptionButOmitsLabelWrite() {
        val profiles = profiles(MenuLaunch.SIMULATOR).associateBy { it.id }
        val minimal = profiles.getValue("basic-minimal")
        val focus = profiles.getValue("basic-focus-only")
        assertEquals(BasicRhmiMinimal.OPEN_BEHAVIOR, minimal.openBehavior)
        assertArrayEquals(minimal.descriptionBytes(), focus.descriptionBytes())
        assertEquals(minimal.sha256Hex, focus.sha256Hex)
        assertEquals(BasicRhmiMinimal.OPEN_BEHAVIOR.copy(labelModelId = null, labelText = ""), focus.openBehavior)
    }

    @Test
    fun staticBannerTargetsItsOwnLabelWithNoRefreshAction() {
        val profiles = profiles(MenuLaunch.SIMULATOR, reference = null).associateBy { it.id }
        val banner = profiles.getValue("basic-static")
        assertNotEquals(profiles.getValue("basic-minimal").sha256Hex, banner.sha256Hex)
        assertEquals(setOf(RhmiResourceType.DESCRIPTION), banner.resources.keys)
        val open = requireNotNull(banner.openBehavior)
        assertTrue(open.labelText.isNotBlank())
        val xml = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(requireNotNull(banner.descriptionBytes()).inputStream())
        fun attribute(tag: String, name: String): Int =
            xml.getElementsByTagName(tag).item(0).attributes.getNamedItem(name).nodeValue.toInt()

        assertEquals(open.focusEventId, attribute("focusEvent", "id"))
        assertEquals(open.stateId, attribute("hmiState", "id"))
        assertEquals(open.labelModelId, attribute("label", "model"))
        assertEquals(2, xml.getElementsByTagName("separator").length)
        assertEquals(0, xml.getElementsByTagName("button").length)
        assertEquals(1, xml.getElementsByTagName("raAction").length)
        assertEquals(BasicRhmiMinimal.ENTRY_ACTION_ID, attribute("entryButton", "action"))
    }

    @Test
    fun syncedProfilesCannotReplaceBuiltins(@TempDir tmp: java.nio.file.Path) {
        val manifest = tmp.resolve("menu.json").toFile()
        assertEquals(
            (simRhmiIds + listOf(
                "id5-spotify-basic-rhmi",
                "id5-basic-lab",
                "id5-pidrive-basic-rhmi",
                "id5-mirror-lab",
                "id5-spotify-music-am",
                "id5-spotify",
                "id5-smartthings-control",
            )).toSet(),
            BasicRhmiCatalog.PROTECTED_BUILTIN_IDS,
        )
        for (id in simRhmiIds + phoneRhmiIds) {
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