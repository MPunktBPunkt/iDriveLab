package lab.idrive.console.lab

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import lab.idrive.console.MainActivity

/**
 * Headless entry for `adb shell am start -a lab.idrive.console.action.*`.
 * Brings [MainActivity] forward when the process has no bound [LabCommands] yet.
 */
class LabCommandActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val cmd = LabCommandActions.fromIntentAction(intent?.action)
            ?: intent.getStringExtra(EXTRA_CMD)?.trim()?.takeIf { it.isNotBlank() }
        if (cmd == null) {
            finish()
            return
        }
        val host = intent.getStringExtra(EXTRA_HOST)
        val port = if (intent.hasExtra(EXTRA_PORT)) intent.getIntExtra(EXTRA_PORT, 0) else null
        val brand = intent.getStringExtra(EXTRA_BRAND)
        val executed = LabCommandBridge.dispatch(this, cmd, host, port, brand)
        if (!executed) {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            )
        }
        finish()
    }

    companion object {
        const val EXTRA_CMD = "cmd"
        const val EXTRA_HOST = "host"
        const val EXTRA_PORT = "port"
        const val EXTRA_BRAND = "brand"
    }
}