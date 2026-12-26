package com.example.server

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Restarts the embedded local provider server after device boot or app update.
 */
class ServerBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            LocalProviderServerManager.ensureStarted(context.applicationContext)
        }
    }

    /**
     * Internal non-exported receiver invoked by the service's gentle AlarmManager keep-alive.
     */
    class KeepAliveReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            if (intent?.action == ACTION_KEEP_ALIVE) {
                LocalProviderServerManager.ensureStarted(context.applicationContext)
            }
        }
    }

    companion object {
        const val ACTION_KEEP_ALIVE = "com.example.server.ACTION_KEEP_ALIVE"
    }
}
