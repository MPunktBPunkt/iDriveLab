package lab.idrive.basic.navi

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Robolectric tests swap the MapLibre view for a lightweight stub. */
internal object NaviMapViewTesting {
    var content: (@Composable (Modifier) -> Unit)? = null
}