package com.chronoflip.app.phase3

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlin.random.Random

/** Locally generated white-noise ambience. No microphone, network, or audio files are used. */
class AmbientSoundService : Service() {
    private var track: AudioTrack? = null
    @Volatile private var running = false
    private var audioThread: Thread? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopPlayback()
            stopSelf()
            return START_NOT_STICKY
        }
        createChannel()
        startForeground(NOTIFICATION_ID, notification())
        if (!running) startPlayback()
        return START_NOT_STICKY
    }

    private fun startPlayback() {
        val sampleRate = 22_050
        val minBytes = AudioTrack.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minBytes <= 0) { stopSelf(); return }
        val buffer = ShortArray((minBytes / 2).coerceAtLeast(1024))
        val audio = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(sampleRate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setBufferSizeInBytes(buffer.size * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        track = audio
        running = true
        audio.play()
        audioThread = Thread {
            val random = Random.Default
            while (running && !Thread.currentThread().isInterrupted) {
                for (i in buffer.indices) buffer[i] = random.nextInt(-1800, 1801).toShort()
                val written = audio.write(buffer, 0, buffer.size)
                if (written < 0) break
            }
        }.apply { name = "ChronoFlip-AmbientAudio"; start() }
    }

    private fun stopPlayback() {
        running = false
        audioThread?.interrupt()
        audioThread?.join(500)
        audioThread = null
        track?.runCatching { pause(); flush(); stop(); release() }
        track = null
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Ambient sound", NotificationManager.IMPORTANCE_LOW))
        }
    }

    private fun notification(): Notification {
        val stopIntent = PendingIntent.getService(this, 1, Intent(this, AmbientSoundService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
            .setContentTitle("ChronoFlip ambient sound")
            .setContentText("White noise is playing on this device")
            .setOngoing(true)
            .addAction(android.R.drawable.ic_media_pause, "Stop", stopIntent)
            .build()
    }

    override fun onDestroy() { stopPlayback(); super.onDestroy() }

    companion object {
        const val ACTION_STOP = "com.chronoflip.app.phase3.AMBIENT_STOP"
        private const val CHANNEL_ID = "chronoflip_ambient"
        private const val NOTIFICATION_ID = 3107
    }
}
