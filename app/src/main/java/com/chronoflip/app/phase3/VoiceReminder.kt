package com.chronoflip.app.phase3

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import java.util.Calendar
import java.util.Locale

/** Daily, user-scheduled spoken reminder. No microphone permission or recording is used. */
object VoiceReminder {
    private const val REQUEST_CODE = 7319
    private const val PREF_ENABLED = "p3_voice_enabled"
    private const val PREF_HOUR = "p3_voice_hour"
    private const val PREF_MINUTE = "p3_voice_minute"
    private const val PREF_TEXT = "p3_voice_text"

    fun schedule(context: Context, hour: Int, minute: Int, text: String) {
        require(hour in 0..23 && minute in 0..59)
        val message = text.trim().take(160).ifBlank { "সময় হয়েছে। একটু বিরতি নিন।" }
        context.getSharedPreferences("chronoflip", Context.MODE_PRIVATE).edit()
            .putBoolean(PREF_ENABLED, true).putInt(PREF_HOUR, hour).putInt(PREF_MINUTE, minute)
            .putString(PREF_TEXT, message).apply()
        scheduleNext(context, hour, minute)
    }

    fun cancel(context: Context) {
        context.getSharedPreferences("chronoflip", Context.MODE_PRIVATE).edit().putBoolean(PREF_ENABLED, false).apply()
        val intent = Intent(context, VoiceReminderReceiver::class.java)
        val pending = PendingIntent.getBroadcast(context, REQUEST_CODE, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pending)
    }

    fun restoreIfEnabled(context: Context) {
        val prefs = context.getSharedPreferences("chronoflip", Context.MODE_PRIVATE)
        if (prefs.getBoolean(PREF_ENABLED, false)) scheduleNext(context, prefs.getInt(PREF_HOUR, 9), prefs.getInt(PREF_MINUTE, 0))
    }

    internal fun speakAndReschedule(context: Context, finish: () -> Unit) {
        val prefs = context.getSharedPreferences("chronoflip", Context.MODE_PRIVATE)
        if (!prefs.getBoolean(PREF_ENABLED, false)) { finish(); return }
        scheduleNext(context, prefs.getInt(PREF_HOUR, 9), prefs.getInt(PREF_MINUTE, 0))
        val message = prefs.getString(PREF_TEXT, "সময় হয়েছে। একটু বিরতি নিন।") ?: "সময় হয়েছে। একটু বিরতি নিন।"
        var tts: TextToSpeech? = null
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                val engine = tts
                if (status != TextToSpeech.SUCCESS || engine == null) { engine?.shutdown(); finish(); return@TextToSpeech }
                val locale = Locale.getDefault()
                val languageResult = engine.setLanguage(locale)
                if (languageResult == TextToSpeech.LANG_MISSING_DATA || languageResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(Locale.US)
                }
                engine.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit
                    override fun onDone(utteranceId: String?) { engine.shutdown(); finish() }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) { engine.shutdown(); finish() }
                })
                engine.speak(message, TextToSpeech.QUEUE_FLUSH, null, "chronoflip_voice_reminder")
            }
        } catch (_: Exception) { tts?.shutdown(); finish() }
    }

    private fun scheduleNext(context: Context, hour: Int, minute: Int) {
        val now = Calendar.getInstance()
        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, minute); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis) add(Calendar.DAY_OF_YEAR, 1)
        }
        val intent = Intent(context, VoiceReminderReceiver::class.java)
        val pending = PendingIntent.getBroadcast(context, REQUEST_CODE, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.timeInMillis, pending)
    }
}

class VoiceReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        VoiceReminder.speakAndReschedule(context) { pending.finish() }
    }
}
