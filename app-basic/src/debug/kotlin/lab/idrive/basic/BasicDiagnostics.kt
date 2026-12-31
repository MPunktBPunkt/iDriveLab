package lab.idrive.basic

import android.content.Context
import android.os.Build
import com.jcraft.jsch.ChannelSftp
import com.jcraft.jsch.SftpException
import lab.idrive.domain.AppStatusApp
import lab.idrive.domain.BasicConnectionSnapshot
import lab.idrive.domain.BasicConnectionStatusReport
import lab.idrive.domain.BasicConnectionStatusReports
import lab.idrive.domain.BasicDiagEvent
import lab.idrive.domain.BasicStatusServer
import lab.idrive.feature.rhmi.HuMenuState
import lab.idrive.feature.rhmi.MenuPhase
import lab.idrive.feature.rhmi.RhmiExperimentPhase
import lab.idrive.runtime.ConnectionDiagLog
import lab.idrive.runtime.MyBmwLogin
import lab.idrive.runtime.myBmwInstalled
import lab.idrive.security.OemSecurityBridge
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val DIAG_STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss'Z'")

internal fun buildBasicStatusReport(
    context: Context,
    dashboard: Dashboard,
    server: Server,
    menu: HuMenuState? = null,
    menuProfileId: String = "",
    mirror: HuMenuState? = null,
): String {
    val app = context.applicationContext
    val security = OemSecurityBridge(app)
    val zone = ZoneId.systemDefault()
    val now = Instant.now()
    val events = ConnectionDiagLog.snapshot().map { entry ->
        BasicDiagEvent(
            at = ConnectionDiagLog.isoTime(entry.epochMillis),
            tag = entry.tag,
            message = entry.message,
            fields = entry.fields,
        )
    }
    val report = BasicConnectionStatusReport(
        capturedAt = now.toString(),
        capturedAtLocal = now.atZone(zone).toString(),
        timeZoneId = zone.id,
        app = AppStatusApp(
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            manufacturer = Build.MANUFACTURER,
            model = Build.MODEL,
            sdkInt = Build.VERSION.SDK_INT,
        ),
        connection = BasicConnectionSnapshot(
            phase = dashboard.connection.name,
            myBmwVisible = app.packageManager.myBmwInstalled(),
            loginClientBound = app is MyBmwLogin,
            telemetryLive = dashboard.telemetry.hasAny,
        ),
        sasTrace = security.lastDiagnostics?.traceLine().orEmpty(),
        sasSecretsSummary = security.secretsOperatorSummary(),
        oemPackages = security.installedOemPackages(),
        server = BasicStatusServer(
            host = server.host,
            port = server.port,
            username = server.user,
        ),
        events = events,
        menuHu = menu?.let { buildMenuHuSnapshot(context, it, menuProfileId) },
        mirrorHu = mirror?.takeIf { it.phase != MenuPhase.IDLE || it.rhmiPhase != RhmiExperimentPhase.OFF }
            ?.let { buildMenuHuSnapshot(context, it, BasicRhmiCatalog.PROFILE_ID5_MIRROR_LAB) },
    )
    return BasicConnectionStatusReports.encode(report)
}

internal suspend fun uploadBasicStatus(server: Server, password: String, json: String): String {
    val stamp = DIAG_STAMP.format(Instant.now().atOffset(ZoneOffset.UTC))
    val remote = "idrive-lab/inbox/basic-status/status-$stamp.json"
    withSftp(server, password) { channel ->
        ensureRemoteDir(channel, "idrive-lab/inbox/basic-status")
        val bytes = json.toByteArray(StandardCharsets.UTF_8)
        channel.put(bytes.inputStream(), remote, ChannelSftp.OVERWRITE)
    }
    return remote
}

internal fun ensureRemoteDir(channel: ChannelSftp, path: String) {
    val parts = path.split('/').filter { it.isNotEmpty() }
    var current = ""
    for (part in parts) {
        current = if (current.isEmpty()) part else "$current/$part"
        if (remoteMissing(channel, current)) {
            channel.mkdir(current)
        }
    }
}

private fun remoteMissing(channel: ChannelSftp, path: String): Boolean = try {
    channel.lstat(path)
    false
} catch (error: SftpException) {
    error.id == ChannelSftp.SSH_FX_NO_SUCH_FILE
}