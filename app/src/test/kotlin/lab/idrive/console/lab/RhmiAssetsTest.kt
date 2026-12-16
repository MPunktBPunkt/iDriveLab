package lab.idrive.console.lab

import lab.idrive.protocol.etch.LinkEncoding
import lab.idrive.protocol.etch.RhmiResourceType
import lab.idrive.session.LinkProfiles
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.FileNotFoundException
import java.security.MessageDigest

class RhmiAssetsTest {
    private val xml = """
        <pluginApps><pluginApp>
          <models><raDataModel id="71"/><raImageModel id="72"/></models>
          <hmiStates><hmiState id="73"><components>
            <label model="71"/><image model="72"/>
          </components></hmiState></hmiStates>
          <events><focusEvent id="74"/></events>
        </pluginApp></pluginApps>
    """.trimIndent()
    private val layout = "textModelId=71\nimageModelId=72\nstateId=73\nfocusEventId=74"
    private val root = "rhmi-authorized/"
    private val opened = mutableListOf<String>()

    private fun sha(bytes: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun assets(description: String = xml, mapping: String = layout): Map<String, ByteArray> {
        val bytes = description.encodeToByteArray()
        return mapOf(
            root + "layout.properties" to "descriptionSha256=${sha(bytes)}\n$mapping".encodeToByteArray(),
            root + "description.xml" to bytes,
        )
    }

    private fun load(
        files: Map<String, ByteArray>,
        profile: String = LinkProfiles.VEHICLE_BMW,
        encoding: LinkEncoding = LinkEncoding.TCP_ETCH,
    ) = RhmiAssets.load(profile, encoding) { path ->
        opened += path
        files[path]?.inputStream() ?: throw FileNotFoundException()
    }

    @Test
    fun `only a simulator profile on BCL can read the lab XML`() {
        val files = mapOf(LabRhmiMenu.DESCRIPTION_ASSET to xml.encodeToByteArray())
        assertThrows(RhmiAssets.Invalid::class.java) { load(files) }
        assertThrows(RhmiAssets.Invalid::class.java) { load(files, LinkProfiles.UNKNOWN) }
        assertThrows(RhmiAssets.Invalid::class.java) { load(files, LinkProfiles.IDRIVESIM) }
        assertTrue(opened.none { it.startsWith("lab/") })
        assertNull(load(files, LinkProfiles.IDRIVESIM, LinkEncoding.BCL_RFCOMM).layout)
        assertEquals(LabRhmiMenu.DESCRIPTION_ASSET, opened.last())
    }

    @Test
    fun `layout is bound to original bytes and only declared databases are loaded`() {
        val db = "synthetic database".encodeToByteArray()
        val withImage = assets(mapping = "$layout\nimagedbSha256=${sha(db)}")
        assertThrows(RhmiAssets.Invalid::class.java) { load(withImage) }
        val bundle = load(withImage + (root + "imagedb.zip" to db))
        assertEquals(RhmiLayout(71, 72, 74, 73), bundle.layout)
        assertArrayEquals(xml.encodeToByteArray(), bundle.resources[RhmiResourceType.DESCRIPTION])
        assertArrayEquals(db, bundle.resources[RhmiResourceType.IMAGEDB])
        assertNull(bundle.resources[RhmiResourceType.TEXTDB])
        assertThrows(RhmiAssets.Invalid::class.java) {
            load(assets() + (root + "description.xml" to (xml + "\n").encodeToByteArray()))
        }
    }

    @Test
    fun `invalid config unknown model type or missing state binding blocks the menu`() {
        for (mapping in listOf(
            layout.replace("=71", "=72"), layout.replace("=73", "=0"), layout.replace("=74", "=99"),
            layout + "\ntextModelId=71", layout + "\nappId=other", layout.substringBefore("focusEventId"),
        )) {
            assertThrows(RhmiAssets.Invalid::class.java) { load(assets(mapping = mapping)) }
        }
        for (description in listOf(
            xml.replace("raImageModel", "raDataModel"), xml.replace("image model", "label model"),
            xml.replace("<raDataModel", "<raDataModel id=\"71\"/><raDataModel"),
            xml.replace("<focusEvent", "<anotherEvent"), "<!DOCTYPE pluginApps>$xml",
        )) {
            assertThrows(RhmiAssets.Invalid::class.java) { load(assets(description)) }
        }
    }
}
