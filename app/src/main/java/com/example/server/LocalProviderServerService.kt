package com.example.server

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R

class LocalProviderServerService : Service() {

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                LocalProviderServerManager.stopServerInProcess()
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_RESTART -> {
                LocalProviderServerManager.stopServerInProcess()
                LocalProviderServerManager.startServerInProcess(this)
                promoteToForeground()
                return START_STICKY
            }
            ACTION_START, null -> {
                LocalProviderServerManager.startServerInProcess(this)
                promoteToForeground()
                return START_STICKY
            }
            else -> {
                LocalProviderServerManager.startServerInProcess(this)
                promoteToForeground()
                return START_STICKY
            }
        }
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        // Android 15+ dataSync FGS time limit: stop foreground cleanly without killing the in-process server
        Log.i(TAG, "Foreground service timeout reached; stopping foreground notification gracefully.")
        stopForegroundCompat()
        stopSelf(startId)
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        scheduleGentleRestart()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun promoteToForeground() {
        val status = LocalProviderServerManager.status.value
        val notification = buildNotification(status)
        try {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            } else {
                0
            }
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to enter foreground safely: ${e.message}")
        }
    }

    private fun stopForegroundCompat() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing != null) return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "GlassStream Local Server",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps the built-in local CB Providers server active on this device."
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(status: LocalServerStatus): Notification {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            REQ_CODE_OPEN_APP,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentText = if (status.running) {
            "${status.providerCount} providers active on ${status.baseUrl}"
        } else {
            "Starting local provider server..."
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_local_server)
            .setContentTitle("GlassStream Local Server")
            .setContentText(contentText)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(contentPendingIntent)
            .build()
    }

    private fun scheduleGentleRestart() {
        runCatching {
            val alarmManager = getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val restartIntent = Intent(this, ServerBootReceiver.KeepAliveReceiver::class.java).apply {
                action = ServerBootReceiver.ACTION_KEEP_ALIVE
            }
            val pendingIntent = PendingIntent.getBroadcast(
                this,
                REQ_CODE_RESTART_ALARM,
                restartIntent,
                PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE
            )
            val triggerAt = SystemClock.elapsedRealtime() + TASK_REMOVED_RESTART_DELAY_MS
            alarmManager.set(AlarmManager.ELAPSED_REALTIME, triggerAt, pendingIntent)
        }.onFailure { err ->
            Log.w(TAG, "Unable to schedule gentle server restart: ${err.message}")
        }
    }

    companion object {
        private const val TAG = "LocalProviderService"
        private const val CHANNEL_ID = "local_provider_server_channel"
        private const val NOTIFICATION_ID = 17890
        private const val REQ_CODE_OPEN_APP = 17891
        private const val REQ_CODE_RESTART_ALARM = 17892
        private const val TASK_REMOVED_RESTART_DELAY_MS = 2_000L

        const val ACTION_START = "com.example.server.ACTION_START"
        const val ACTION_RESTART = "com.example.server.ACTION_RESTART"
        const val ACTION_STOP = "com.example.server.ACTION_STOP"
    }
}
