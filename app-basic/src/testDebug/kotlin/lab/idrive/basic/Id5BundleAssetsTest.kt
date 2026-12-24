package lab.idrive.basic

import org.json.JSONObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/** JVM check that APK-bundled ID5 bytes match inventory (Spotify + reference profiles share this tree). */
class Id5BundleAssetsTest {
    private val root = File("src/main/assets/rhmi/id5")

    @Test
    fun inventoryMatchesFilesOnDisk() {
        val inventory = JSONObject(root.resolve("inventory.json").readText())
        for (type in inventory.keys()) {
            val entry = inventory.getJSONObject(type)
            val file = root.resolve(entry.getString("path"))
            assertTrue(file.isFile, "missing $type at ${entry.getString("path")}")
            val bytes = file.readBytes()
            assertEquals(entry.getInt("size"), bytes.size, type)
            assertEquals(entry.getString("sha256"), BasicRhmiCatalog.sha256Hex(bytes), type)
        }
    }

    @Test
    fun spotifySasBundled() {
        val spotify = File("src/main/assets/secrets/sas-app-spotify.p7b")
        val smartthings = File("src/main/assets/secrets/sas-app.p7b")
        assertTrue(spotify.length() > 1000)
        assertTrue(smartthings.length() > 1000)
    }
}