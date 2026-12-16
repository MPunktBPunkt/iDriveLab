package lab.idrive.basic

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.lifecycle.compose.collectAsStateWithLifecycle

class MainActivity : ComponentActivity() {
    private val model by viewModels<BasicViewModel>()
    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (it.values.all { granted -> granted }) keepConnected() else showPermissionHint()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BasicScreen(
                model.dashboard.collectAsStateWithLifecycle().value,
                retry = model::retry,
                toggleBackground = ::toggleBackground
            )
        }
    }

    override fun onStart() {
        super.onStart()
        // Bind alone can be deferred on some OEM builds; starting keeps the tunnel loop alive.
        startService(Intent(this, CarService::class.java))
        model.bind(applicationContext)
    }

    override fun onStop() {
        if (!isChangingConfigurations) model.unbind()
        super.onStop()
    }

    private fun toggleBackground() {
        if (model.dashboard.value.background) {
            model.endBackground()
            return
        }
        val missing = buildList {
            if (Build.VERSION.SDK_INT >= 31) add(Manifest.permission.BLUETOOTH_CONNECT)
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        }.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) keepConnected() else permissions.launch(missing.toTypedArray())
    }

    private fun keepConnected() {
        if (!model.dashboard.value.authenticated) return
        try {
            startForegroundService(Intent(this, CarService::class.java))
        } catch (_: IllegalStateException) {
            showPermissionHint()
        } catch (_: SecurityException) {
            showPermissionHint()
        }
    }

    private fun showPermissionHint() {
        Toast.makeText(this, R.string.permission_hint, Toast.LENGTH_LONG).show()
    }
}
