package lab.idrive.basic

/** Pre-filled research-host SFTP target for debug builds (password optional in ServerStore). */
internal object LabServerDefaults {
    const val HOST = "192.168.178.187"
    const val USER = "martin"
    const val HOST_KEY =
        "ssh-ed25519 AAAAC3NzaC1lZDI1NTE5AAAAIHn/Sknt3oAvoWPuVUcHzOh6kbe2HtI7WYOFpL0s0/4S"

    fun applyIfEmpty(server: Server): Server {
        if (server.host.isNotBlank() || server.user.isNotBlank() || server.hostKey.isNotBlank()) {
            return server
        }
        return server.copy(host = HOST, user = USER, hostKey = HOST_KEY)
    }
}