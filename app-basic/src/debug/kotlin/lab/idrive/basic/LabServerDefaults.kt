package lab.idrive.basic

/** Pre-filled research-host SFTP target for debug builds (password optional in ServerStore). */
internal object LabServerDefaults {
    const val HOST = "192.168.178.187"
    const val USER = "martin"

    fun applyIfEmpty(server: Server): Server {
        if (server.host.isNotBlank() || server.user.isNotBlank()) {
            return alignResearchHost(server)
        }
        return server.copy(host = HOST, user = USER)
    }

    fun alignResearchHost(server: Server): Server {
        val s = server.trimmed()
        if (s.host != HOST) return s
        if (s.user.isNotBlank() && s.user != USER) return s
        return s.copy(user = if (s.user.isBlank()) USER else s.user)
    }

    fun labPreset(): Server = Server(
        host = HOST,
        user = USER,
        port = "22",
        path = "idrive-lab/dist/basic.theme",
    )
}