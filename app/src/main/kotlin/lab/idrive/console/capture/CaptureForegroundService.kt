package lab.idrive.console.capture

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import lab.idrive.console.R

/**
 * Keeps the process in the foreground while a capture is running.
 * The socket stays in the view model. Swiping the app away still ends the capture.
 */
class CaptureForegroundService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(CHANNEL, "Aufnahme", NotificationManager.IMPORTANCE_LOW)
        manager.createNotificationChannel(channel)
        val notification = Notification.Builder(this, CHANNEL)
            .setContentTitle("iDriveLab")
            .setContentText("Bluetooth-Aufnahme läuft")
            .setSmallIcon(R.drawable.ic_launcher)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        return START_NOT_STICKY
    }

    companion object {
        private const val CHANNEL = "capture"
        private const val NOTIFICATION_ID = 7

        fun start(context: Context) {
            startSafely(context)
        }

        /** Returns false when Android blocks FGS (app in background on API 31+). */
        fun startSafely(context: Context): Boolean {
            return try {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, CaptureForegroundService::class.java),
                )
                true
            } catch (error: Exception) {
                android.util.Log.w("CaptureForegroundService", "start blocked: ${error.message}")
                false
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, CaptureForegroundService::class.java))
        }
    }
}
