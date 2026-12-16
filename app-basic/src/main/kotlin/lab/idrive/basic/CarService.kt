package lab.idrive.basic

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
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import lab.idrive.runtime.BasicConnection
import lab.idrive.runtime.CarTelemetry
import lab.idrive.runtime.ConnectionState
import kotlinx.coroutines.flow.StateFlow

class CarService : Service() {
    private val scope = MainScope()
    private val attempts = MutableStateFlow(0)
    private val connection by lazy { BasicConnection(applicationContext) }
    private val continuing = MutableStateFlow(false)
    val background = continuing.asStateFlow()
    val state get() = connection.state
    val telemetry: StateFlow<CarTelemetry> get() = connection.telemetry

    inner class LocalBinder : Binder() {
        val service get() = this@CarService
    }

    override fun onBind(intent: Intent) = LocalBinder()

    override fun onCreate() {
        super.onCreate()
        scope.launch {
            attempts.collectLatest { connection.run() }
        }
        scope.launch {
            state.collect { status ->
                if (continuing.value && status != ConnectionState.AUTHENTICATED) endBackground()
            }
        }
    }

    fun retry() {
        if (state.value == ConnectionState.ERROR) attempts.update { it + 1 }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP) {
            endBackground()
        } else {
            try {
                showNotification()
                continuing.value = true
                if (state.value != ConnectionState.AUTHENTICATED) endBackground()
            } catch (_: SecurityException) {
                endBackground()
            }
        }
        return START_NOT_STICKY
    }

    private fun showNotification() {
        val channel = NotificationChannel(
            CHANNEL,
            getString(R.string.connection),
            NotificationManager.IMPORTANCE_LOW
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val stop = PendingIntent.getService(this, 1, Intent(this, CarService::class.java).setAction(STOP), flags)
        val open = PendingIntent.getActivity(this, 2, Intent(this, MainActivity::class.java), flags)
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_signal)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.keep_connection))
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(0, getString(R.string.end_background), stop)
            .build()
        startForeground(1, notification)
    }

    fun endBackground() {
        continuing.value = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val CHANNEL = "connection"
        const val STOP = "lab.idrive.basic.STOP"
    }
}
