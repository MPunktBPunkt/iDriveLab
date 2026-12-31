package lab.idrive.basic

import androidx.compose.runtime.Composable
import lab.idrive.feature.rhmi.HuMenuState

@Composable
internal fun FullScreenDiagFooter(dashboard: Dashboard, menu: MenuTab, mirror: HuMenuState) {
    DiagSendButton(dashboard, menu, mirror = mirror)
}