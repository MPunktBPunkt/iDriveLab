package lab.idrive.demo

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Binder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import lab.idrive.domain.CounterRate
import lab.idrive.feature.cds.CarTelemetry
import lab.idrive.feature.cds.withCdsEvent
import lab.idrive.runtime.ConnectionState
import lab.idrive.runtime.IdriveConnection

class DemoConnectionService : Service() {
    private val scope = MainScope()
    private val attempts = MutableStateFlow(0)
    private val consumptionRate = CounterRate()
    private val connection by lazy {
        IdriveConnection(applicationContext, DEMO_CDS_PROPERTIES)
    }
    private val telemetryDisplay = MutableStateFlow(CarTelemetry())

    val state get() = connection.state
    val telemetry: StateFlow<CarTelemetry> = telemetryDisplay.asStateFlow()

    inner class LocalBinder : Binder() {
        val service get() = this@DemoConnectionService
    }

    override fun onBind(intent: Intent) = LocalBinder()

    override fun onCreate() {
        super.onCreate()
        updateForegroundNotification(state.value)
        scope.launch {
            attempts.collectLatest { connection.run() }
        }
        scope.launch {
            state.collect { status ->
                runCatching { updateForegroundNotification(status) }
            }
        }
        scope.launch {
            connection.cdsEvents.collect { event ->
                val now = System.currentTimeMillis()
                telemetryDisplay.value = telemetryDisplay.value.withCdsEvent(event, consumptionRate, now)
            }
        }
    }

    fun retry() {
        if (state.value == ConnectionState.ERROR) attempts.update { it + 1 }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun updateForegroundNotification(status: ConnectionState) {
        val channel = NotificationChannel(
            CHANNEL,
            getString(R.string.connection),
            NotificationManager.IMPORTANCE_LOW,
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(statusLabel(status)))
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        startForeground(1, notification)
    }

    private fun statusLabel(status: ConnectionState): Int = when (status) {
        ConnectionState.WAITING_MYBMW -> R.string.wait_mybmw
        ConnectionState.WAITING_CAR -> R.string.wait_car
        ConnectionState.CONNECTING -> R.string.connecting
        ConnectionState.CONNECTED -> R.string.connected
        ConnectionState.AUTHENTICATED -> R.string.authenticated
        ConnectionState.ERROR -> R.string.failed
    }

    private companion object {
        const val CHANNEL = "demo_connection"
    }
}