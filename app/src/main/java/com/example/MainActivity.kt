package com.example

import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.server.LocalProviderServerManager
import com.example.ui.navigation.GlassStreamRoot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val isInPipMode = MutableStateFlow(false)
    private var pipReceiverRegistered = false

    private val pipActionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == ACTION_PIP_TOGGLE_PLAY) {
                (application as? GlassStreamApp)?.container?.playerController?.togglePlayPause()
                updatePipParams()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        val app = application as GlassStreamApp
        lifecycleScope.launch(Dispatchers.IO) {
            LocalProviderServerManager.ensureStarted(applicationContext)
        }
        registerPipReceiver()

        // Keep Android PiP params (aspect ratio, play/pause action, auto-enter) synced with live ExoPlayer state
        lifecycleScope.launch {
            app.container.playerController.session.collect {
                updatePipParams()
            }
        }

        setContent {
            val pipActive by isInPipMode.collectAsStateWithLifecycle()
            GlassStreamRoot(
                container = app.container,
                isInPipMode = pipActive,
                onRequestPip = { enterPipModeIfSupported() }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        if (!LocalProviderServerManager.status.value.running) {
            lifecycleScope.launch(Dispatchers.IO) {
                LocalProviderServerManager.ensureStarted(applicationContext)
            }
        }
        updatePipParams()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val session = (application as? GlassStreamApp)?.container?.playerController?.session?.value
        if (session != null && session.hasActiveMedia && session.isPlaying && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            enterPipModeIfSupported()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipMode.value = isInPictureInPictureMode
    }

    override fun onDestroy() {
        if (pipReceiverRegistered) {
            runCatching { unregisterReceiver(pipActionReceiver) }
            pipReceiverRegistered = false
        }
        super.onDestroy()
    }

    private fun registerPipReceiver() {
        if (pipReceiverRegistered || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val filter = IntentFilter(ACTION_PIP_TOGGLE_PLAY)
        ContextCompat.registerReceiver(
            this,
            pipActionReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        pipReceiverRegistered = true
    }

    private fun supportsPip(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    }

    private fun buildPipParams(): PictureInPictureParams? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        val session = (application as? GlassStreamApp)?.container?.playerController?.session?.value
        val rawAspect = if (session != null && session.actualVideoWidth > 0 && session.actualVideoHeight > 0) {
            session.actualVideoWidth.toFloat() / session.actualVideoHeight.toFloat()
        } else {
            16f / 9f
        }
        val clamped = rawAspect.coerceIn(1.2f, 2.39f)
        val rational = Rational((clamped * 100).toInt(), 100)

        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(rational)

        if (session != null && session.hasActiveMedia) {
            val isPlaying = session.isPlaying
            val pendingIntent = PendingIntent.getBroadcast(
                this,
                REQUEST_CODE_PIP_PLAY,
                Intent(ACTION_PIP_TOGGLE_PLAY).setPackage(packageName),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val iconRes = if (isPlaying) {
                android.R.drawable.ic_media_pause
            } else {
                android.R.drawable.ic_media_play
            }
            val label = if (isPlaying) "Pause" else "Play"
            builder.setActions(
                listOf(
                    RemoteAction(
                        Icon.createWithResource(this, iconRes),
                        label,
                        label,
                        pendingIntent
                    )
                )
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val autoEnter = session != null && session.hasActiveMedia && session.isPlaying
            builder.setAutoEnterEnabled(autoEnter)
            builder.setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    private fun updatePipParams() {
        if (!supportsPip() || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val params = buildPipParams() ?: return
        runCatching { setPictureInPictureParams(params) }
    }

    fun enterPipModeIfSupported(): Boolean {
        if (!supportsPip() || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val session = (application as? GlassStreamApp)?.container?.playerController?.session?.value
        if (session == null || !session.hasActiveMedia) return false
        val params = buildPipParams() ?: return false
        return runCatching { enterPictureInPictureMode(params) }.getOrDefault(false)
    }

    companion object {
        private const val ACTION_PIP_TOGGLE_PLAY = "com.example.ACTION_PIP_TOGGLE_PLAY"
        private const val REQUEST_CODE_PIP_PLAY = 4012
    }
}
