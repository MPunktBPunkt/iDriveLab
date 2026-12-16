package lab.idrive.console.lab

import lab.idrive.protocol.etch.LinkEncoding
import lab.idrive.protocol.etch.RhmiInstallation
import lab.idrive.protocol.etch.RhmiResourceType
import lab.idrive.session.LinkProfiles
import org.w3c.dom.Element
import org.xml.sax.InputSource
import org.xml.sax.helpers.DefaultHandler
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.StringReader
import java.security.MessageDigest
import javax.xml.parsers.DocumentBuilderFactory

internal data class RhmiLayout(
    val textModelId: Int,
    val imageModelId: Int,
    val focusEventId: Int,
    val stateId: Int,
)

internal class RhmiAssets(
    val resources: Map<RhmiResourceType, ByteArray>,
    val layout: RhmiLayout?,
) {
    class Invalid(reason: String) : Exception(reason)

    companion object {
        private const val ROOT = "rhmi-authorized/"
        private val keys = setOf(
            "descriptionSha256", "textdbSha256", "imagedbSha256",
            "textModelId", "imageModelId", "focusEventId", "stateId",
        )

        fun load(profile: String, encoding: LinkEncoding, open: (String) -> InputStream): RhmiAssets {
            val limit = RhmiInstallation.maxBytes(encoding)
            if (profile == LinkProfiles.IDRIVESIM && encoding == LinkEncoding.BCL_RFCOMM) {
                val xml = read(LabRhmiMenu.DESCRIPTION_ASSET, limit, open)
                return RhmiAssets(mapOf(RhmiResourceType.DESCRIPTION to xml), null)
            }
            if (profile != LinkProfiles.VEHICLE_BMW) throw Invalid("Unbekanntes Verbindungsprofil")
            val config = mutableMapOf<String, String>()
            val manifest = read(ROOT + "layout.properties", 4096, open).decodeToString()
            for (line in manifest.lineSequence().map { it.trim() }) {
                if (line.isEmpty() || line.startsWith('#')) continue
                val key = line.substringBefore('=').trim()
                val value = line.substringAfter('=', "").trim()
                if (key !in keys || value.isEmpty() || config.put(key, value) != null) {
                    throw Invalid("Ungültiger oder doppelter Eintrag in layout.properties")
                }
            }
            fun id(key: String) = config[key]?.toIntOrNull()?.takeIf { it > 0 }
                ?: throw Invalid("layout.properties: $key fehlt oder ist ungültig")
            val layout = RhmiLayout(id("textModelId"), id("imageModelId"), id("focusEventId"), id("stateId"))
            val resources = linkedMapOf<RhmiResourceType, ByteArray>()
            for (type in RhmiResourceType.values()) {
                val stem = type.name.lowercase()
                val expected = config[stem + "Sha256"]
                if (expected == null && type != RhmiResourceType.DESCRIPTION) continue
                val filename = if (type == RhmiResourceType.DESCRIPTION) "description.xml" else "$stem.zip"
                val data = read(ROOT + filename, limit, open)
                // Consistency with the supplied manifest only. Permission is still decided by the HU.
                val digest = MessageDigest.getInstance("SHA-256").digest(data).joinToString("") { "%02x".format(it) }
                if (!digest.equals(expected, ignoreCase = true)) throw Invalid("$type: SHA-256 fehlt oder passt nicht")
                resources[type] = data
            }
            validate(resources.getValue(RhmiResourceType.DESCRIPTION), layout)
            return RhmiAssets(resources, layout)
        }

        private fun read(path: String, limit: Int, open: (String) -> InputStream): ByteArray {
            try {
                return open(path).use { input ->
                    val output = ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        if (output.size() + count > limit) throw Invalid("$path überschreitet $limit Bytes")
                        output.write(buffer, 0, count)
                    }
                    if (output.size() == 0) throw Invalid("$path ist leer")
                    output.toByteArray()
                }
            } catch (_: IOException) {
                throw Invalid("Freigegebene Ressource fehlt oder ist nicht lesbar: assets/$path")
            }
        }

        // Deliberately narrow: one plugin, one state with a text/title and an image. No DTDs,
        // external entities, alternative encodings or attempts to infer IDs from unrelated layouts.
        private fun validate(description: ByteArray, layout: RhmiLayout) {
            val document = try {
                val xml = description.decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF")
                require(!xml.contains("<!DOCTYPE", ignoreCase = true))
                val parser = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                parser.setErrorHandler(DefaultHandler())
                parser.setEntityResolver { _, _ -> throw Invalid("Externe XML-Verweise sind nicht erlaubt") }
                parser.parse(InputSource(StringReader(xml)))
            } catch (_: Exception) {
                throw Invalid("DESCRIPTION ist kein unterstütztes UTF-8-XML ohne DTD")
            }
            fun Element.children(): List<Element> = (0 until childNodes.length).mapNotNull {
                childNodes.item(it) as? Element
            }
            fun Element.one(tag: String, id: Int? = null): Element {
                val element = children().singleOrNull {
                    if (id == null) it.tagName == tag else it.getAttribute("id").toIntOrNull() == id
                }
                if (element?.tagName != tag) throw Invalid("DESCRIPTION: $tag fehlt oder ist nicht eindeutig")
                return element
            }
            val root = document.documentElement
            if (root.tagName != "pluginApps") throw Invalid("DESCRIPTION: pluginApps erwartet")
            val app = root.one("pluginApp")
            val models = app.one("models")
            models.one("raDataModel", layout.textModelId)
            models.one("raImageModel", layout.imageModelId)
            app.one("events").one("focusEvent", layout.focusEventId)
            val state = app.one("hmiStates").one("hmiState", layout.stateId)
            val components = state.one("components").children()
            val text = state.getAttribute("textModel").toIntOrNull() == layout.textModelId ||
                components.any { it.tagName == "label" && it.getAttribute("model").toIntOrNull() == layout.textModelId }
            val image = components.any {
                it.tagName == "image" && it.getAttribute("model").toIntOrNull() == layout.imageModelId
            }
            if (!text || !image) throw Invalid("DESCRIPTION: Text und Bild sind nicht im Zielzustand gebunden")
        }
    }
}
