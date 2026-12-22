package lab.idrive.basic

import android.content.Context
import lab.idrive.feature.rhmi.BasicRhmiMinimal
import lab.idrive.feature.rhmi.RhmiMenuMode
import lab.idrive.feature.rhmi.RhmiMenuProfile
import lab.idrive.feature.rhmi.RhmiMenuProfileSource
import lab.idrive.feature.rhmi.RhmiOpenBehavior
import lab.idrive.protocol.etch.RhmiResourceType
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

object BasicRhmiCatalog {
    const val PROFILE_AM_ONLY = "am-only"
    const val PROFILE_MINIMAL = "basic-minimal"
    const val PROFILE_VEHICLE = "basic-vehicle"
    const val PROFILE_REFERENCE = "multimedia-reference"
    private const val RHMI_DIR = "basic-rhmi"
    /** Built-in ids must not be overwritten by SFTP sync. */
    val PROTECTED_BUILTIN_IDS = setOf(PROFILE_AM_ONLY, PROFILE_MINIMAL, PROFILE_VEHICLE, PROFILE_REFERENCE)
    const val MAX_RESOURCE_BYTES = 512 * 1024

    fun allProfiles(context: Context): List<RhmiMenuProfile> {
        val app = context.applicationContext as BasicApplication
        val builtins = listOfNotNull(
            profileAmOnly(),
            profileMinimal(context),
            assetProfile(
                context,
                PROFILE_VEHICLE,
                context.getString(R.string.menu_vehicle_title),
                "rhmi_basic_vehicle_description.xml",
                BasicRhmiMinimal.OPEN_BEHAVIOR.copy(labelText = context.getString(R.string.menu_vehicle_refresh)),
            ),
            app.multimediaReference,
        )
        if (app.menuLaunch == MenuLaunch.F20) return builtins
        val byId = linkedMapOf<String, RhmiMenuProfile>()
        for (profile in builtins + loadSyncedProfiles(context)) {
            byId[profile.id] = profile
        }
        return byId.values.toList()
    }

    fun resolve(context: Context, id: String): RhmiMenuProfile? =
        allProfiles(context).firstOrNull { it.id == id }

    fun profileAmOnly(): RhmiMenuProfile = RhmiMenuProfile(
        id = PROFILE_AM_ONLY,
        title = "AM nur (Stufe 1)",
        version = "1",
        mode = RhmiMenuMode.AM_ONLY,
        source = RhmiMenuProfileSource.BUILTIN,
    )

    fun profileMinimal(context: Context): RhmiMenuProfile = assetProfile(
        context,
        PROFILE_MINIMAL,
        "Basic minimal (DESCRIPTION)",
        "rhmi_basic_minimal_description.xml",
        BasicRhmiMinimal.OPEN_BEHAVIOR,
    )

    private fun assetProfile(
        context: Context,
        id: String,
        title: String,
        filename: String,
        behavior: RhmiOpenBehavior,
    ): RhmiMenuProfile {
        val bytes = context.assets.open("rhmi/$filename").use { it.readBytes() }
        val sha = sha256Hex(bytes)
        return RhmiMenuProfile(
            id = id,
            title = title,
            version = "1",
            mode = RhmiMenuMode.RHMI_MINIMAL,
            resources = mapOf(RhmiResourceType.DESCRIPTION to bytes),
            openBehavior = behavior,
            source = RhmiMenuProfileSource.ASSET,
            sha256Hex = mapOf(RhmiResourceType.DESCRIPTION to sha),
        )
    }

    fun rhmiRoot(context: Context): File =
        File(context.applicationContext.filesDir, RHMI_DIR)

    private fun loadSyncedProfiles(context: Context): List<RhmiMenuProfile> {
        val root = rhmiRoot(context)
        if (!root.isDirectory) return emptyList()
        return root.listFiles()
            ?.filter { it.isDirectory && !it.name.startsWith('.') }
            ?.mapNotNull { dir -> loadProfileDir(dir) }
            .orEmpty()
    }

    internal fun loadProfileDir(dir: File): RhmiMenuProfile? =
        validateProfileDir(dir).getOrNull()

    /** Validates manifest, sizes and SHA-256 before exposing a synced profile. */
    fun validateProfileDir(dir: File): Result<RhmiMenuProfile> = runCatching {
        val root = dir.canonicalFile
        val manifest = File(root, "menu.json")
        if (!manifest.isFile) error("menu.json fehlt")
        val json = JSONObject(manifest.readText())
        val id = json.getString("id")
        require(id !in PROTECTED_BUILTIN_IDS) { "Profil-ID „$id“ ist geschützt (Builtin)" }
        val title = json.getString("title")
        val version = json.optString("version", "0")
        val mode = when (json.optString("mode", "rhmi_minimal").lowercase()) {
            "am_only", "am-only" -> RhmiMenuMode.AM_ONLY
            else -> RhmiMenuMode.RHMI_MINIMAL
        }
        val resourcesJson = json.optJSONObject("resources") ?: JSONObject()
        val shaJson = json.optJSONObject("sha256") ?: JSONObject()
        val resources = linkedMapOf<RhmiResourceType, ByteArray>()
        val sha = linkedMapOf<RhmiResourceType, String>()
        for (key in resourcesJson.keys()) {
            val type = RhmiResourceType.entries.firstOrNull { it.name == key.uppercase() }
                ?: error("unbekannter Ressourcentyp: $key")
            val bytes = readResource(root, resourcesJson.getString(key))
            resources[type] = bytes
            val expected = shaJson.optString(key).takeIf { it.isNotBlank() }
            val actual = sha256Hex(bytes)
            if (expected != null && !expected.equals(actual, ignoreCase = true)) {
                error("SHA-256 für $key stimmt nicht (manifest vs Datei)")
            }
            sha[type] = actual
        }
        if (mode == RhmiMenuMode.RHMI_MINIMAL && resources.isEmpty()) {
            error("rhmi_minimal braucht mindestens eine Ressource")
        }
        val openBehavior = parseOpenBehavior(json)
            ?: BasicRhmiMinimal.OPEN_BEHAVIOR.takeIf { mode == RhmiMenuMode.RHMI_MINIMAL }
        RhmiMenuProfile(
            id = id,
            title = title,
            version = version,
            mode = mode,
            resources = resources,
            openBehavior = openBehavior,
            source = RhmiMenuProfileSource.SFTP,
            sha256Hex = sha,
            storageDirName = root.name,
        )
    }

    private fun readResource(root: File, fileName: String): ByteArray {
        require(!fileName.contains("..") && !fileName.contains('/')) { "unsicherer Dateiname: $fileName" }
        val file = File(root, fileName).canonicalFile
        require(file.parentFile?.canonicalPath == root.canonicalPath) { "Pfad außerhalb des Profils: $fileName" }
        if (!file.isFile) error("Ressource fehlt: $fileName")
        val bytes = file.readBytes()
        require(bytes.size <= MAX_RESOURCE_BYTES) { "$fileName zu groß (${bytes.size} > $MAX_RESOURCE_BYTES)" }
        return bytes
    }

    internal fun parseOpenBehavior(json: JSONObject): RhmiOpenBehavior? {
        val ob = json.optJSONObject("openBehavior") ?: return null
        return RhmiOpenBehavior(
            focusEventId = ob.getInt("focusEventId"),
            stateId = ob.getInt("stateId"),
            labelModelId = ob.getInt("labelModelId"),
            labelText = ob.getString("labelText"),
        )
    }

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}