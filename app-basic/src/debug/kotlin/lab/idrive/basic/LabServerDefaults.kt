package lab.idrive.basic

/** Pre-filled research-host SFTP target for debug builds (password optional in ServerStore). */
internal object LabServerDefaults {
    const val HOST = "192.168.178.187"
    const val USER = "martin"
    const val HOST_KEY =
        "ssh-ed25519 AAAAC3NzaC1lZDI1NTE5AAAAIHn/Sknt3oAvoWPuVUcHzOh6kbe2HtI7WYOFpL0s0/4S"

    fun applyIfEmpty(server: Server): Server {
        if (server.host.isNotBlank() || server.user.isNotBlank() || server.hostKey.isNotBlank()) {
            return alignResearchHost(server)
        }
        return server.copy(host = HOST, user = USER, hostKey = HOST_KEY)
    }

    /** Lab host has a single Ed25519 pin; fix stale/wrong keys still in EncryptedSharedPreferences. */
    fun alignResearchHost(server: Server): Server {
        val s = server.trimmed()
        if (s.host != HOST) return s
        if (s.user.isNotBlank() && s.user != USER) return s
        return s.copy(
            user = if (s.user.isBlank()) USER else s.user,
            hostKey = HOST_KEY,
        )
    }

    fun labPreset(): Server = Server(
        host = HOST,
        user = USER,
        hostKey = HOST_KEY,
        port = "22",
        path = "idrive-lab/dist/basic.theme",
    )
}