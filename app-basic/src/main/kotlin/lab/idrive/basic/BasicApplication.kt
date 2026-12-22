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

    internal val menuLaunch by lazy { consumeMenuLaunch(cacheDir.resolve("rhmi-reference"), BuildConfig.DEBUG) }

    internal val fieldJournal by lazy { FieldJournal(filesDir.resolve("field-runs")) }

    internal val multimediaReference by lazy {
        if (BuildConfig.DEBUG) multimediaReferenceProfile(this, menuLaunch) else null
    }

    override val sasAuthEvents: SharedFlow<SasAuthEvent> get() = sas.authEvents

    override suspend fun authenticate(tunnel: Socket): Boolean = sas.authenticate(tunnel)
}