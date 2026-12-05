package com.chronoflip.app.platform

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.chronoflip.app.AlarmReceiver
import com.chronoflip.app.data.AlarmEntity

object AlarmScheduler {
    fun schedule(context: Context, alarm: AlarmEntity): Boolean {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AlarmReceiver::class.java).putExtra("alarm_id", alarm.id).putExtra("alarm_label", alarm.label)
        val pending = PendingIntent.getBroadcast(context, alarm.id.toInt(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return try {
            if (Build.VERSION.SDK_INT >= 31 && !manager.canScheduleExactAlarms()) {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, alarm.triggerAtEpochMs, pending)
                false
            } else if (Build.VERSION.SDK_INT >= 23) {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, alarm.triggerAtEpochMs, pending)
                true
            } else {
                manager.setExact(AlarmManager.RTC_WAKEUP, alarm.triggerAtEpochMs, pending)
                true
            }
        } catch (_: SecurityException) {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, alarm.triggerAtEpochMs, pending)
            false
        }
    }

    fun cancel(context: Context, alarmId: Long) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        listOf(alarmId.toInt(), (10000L + alarmId).toInt(), (20000L + alarmId).toInt()).forEach { requestCode ->
            val pending = PendingIntent.getBroadcast(context, requestCode, Intent(context, AlarmReceiver::class.java), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
            if (pending != null) {
                manager.cancel(pending)
                pending.cancel()
            }
        }
    }
}
