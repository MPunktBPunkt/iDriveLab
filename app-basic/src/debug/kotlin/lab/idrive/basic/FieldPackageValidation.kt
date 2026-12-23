package lab.idrive.basic

import lab.idrive.feature.rhmi.BasicRhmiMinimal
import lab.idrive.feature.rhmi.RhmiMenuMode
import lab.idrive.feature.rhmi.RhmiMenuProfile
import lab.idrive.feature.rhmi.RhmiMenuProfileSource
import lab.idrive.feature.rhmi.RhmiOpenBehavior
import lab.idrive.protocol.etch.RhmiResourceType
import org.json.JSONObject
import org.w3c.dom.Element
import java.io.File
import java.io.InputStream
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

internal class FieldPackageValidation(
    private val inventory: () -> JSONObject,
    private val vehicleDescription: () -> ByteArray,
    private val vehicleRefresh: () -> String,
    private val shellBindingsJson: () -> JSONObject? = { null },
) {
    fun validate(file: File, profileId: String): RhmiMenuProfile {
        require(file.isFile && file.length() in 1L..BasicRhmiCatalog.MAX_RESOURCE_BYTES.toLong())
        return when (profileId) {
            BasicRhmiCatalog.PROFILE_REFERENCE -> reference(file)
            BasicRhmiCatalog.PROFILE_VEHICLE -> vehicle(file)
            else -> error("Unsupported field profile")
        }
    }

    private fun reference(file: File): RhmiMenuProfile {
        val expected = inventory()
        val sizes = RhmiResourceType.entries.associateWith { expected.getJSONObject(it.name).getInt("size") }
        val resources = readArchive(file, sizes)
        val hashes = referenceHashes(resources, expected)
        // Parse only the exact APK-inventoried bytes, never unverified XML or an imported focus.json.
        val description = resources.getValue(RhmiResourceType.DESCRIPTION)
        val open = referenceTarget(description)
        val shell = shellBindingsJson()?.let { json ->
            runCatching { lab.idrive.feature.rhmi.RhmiShellBindings.fromJson(description, json) }.getOrNull()
        }
        return RhmiMenuProfile(
            id = BasicRhmiCatalog.PROFILE_REFERENCE,
            title = "ID5 v3",
            version = "ID5 v3",
            mode = RhmiMenuMode.RHMI_REFERENCE,
            resources = resources,
            openBehavior = open,
            source = RhmiMenuProfileSource.F20_EXPERIMENT,
            sha256Hex = hashes,
            shellBindings = shell,
        )
    }

    private fun vehicle(file: File): RhmiMenuProfile {
        val description = RhmiResourceType.DESCRIPTION
        val known = vehicleDescription()
        val resources = readArchive(file, mapOf(description to known.size))
        // Pin the entire layout, including entry 100, refresh 101 and the five telemetry models.
        require(resources.getValue(description).contentEquals(known))
        return RhmiMenuProfile(
            id = BasicRhmiCatalog.PROFILE_VEHICLE,
            title = "iDrive Basic",
            version = "1",
            mode = RhmiMenuMode.RHMI_MINIMAL,
            resources = resources,
            openBehavior = BasicRhmiMinimal.OPEN_BEHAVIOR.copy(labelText = vehicleRefresh()),
            source = RhmiMenuProfileSource.F20_EXPERIMENT,
            sha256Hex = mapOf(description to BasicRhmiCatalog.sha256Hex(known)),
        )
    }
}

/** Check both ZIP indexes. No entry name is ever used as a path; reads include a one-byte overflow probe. */
private fun readArchive(file: File, sizes: Map<RhmiResourceType, Int>): Map<RhmiResourceType, ByteArray> {
    val names = sizes.keys.associateBy { it.name }
    ZipFile(file).use { zip ->
        require(zip.size() == names.size)
        for ((name, type) in names) {
            val entry = requireNotNull(zip.getEntry(name))
            require(entry.name == name && entry.size == sizes.getValue(type).toLong())
        }
    }
    val result = mutableMapOf<RhmiResourceType, ByteArray>()
    ZipInputStream(file.inputStream().buffered()).use { zip ->
        while (true) {
            val entry = zip.nextEntry ?: break
            val type = requireNotNull(names[entry.name])
            require(type !in result)
            val size = sizes.getValue(type)
            result[type] = zip.readFieldBytes(size).also { require(it.size == size) }
        }
    }
    require(result.keys == sizes.keys)
    return result
}

internal fun InputStream.readFieldBytes(limit: Int): ByteArray {
    require(limit in 1..BasicRhmiCatalog.MAX_RESOURCE_BYTES)
    val buffer = ByteArray(limit + 1)
    var offset = 0
    while (offset <= limit) {
        val count = read(buffer, offset, buffer.size - offset)
        if (count == -1) return buffer.copyOf(offset)
        require(count > 0)
        offset += count
    }
    error("Field package exceeds limit")
}

/** Match the staging helper: first focus event, prefer an audio/playback state over the first state. */
private fun referenceTarget(description: ByteArray): RhmiOpenBehavior {
    val builder = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }.newDocumentBuilder()
    builder.setEntityResolver { _, _ -> error("External XML entities are not supported") }
    val document = builder.parse(description.inputStream())
    require(document.doctype == null)
    val elements = document.getElementsByTagName("*")
    var focus: Int? = null
    var first: Int? = null
    var playback: Int? = null
    for (index in 0 until elements.length) {
        val element = elements.item(index) as Element
        val id = element.getAttribute("id").toIntOrNull()?.takeIf { it > 0 } ?: continue
        val tag = (element.localName ?: element.tagName).lowercase()
        if (tag == "focusevent" && focus == null) focus = id
        if (!tag.endsWith("state") || !element.parentNode.localName.equals("hmiStates", ignoreCase = true)) continue
        if (first == null) first = id
        if (playback == null && ("audio" in tag || "playback" in tag)) playback = id
    }
    return RhmiOpenBehavior(requireNotNull(focus), requireNotNull(playback ?: first))
}
