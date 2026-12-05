package com.chronoflip.app.phase3

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Handler
import android.os.Looper
import android.service.dreams.DreamService
import android.view.View
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** User-started standby clock (Android Daydream); never starts itself. */
class ChronoFlipDreamService : DreamService() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var clockView: ClockView
    private val tick = object : Runnable {
        override fun run() {
            if (::clockView.isInitialized) clockView.invalidate()
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false
        isFullscreen = true
        isScreenBright = false
        clockView = ClockView()
        setContentView(clockView)
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    override fun onDreamingStopped() {
        handler.removeCallbacks(tick)
        super.onDreamingStopped()
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacks(tick)
        super.onDetachedFromWindow()
    }

    private inner class ClockView : View(this@ChronoFlipDreamService) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL)
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            canvas.drawColor(Color.BLACK)
            paint.textSize = width * 0.20f
            canvas.drawText(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()), width / 2f, height / 2f, paint)
            paint.textSize = width * 0.045f
            paint.alpha = 170
            canvas.drawText(SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date()), width / 2f, height / 2f + width * 0.11f, paint)
        }
    }
}
