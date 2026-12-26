package lab.idrive.basic

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import lab.idrive.basic.debug.RhmiDebugLabHostImpl
import lab.idrive.basic.debug.RhmiDebugLabHosts

@Composable
internal fun RhmiDebugLabHostEffect(model: BasicViewModel) {
    val context = LocalContext.current
    DisposableEffect(model) {
        RhmiDebugLabHosts.current = RhmiDebugLabHostImpl(context.applicationContext, model)
        onDispose { RhmiDebugLabHosts.current = null }
    }
}