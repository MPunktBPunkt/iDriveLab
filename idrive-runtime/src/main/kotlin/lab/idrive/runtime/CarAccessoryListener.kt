package lab.idrive.runtime

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Listens for BMW Connected / myBMW car accessory announcements
 * (same contract as IDriveConnectKit and iDriveLab tunnel auto-connect).
 */
class CarAccessoryListener(private val context: Context) {
    data class Announcement(
        val brand: String,
        val host: String,
        val port: Int,
        val instanceId: Int,
    )

    private val _announcement = MutableStateFlow<Announcement?>(null)
    val announcement: StateFlow<Announcement?> = _announcement.asStateFlow()

    private var registered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            intent ?: return
            when (intent.action) {
                INTENT_ATTACHED, INTENT_ADDON_CONNECTION -> {
                    val brand = intent.getStringExtra("EXTRA_BRAND") ?: return
                    val host = intent.getStringExtra("EXTRA_HOST") ?: return
                    val port = intent.getIntExtra("EXTRA_PORT", -1)
                    val instanceId = intent.getIntExtra("EXTRA_INSTANCE_ID", -1)
                    if (port < 1 || instanceId < 0) {
                        return
                    }
                    Log.i(TAG, "Car accessory attached: $brand $instanceId@$host:$port")
                    _announcement.value = Announcement(brand, host, port, instanceId)
                    ConnectionDiagLog.event(
                        "tunnel",
                        "accessory",
                        mapOf(
                            "host" to host,
                            "port" to port.toString(),
                            "brand" to brand,
                        ),
                    )
                }
                INTENT_DETACHED -> {
                    Log.i(TAG, "Car accessory detached")
                    _announcement.value = null
                    ConnectionDiagLog.event("tunnel", "accessory_detached")
                }
            }
        }
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    fun start() {
        if (registered) {
            return
        }
        val filter = IntentFilter(INTENT_ATTACHED).apply {
            addAction(INTENT_DETACHED)
            addAction(INTENT_ADDON_CONNECTION)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        } else {
            context.registerReceiver(receiver, filter)
        }
        registered = true
    }

    fun stop() {
        if (!registered) {
            return
        }
        runCatching { context.unregisterReceiver(receiver) }
        registered = false
    }

    companion object {
        private const val TAG = "CarAccessoryListen"
        const val INTENT_ATTACHED = "com.bmwgroup.connected.accessory.ACTION_CAR_ACCESSORY_ATTACHED"
        const val INTENT_DETACHED = "com.bmwgroup.connected.accessory.ACTION_CAR_ACCESSORY_DETACHED"
        const val INTENT_ADDON_CONNECTION = "io.bimmergestalt.carconnection.service"
    }
}