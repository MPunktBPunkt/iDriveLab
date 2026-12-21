package lab.idrive.basic

import lab.idrive.feature.rhmi.RhmiMenuProfile
import com.jcraft.jsch.ChannelSftp
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Vector

/** Default host path for HU menu RHMI bundles (debug SFTP). */
internal const val DEFAULT_RHMI_SFTP_PATH = "idrive-lab/dist/basic-rhmi"

internal suspend fun syncRhmiProfilesFromSftp(
    context: android.content.Context,
    server: Server,
    password: String,
): Int {
    val prepared = server.copy(path = server.path.ifBlank { DEFAULT_RHMI_SFTP_PATH }).preparedForSftp()
    return withSftp(prepared, password) { channel ->
        val catalogBytes = channel.readUtf8("${prepared.path}/catalog.json")
        val catalog = JSONObject(catalogBytes)
        val entries = catalog.optJSONArray("profiles") ?: JSONArray()
        val root = BasicRhmiCatalog.rhmiRoot(context)
        root.mkdirs()
        val staging = File(root, ".staging-${System.currentTimeMillis()}")
        staging.mkdirs()
        val accepted = mutableListOf<Pair<String, RhmiMenuProfile>>()
        try {
            for (index in 0 until entries.length()) {
                val entry = entries.getJSONObject(index)
                val dirName = entry.getString("dir")
                val remoteDir = "${prepared.path}/$dirName"
                val localDir = File(staging, dirName)
                localDir.mkdirs()
                channel.downloadTree(remoteDir, localDir)
                val profile = BasicRhmiCatalog.validateProfileDir(localDir).getOrElse { failure ->
                    error("$dirName: ${failure.message}")
                }
                if (profile.id in BasicRhmiCatalog.PROTECTED_BUILTIN_IDS) {
                    error("Profil-ID „${profile.id}“ ist geschützt (Builtin)")
                }
                accepted += dirName to profile
            }
            root.listFiles()
                ?.filter { it.isDirectory && !it.name.startsWith('.') }
                ?.forEach { it.deleteRecursively() }
            for ((dirName, _) in accepted) {
                val from = File(staging, dirName)
                val to = File(root, dirName)
                if (!from.renameTo(to)) {
                    from.copyRecursively(to, overwrite = true)
                    from.deleteRecursively()
                }
            }
            accepted.size
        } finally {
            staging.deleteRecursively()
        }
    }
}

private fun ChannelSftp.readUtf8(path: String): String =
    get(path).use { stream ->
        ByteArrayOutputStream().also { out -> stream.copyTo(out) }.toString(Charsets.UTF_8.name())
    }

private fun ChannelSftp.downloadTree(remoteDir: String, localDir: File) {
    @Suppress("UNCHECKED_CAST")
    val entries = ls(remoteDir) as Vector<ChannelSftp.LsEntry>
    for (entry in entries) {
        if (entry.attrs.isDir) {
            if (entry.filename == "." || entry.filename == "..") continue
            downloadTree("$remoteDir/${entry.filename}", File(localDir, entry.filename))
        } else {
            val target = File(localDir, entry.filename)
            get("$remoteDir/${entry.filename}", target.absolutePath)
        }
    }
}