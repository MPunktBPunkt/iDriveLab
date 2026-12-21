package lab.idrive.basic

import android.content.Context
import lab.idrive.feature.rhmi.BasicRhmiMinimal
import lab.idrive.feature.rhmi.RhmiMenuMode
import lab.idrive.feature.rhmi.RhmiMenuProfile
import lab.idrive.feature.rhmi.RhmiMenuProfileSource
import lab.idrive.protocol.etch.RhmiResourceType
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

object BasicRhmiCatalog {
    const val PROFILE_AM_ONLY = "am-only"
    const val PROFILE_MINIMAL = "basic-minimal"
    private const val RHMI_DIR = "basic-rhmi"

    fun allProfiles(context: Context): List<RhmiMenuProfile> {
        val synced = loadSyncedProfiles(context)
        val builtins = listOf(profileAmOnly(), profileMinimal(context))
        val byId = linkedMapOf<String, RhmiMenuProfile>()
        for (profile in builtins + synced) {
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

    fun profileMinimal(context: Context): RhmiMenuProfile {
        val bytes = context.assets.open("rhmi/rhmi_basic_minimal_description.xml").use { it.readBytes() }
        val sha = sha256Hex(bytes)
        return RhmiMenuProfile(
            id = PROFILE_MINIMAL,
            title = "Basic minimal (DESCRIPTION)",
            version = "1",
            mode = RhmiMenuMode.RHMI_MINIMAL,
            resources = mapOf(RhmiResourceType.DESCRIPTION to bytes),
            openBehavior = BasicRhmiMinimal.OPEN_BEHAVIOR,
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
            ?.filter { it.isDirectory }
            ?.mapNotNull { dir -> loadProfileDir(dir) }
            .orEmpty()
    }

    internal fun loadProfileDir(dir: File): RhmiMenuProfile? {
        val manifest = File(dir, "menu.json")
        if (!manifest.isFile) return null
        return runCatching {
            val json = JSONObject(manifest.readText())
            val id = json.getString("id")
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
                val type = RhmiResourceType.entries.firstOrNull { it.name == key.uppercase() } ?: continue
                val fileName = resourcesJson.getString(key)
                val file = File(dir, fileName)
                if (!file.isFile) error("missing resource $fileName")
                val bytes = file.readBytes()
                resources[type] = bytes
                shaJson.optString(key).takeIf { it.isNotBlank() }?.let { sha[type] = it }
                    ?: run { sha[type] = sha256Hex(bytes) }
            }
            RhmiMenuProfile(
                id = id,
                title = title,
                version = version,
                mode = mode,
                resources = resources,
                openBehavior = BasicRhmiMinimal.OPEN_BEHAVIOR.takeIf { mode == RhmiMenuMode.RHMI_MINIMAL },
                source = RhmiMenuProfileSource.SFTP,
                sha256Hex = sha,
            )
        }.getOrNull()
    }

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}