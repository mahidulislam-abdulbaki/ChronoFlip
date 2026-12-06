package com.chronoflip.app.phase2

import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import android.graphics.Color
import android.view.WindowManager.LayoutParams
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Explicit opt-in overlay. Start only after the user grants SYSTEM_ALERT_WINDOW in Settings. */
class FloatingClockService : Service() {
    private var windowManager: WindowManager? = null
    private var clockView: TextView? = null
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            clockView?.text = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
            handler.postDelayed(this, 1_000L)
        }
    }
    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return }
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        clockView = TextView(this).apply {
            setTextColor(Color.WHITE); textSize = 20f; setPadding(18, 10, 18, 10)
            setBackgroundColor(0xCC202633.toInt())
        }
        val type = if (Build.VERSION.SDK_INT >= 26) LayoutParams.TYPE_APPLICATION_OVERLAY else LayoutParams.TYPE_PHONE
        val params = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, type,
            LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.END; x = 24; y = 160 }
        runCatching { windowManager?.addView(clockView, params) }.onFailure { stopSelf() }
        handler.post(tick)
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_NOT_STICKY
    override fun onDestroy() {
        handler.removeCallbacks(tick)
        runCatching { clockView?.let { windowManager?.removeView(it) } }
        clockView = null
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}
