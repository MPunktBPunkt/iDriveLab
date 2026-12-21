package lab.idrive.basic

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri

@Suppress("UNUSED_PARAMETER")
internal fun initialAccent(context: Context) = Accent.ICE

@Composable
@Suppress("UNUSED_PARAMETER")
internal fun UpdatePanel(dashboard: Dashboard, menu: MenuTab, onAccent: (Accent) -> Unit) {
    val context = LocalContext.current
    Button(onClick = {
        val uri = "https://play.google.com/store/apps/details?id=${context.packageName}".toUri()
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, R.string.play_unavailable, Toast.LENGTH_LONG).show()
        }
    }) {
        Text(stringResource(R.string.play_update))
    }
}
