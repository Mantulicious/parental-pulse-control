package com.mantulicious.parentalpulsecontrol.monitoring

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.getcapacitor.JSObject
import com.mantulicious.parentalpulsecontrol.MainActivity
import com.mantulicious.parentalpulsecontrol.R

/** Owns the data source and warning evaluation so both keep working with the UI closed or locked. */
class HeartRateService : Service(), HeartRateListener {
    companion object {
        private const val ACTION_STOP = "stop"
        private const val CHANNEL_ONGOING = "hr_monitoring"
        private const val CHANNEL_WARNING = "hr_warnings_v1" // change the id if its sound changes
        private const val CHANNEL_STATUS = "hr_status"

        // High ids so they never collide with reminder notification ids.
        private const val ID_ONGOING = 900001
        private const val ID_WARNING = 900002
        private const val ID_DISCONNECTED = 900003
        private const val STALE_MS = 5000L

        var onEvent: ((String, JSObject) -> Unit)? = null
        private var instance: HeartRateService? = null

        fun start(context: Context, maxBpm: Int, margin: Int, demo: Boolean, deviceId: String?) {
            context.startForegroundService(
                Intent(context, HeartRateService::class.java)
                    .putExtra("maxBpm", maxBpm)
                    .putExtra("margin", margin)
                    .putExtra("demo", demo)
                    .putExtra("deviceId", deviceId),
            )
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, HeartRateService::class.java))
        }

        fun updateConfig(maxBpm: Int, margin: Int) {
            instance?.applyConfig(maxBpm, margin)
        }

        fun status(): JSObject = instance?.snapshot() ?: JSObject()
            .put("running", false)
            .put("demoMode", false)
            .put("connection", "disconnected")
            .put("bpm", JSObject.NULL)
            .put("warningState", "unavailable")
            .put("maxBpm", 0)
            .put("warningMargin", 0)
    }

    private val handler = Handler(Looper.getMainLooper())
    private var source: HeartRateSource? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private lateinit var engine: WarningEngine
    private lateinit var notifications: NotificationManager
    private var maxBpm = 0
    private var margin = 0
    private var demo = false
    private var connection = "disconnected"
    private var bpm: Int? = null
    private var lastReadingAt = 0L

    private val staleCheck = object : Runnable {
        override fun run() {
            if (bpm != null && SystemClock.elapsedRealtime() - lastReadingAt > STALE_MS) {
                bpm = null
                engine.unavailable()
                emit("heartRate")
            }
            handler.postDelayed(this, 1000)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    @SuppressLint("WakelockTimeout")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null || intent.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        release() // a second start replaces the running session
        notifications = getSystemService(NotificationManager::class.java)
        createChannels()
        maxBpm = intent.getIntExtra("maxBpm", 0)
        margin = intent.getIntExtra("margin", 0)
        demo = intent.getBooleanExtra("demo", false)
        engine = WarningEngine(maxBpm, margin)
        instance = this

        try {
            ServiceCompat.startForeground(
                this, ID_ONGOING, ongoingNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE,
            )
        } catch (e: Exception) {
            onError("Android did not allow monitoring to start: ${e.message}")
            stopSelf()
            return START_NOT_STICKY
        }

        // shortcut: CPU held awake for the whole session so timers run while locked; revisit if battery matters.
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ParentalPulse:monitoring")
            .apply { acquire() }

        source = if (demo) MockHeartRateSource(this)
        else BleHeartRateSource(this, intent.getStringExtra("deviceId")!!, this)
        source?.start()
        handler.post(staleCheck)
        emit("connectionState")
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        release()
        instance = null
        onEvent?.invoke("connectionState", status())
        super.onDestroy()
    }

    private fun release() {
        handler.removeCallbacksAndMessages(null)
        source?.stop()
        source = null
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
        connection = "disconnected"
        bpm = null
    }

    override fun onBpm(bpm: Int) {
        this.bpm = bpm
        lastReadingAt = SystemClock.elapsedRealtime()
        val alert = engine.update(bpm)
        emit("heartRate")
        if (alert != null) {
            notifyWarning(alert, bpm)
            emit("warning")
        }
    }

    override fun onConnection(state: String) {
        val lost = connection == "connected" && state == "disconnected"
        connection = state
        if (state == "connected") notifications.cancel(ID_DISCONNECTED)
        if (state != "connected") {
            bpm = null
            engine.reset()
        }
        if (lost) {
            notifications.notify(
                ID_DISCONNECTED,
                builder(CHANNEL_STATUS, "Sensor disconnected", "Heart rate is unavailable. Trying to reconnect.").build(),
            )
        }
        emit("connectionState")
    }

    override fun onError(message: String) {
        onEvent?.invoke("monitoringError", snapshot().put("message", message))
    }

    private fun applyConfig(maxBpm: Int, margin: Int) {
        this.maxBpm = maxBpm
        this.margin = margin
        engine.configure(maxBpm, margin)
        emit("warning")
    }

    private fun snapshot(): JSObject = JSObject()
        .put("running", true)
        .put("demoMode", demo)
        .put("connection", connection)
        .put("bpm", bpm ?: JSObject.NULL)
        .put("warningState", engine.state.name.lowercase())
        .put("maxBpm", maxBpm)
        .put("warningMargin", margin)

    private fun emit(event: String) {
        onEvent?.invoke(event, snapshot())
    }

    private fun createChannels() {
        notifications.createNotificationChannels(
            listOf(
                NotificationChannel(CHANNEL_ONGOING, "Monitoring status", NotificationManager.IMPORTANCE_LOW),
                NotificationChannel(CHANNEL_WARNING, "Heart rate warnings", NotificationManager.IMPORTANCE_HIGH)
                    .apply { enableVibration(true) },
                NotificationChannel(CHANNEL_STATUS, "Sensor connection", NotificationManager.IMPORTANCE_DEFAULT),
            ),
        )
    }

    private fun builder(channel: String, title: String, text: String) = NotificationCompat.Builder(this, channel)
        .setSmallIcon(R.drawable.ic_stat_heart)
        .setContentTitle(title)
        .setContentText(text)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setContentIntent(
            PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE),
        )

    private fun ongoingNotification(): Notification {
        val stop = PendingIntent.getService(
            this, 1, Intent(this, HeartRateService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        val title = if (demo) "DEMO monitoring (simulated data)" else "Heart rate monitoring"
        return builder(CHANNEL_ONGOING, title, "Educational demo, not a medical device")
            .setOngoing(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, "Stop", stop)
            .build()
    }

    private fun notifyWarning(level: WarningState, bpm: Int) {
        val title = if (level == WarningState.MAXIMUM) "Maximum heart rate reached" else "Heart rate warning"
        val text = "$bpm BPM" + if (demo) " (simulated)" else ""
        notifications.cancel(ID_WARNING) // a fresh post pops up again instead of updating quietly
        notifications.notify(
            ID_WARNING,
            builder(CHANNEL_WARNING, title, text).setCategory(NotificationCompat.CATEGORY_ALARM).build(),
        )
    }
}
