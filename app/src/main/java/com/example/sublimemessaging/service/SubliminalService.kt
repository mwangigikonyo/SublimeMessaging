package com.example.sublimemessaging.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.example.sublimemessaging.MainActivity
import com.example.sublimemessaging.R
import com.example.sublimemessaging.data.Message
import com.example.sublimemessaging.data.MessageRepository
import java.util.Calendar
import java.util.Locale

class SubliminalService : Service(), TextToSpeech.OnInitListener {

    private lateinit var windowManager: WindowManager
    private lateinit var repository: MessageRepository
    private lateinit var handler: Handler

    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private val lastShown = mutableMapOf<String, Long>()

    private val ticker = object : Runnable {
        override fun run() {
            checkAndFlash()
            handler.postDelayed(this, TICK_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        repository = MessageRepository(this)
        handler = Handler(Looper.getMainLooper())
        tts = TextToSpeech(this, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts?.setLanguage(Locale.getDefault())
            ttsReady = result != TextToSpeech.LANG_MISSING_DATA &&
                    result != TextToSpeech.LANG_NOT_SUPPORTED
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        startForeground(NOTIF_ID, buildNotification())
        handler.post(ticker)
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
        tts?.stop()
        tts?.shutdown()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    // ── Scheduling ────────────────────────────────────────────────────────────

    private fun checkAndFlash() {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance()
        val todayDow = cal.get(Calendar.DAY_OF_WEEK)
        val currentMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

        for (msg in repository.getMessages().filter { it.enabled }) {
            // Day-of-week gate
            if (msg.activeDays.isNotEmpty() && !msg.activeDays.contains(todayDow)) continue

            // Time-of-day gate
            if (msg.hasTimeWindow && !isInTimeWindow(currentMinutes, msg.activeStartTime, msg.activeEndTime)) continue

            // Interval gate
            val due = (lastShown[msg.id] ?: 0L) + msg.intervalSeconds * 1000L
            if (now >= due) {
                lastShown[msg.id] = now
                flashMessage(msg)
            }
        }
    }

    /**
     * Returns true if [currentMinutes] (minutes since midnight) falls within the
     * window defined by [startStr] and [endStr] (both "HH:mm").
     * Handles overnight windows, e.g. 22:00 → 06:00.
     */
    private fun isInTimeWindow(currentMinutes: Int, startStr: String, endStr: String): Boolean {
        fun parse(t: String): Int {
            val parts = t.split(":")
            return parts[0].toIntOrNull()?.times(60)?.plus(parts[1].toIntOrNull() ?: 0) ?: 0
        }
        val start = parse(startStr)
        val end = parse(endStr)
        return if (start <= end) {
            currentMinutes in start..end
        } else {
            // Overnight: e.g. 22:00–06:00
            currentMinutes >= start || currentMinutes <= end
        }
    }

    // ── Flash overlay ─────────────────────────────────────────────────────────

    @SuppressLint("WakelockTimeout")
    private fun flashMessage(msg: Message) {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        @Suppress("DEPRECATION")
        val wl = pm.newWakeLock(
            PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
            "SublimeMessaging:flash"
        )
        wl.acquire(msg.durationMs + 1500)

        if (msg.readAloud && ttsReady) {
            tts?.speak(msg.text, TextToSpeech.QUEUE_FLUSH, null, "flash_${msg.id}")
        }

        val view = buildOverlayView(msg.text)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    @Suppress("DEPRECATION")
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    @Suppress("DEPRECATION")
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = Gravity.CENTER

        try {
            windowManager.addView(view, params)
        } catch (_: Exception) {
            if (wl.isHeld) wl.release()
            return
        }

        handler.postDelayed({
            try { windowManager.removeView(view) } catch (_: Exception) {}
            if (wl.isHeld) wl.release()
        }, msg.durationMs)
    }

    private fun buildOverlayView(text: String): TextView {
        val tv = TextView(this)
        tv.text = text
        tv.setTextColor(Color.WHITE)
        tv.textSize = 42f
        tv.gravity = Gravity.CENTER
        tv.setBackgroundColor(Color.argb(220, 8, 8, 18))
        tv.setPadding(80, 60, 80, 60)
        return tv
    }

    // ── Notification ──────────────────────────────────────────────────────────

    private fun buildNotification(): Notification {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "MindFlash Service", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val openIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, SubliminalService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("MindFlash Active")
            .setContentText("Subliminal messages are being delivered")
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(openIntent)
            .addAction(0, "Stop", stopIntent)
            .setOngoing(true)
            .build()
    }

    companion object {
        const val ACTION_STOP = "com.example.sublimemessaging.STOP_SERVICE"
        private const val NOTIF_ID = 1001
        private const val CHANNEL_ID = "mindflash_service"
        private const val TICK_MS = 1000L
    }
}
