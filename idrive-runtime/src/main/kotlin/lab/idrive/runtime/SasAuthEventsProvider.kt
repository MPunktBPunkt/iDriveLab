package lab.idrive.runtime

import kotlinx.coroutines.flow.SharedFlow
import lab.idrive.security.SasAuthEvent

/** Application exposes SAS progress when [MyBmwTunnelSas] handles login. */
interface SasAuthEventsProvider {
    val sasAuthEvents: SharedFlow<SasAuthEvent>
}