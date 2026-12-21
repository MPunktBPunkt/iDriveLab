package lab.idrive.basic

import com.jcraft.jsch.HostKey
import com.jcraft.jsch.HostKeyRepository
import com.jcraft.jsch.JSch
import com.jcraft.jsch.UserInfo
import java.util.Base64

internal fun JSch.setPinnedHostKey(connectHost: String, port: Int, hostKeyLine: String) {
    parseOpenSshPublicKey(hostKeyLine) // validate type + base64
    val keyBytes = decodeHostKeyMaterial(hostKeyLine)
    val aliases = hostKeyAliases(connectHost, port)
    val pinned = aliases.map { HostKey(it, keyBytes) }.toTypedArray()
    hostKeyRepository = object : HostKeyRepository {
        override fun check(host: String, key: ByteArray): Int {
            if (aliases.none { hostMatches(host, it) }) return HostKeyRepository.NOT_INCLUDED
            return if (key.contentEquals(keyBytes)) HostKeyRepository.OK else HostKeyRepository.CHANGED
        }

        override fun add(hostkey: HostKey, ui: UserInfo?) = Unit

        override fun remove(host: String, type: String) = Unit

        override fun remove(host: String, type: String, key: ByteArray) = Unit

        override fun getHostKey(): Array<HostKey> = pinned

        override fun getHostKey(host: String, type: String?): Array<HostKey> =
            pinned.filter { hostMatches(host, it.host) }.toTypedArray()

        override fun getKnownHostsRepositoryID(): String = "idrive-basic-pin"
    }
}

internal fun parseOpenSshPublicKey(line: String): Pair<String, ByteArray> {
    val type = line.trim().substringBefore(' ')
    val keyBytes = decodeHostKeyMaterial(line)
    return type to keyBytes
}

internal fun decodeHostKeyMaterial(line: String): ByteArray {
    val parts = line.trim().split(Regex("\\s+"), limit = 3)
    require(parts.size >= 2) { "invalid host key" }
    val keyBytes = Base64.getDecoder().decode(parts[1])
    require(keyBytes.isNotEmpty())
    return keyBytes
}

private fun hostKeyAliases(host: String, port: Int): List<String> =
    if (port == 22) {
        listOf(host)
    } else {
        listOf(host, "[$host]:$port")
    }

private fun hostMatches(sessionHost: String, alias: String): Boolean {
    if (sessionHost.equals(alias, ignoreCase = true)) return true
    fun normalize(host: String): String =
        host.removePrefix("[").substringBefore("]").substringBefore(":").lowercase()
    return normalize(sessionHost) == normalize(alias)
}