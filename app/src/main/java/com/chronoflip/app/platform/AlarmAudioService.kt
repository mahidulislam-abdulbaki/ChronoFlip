package com.chronoflip.app.platform

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat

/** Plays the active alarm as an alarm-usage foreground service. */
class AlarmAudioService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var startedAt = 0L
    private var rampDuration = 0L
    private var rampEnabled = false
    private val timeout = Runnable { stopPlayback(); stopSelf() }

    private val ramp = object : Runnable {
        override fun run() {
            val active = player ?: return
            val volume = if (!rampEnabled || rampDuration <= 0L) 1f else {
                val fraction = ((System.currentTimeMillis() - startedAt).toFloat() / rampDuration).coerceIn(0f, 1f)
                0.12f + 0.88f * fraction
            }
            runCatching { active.setVolume(volume, volume) }
            if (volume < 1f) handler.postDelayed(this, 1_000L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopPlayback()
            stopSelf()
            return START_NOT_STICKY
        }
        val label = intent?.getStringExtra(EXTRA_LABEL).orEmpty().ifBlank { "ChronoFlip Alarm" }
        rampEnabled = intent?.getBooleanExtra(EXTRA_CRESCENDO, false) == true
        rampDuration = intent?.getLongExtra(EXTRA_RAMP_MS, 60_000L)?.coerceIn(1_000L, 3_600_000L) ?: 60_000L
        startForeground(NOTIFICATION_ID, buildNotification(label))
        handler.removeCallbacks(timeout)
        handler.postDelayed(timeout, MAX_RING_DURATION_MS)
        startPlayback()
        return START_NOT_STICKY
    }

    private fun buildNotification(label: String): Notification {
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Active alarm", NotificationManager.IMPORTANCE_LOW).apply {
                    setSound(null, null)
                    setShowBadge(false)
                }
            )
        }
        val stop = PendingIntent.getService(
            this, 7219, Intent(this, AlarmAudioService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("ChronoFlip · $label")
            .setContentText("Alarm is ringing")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Dismiss", stop)
            .build()
    }

    private fun startPlayback() {
        releasePlayer()
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: return
        val audio = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        player = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(audio)
                setDataSource(this@AlarmAudioService, uri)
                isLooping = true
                setOnPreparedListener { media ->
                    if (player !== media) return@setOnPreparedListener
                    startedAt = System.currentTimeMillis()
                    media.setVolume(if (rampEnabled) 0.12f else 1f, if (rampEnabled) 0.12f else 1f)
                    media.start()
                    handler.removeCallbacks(ramp)
                    if (rampEnabled) handler.post(ramp)
                }
                setOnErrorListener { _, _, _ -> stopPlayback(); stopSelf(); true }
                prepareAsync()
            }
        }.getOrNull()
        if (player == null) stopSelf()
    }

    private fun releasePlayer() {
        handler.removeCallbacks(ramp)
        player?.let { media ->
            runCatching { if (media.isPlaying) media.stop() }
            runCatching { media.reset() }
            runCatching { media.release() }
        }
        player = null
    }

    private fun stopPlayback() {
        handler.removeCallbacks(timeout)
        releasePlayer()
        if (Build.VERSION.SDK_INT >= 24) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    override fun onDestroy() {
        stopPlayback()
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.chronoflip.app.action.STOP_ALARM_AUDIO"
        const val EXTRA_LABEL = "alarm_audio_label"
        const val EXTRA_CRESCENDO = "alarm_audio_crescendo"
        const val EXTRA_RAMP_MS = "alarm_audio_ramp_ms"
        const val CHANNEL_ID = "chronoflip_active_alarm"
        const val NOTIFICATION_ID = 7218
        const val MAX_RING_DURATION_MS = 10 * 60 * 1_000L

        fun start(context: Context, label: String, crescendo: Boolean, rampMs: Long) {
            val intent = Intent(context, AlarmAudioService::class.java)
                .putExtra(EXTRA_LABEL, label)
                .putExtra(EXTRA_CRESCENDO, crescendo)
                .putExtra(EXTRA_RAMP_MS, rampMs)
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent) else context.startService(intent)
        }
    }
}
