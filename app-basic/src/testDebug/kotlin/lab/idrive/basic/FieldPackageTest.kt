package lab.idrive.basic

import lab.idrive.feature.rhmi.BasicRhmiMinimal
import lab.idrive.feature.rhmi.RhmiMenuMode
import lab.idrive.feature.rhmi.RhmiMenuProfile
import lab.idrive.feature.rhmi.RhmiMenuProfileSource
import lab.idrive.feature.rhmi.RhmiOpenBehavior
import lab.idrive.protocol.etch.RhmiResourceType
import org.json.JSONObject
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class FieldPackageTest {
    @TempDir
    lateinit var root: File

    private val reference = RhmiMenuProfile("multimedia-reference", "Reference", "1", RhmiMenuMode.RHMI_REFERENCE)
    private val vehicle = RhmiMenuProfile("basic-vehicle", "Vehicle", "1", RhmiMenuMode.RHMI_MINIMAL)
    private val vehicleXml = File("src/main/assets/rhmi/rhmi_basic_vehicle_description.xml").readBytes()
    private val vehicleEntries = mapOf("DESCRIPTION" to vehicleXml)
    private val entries = mapOf(
        "DESCRIPTION" to """
            <pluginApp xmlns="urn:fixture">
                <hmiStates><hmiState id="7"/><audioHmiState id="82"/></hmiStates>
                <events><focusEvent id="4"/><focusEvent id="5"/></events>
            </pluginApp>
        """.trimIndent().encodeToByteArray(),
        "TEXTDB" to byteArrayOf(1, 2),
        "IMAGEDB" to byteArrayOf(3, 4),
    )

    private fun newStore(known: Map<String, ByteArray> = entries): FieldPackageStore {
        val inventory = JSONObject()
        for ((type, bytes) in known) {
            val sha = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
            inventory.put(type, JSONObject().put("size", bytes.size).put("sha256", sha))
        }
        return FieldPackageStore(root, FieldPackageValidation({ inventory }, { vehicleXml }, { "Refresh" }))
    }

    private fun zip(files: Map<String, ByteArray>): ByteArray {
        val buffer = ByteArrayOutputStream()
        ZipOutputStream(buffer).use { zip ->
            files.forEach { (name, bytes) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return buffer.toByteArray()
    }

    @Test
    fun onlyThreeAmProfilesPassThroughWithoutImport() {
        for (id in listOf("am-only", "am-custom-icon", "am-alternative-category")) {
            val am = BasicRhmiCatalog.profileAmOnly().copy(id = id)
            assertSame(am, resolvePhoneProfile(am) { error("unexpected import") })
            assertNull(resolvePhoneProfile(vehicle.copy(id = id)) { error("unexpected import") })
        }
        for (id in listOf("basic-static", "basic-focus-only", "basic-minimal", "synced")) {
            assertNull(resolvePhoneProfile(vehicle.copy(id = id)) { error("unexpected import") })
        }
        val store = newStore()
        assertNull(resolvePhoneProfile(vehicle, store::resolve))
        assertNull(resolvePhoneProfile(reference, store::resolve))
    }

    @Test
    fun referenceNeedsPerProcessConfirmationAndDerivesOnlyFocusFromVerifiedXml() {
        val store = newStore()
        assertEquals(FieldPackageStatus.MISSING, store.inspect(reference.id, confirmUse = true))
        assertEquals(FieldPackageStatus.UNCONFIRMED, store.replace(reference.id) { zip(entries).inputStream() })
        assertNull(store.resolve(reference))
        assertEquals(FieldPackageStatus.CONFIRMED, store.inspect(reference.id, confirmUse = true))
        val profile = requireNotNull(resolvePhoneProfile(reference, store::resolve))
        assertTrue(profile.canRegister())
        assertEquals(RhmiMenuMode.RHMI_REFERENCE, profile.mode)
        assertEquals(RhmiMenuProfileSource.F20_EXPERIMENT, profile.source)
        assertEquals(RhmiOpenBehavior(4, 82), profile.openBehavior)
        assertEquals(RhmiResourceType.entries.toSet(), profile.sha256Hex.keys)
        profile.resources.getValue(RhmiResourceType.TEXTDB).fill(0)
        val again = requireNotNull(store.resolve(reference))
        assertArrayEquals(entries.getValue("TEXTDB"), again.resources.getValue(RhmiResourceType.TEXTDB))
        assertNull(store.resolve(vehicle))
        val nextProcess = newStore()
        assertEquals(FieldPackageStatus.UNCONFIRMED, nextProcess.inspect(reference.id))
        assertNull(nextProcess.resolve(reference))
        assertEquals(FieldPackageStatus.UNCONFIRMED, store.replace(reference.id) { zip(entries).inputStream() })
        assertNull(store.resolve(reference))
    }

    @Test
    fun rejectsMissingExtraNestedAlteredAndOversizedEntries() {
        val store = newStore()
        val invalid = mutableListOf<Map<String, ByteArray>>()
        for ((name, bytes) in entries) {
            invalid += entries - name
            invalid += entries + (name to ByteArray(bytes.size))
        }
        for (extra in listOf("focus.json", "menu.json", "../DESCRIPTION", "a/b", "a\\b", "/absolute", "directory/")) {
            invalid += entries + (extra to byteArrayOf(1))
        }
        invalid += entries + ("TEXTDB" to ByteArray(BasicRhmiCatalog.MAX_RESOURCE_BYTES + 1))
        for (files in invalid) {
            assertEquals(FieldPackageStatus.INVALID, store.replace(reference.id) { zip(files).inputStream() })
        }
        val archive = zip(entries)
        val truncated = archive.copyOf(archive.size - 10)
        assertEquals(FieldPackageStatus.INVALID, store.replace(reference.id) { truncated.inputStream() })
        assertEquals(
            FieldPackageStatus.INVALID,
            store.replace(reference.id) { (archive + ByteArray(BasicRhmiCatalog.MAX_RESOURCE_BYTES)).inputStream() },
        )
        assertTrue(root.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun boundedReaderProbesOnlyOneExtraByte() {
        val bytes = byteArrayOf(1, 2, 3, 4)
        assertArrayEquals(bytes, bytes.inputStream().readFieldBytes(bytes.size))
        val stream = bytes.inputStream()
        assertThrows(IllegalStateException::class.java) { stream.readFieldBytes(2) }
        assertEquals(1, stream.available())
    }

    @Test
    fun evenInventoryMatchesRequireValidFocusAndState() {
        val invalid = listOf(
            """<hmiStates><hmiState id="7"/></hmiStates>""",
            """<app><focusEvent id="1"/><hmiState id="7"/></app>""",
            """<app><focusEvent id="0"/><hmiStates><hmiState id="2"/></hmiStates></app>""",
            """<app><focusEvent id="1"/><hmiStates><hmiState id="-2"/></hmiStates></app>""",
            """<app><focusEvent id="1"/><hmiStates><label id="2"/></hmiStates></app>""",
        )
        for (xml in invalid) {
            val files = entries + ("DESCRIPTION" to xml.encodeToByteArray())
            assertEquals(FieldPackageStatus.INVALID, newStore(files).replace(reference.id) { zip(files).inputStream() })
        }
    }

    @Test
    fun exactVehicleAssetOnlyAndFailedReplacementPreservesFileButRevokesConsent() {
        val store = newStore()
        val archive = zip(vehicleEntries)
        assertEquals(FieldPackageStatus.UNCONFIRMED, store.replace(vehicle.id) { archive.inputStream() })
        assertNull(store.resolve(vehicle))
        assertEquals(FieldPackageStatus.CONFIRMED, store.inspect(vehicle.id, confirmUse = true))
        val ready = requireNotNull(store.resolve(vehicle))
        assertEquals(BasicRhmiMinimal.OPEN_BEHAVIOR.copy(labelText = "Refresh"), ready.openBehavior)
        assertArrayEquals(vehicleXml, ready.resources.getValue(RhmiResourceType.DESCRIPTION))
        val bindings = listOf(
            "action=\"100\"", "action=\"101\"", "model=\"41\"", "model=\"444\"", "focusEvent id=\"1\"", "hmiState id=\"1\"",
        )
        for (binding in bindings) {
            val changed = vehicleXml.decodeToString().replace(binding, binding.replace('1', '9').replace('4', '8'))
            val files = mapOf("DESCRIPTION" to changed.encodeToByteArray())
            assertEquals(FieldPackageStatus.INVALID, store.replace(vehicle.id) { zip(files).inputStream() })
        }
        assertEquals(FieldPackageStatus.INVALID, store.replace(vehicle.id) { zip(entries).inputStream() })
        assertNull(store.resolve(vehicle))
        val saved = requireNotNull(root.listFiles()).single()
        assertArrayEquals(archive, saved.readBytes())
        assertEquals(FieldPackageStatus.UNCONFIRMED, store.inspect(vehicle.id))
        saved.writeBytes(byteArrayOf(1))
        assertEquals(FieldPackageStatus.INVALID, store.inspect(vehicle.id, confirmUse = true))
        assertNull(store.resolve(vehicle))
    }
}
