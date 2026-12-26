package lab.idrive.basic

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

@Composable
fun FullScreenTabBody(
    dashboard: Dashboard,
    menu: MenuTab,
    onSend: suspend (FullScreenImageRequest) -> FullScreenSendResult,
) {
    Text(stringResource(R.string.fullscreen_debug_only))
}