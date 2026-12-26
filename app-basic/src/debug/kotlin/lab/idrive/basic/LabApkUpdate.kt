package lab.idrive.basic

import android.content.Context
import com.jcraft.jsch.ChannelSftp
import com.jcraft.jsch.SftpException
import java.io.File

private const val DIST_APK = "idrive-lab/dist/iDriveBasic-debug.apk"
private const val DIST_VERSION_TXT = "idrive-lab/dist/iDriveBasic-debug.version.txt"

internal suspend fun fetchLabApkUpdate(context: Context, server: Server, password: String): String {
    val destination = File(context.cacheDir, "updates/iDriveBasic-debug.apk")
    return withSftp(server, password) { channel ->
        try {
            channel.fetchSftp(DIST_APK, destination)
        } catch (error: SftpException) {
            if (error.missingFile()) {
                error(
                    "Auf dem Server fehlt $DIST_APK — am Host: ./gradlew :app-basic:publishBasicDist",
                )
            }
            throw error
        }
        val remoteLabel = readRemoteApkVersionLabel(context, channel, destination)
        val installMessage = ApkInstall.start(context, destination)
        context.getString(R.string.apk_update_ok, remoteLabel, installMessage)
    }
}

private fun readRemoteApkVersionLabel(context: Context, channel: ChannelSftp, cachedApk: File): String {
    val fromTxt = runCatching {
        channel.get(DIST_VERSION_TXT).use { stream ->
            String(stream.readBytes()).trim().lineSequence().first().take(48)
        }
    }.getOrNull()
    if (!fromTxt.isNullOrBlank()) return fromTxt
    val info = context.packageManager.getPackageArchiveInfo(cachedApk.absolutePath, 0)
    return if (info != null) {
        "${info.versionName ?: "?"} (${info.longVersionCode})"
    } else {
        "iDriveBasic-debug.apk (${cachedApk.length()} B)"
    }
}

private fun ChannelSftp.fetchSftp(remote: String, destination: File) {
    destination.parentFile?.mkdirs()
    val temporary = File(destination.parentFile, destination.name + ".part")
    if (temporary.exists()) temporary.delete()
    try {
        get(remote, temporary.absolutePath)
    } catch (error: SftpException) {
        temporary.delete()
        throw error
    }
    if (!temporary.renameTo(destination)) {
        temporary.copyTo(destination, overwrite = true)
        temporary.delete()
    }
}

private fun SftpException.missingFile(): Boolean = id == ChannelSftp.SSH_FX_NO_SUCH_FILE