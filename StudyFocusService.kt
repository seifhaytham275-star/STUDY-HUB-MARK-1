package com.focusstudy.hub

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class StudyFocusService : Service() {

    companion object {
        const val CHANNEL_ID = "study_focus_channel"
        const val NOTIFICATION_ID = 1001
        const val ACTION_START = "com.focusstudy.hub.START"
        const val ACTION_STOP = "com.focusstudy.hub.STOP"
        const val EXTRA_MINUTES = "extra_minutes"

        private val WHITELIST = setOf(
            "com.focusstudy.hub",
            "com.android.systemui",
            "com.android.settings",
            "com.android.dialer",
            "com.google.android.dialer"
        )
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var monitorJob: Job? = null
    private var lastForegroundPackage: String? = null
    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var overlayCountdownView: TextView? = null
    private lateinit var prefs: AppPreferences

    override fun onCreate() {
        super.onCreate()
        prefs = AppPreferences(this)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSession()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val minutes = intent.getIntExtra(EXTRA_MINUTES, 25).coerceIn(1, 240)
                val endMillis = System.currentTimeMillis() + minutes * 60_000L
                startForeground(NOTIFICATION_ID, buildNotification(minutes * 60L))
                serviceScope.launch {
                    prefs.setSessionEndMillis(endMillis)
                    startMonitoring(endMillis)
                }
            }
            else -> {
                startForeground(NOTIFICATION_ID, buildNotification(0L))
                serviceScope.launch {
                    val savedEnd = prefs.sessionEndMillis.first()
                    val remaining = savedEnd - System.currentTimeMillis()
                    if (remaining > 0L) {
                        startForeground(NOTIFICATION_ID, buildNotification(remaining / 1000L))
                        startMonitoring(savedEnd)
                    } else {
                        stopSelf(startId)
                    }
                }
            }
        }
        return START_STICKY
    }

    private fun startMonitoring(endMillis: Long) {
        monitorJob?.cancel()
        monitorJob = serviceScope.launch {
            while (true) {
                val remainingMillis = endMillis - System.currentTimeMillis()
                if (remainingMillis <= 0) {
                    stopSession()
                    break
                }
                val remainingSec = remainingMillis / 1000L
                updateNotification(remainingSec)
                overlayCountdownView?.text = formatTime(remainingSec)

                val blocked = prefs.blockedPackages.first()
                val fgPkg = getForegroundPackage()
                if (fgPkg != null && fgPkg !in WHITELIST && fgPkg in blocked) {
                    showOverlay(remainingSec)
                } else {
                    hideOverlay()
                }
                delay(1000L)
            }
        }
    }

    private fun stopSession() {
        monitorJob?.cancel()
        hideOverlay()
        serviceScope.launch {
            prefs.setSessionEndMillis(0L)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun getForegroundPackage(): String? {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val events = usm.queryEvents(now - 5_000L, now)
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
                lastForegroundPackage = event.packageName
            }
        }
        return lastForegroundPackage
    }

    private fun showOverlay(remainingSec: Long) {
        if (overlayView != null || !Settings.canDrawOverlays(this)) return

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#F50F172A"))
            setPadding(64, 64, 64, 64)
        }

        val title = TextView(this).apply {
            text = "Focus session is active!"
            setTextColor(Color.WHITE)
            textSize = 26f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
        }

        val subtitle = TextView(this).apply {
            text = "This app is blocked until your focus session ends."
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 32)
        }

        val countdown = TextView(this).apply {
            text = formatTime(remainingSec)
            setTextColor(Color.parseColor("#38BDF8"))
            textSize = 44f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 48)
        }
        overlayCountdownView = countdown

        val backBtn = Button(this).apply {
            text = "Back to FocusStudy Hub"
            setBackgroundColor(Color.parseColor("#2563EB"))
            setTextColor(Color.WHITE)
            setPadding(48, 24, 48, 24)
            setOnClickListener {
                hideOverlay()
                val backIntent = Intent(this@StudyFocusService, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
                startActivity(backIntent)
            }
        }

        container.addView(title)
        container.addView(subtitle)
        container.addView(countdown)
        container.addView(backBtn)

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            type,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )

        try {
            windowManager?.addView(container, params)
            overlayView = container
        } catch (_: Exception) {
            overlayView = null
            overlayCountdownView = null
        }
    }

    private fun hideOverlay() {
        overlayView?.let {
            try {
                windowManager?.removeView(it)
            } catch (_: Exception) {}
        }
        overlayView = null
        overlayCountdownView = null
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Focus sessions",
                NotificationManager.IMPORTANCE_LOW
            )
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(remainingSec: Long): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, StudyFocusService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Focus session active")
            .setContentText("Time remaining: ${formatTime(remainingSec)}")
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopIntent)
            .build()
    }

    private fun updateNotification(remainingSec: Long) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIFICATION_ID, buildNotification(remainingSec))
    }

    private fun formatTime(totalSec: Long): String {
        val mins = totalSec / 60
        val secs = totalSec % 60
        return String.format("%02d:%02d", mins, secs)
    }

    override fun onDestroy() {
        hideOverlay()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
