package com.chronoflip.app.platform

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.chronoflip.app.TimerReceiver

object TimerScheduler {
    private const val REQUEST_CODE = 8801
    fun schedule(context: Context, endAtEpochMs: Long) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = PendingIntent.getBroadcast(context, REQUEST_CODE, Intent(context, TimerReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        try {
            if (Build.VERSION.SDK_INT >= 23) manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endAtEpochMs, pending)
            else manager.setExact(AlarmManager.RTC_WAKEUP, endAtEpochMs, pending)
        } catch (_: SecurityException) {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endAtEpochMs, pending)
        }
    }
    fun cancel(context: Context) {
        val pending = PendingIntent.getBroadcast(context, REQUEST_CODE, Intent(context, TimerReceiver::class.java), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
        if (pending != null) (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pending)
    }
}
