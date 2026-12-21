package lab.idrive.basic

import com.jcraft.jsch.ChannelSftp
import com.jcraft.jsch.JSch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull
import java.io.InputStream

data class Server(
    val host: String = "",
    val port: String = "22",
    val user: String = "",
    val hostKey: String = "",
    val path: String = "idrive-lab/dist/basic.theme"
) {
    fun trimmed(): Server = copy(
        host = host.trim(),
        port = port.trim(),
        user = user.trim(),
        hostKey = hostKey.trim(),
        path = path.trim(),
    )

    val valid: Boolean
        get() = host.matches(Regex("[a-zA-Z0-9][a-zA-Z0-9.-]{0,252}")) &&
            port.toIntOrNull()?.let { it in 1..65535 } == true &&
            user.matches(Regex("[a-zA-Z0-9_.-]{1,128}")) &&
            hostKey.matches(Regex("(ssh-ed25519|ssh-rsa|ecdsa-sha2-nistp256) [A-Za-z0-9+/]{32,4096}={0,2}")) &&
            path.matches(Regex("[a-zA-Z0-9_./-]{1,512}")) && ".." !in path.split("/")
}

internal fun readAccent(input: InputStream): Accent {
    val bytes = ByteArray(64)
    var size = 0
    while (size < bytes.size) {
        val count = input.read(bytes, size, bytes.size - size)
        if (count < 0) break
        require(count > 0)
        size += count
    }
    require(size < bytes.size)
    val line = String(bytes, 0, size, Charsets.US_ASCII).trimEnd('\r', '\n')
    return Accent.entries.single { line == "basic-theme-v1:${it.name}" }
}

internal suspend fun <T> withSftp(
    server: Server,
    password: String,
    timeoutMs: Long = 30_000,
    block: suspend (ChannelSftp) -> T,
): T = coroutineScope {
    require(server.valid && password.isNotEmpty())
    val port = server.port.toInt()
    val host = if (port == 22) server.host else "[${server.host}]:$port"
    val client = JSch()
    client.setKnownHosts("$host ${server.hostKey}\n".byteInputStream())
    val session = client.getSession(server.user, server.host, port)
    val transfer = async(Dispatchers.IO) {
        session.setConfig("StrictHostKeyChecking", "yes")
        session.setConfig("PreferredAuthentications", "password")
        session.setPassword(password)
        session.timeout = 10_000
        try {
            session.connect(10_000)
            ensureActive()
            val channel = session.openChannel("sftp") as ChannelSftp
            try {
                channel.connect(10_000)
                block(channel)
            } finally {
                channel.disconnect()
            }
        } finally {
            session.disconnect()
        }
    }
    try {
        checkNotNull(withTimeoutOrNull(timeoutMs) { transfer.await() })
    } finally {
        transfer.cancel()
        session.disconnect()
    }
}

internal suspend fun download(server: Server, password: String): Accent =
    withSftp(server, password) { channel -> channel.get(server.path).use(::readAccent) }
