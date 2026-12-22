package lab.idrive.basic

import android.app.Application
import kotlinx.coroutines.flow.SharedFlow
import lab.idrive.runtime.MyBmwLogin
import lab.idrive.runtime.MyBmwTunnelSas
import lab.idrive.runtime.SasAuthEventsProvider
import lab.idrive.security.SasAuthEvent
import java.net.Socket

class BasicApplication : Application(), MyBmwLogin, SasAuthEventsProvider {
    private val sas by lazy { MyBmwTunnelSas(this) }

    // The lab helper arms exactly one process. Never persist simulator routing in user preferences.
    internal val simulatorOnly by lazy { BuildConfig.DEBUG && cacheDir.resolve("rhmi-reference/launch").delete() }

    internal val multimediaReference by lazy {
        if (BuildConfig.DEBUG) multimediaReferenceProfile(this, simulatorOnly) else null
    }

    override val sasAuthEvents: SharedFlow<SasAuthEvent> get() = sas.authEvents

    override suspend fun authenticate(tunnel: Socket): Boolean = sas.authenticate(tunnel)
}