package com.chronoflip.app

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.runBlocking
import com.chronoflip.app.data.ChronoDatabase
import com.chronoflip.app.data.ClockPreferences
import com.chronoflip.app.data.AlarmEntity
import com.chronoflip.app.data.TimerRecordEntity
import com.chronoflip.app.platform.AlarmScheduler
import com.chronoflip.app.platform.TimerScheduler
import com.chronoflip.app.data.WorldClockEntity
import com.chronoflip.app.data.PomodoroSessionEntity
import com.chronoflip.app.phase2.FocusPhase
import com.chronoflip.app.phase2.FocusAction
import com.chronoflip.app.phase2.PomodoroConfig
import com.chronoflip.app.phase2.PomodoroMachine
import com.chronoflip.app.phase2.PomodoroState
import com.chronoflip.app.phase3.FocusRecord
import com.chronoflip.app.phase3.FocusStatsAggregator
import com.chronoflip.app.phase3.StatsPeriod
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

private val Ink = Color(0xFF10131B)
private val Panel = Color(0xFF202633)
private val Accent = Color(0xFF9EE7D8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        createAlarmChannel()
        setContent { ChronoFlipApp() }
    }
    private fun createAlarmChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel("chronoflip_alarm", "ঘড়ির অ্যালার্ম", NotificationManager.IMPORTANCE_HIGH).apply { enableVibration(true) }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val alarmId = intent?.getLongExtra("alarm_id", -1L) ?: -1L
        val label = intent?.getStringExtra("alarm_label") ?: "আপনার নির্ধারিত সময় হয়েছে"
        if (alarmId >= 0 && intent?.getBooleanExtra("snooze_request", false) != true && intent?.getBooleanExtra("snooze", false) != true) {
            val skipped = runBlocking {
                val dao = ChronoDatabase.get(context).chronoDao()
                val alarm = dao.alarm(alarmId)
                if (alarm?.skipNext == true) {
                    if (alarm.repeatDaysMask != 0) {
                        val next = com.chronoflip.app.domain.AlarmTimeMath.nextOccurrence(alarm.hour, alarm.minute, alarm.repeatDaysMask, System.currentTimeMillis())
                        val updated = alarm.copy(triggerAtEpochMs = next, skipNext = false)
                        dao.upsertAlarm(updated); AlarmScheduler.schedule(context, updated)
                    } else dao.disableAlarm(alarmId)
                    true
                } else false
            }
            if (skipped) return
        }
        val nm = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel("chronoflip_alarm", "ChronoFlip অ্যালার্ম", NotificationManager.IMPORTANCE_HIGH).apply { enableVibration(true) })
        if (intent?.getBooleanExtra("snooze_request", false) == true) {
            // Stop the current audio before scheduling the five-minute snooze.
            runCatching { context.stopService(Intent(context, com.chronoflip.app.platform.AlarmAudioService::class.java)) }
            val label = intent.getStringExtra("alarm_label") ?: "ChronoFlip Alarm"
            val pending = PendingIntent.getBroadcast(context, (20000L + alarmId).toInt(), Intent(context, AlarmReceiver::class.java)
                .putExtra("snooze", true).putExtra("alarm_label", label).putExtra("alarm_id", alarmId), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 5 * 60_000L, pending)
            if (alarmId >= 0) NotificationManagerCompat.from(context).cancel(alarmId.toInt())
            return
        }
        if (intent?.getBooleanExtra("snooze", false) == true) {
            val label = intent.getStringExtra("alarm_label") ?: "ChronoFlip Alarm"
            if (alarmId >= 0) {
                val alarmOptions = runBlocking { ChronoDatabase.get(context).chronoDao().alarm(alarmId) }
                if (alarmOptions != null) runCatching {
                    com.chronoflip.app.platform.AlarmAudioService.start(context, label, alarmOptions.crescendoEnabled, alarmOptions.crescendoDurationMs)
                }
            }
            val notification = NotificationCompat.Builder(context, "chronoflip_alarm").setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("ChronoFlip · $label").setContentText("স্নুজ শেষ; আবার সময় হয়েছে")
                .setPriority(NotificationCompat.PRIORITY_HIGH).setAutoCancel(true).build()
            if (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) NotificationManagerCompat.from(context).notify(1002, notification)
            return
        }
        // Read the persisted alarm options and start audible playback independently of notification permission.
        if (alarmId >= 0) {
            val alarmOptions = runBlocking { ChronoDatabase.get(context).chronoDao().alarm(alarmId) }
            if (alarmOptions != null) {
                runCatching {
                    com.chronoflip.app.platform.AlarmAudioService.start(
                        context, label, alarmOptions.crescendoEnabled, alarmOptions.crescendoDurationMs
                    )
                }
            }
        }
        if (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            val snoozeIntent = PendingIntent.getBroadcast(context, (10000L + alarmId).toInt(), Intent(context, AlarmReceiver::class.java)
                .putExtra("snooze_request", true).putExtra("alarm_label", label).putExtra("alarm_id", alarmId), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val dismissAudio = PendingIntent.getService(
                context, 30000 + alarmId.toInt(), Intent(context, com.chronoflip.app.platform.AlarmAudioService::class.java)
                    .setAction(com.chronoflip.app.platform.AlarmAudioService.ACTION_STOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = NotificationCompat.Builder(context, "chronoflip_alarm")
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle("ChronoFlip · $label")
                .setContentText("আপনার নির্ধারিত সময় হয়েছে").setPriority(NotificationCompat.PRIORITY_HIGH)
                .addAction(android.R.drawable.ic_lock_idle_alarm, "৫ মিনিট স্নুজ", snoozeIntent)
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "বন্ধ", dismissAudio)
                .setAutoCancel(false).build()
            NotificationManagerCompat.from(context).notify(if (alarmId >= 0) alarmId.toInt() else 1001, notification)
        }
        if (alarmId >= 0) runBlocking {
            val dao = ChronoDatabase.get(context).chronoDao()
            val alarm = dao.alarm(alarmId)
            if (alarm != null && alarm.repeatDaysMask != 0) {
                val next = com.chronoflip.app.domain.AlarmTimeMath.nextOccurrence(alarm.hour, alarm.minute, alarm.repeatDaysMask, System.currentTimeMillis())
                val updated = alarm.copy(triggerAtEpochMs = next)
                dao.upsertAlarm(updated)
                AlarmScheduler.schedule(context, updated)
            } else dao.disableAlarm(alarmId)
        }
    }
}

object TimerNotification {
    const val CHANNEL_ID = "chronoflip_timer_running"
    const val NOTIFICATION_ID = 8802
    fun show(context: Context, endAtEpochMs: Long) {
        val nm = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel(CHANNEL_ID, "চলমান টাইমার", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
        val pauseIntent = PendingIntent.getBroadcast(context, 8803, Intent(context, TimerActionReceiver::class.java).setAction(TimerActionReceiver.ACTION_PAUSE), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val stopIntent = PendingIntent.getBroadcast(context, 8804, Intent(context, TimerActionReceiver::class.java).setAction(TimerActionReceiver.ACTION_STOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val left = (endAtEpochMs - System.currentTimeMillis()).coerceAtLeast(0L)
        val text = String.format(Locale.US, "%02d:%02d:%02d বাকি", left / 3_600_000, (left / 60_000) % 60, (left / 1_000) % 60)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("ChronoFlip · টাইমার চলছে")
            .setContentText(text)
            .setWhen(endAtEpochMs)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(android.R.drawable.ic_media_pause, "বিরতি", pauseIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "বন্ধ", stopIntent)
            .build()
        if (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) nm.notify(NOTIFICATION_ID, notification)
    }
    fun cancel(context: Context) { context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID) }
}

class TimerActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val prefs = context.getSharedPreferences("chronoflip", Context.MODE_PRIVATE)
        val dao = ChronoDatabase.get(context).chronoDao()
        val pending = goAsync()
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            try {
                when (intent?.action) {
                    ACTION_PAUSE -> {
                        val endAt = prefs.getLong("timer_end", 0L)
                        val remaining = (endAt - System.currentTimeMillis()).coerceAtLeast(0L)
                        TimerScheduler.cancel(context)
                        prefs.edit().putLong("timer_end", 0L).putLong("timer_remaining", remaining).apply()
                        dao.upsertTimer(TimerRecordEntity(durationMs = remaining, pausedRemainingMs = remaining, state = "PAUSED"))
                    }
                    ACTION_STOP -> {
                        TimerScheduler.cancel(context)
                        prefs.edit().putLong("timer_end", 0L).putLong("timer_remaining", 0L).apply()
                        dao.clearTimer()
                    }
                }
                TimerNotification.cancel(context)
            } finally { pending.finish() }
        }
    }
    companion object {
        const val ACTION_PAUSE = "com.chronoflip.app.action.TIMER_PAUSE"
        const val ACTION_STOP = "com.chronoflip.app.action.TIMER_STOP"
    }
}

class TimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        TimerNotification.cancel(context)
        val nm = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel("chronoflip_timer", "ChronoFlip টাইমার", NotificationManager.IMPORTANCE_HIGH))
        if (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            val notification = NotificationCompat.Builder(context, "chronoflip_timer")
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle("ChronoFlip টাইমার শেষ")
                .setContentText("আপনার নির্ধারিত সময় শেষ হয়েছে").setPriority(NotificationCompat.PRIORITY_HIGH).setAutoCancel(true).build()
            NotificationManagerCompat.from(context).notify(8801, notification)
        }
        context.getSharedPreferences("chronoflip", Context.MODE_PRIVATE).edit().putLong("timer_end", 0L).putLong("timer_remaining", 0L).apply()
        kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) { ChronoDatabase.get(context).chronoDao().clearTimer() }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            try {
                val prefs = context.getSharedPreferences("chronoflip", Context.MODE_PRIVATE)
                com.chronoflip.app.phase3.VoiceReminder.restoreIfEnabled(context)
                val timerEnd = prefs.getLong("timer_end", 0L)
                if (timerEnd > System.currentTimeMillis()) { TimerScheduler.schedule(context, timerEnd); TimerNotification.show(context, timerEnd) }
                else if (timerEnd > 0L) TimerReceiver().onReceive(context, Intent())
                val dao = ChronoDatabase.get(context).chronoDao()
                val now = System.currentTimeMillis()
                val wallClockChanged = intent?.action == Intent.ACTION_TIME_CHANGED || intent?.action == Intent.ACTION_TIMEZONE_CHANGED
                dao.activeAlarms().forEach { alarm ->
                    val restored = if (wallClockChanged || (alarm.repeatDaysMask != 0 && alarm.triggerAtEpochMs <= now)) {
                        val next = if (alarm.scheduledDate != null) {
                            com.chronoflip.app.domain.AlarmTimeMath.atDate(alarm.scheduledDate, alarm.hour, alarm.minute)
                        } else {
                            com.chronoflip.app.domain.AlarmTimeMath.nextOccurrence(alarm.hour, alarm.minute, alarm.repeatDaysMask, now)
                        }
                        alarm.copy(triggerAtEpochMs = next)
                    } else alarm
                    if (restored.triggerAtEpochMs > now) {
                        dao.upsertAlarm(restored)
                        AlarmScheduler.schedule(context, restored)
                    } else dao.disableAlarm(alarm.id)
                }
            } finally { pending.finish() }
        }
    }
}

@Composable
private fun ChronoFlipApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("chronoflip", Context.MODE_PRIVATE) }
    val visualPrefs = remember { com.chronoflip.app.phase2.Phase2Preferences(context) }
    var themeId by remember { mutableStateOf(visualPrefs.themeId) }
    var fontId by remember { mutableStateOf(visualPrefs.fontId) }
    val clockPreferences = remember { ClockPreferences(context) }
    val storedSettings by clockPreferences.settings.collectAsState(initial = com.chronoflip.app.data.ClockSettings())
    val scope = rememberCoroutineScope()
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        Toast.makeText(context, if (granted) "নোটিফিকেশন অনুমতি চালু হয়েছে" else "নোটিফিকেশন বন্ধ থাকলে অ্যালার্ম/টাইমারের সতর্কতা দেখা যাবে না", Toast.LENGTH_LONG).show()
    }
    var tab by remember { mutableStateOf("ঘড়ি") }
    val dark = storedSettings.darkTheme
    val palette = when (themeId) {
        "paper_light" -> Triple(Color(0xFF8A4B2A), Color(0xFFF5EBDD), Color(0xFFFFF9F0))
        "midnight" -> Triple(Color(0xFFB6A0FF), Color(0xFF090B16), Color(0xFF171A2B))
        else -> Triple(Accent, Ink, Panel)
    }
    val selectedFontFamily = when (fontId) {
        "serif" -> FontFamily.Serif
        "monospace" -> FontFamily.Monospace
        else -> FontFamily.Default
    }
    val baseTypography = Typography()
    val appTypography = baseTypography.copy(
        displayLarge = baseTypography.displayLarge.copy(fontFamily = selectedFontFamily),
        displayMedium = baseTypography.displayMedium.copy(fontFamily = selectedFontFamily),
        displaySmall = baseTypography.displaySmall.copy(fontFamily = selectedFontFamily),
        headlineLarge = baseTypography.headlineLarge.copy(fontFamily = selectedFontFamily),
        headlineMedium = baseTypography.headlineMedium.copy(fontFamily = selectedFontFamily),
        headlineSmall = baseTypography.headlineSmall.copy(fontFamily = selectedFontFamily),
        titleLarge = baseTypography.titleLarge.copy(fontFamily = selectedFontFamily),
        titleMedium = baseTypography.titleMedium.copy(fontFamily = selectedFontFamily),
        titleSmall = baseTypography.titleSmall.copy(fontFamily = selectedFontFamily),
        bodyLarge = baseTypography.bodyLarge.copy(fontFamily = selectedFontFamily),
        bodyMedium = baseTypography.bodyMedium.copy(fontFamily = selectedFontFamily),
        bodySmall = baseTypography.bodySmall.copy(fontFamily = selectedFontFamily),
        labelLarge = baseTypography.labelLarge.copy(fontFamily = selectedFontFamily),
        labelMedium = baseTypography.labelMedium.copy(fontFamily = selectedFontFamily),
        labelSmall = baseTypography.labelSmall.copy(fontFamily = selectedFontFamily)
    )
    val bangla = storedSettings.banglaUi
    val hour24 = storedSettings.hour24
    val seconds = storedSettings.showSeconds
    val banglaDigits = storedSettings.banglaDigits
    val tabs = listOf("ঘড়ি", "অ্যালার্ম", "টাইমার", "স্টপওয়াচ", "ফোকাস", "পরিসংখ্যান", "বিশ্বঘড়ি", "সেটিংস")
    val lightMode = themeId == "paper_light" || !dark
    val screenBackground = if (themeId == "paper_light") palette.second else if (lightMode) Color(0xFFF2F4F7) else palette.second
    val screenSurface = if (themeId == "paper_light") palette.third else if (lightMode) Color.White else palette.third
    val themedDark = !lightMode
    MaterialTheme(colorScheme = if (lightMode) lightColorScheme(primary = palette.first, background = screenBackground, surface = screenSurface) else darkColorScheme(primary = palette.first, background = screenBackground, surface = screenSurface), typography = appTypography) {
        Scaffold(containerColor = screenBackground, bottomBar = {
            NavigationBar(containerColor = screenSurface) {
                tabs.forEach { name -> NavigationBarItem(selected = tab == name, onClick = { tab = name }, icon = { Text(when(name){"ঘড়ি"->"◷";"অ্যালার্ম"->"◉";"টাইমার"->"◴";"স্টপওয়াচ"->"◌";"ফোকাস"->"◎";"বিশ্বঘড়ি"->"⊕";"পরিসংখ্যান"->"▥";else->"⚙"}, fontSize = 18.sp) }, label = { Text(name, fontSize = 9.sp) }) }
            }
        }) { padding ->
            Box(Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp, vertical = 12.dp)) {
                when (tab) {
                    "ঘড়ি" -> ClockScreen(hour24, seconds, themedDark, banglaDigits)
                    "অ্যালার্ম" -> AlarmScreen(context)
                    "টাইমার" -> TimerScreen(context, prefs)
                    "স্টপওয়াচ" -> StopwatchScreen(context, prefs)
                    "ফোকাস" -> PomodoroScreen(context, prefs)
                    "বিশ্বঘড়ি" -> WorldClockScreen(context)
                    "পরিসংখ্যান" -> FocusStatisticsScreen(context)
                                        else -> SettingsScreen(context, dark, { value -> scope.launch { clockPreferences.setDark(value) } }, hour24, { value -> scope.launch { clockPreferences.setHour24(value); com.chronoflip.app.phase2.ChronoFlipWidget.refresh(context) } }, seconds, { value -> scope.launch { clockPreferences.setSeconds(value) } }, banglaDigits, { value -> scope.launch { clockPreferences.setBanglaDigits(value) } }, themeId, { value -> visualPrefs.themeId = value; themeId = value }, fontId, { value -> visualPrefs.fontId = value; fontId = value }, { if (Build.VERSION.SDK_INT >= 33) notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS) else Toast.makeText(context, "এই Android সংস্করণে runtime notification permission লাগে না", Toast.LENGTH_SHORT).show() })
                }
            }
        }
    }
}

@Composable
private fun ClockScreen(hour24: Boolean, seconds: Boolean, dark: Boolean, banglaDigits: Boolean) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(seconds) { while (true) { now = System.currentTimeMillis(); delay(if (seconds) 250 else 15000) } }
    val fmt = if (hour24) if (seconds) "HH:mm:ss" else "HH:mm" else if (seconds) "hh:mm:ss a" else "hh:mm a"
    val time = remember(now, fmt, banglaDigits) {
        val value = SimpleDateFormat(fmt, Locale.getDefault()).format(Date(now))
        if (banglaDigits) value.map { ch -> if (ch in '0'..'9') ('০'.code + (ch - '0')).toChar() else ch }.joinToString("") else value
    }
    val date = remember(now) { SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(Date(now)) }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("CHRONOFLIP", color = if (dark) Accent else Color(0xFF176B61), letterSpacing = 5.sp, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(32.dp))
        Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            time.split(":").forEachIndexed { i, part ->
                if (i > 0) Text(if (part.contains(" ")) " " else ":", fontSize = 38.sp, color = if (dark) Accent else Color.DarkGray)
                FlipPanel(part.trim(), dark)
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(date, color = if (dark) Color.LightGray else Color.DarkGray, fontSize = 16.sp)
        Spacer(Modifier.height(44.dp))
        Text("সময়কে নিজের ছন্দে সাজান", color = if (dark) Color.Gray else Color.DarkGray, fontSize = 13.sp)
    }
}

@Composable
private fun FlipPanel(value: String, dark: Boolean) {
    val bg = if (dark) Panel else Color.White
    Card(colors = CardDefaults.cardColors(containerColor = bg), shape = RoundedCornerShape(14.dp), modifier = Modifier.padding(horizontal = 3.dp).widthIn(min = 55.dp)) {
        AnimatedContent(targetState = value, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "flip_digit") { digit ->
            Text(digit, modifier = Modifier.padding(horizontal = 9.dp, vertical = 16.dp).semantics { contentDescription = "সময় $digit" }, fontSize = 35.sp, fontWeight = FontWeight.SemiBold, color = if (dark) Color.White else Ink, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun AlarmScreen(context: Context) {
    val dao = remember { ChronoDatabase.get(context).chronoDao() }
    val scope = rememberCoroutineScope()
    var hour by remember { mutableIntStateOf(7) }
    var minute by remember { mutableIntStateOf(0) }
    var label by remember { mutableStateOf("সকালের অ্যালার্ম") }
    var presetName by remember { mutableStateOf("সাধারণ") }
    var crescendoEnabled by remember { mutableStateOf(false) }
    var crescendoSeconds by remember { mutableFloatStateOf(60f) }
    var scheduledDate by remember { mutableStateOf("") }
    val weekdayLabels = listOf("রবি", "সোম", "মঙ্গল", "বুধ", "বৃহস্পতি", "শুক্র", "শনি")
    val weekdayCalendarValues = listOf(java.util.Calendar.SUNDAY, java.util.Calendar.MONDAY, java.util.Calendar.TUESDAY, java.util.Calendar.WEDNESDAY, java.util.Calendar.THURSDAY, java.util.Calendar.FRIDAY, java.util.Calendar.SATURDAY)
    var selectedDays by remember { mutableStateOf(setOf<Int>()) }
    var status by remember { mutableStateOf("") }
    var alarms by remember { mutableStateOf<List<AlarmEntity>>(emptyList()) }
    LaunchedEffect(Unit) { alarms = dao.activeAlarms() }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("অ্যালার্ম", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("একবার, নির্দিষ্ট সপ্তাহের দিন বা প্রতিদিনের অ্যালার্ম; রিস্টার্ট ও সময় পরিবর্তনের পর পুনঃনির্ধারণের চেষ্টা করা হবে।", color = Color.Gray, fontSize = 12.sp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(hour.toString(), { hour = it.filter(Char::isDigit).toIntOrNull()?.coerceIn(0,23) ?: 0 }, label = { Text("ঘণ্টা") }, modifier = Modifier.weight(1f), singleLine = true)
            Text(":", fontSize = 28.sp)
            OutlinedTextField(minute.toString(), { minute = it.filter(Char::isDigit).toIntOrNull()?.coerceIn(0,59) ?: 0 }, label = { Text("মিনিট") }, modifier = Modifier.weight(1f), singleLine = true)
        }
        OutlinedTextField(label, { label = it }, label = { Text("নাম") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(presetName, { presetName = it }, label = { Text("Preset / Tag") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("ধীরে ধীরে অ্যালার্মের শব্দ বাড়ান")
                Text("Crescendo volume", color = Color.Gray, fontSize = 11.sp)
            }
            Switch(checked = crescendoEnabled, onCheckedChange = { crescendoEnabled = it })
        }
        if (crescendoEnabled) {
            Text("শব্দ সর্বোচ্চ হবে ${crescendoSeconds.toInt()} সেকেন্ডে", color = Color.Gray, fontSize = 12.sp)
            Slider(value = crescendoSeconds, onValueChange = { crescendoSeconds = it }, valueRange = 15f..300f, steps = 18)
        }
        OutlinedTextField(
            value = scheduledDate,
            onValueChange = { scheduledDate = it.filter { ch -> ch.isDigit() || ch == '-' }.take(10) },
            label = { Text("নির্দিষ্ট তারিখ (ঐচ্ছিক: YYYY-MM-DD)") },
            supportingText = { Text("তারিখ দিলে সপ্তাহের দিন নির্বাচন প্রযোজ্য হবে না") },
            modifier = Modifier.fillMaxWidth(), singleLine = true
        )
        Text("পুনরাবৃত্তির দিন (কোনো দিন না বাছলে একবারের অ্যালার্ম)", color = Color.Gray, fontSize = 12.sp)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            weekdayLabels.forEachIndexed { index, day ->
                FilterChip(selected = index in selectedDays, onClick = {
                    selectedDays = if (index in selectedDays) selectedDays - index else selectedDays + index
                }, label = { Text(day, fontSize = 10.sp) })
            }
        }
        Button(onClick = {
            val mask = if (scheduledDate.isBlank()) selectedDays.fold(0) { acc, index -> acc or (1 shl weekdayCalendarValues[index]) } else 0
            val trigger = try {
                if (scheduledDate.isBlank()) com.chronoflip.app.domain.AlarmTimeMath.nextOccurrence(hour, minute, mask, System.currentTimeMillis())
                else com.chronoflip.app.domain.AlarmTimeMath.atDate(scheduledDate, hour, minute)
            } catch (e: IllegalArgumentException) {
                status = "তারিখটি YYYY-MM-DD ফরম্যাটে দিন"; return@Button
            }
            if (trigger <= System.currentTimeMillis()) { status = "ভবিষ্যতের তারিখ ও সময় নির্বাচন করুন"; return@Button }
            scope.launch {
                val id = dao.upsertAlarm(AlarmEntity(label = label.ifBlank { "ChronoFlip Alarm" }, hour = hour, minute = minute, triggerAtEpochMs = trigger, repeatDaysMask = mask, scheduledDate = scheduledDate.ifBlank { null }, presetName = presetName.ifBlank { null }, crescendoEnabled = crescendoEnabled, crescendoDurationMs = crescendoSeconds.toLong() * 1_000L))
                val saved = dao.alarm(id)
                if (saved != null) {
                    val exact = AlarmScheduler.schedule(context, saved)
                    status = if (exact) "অ্যালার্ম সেট হয়েছে" else "Inexact fallback ব্যবহার হয়েছে; নির্ভুল অ্যালার্মের জন্য Settings থেকে অনুমতি দিন।"
                    alarms = dao.activeAlarms()
                    if (Build.VERSION.SDK_INT >= 31 && !(context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).canScheduleExactAlarms()) {
                        context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
                    }
                }
            }
        }, modifier = Modifier.fillMaxWidth()) { Text("অ্যালার্ম সেট করুন") }
        if (status.isNotBlank()) Text(status, color = Accent, fontSize = 12.sp)
        Text("সক্রিয় অ্যালার্ম", fontWeight = FontWeight.Bold)
        if (alarms.isEmpty()) Text("কোনো সক্রিয় অ্যালার্ম নেই", color = Color.Gray)
        alarms.forEach { alarm ->
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(alarm.label, fontWeight = FontWeight.SemiBold)
                        Text(String.format(Locale.US, "%02d:%02d", alarm.hour, alarm.minute), color = Color.Gray)
                        Text(alarm.scheduledDate ?: if (alarm.repeatDaysMask == 0) "একবার" else weekdayLabels.filterIndexed { index, _ -> (alarm.repeatDaysMask and (1 shl weekdayCalendarValues[index])) != 0 }.joinToString(" · "), color = Color.Gray, fontSize = 11.sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        TextButton(onClick = {
                            scope.launch {
                                if (alarm.repeatDaysMask != 0) {
                                    dao.markSkipNext(alarm.id)
                                    status = "পরবর্তী occurrence skip হবে"
                                } else {
                                    AlarmScheduler.cancel(context, alarm.id); dao.disableAlarm(alarm.id)
                                    status = "একবারের অ্যালার্ম বাতিল হয়েছে"
                                }
                                alarms = dao.activeAlarms()
                            }
                        }) { Text("পরেরটি বাদ") }
                        TextButton(onClick = {
                            scope.launch {
                                val next = com.chronoflip.app.domain.AlarmTimeMath.nextOccurrence(alarm.hour, alarm.minute, alarm.repeatDaysMask, System.currentTimeMillis())
                                val copy = alarm.copy(id = 0, label = alarm.label + " (কপি)", triggerAtEpochMs = next, skipNext = false)
                                val newId = dao.upsertAlarm(copy)
                                dao.alarm(newId)?.let { AlarmScheduler.schedule(context, it) }
                                alarms = dao.activeAlarms()
                            }
                        }) { Text("Duplicate") }
                        TextButton(onClick = {
                            scope.launch { AlarmScheduler.cancel(context, alarm.id); dao.disableAlarm(alarm.id); alarms = dao.activeAlarms() }
                        }) { Text("বাতিল") }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimerScreen(context: Context, prefs: android.content.SharedPreferences) {
    val dao = remember { ChronoDatabase.get(context).chronoDao() }
    val scope = rememberCoroutineScope()
    var durationForRecord by remember { mutableLongStateOf(300_000L) }
    var hours by remember { mutableIntStateOf(0) }; var minutes by remember { mutableIntStateOf(5) }; var secs by remember { mutableIntStateOf(0) }
    var endAt by remember { mutableLongStateOf(prefs.getLong("timer_end", 0L)) }; var remaining by remember { mutableLongStateOf(prefs.getLong("timer_remaining", 0L)) }
    var running by remember { mutableStateOf(endAt > System.currentTimeMillis()) }; var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        val saved = dao.timer()
        if (saved != null) {
            durationForRecord = saved.durationMs
            if (saved.state == "RUNNING" && saved.endAtEpochMs > System.currentTimeMillis()) {
                endAt = saved.endAtEpochMs; remaining = 0L; running = true
                prefs.edit().putLong("timer_end", endAt).putLong("timer_remaining", 0L).apply()
                TimerScheduler.schedule(context, endAt)
                TimerNotification.show(context, endAt)
            } else if (saved.state == "PAUSED") {
                endAt = 0L; remaining = saved.pausedRemainingMs; running = false
                prefs.edit().putLong("timer_end", 0L).putLong("timer_remaining", remaining).apply()
            } else if (saved.state == "RUNNING") {
                dao.clearTimer()
                prefs.edit().putLong("timer_end", 0L).putLong("timer_remaining", 0L).apply()
            }
        }
    }
    LaunchedEffect(running) {
        while (running) {
            val externallySavedEnd = prefs.getLong("timer_end", 0L)
            if (externallySavedEnd == 0L) {
                remaining = prefs.getLong("timer_remaining", 0L)
                endAt = 0L
                running = false
                break
            }
            if (externallySavedEnd != endAt) endAt = externallySavedEnd
            now = System.currentTimeMillis()
            val left = (endAt - now).coerceAtLeast(0L)
            if (left == 0L) {
                running = false; remaining = 0L
                prefs.edit().putLong("timer_end", 0L).putLong("timer_remaining", 0L).apply()
                scope.launch { dao.clearTimer() }
            } else delay(200)
        }
    }
    val left = if (running) (endAt-now).coerceAtLeast(0) else remaining
    val display = if (left > 0) left else if (running) 0L else (hours*3600L+minutes*60L+secs)*1000L
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("টাইমার", fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth())
        Text(formatDuration(display), fontSize = 52.sp, fontWeight = FontWeight.Light)
        if (!running && remaining == 0L) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField("ঘণ্টা", hours) { hours = it.coerceIn(0,99) }; NumberField("মিনিট", minutes) { minutes = it.coerceIn(0,59) }; NumberField("সেকেন্ড", secs) { secs = it.coerceIn(0,59) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { if (running) { remaining = (endAt-System.currentTimeMillis()).coerceAtLeast(0); running = false; TimerScheduler.cancel(context); TimerNotification.cancel(context); prefs.edit().putLong("timer_end",0).putLong("timer_remaining",remaining).apply(); scope.launch { dao.upsertTimer(TimerRecordEntity(durationMs = durationForRecord, pausedRemainingMs = remaining, state = "PAUSED")) } } else { val d = if (remaining > 0) remaining else (hours*3600L+minutes*60L+secs)*1000L; if (d > 0) { durationForRecord=d; endAt=System.currentTimeMillis()+d; remaining=0; running=true; TimerScheduler.schedule(context, endAt); TimerNotification.show(context, endAt); prefs.edit().putLong("timer_end",endAt).putLong("timer_remaining",0).apply(); scope.launch { dao.upsertTimer(TimerRecordEntity(durationMs = d, endAtEpochMs = endAt, state = "RUNNING")) } } } }) { Text(if (running) "বিরতি" else if (remaining>0) "চালু" else "শুরু") }
            OutlinedButton(onClick = { running=false; remaining=0; endAt=0; TimerScheduler.cancel(context); TimerNotification.cancel(context); prefs.edit().putLong("timer_end",0).putLong("timer_remaining",0).apply(); scope.launch { dao.clearTimer() } }) { Text("রিসেট") }
        }
        Text("সময় absolute deadline থেকে হিসাব হয়; অ্যাপ আবার খুললেও বাকি সময় নির্ণয় করা যায়।", color = Color.Gray, fontSize = 12.sp)
    }
}

@Composable
private fun NumberField(label: String, value: Int, onChange: (Int)->Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(88.dp)) {
        OutlinedTextField(value.toString(), { onChange(it.filter(Char::isDigit).toIntOrNull() ?: 0) }, label = { Text(label, fontSize = 10.sp) }, singleLine = true)
    }
}

private fun formatDuration(ms: Long): String { val total = (ms/1000).coerceAtLeast(0); return String.format("%02d:%02d:%02d", total/3600, (total%3600)/60, total%60) }

@Composable
private fun StopwatchScreen(context: Context, prefs: android.content.SharedPreferences) {
    val dao = remember { ChronoDatabase.get(context).chronoDao() }
    val scope = rememberCoroutineScope()
    val sessionId = remember { prefs.getString("sw_session_id", null) ?: java.util.UUID.randomUUID().toString().also { prefs.edit().putString("sw_session_id", it).apply() } }
    var accumulated by remember { mutableLongStateOf(prefs.getLong("sw_elapsed",0)) }
    var started by remember { mutableLongStateOf(prefs.getLong("sw_started_elapsed",0)) }
    // elapsedRealtime is monotonic and is not affected by manual clock/time-zone changes.
    // If it is lower than the persisted value, the device rebooted; preserve completed time
    // and stop rather than displaying a negative/incorrect running interval.
    val bootCount = remember { android.provider.Settings.Global.getInt(context.contentResolver, android.provider.Settings.Global.BOOT_COUNT, 0) }
    val savedBootCount = remember { prefs.getInt("sw_boot_count", bootCount) }
    val rebooted = started > 0L && savedBootCount != bootCount
    var running by remember { mutableStateOf(started > 0 && !rebooted) }
    var now by remember { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }
    if (rebooted) {
        started = 0L
        prefs.edit().putLong("sw_started_elapsed", 0L).putInt("sw_boot_count", bootCount).apply()
    }
    val laps = remember { mutableStateListOf<Long>() }
    LaunchedEffect(sessionId) {
        laps.clear()
        dao.laps(sessionId).forEach { laps.add(it.elapsedMs) }
    }
    LaunchedEffect(running) { while (running) { now=android.os.SystemClock.elapsedRealtime(); delay(30) } }
    val elapsed = accumulated + if (running) (now-started).coerceAtLeast(0) else 0
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Text("স্টপওয়াচ", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text(String.format(Locale.US,"%02d:%02d.%02d", elapsed/60000, (elapsed/1000)%60, (elapsed/10)%100), fontSize = 48.sp, fontWeight = FontWeight.Light)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { if (running) { accumulated=elapsed; running=false; started=0; prefs.edit().putLong("sw_elapsed",accumulated).putLong("sw_started_elapsed",0).remove("sw_started").apply() } else { started=android.os.SystemClock.elapsedRealtime(); running=true; prefs.edit().putLong("sw_started_elapsed",started).putInt("sw_boot_count",bootCount).remove("sw_started").apply() } }) { Text(if(running) "বিরতি" else "শুরু / চালু") }
            OutlinedButton(onClick = { if(running) { val index = laps.size + 1; laps.add(elapsed); scope.launch { dao.upsertLap(com.chronoflip.app.data.StopwatchLapEntity(sessionId = sessionId, lapIndex = index, elapsedMs = elapsed)) } } else { accumulated=0; started=0; running=false; laps.clear(); scope.launch { dao.clearLaps(sessionId) }; prefs.edit().putLong("sw_elapsed",0).putLong("sw_started_elapsed",0).remove("sw_started").apply() } }) { Text(if(running) "ল্যাপ" else "রিসেট") }
        }
        Text("ল্যাপ রেকর্ড", fontWeight = FontWeight.Bold)
        LazyColumn { items(laps.reversed().mapIndexed { i,v -> "${laps.size-i}.  ${String.format("%02d:%02d.%02d",v/60000,(v/1000)%60,(v/10)%100)}" }) { Text(it, modifier=Modifier.fillMaxWidth().padding(10.dp)) } }
    }
}

@Composable
private fun PomodoroScreen(context: Context, prefs: android.content.SharedPreferences) {
    val dao = remember { ChronoDatabase.get(context).chronoDao() }
    val scope = rememberCoroutineScope()
    var focusMin by remember { mutableIntStateOf(prefs.getInt("p_focus", 25).coerceIn(1, 180)) }
    var breakMin by remember { mutableIntStateOf(prefs.getInt("p_break", 5).coerceIn(1, 60)) }
    var longBreakMin by remember { mutableIntStateOf(prefs.getInt("p_long_break", 20).coerceIn(1, 90)) }
    var cycleSize by remember { mutableIntStateOf(prefs.getInt("p_cycle", 4).coerceIn(1, 12)) }
    val config = remember(focusMin, breakMin, longBreakMin, cycleSize) {
        PomodoroConfig(focusMin * 60_000L, breakMin * 60_000L, longBreakMin * 60_000L, cycleSize)
    }
    fun readState(): PomodoroState {
        val phase = runCatching { FocusPhase.valueOf(prefs.getString("p_phase", "READY") ?: "READY") }.getOrDefault(FocusPhase.READY)
        return PomodoroState(phase, prefs.getInt("p_count", 0), prefs.getLong("p_end", 0L), prefs.getLong("p_left", 0L), runCatching { FocusPhase.valueOf(prefs.getString("p_last", "FOCUS_RUNNING") ?: "FOCUS_RUNNING") }.getOrDefault(FocusPhase.FOCUS_RUNNING))
    }
    var state by remember { mutableStateOf(readState()) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var history by remember { mutableStateOf<List<PomodoroSessionEntity>>(emptyList()) }
    fun persist(next: PomodoroState) {
        val previous = state
        val nowMs = System.currentTimeMillis()
        val editor = prefs.edit()
        val previousEffective = if (previous.phase == FocusPhase.PAUSED) previous.lastPhase else previous.phase
        val nextEffective = if (next.phase == FocusPhase.PAUSED) next.lastPhase else next.phase
        val accumulatedBefore = prefs.getLong("p_elapsed_before_segment", 0L)
        val segmentStart = prefs.getLong("p_segment_started", prefs.getLong("p_started", nowMs))

        if (PomodoroMachine.startsNewFocus(previous, next)) {
            editor.putLong("p_started", nowMs)
                .putLong("p_segment_started", nowMs)
                .putLong("p_elapsed_before_segment", 0L)
        } else if (previousEffective == FocusPhase.FOCUS_RUNNING && next.phase == FocusPhase.PAUSED) {
            editor.putLong("p_elapsed_before_segment", accumulatedBefore + (nowMs - segmentStart).coerceAtLeast(0L))
        } else if (previous.phase == FocusPhase.PAUSED && nextEffective == FocusPhase.FOCUS_RUNNING) {
            editor.putLong("p_segment_started", nowMs)
        }

        // Persist every focus attempt when it exits the focus phase; pausing is not an attempt end.
        if (previousEffective == FocusPhase.FOCUS_RUNNING && nextEffective != FocusPhase.FOCUS_RUNNING) {
            val startedAt = prefs.getLong("p_started", nowMs).takeIf { it > 0L } ?: nowMs
            val elapsed = if (previous.phase == FocusPhase.PAUSED) accumulatedBefore
                else accumulatedBefore + (nowMs - segmentStart).coerceAtLeast(0L)
            val completed = next.completedFocusCount > previous.completedFocusCount
            val duration = if (completed) config.focusMs else elapsed.coerceAtMost(config.focusMs)
            scope.launch {
                dao.upsertPomodoroSession(PomodoroSessionEntity(
                    phase = FocusPhase.FOCUS_RUNNING.name,
                    startedAtEpochMs = startedAt,
                    endedAtEpochMs = nowMs,
                    completedFocusCount = next.completedFocusCount,
                    completed = completed,
                    focusDurationMs = duration
                ))
                history = dao.recentPomodoroHistory()
            }
            editor.remove("p_started").remove("p_segment_started").putLong("p_elapsed_before_segment", 0L)
        }
        if (next.phase == FocusPhase.READY || next.phase == FocusPhase.COMPLETED) editor.remove("p_started")
        state = next
        editor.putString("p_phase", next.phase.name).putInt("p_count", next.completedFocusCount)
            .putLong("p_end", next.endAtEpochMs).putLong("p_left", next.pausedRemainingMs)
            .putString("p_last", next.lastPhase.name).apply()
    }
    LaunchedEffect(Unit) { history = dao.recentPomodoroHistory() }
    LaunchedEffect(state.phase, state.endAtEpochMs) {
        while (state.phase == FocusPhase.FOCUS_RUNNING || state.phase == FocusPhase.SHORT_BREAK_RUNNING || state.phase == FocusPhase.LONG_BREAK_RUNNING) {
            now = System.currentTimeMillis()
            if (state.endAtEpochMs <= now) {
                val old = state
                val next = PomodoroMachine.transition(old, FocusAction.DEADLINE_REACHED, now, config)
                persist(next)
            }
            delay(250)
        }
    }
    val left = PomodoroMachine.remainingMs(state, now)
    val phaseLabel = when (state.phase) {
        FocusPhase.FOCUS_RUNNING -> "ফোকাস চলছে"
        FocusPhase.SHORT_BREAK_RUNNING -> "ছোট বিরতি"
        FocusPhase.LONG_BREAK_RUNNING -> "দীর্ঘ বিরতি"
        FocusPhase.PAUSED -> "বিরতিতে"
        FocusPhase.COMPLETED -> "সম্পন্ন"
        else -> "প্রস্তুত"
    }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("ফোকাস / Pomodoro", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(phaseLabel, color = Accent, fontSize = 18.sp)
        Text(formatDuration(left), fontSize = 50.sp)
        Text("সম্পন্ন ফোকাস: ${state.completedFocusCount}", color = Color.Gray)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                val action = if (state.phase == FocusPhase.PAUSED) FocusAction.RESUME else if (state.phase == FocusPhase.READY || state.phase == FocusPhase.COMPLETED) FocusAction.START else FocusAction.PAUSE
                persist(PomodoroMachine.transition(state, action, System.currentTimeMillis(), config))
            }) { Text(if (state.phase == FocusPhase.FOCUS_RUNNING || state.phase == FocusPhase.SHORT_BREAK_RUNNING || state.phase == FocusPhase.LONG_BREAK_RUNNING) "বিরতি" else if (state.phase == FocusPhase.PAUSED) "চালু" else "শুরু") }
            OutlinedButton(onClick = { persist(PomodoroMachine.transition(state, FocusAction.SKIP, System.currentTimeMillis(), config)) }) { Text("পরের ধাপ") }
            TextButton(onClick = { persist(PomodoroMachine.transition(state, FocusAction.RESET, System.currentTimeMillis(), config)) }) { Text("রিসেট") }
        }
        Text("সেশন সেটিংস", fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField("ফোকাস মিনিট", focusMin) { focusMin = it.coerceIn(1, 180); prefs.edit().putInt("p_focus", focusMin).apply() }
            NumberField("বিরতি মিনিট", breakMin) { breakMin = it.coerceIn(1, 60); prefs.edit().putInt("p_break", breakMin).apply() }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField("দীর্ঘ বিরতি", longBreakMin) { longBreakMin = it.coerceIn(1, 90); prefs.edit().putInt("p_long_break", longBreakMin).apply() }
            NumberField("সাইকেল", cycleSize) { cycleSize = it.coerceIn(1, 12); prefs.edit().putInt("p_cycle", cycleSize).apply() }
        }
        Text("সাম্প্রতিক সম্পন্ন সেশন", fontWeight = FontWeight.Bold)
        if (history.isEmpty()) Text("এখনো কোনো সেশন সংরক্ষিত হয়নি", color = Color.Gray)
        history.take(8).forEach { Text("${Date(it.startedAtEpochMs)} · ${it.completedFocusCount} ফোকাস", color = Color.Gray, fontSize = 12.sp) }
    }
}


@Composable
private fun FocusStatisticsScreen(context: Context) {
    val dao = remember { ChronoDatabase.get(context).chronoDao() }
    var period by remember { mutableStateOf(StatsPeriod.DAY) }
    var history by remember { mutableStateOf<List<PomodoroSessionEntity>>(emptyList()) }
    var today by remember { mutableStateOf(java.time.LocalDate.now()) }
    val zone = remember { ZoneId.systemDefault() }
    val locale = remember { Locale.getDefault() }
    val refreshScope = rememberCoroutineScope()
    LaunchedEffect(Unit) { history = dao.pomodoroHistory() }
    val records = remember(history) {
        history.map {
            FocusRecord(
                id = it.id,
                startedAtEpochMs = it.startedAtEpochMs,
                endedAtEpochMs = it.endedAtEpochMs,
                completed = it.completed,
                focusDurationMs = it.focusDurationMs.takeIf { duration -> duration > 0L }
                    ?: (it.endedAtEpochMs - it.startedAtEpochMs).coerceAtLeast(0L)
            )
        }
    }
    val stats = remember(records, period, today, zone, locale) {
        FocusStatsAggregator.aggregate(records, period, today, zone, locale)
    }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("ফোকাস পরিসংখ্যান", fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(StatsPeriod.DAY to "দিন", StatsPeriod.WEEK to "সপ্তাহ", StatsPeriod.MONTH to "মাস", StatsPeriod.YEAR to "বছর").forEach { (value, label) ->
                FilterChip(selected = period == value, onClick = { period = value }, label = { Text(label) })
            }
        }
        Text("তারিখ: $today", color = Color.Gray)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { today = today.minusDays(1) }) { Text("আগের") }
            OutlinedButton(onClick = { today = java.time.LocalDate.now() }) { Text("আজ") }
            OutlinedButton(onClick = { today = today.plusDays(1) }) { Text("পরের") }
        }
        StatTile("ফোকাস সেশন", stats.sessionCount.toString())
        StatTile("সম্পন্ন সেশন", stats.completedCount.toString())
        StatTile("মোট ফোকাস সময়", formatDuration(stats.totalFocusMs))
        StatTile("গড় সম্পন্ন সেশন", formatDuration(stats.averageCompletedFocusMs))
        StatTile("সম্পন্নের হার", "${(stats.completionRate * 100).toInt()}%")
        Text("ডেটা: সংরক্ষিত Pomodoro সেশন · স্থানীয় সময় অঞ্চল", color = Color.Gray, fontSize = 12.sp)
        Text("নোট: অসম্পন্ন বা স্কিপ করা ফোকাস প্রচেষ্টাও সংরক্ষিত হয়; বিরতি নেওয়া নিজে আলাদা সেশন নয়।", color = Color.Gray, fontSize = 12.sp)
        TextButton(onClick = { refreshScope.launch { history = dao.pomodoroHistory() } }) { Text("রিফ্রেশ") }
    }
}

@Composable
private fun StatTile(label: String, value: String) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = Color.Gray)
            Text(value, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun WorldClockScreen(context: Context) {
    val dao = remember { ChronoDatabase.get(context).chronoDao() }
    val scope = rememberCoroutineScope()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var clocks by remember { mutableStateOf<List<WorldClockEntity>>(emptyList()) }
    var city by remember { mutableStateOf("") }
    var zone by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        if (dao.worldClockCount() == 0) {
            listOf("ঢাকা" to "Asia/Dhaka", "লন্ডন" to "Europe/London", "নিউ ইয়র্ক" to "America/New_York", "টোকিও" to "Asia/Tokyo")
                .forEachIndexed { index, pair -> dao.upsertWorldClock(WorldClockEntity(pair.second, pair.first, pair.second, index)) }
        }
        clocks = dao.worldClocks()
    }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(1000) } }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("বিশ্বঘড়ি", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("IANA time-zone ব্যবহার করে; DST স্বয়ংক্রিয়ভাবে অনুসরণ করে।", color = Color.Gray, fontSize = 12.sp)
        OutlinedTextField(city, { city = it }, label = { Text("শহরের নাম") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(zone, { zone = it }, label = { Text("IANA Zone ID (যেমন Asia/Dhaka)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Button(onClick = {
            val valid = runCatching { ZoneId.of(zone.trim()) }.isSuccess
            if (city.isBlank() || !valid) message = "শহরের নাম ও সঠিক IANA Zone ID দিন"
            else scope.launch {
                dao.upsertWorldClock(WorldClockEntity(zone.trim(), city.trim(), zone.trim(), clocks.size))
                clocks = dao.worldClocks(); city = ""; zone = ""; message = "শহর যোগ হয়েছে"
            }
        }, modifier = Modifier.fillMaxWidth()) { Text("শহর যোগ করুন") }
        if (message.isNotBlank()) Text(message, color = Accent, fontSize = 12.sp)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(clocks, key = { it.id }) { item ->
                val time = remember(now, item.zoneId) { runCatching { ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(now), ZoneId.of(item.zoneId)).format(DateTimeFormatter.ofPattern("HH:mm:ss · dd MMM")) }.getOrDefault("Invalid zone") }
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Panel)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text(item.cityName, color = Color.White, fontWeight = FontWeight.Bold); Text(item.zoneId, color = Color.Gray, fontSize = 11.sp) }
                        Text(time, color = Accent, fontSize = 16.sp)
                        TextButton(onClick = { scope.launch { dao.deleteWorldClock(item.id); clocks = dao.worldClocks() } }) { Text("মুছুন") }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(context: Context, dark:Boolean,onDark:(Boolean)->Unit,hour24:Boolean,onHour24:(Boolean)->Unit,seconds:Boolean,onSeconds:(Boolean)->Unit,banglaDigits:Boolean,onBanglaDigits:(Boolean)->Unit,themeId:String,onTheme:(String)->Unit,fontId:String,onFont:(String)->Unit,onRequestNotifications:()->Unit) {
    val scope = rememberCoroutineScope()
    var overlayGranted by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    val createBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val json = com.chronoflip.app.phase2.LocalBackupExporter(context).createJson()
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) }
            }
        }
    }
    val restoreBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val result = runCatching {
                val json = withContext(kotlinx.coroutines.Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("Backup file পড়া যায়নি")
                }
                // Preserve the pre-restore schedule if validation/database replacement fails.
                val dao = ChronoDatabase.get(context).chronoDao()
                val previousAlarms = withContext(kotlinx.coroutines.Dispatchers.IO) { dao.allAlarms() }
                com.chronoflip.app.phase2.LocalBackupImporter(context).restore(json)
                withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val restoredAlarms = dao.allAlarms()
                    // Cancel stale PendingIntents for removed alarms, then rebuild the OS schedule
                    // from the newly restored database (the database alone cannot restore alarms).
                    (previousAlarms.map { it.id } + restoredAlarms.map { it.id }).distinct().forEach { id ->
                        com.chronoflip.app.platform.AlarmScheduler.cancel(context, id)
                    }
                    restoredAlarms.filter { it.enabled }.forEach { alarm ->
                        com.chronoflip.app.platform.AlarmScheduler.schedule(context, alarm)
                    }
                }
            }
            Toast.makeText(context, result.fold({ "Backup restore সম্পন্ন; অ্যালার্ম পুনঃনির্ধারণ করা হয়েছে" }, { "Restore ব্যর্থ: ${it.message ?: "Invalid backup"}" }), Toast.LENGTH_LONG).show()
        }
    }
    Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(14.dp)) {
        Text("সেটিংস",fontSize=28.sp,fontWeight=FontWeight.Bold)
        SettingSwitch("ডার্ক থিম",dark,onDark); SettingSwitch("২৪ ঘণ্টার সময়",hour24,onHour24); SettingSwitch("সেকেন্ড দেখান",seconds,onSeconds); SettingSwitch("বাংলা অঙ্ক ব্যবহার",banglaDigits,onBanglaDigits)
        Text("রঙের থিম",fontWeight=FontWeight.Bold)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            listOf("mint_dark" to "Mint", "paper_light" to "Paper", "midnight" to "Midnight").forEach { (id,label) ->
                if (themeId == id) Button(onClick={onTheme(id)}, modifier=Modifier.weight(1f)) { Text(label, fontSize=11.sp) }
                else OutlinedButton(onClick={onTheme(id)}, modifier=Modifier.weight(1f)) { Text(label, fontSize=11.sp) }
            }
        }
        Text("ফন্ট",fontWeight=FontWeight.Bold)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            listOf("system" to "System", "serif" to "Serif", "monospace" to "Mono").forEach { (id,label) ->
                if (fontId == id) Button(onClick={onFont(id)}, modifier=Modifier.weight(1f)) { Text(label, fontSize=11.sp) }
                else OutlinedButton(onClick={onFont(id)}, modifier=Modifier.weight(1f)) { Text(label, fontSize=11.sp) }
            }
        }
        OutlinedButton(onClick=onRequestNotifications, modifier=Modifier.fillMaxWidth()) { Text("নোটিফিকেশন অনুমতি দিন") }
        Divider()
        Text("Floating Clock",fontWeight=FontWeight.Bold)
        OutlinedButton(onClick = {
            overlayGranted = Settings.canDrawOverlays(context)
            if (!overlayGranted) context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:${context.packageName}")))
            else context.startService(Intent(context, com.chronoflip.app.phase2.FloatingClockService::class.java))
        }, modifier=Modifier.fillMaxWidth()) { Text(if (overlayGranted) "Floating Clock চালু করুন" else "Overlay permission দিন") }
        OutlinedButton(onClick = { context.stopService(Intent(context, com.chronoflip.app.phase2.FloatingClockService::class.java)) }, modifier=Modifier.fillMaxWidth()) { Text("Floating Clock বন্ধ করুন") }
        Divider()
        Text("Advanced display", fontWeight = FontWeight.Bold)
        OutlinedButton(onClick = {
            val wallpaper = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(
                WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                android.content.ComponentName(context, com.chronoflip.app.phase3.ChronoFlipLiveWallpaper::class.java)
            )
            runCatching { context.startActivity(wallpaper) }.onFailure {
                Toast.makeText(context, "এই ডিভাইসে Live Wallpaper picker পাওয়া যায়নি", Toast.LENGTH_LONG).show()
            }
        }, modifier = Modifier.fillMaxWidth()) { Text("ChronoFlip Live Wallpaper সেট করুন") }
        OutlinedButton(onClick = {
            runCatching { context.startActivity(Intent(Settings.ACTION_DREAM_SETTINGS)) }.onFailure {
                Toast.makeText(context, "Standby / Dream সেটিংস এই ডিভাইসে নেই", Toast.LENGTH_LONG).show()
            }
        }, modifier = Modifier.fillMaxWidth()) { Text("Standby Clock / Screensaver সেটিংস") }
        Text("Live Wallpaper ও Standby Clock কেবল ব্যবহারকারী নিজে নির্বাচন/চালু করলে চলবে। Always-On Display (AOD) সমর্থন Android ও ফোন নির্মাতার ওপর নির্ভরশীল।", color = Color.Gray, fontSize = 12.sp)
        var voiceEnabled by remember { mutableStateOf(context.getSharedPreferences("chronoflip", Context.MODE_PRIVATE).getBoolean("p3_voice_enabled", false)) }
        var voiceHour by remember { mutableIntStateOf(context.getSharedPreferences("chronoflip", Context.MODE_PRIVATE).getInt("p3_voice_hour", 9)) }
        var voiceMinute by remember { mutableIntStateOf(context.getSharedPreferences("chronoflip", Context.MODE_PRIVATE).getInt("p3_voice_minute", 0)) }
        Text("Voice Reminder", fontWeight = FontWeight.Bold)
        Text("প্রতিদিন নির্দিষ্ট সময়ে ফোনের Text-to-Speech দিয়ে রিমাইন্ডার বলবে; কোনো মাইক্রোফোন বা রেকর্ডিং নেই।", color = Color.Gray, fontSize = 12.sp)
        OutlinedButton(onClick = {
            android.app.TimePickerDialog(context, { _, hour, minute ->
                voiceHour = hour; voiceMinute = minute
                com.chronoflip.app.phase3.VoiceReminder.schedule(context, hour, minute, "সময় হয়েছে। আপনার কাজের মাঝে একটু বিরতি নিন।")
                voiceEnabled = true
                Toast.makeText(context, "প্রতিদিনের Voice Reminder সেট হয়েছে", Toast.LENGTH_SHORT).show()
            }, voiceHour, voiceMinute, true).show()
        }, modifier = Modifier.fillMaxWidth()) { Text("সময় নির্বাচন: %02d:%02d".format(voiceHour, voiceMinute)) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (voiceEnabled) OutlinedButton(onClick = { com.chronoflip.app.phase3.VoiceReminder.cancel(context); voiceEnabled = false }, modifier = Modifier.weight(1f)) { Text("Voice Reminder বন্ধ") }
            else Text("Voice Reminder বন্ধ আছে", color = Color.Gray, modifier = Modifier.weight(1f))
        }
        Divider()
        Text("Ambient Sound", fontWeight = FontWeight.Bold)
        Text("ডিভাইসেই তৈরি হওয়া white noise; microphone বা network ব্যবহার হয় না।", color = Color.Gray, fontSize = 12.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                if (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
                    ContextCompat.startForegroundService(context, Intent(context, com.chronoflip.app.phase3.AmbientSoundService::class.java))
                } else Toast.makeText(context, "Ambient Sound চালাতে notification permission দিন", Toast.LENGTH_LONG).show()
            }, modifier = Modifier.weight(1f)) { Text("চালু") }
            OutlinedButton(onClick = { context.stopService(Intent(context, com.chronoflip.app.phase3.AmbientSoundService::class.java)) }, modifier = Modifier.weight(1f)) { Text("বন্ধ") }
        }
        Divider()
        var weatherEnabled by remember { mutableStateOf(context.getSharedPreferences("chronoflip", Context.MODE_PRIVATE).getBoolean("p3_weather_enabled", false)) }
        var weatherLat by remember { mutableStateOf(context.getSharedPreferences("chronoflip", Context.MODE_PRIVATE).getString("p3_weather_lat", "") ?: "") }
        var weatherLon by remember { mutableStateOf(context.getSharedPreferences("chronoflip", Context.MODE_PRIVATE).getString("p3_weather_lon", "") ?: "") }
        var weatherPlace by remember { mutableStateOf(context.getSharedPreferences("chronoflip", Context.MODE_PRIVATE).getString("p3_weather_place", "") ?: "") }
        var weatherResult by remember { mutableStateOf<String?>(null) }
        var weatherBusy by remember { mutableStateOf(false) }
        Text("Weather (manual location)", fontWeight = FontWeight.Bold)
        Text("শুধু চালু করলে Open-Meteo থেকে বর্তমান আবহাওয়া আনবে। GPS/location permission লাগে না। Public free API non-commercial ব্যবহারের জন্য; commercial অ্যাপে উপযুক্ত plan/permission ছাড়া চালু করবেন না।", color = Color.Gray, fontSize = 12.sp)
        SettingSwitch("Weather network access চালু", weatherEnabled) { enabled ->
            weatherEnabled = enabled
            context.getSharedPreferences("chronoflip", Context.MODE_PRIVATE).edit().putBoolean("p3_weather_enabled", enabled).apply()
            if (!enabled) weatherResult = null
        }
        OutlinedTextField(weatherPlace, { weatherPlace = it }, label = { Text("শহর/স্থান নাম") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(weatherLat, { weatherLat = it }, label = { Text("Latitude") }, modifier = Modifier.weight(1f), singleLine = true)
            OutlinedTextField(weatherLon, { weatherLon = it }, label = { Text("Longitude") }, modifier = Modifier.weight(1f), singleLine = true)
        }
        Button(onClick = {
            val lat = weatherLat.toDoubleOrNull(); val lon = weatherLon.toDoubleOrNull()
            if (!weatherEnabled) Toast.makeText(context, "আগে Weather opt-in চালু করুন", Toast.LENGTH_SHORT).show()
            else if (lat == null || lon == null || weatherPlace.isBlank()) Toast.makeText(context, "স্থান ও বৈধ latitude/longitude দিন", Toast.LENGTH_SHORT).show()
            else scope.launch {
                weatherBusy = true
                runCatching { com.chronoflip.app.phase3.OpenMeteoWeatherClient().current(lat, lon, weatherPlace.trim()) }
                    .onSuccess { snapshot -> weatherResult = "${snapshot.locationLabel}: ${snapshot.temperatureCelsius}°C · ${com.chronoflip.app.phase3.weatherConditionLabel(snapshot.conditionCode)}" }
                    .onFailure { weatherResult = "Weather পাওয়া যায়নি: ${it.message ?: "Network error"}" }
                weatherBusy = false
            }
        }, enabled = weatherEnabled && !weatherBusy, modifier = Modifier.fillMaxWidth()) { Text(if (weatherBusy) "লোড হচ্ছে…" else "আবহাওয়া আনুন") }
        weatherResult?.let { Text(it, color = Accent) }
        Text("Weather data: Open-Meteo · https://open-meteo.com/ (CC BY 4.0 attribution)", color = Color.Gray, fontSize = 11.sp)
        Divider()
        Text("লোকাল ব্যাকআপ",fontWeight=FontWeight.Bold)
        OutlinedButton(onClick = { createBackup.launch("chronoflip-backup.json") }, modifier=Modifier.fillMaxWidth()) { Text("JSON backup export করুন") }
        OutlinedButton(onClick = { restoreBackup.launch(arrayOf("application/json", "text/json", "text/plain")) }, modifier=Modifier.fillMaxWidth()) { Text("JSON backup restore করুন") }
        Text("Restore করলে বর্তমান alarm, world clock, Pomodoro history, stopwatch laps ও timer backup-এর ডেটা দিয়ে প্রতিস্থাপিত হবে।", color=Color.Gray, fontSize=12.sp)
        Divider()
        Text("ভাষা",fontWeight=FontWeight.Bold)
        Text("বাংলা UI ডিফল্ট। English string resources আছে; পূর্ণ language switch এখনো অসম্পূর্ণ।",color=Color.Gray,fontSize=13.sp)
        Text("গোপনীয়তা",fontWeight=FontWeight.Bold);Text("ChronoFlip-এ বিজ্ঞাপন বা analytics নেই। Weather কেবল opt-in করলে network ব্যবহার করে; কোনো location permission নেই। Local backup ব্যবহারকারীর নির্বাচিত ফাইলে export হয়।",color=Color.Gray,fontSize=13.sp)
        Text("সংস্করণ 0.1.0 · Android 8.0+",color=Color.Gray,fontSize=12.sp)
    }
}
@Composable private fun SettingSwitch(title:String,checked:Boolean,onChange:(Boolean)->Unit){ Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Text(title);Switch(checked,onChange)} }
