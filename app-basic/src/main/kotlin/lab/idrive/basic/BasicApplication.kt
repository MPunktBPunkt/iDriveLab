package lab.idrive.basic

import android.app.Application
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asStateFlow
import lab.idrive.runtime.MyBmwLogin
import lab.idrive.runtime.MyBmwTunnelSas
import lab.idrive.runtime.SasAuthEventsProvider
import lab.idrive.security.SasAuthEvent
import java.net.Socket

class BasicApplication : Application(), MyBmwLogin, SasAuthEventsProvider {
    private val sas by lazy { MyBmwTunnelSas(this) }

    internal val processLaunch by lazy { consumeMenuLaunch(cacheDir.resolve("rhmi-reference"), BuildConfig.DEBUG) }
    private val activeLaunch by lazy { MutableStateFlow(processLaunch) }
    internal val launchState by lazy { activeLaunch.asStateFlow() }
    internal val menuLaunch get() = activeLaunch.value
    internal val phoneField get() = processLaunch == MenuLaunch.NORMAL && menuLaunch == MenuLaunch.F20

    internal fun togglePhoneField() {
        check(BuildConfig.DEBUG && processLaunch == MenuLaunch.NORMAL)
        activeLaunch.value = if (phoneField) MenuLaunch.NORMAL else MenuLaunch.F20
    }

    /** Phone installs: BASIC_LAB profiles need `launch=F20` without manual toggle. */
    internal fun ensurePhoneFieldForBasicLab() {
        if (!BuildConfig.DEBUG) return
        if (processLaunch != MenuLaunch.NORMAL) return
        if (menuLaunch == MenuLaunch.F20) return
        activeLaunch.value = MenuLaunch.F20
    }

    internal val fieldJournal by lazy { FieldJournal(filesDir.resolve("field-runs")) }

    internal val rhmiDebug: RhmiDebugBridge by lazy { rhmiDebugBridge(this) }

    internal val multimediaReference by lazy {
        if (BuildConfig.DEBUG) multimediaReferenceProfile(this, processLaunch) else null
    }

    override val sasAuthEvents: SharedFlow<SasAuthEvent> get() = sas.authEvents

    override suspend fun authenticate(tunnel: Socket): Boolean = sas.authenticate(tunnel)
}