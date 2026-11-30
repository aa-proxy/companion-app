package com.github.deadknight.aaproxycompanion.car

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.github.deadknight.aaproxycompanion.MainActivity
import com.github.deadknight.aaproxycompanion.R
import com.github.deadknight.aaproxycompanion.car.data.TripAverageStore
import com.github.deadknight.aaproxycompanion.car.model.WsOdometer
import com.github.deadknight.aaproxycompanion.car.model.WsTyrePressures
import com.github.deadknight.aaproxycompanion.plugin.PluginJson
import com.github.deadknight.aaproxycompanion.service.Topic
import com.github.deadknight.aaproxycompanion.service.WService
import com.github.deadknight.aaproxycompanion.service.apis.ws.WsEventClient

class TrackingService : Service() {

    companion object {
        private const val CHANNEL_ID = "tracking_channel"
        private const val NOTIFICATION_ID = 2001

        const val ACTION_START = "com.github.deadknight.aaproxycompanion.tracking.START"
        const val ACTION_STOP = "com.github.deadknight.aaproxycompanion.tracking.STOP"
        const val ACTION_RESET = "com.github.deadknight.aaproxycompanion.tracking.RESET"
        const val ACTION_SAMPLE = "com.github.deadknight.aaproxycompanion.tracking.SAMPLE"

        const val EXTRA_SPEED_KMH = "extra_speed_kmh"
        const val EXTRA_ODO_KM = "extra_odo_km"
        const val EXTRA_TPMS = "extra_tpms"

        fun startTracking(context: Context) {
            val intent = Intent(context, TrackingService::class.java).apply {
                action = ACTION_START
            }
            androidx.core.content.ContextCompat.startForegroundService(context, intent)
        }

        fun stopTracking(context: Context) {
            val intent = Intent(context, TrackingService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        fun resetTracking(context: Context) {
            val intent = Intent(context, TrackingService::class.java).apply {
                action = ACTION_RESET
            }
            context.startService(intent)
        }

        fun pushSample(context: Context, speedKmh: Float?, odometer: WsOdometer?, tpmsData: WsTyrePressures?) {
            val intent = Intent(context, TrackingService::class.java).apply {
                action = ACTION_SAMPLE
                if (speedKmh != null) putExtra(EXTRA_SPEED_KMH, speedKmh)
                if (odometer != null) putExtra(EXTRA_ODO_KM, odometer)
                if (tpmsData != null) putExtra(EXTRA_TPMS, tpmsData)
            }
            context.startService(intent)
        }
    }

    private lateinit var store: TripAverageStore
    private val topicList = mutableListOf<Topic>()

    private val onSpeed: (String, String) -> Unit = { topic, speed ->
        val intSpeed = speed.toIntOrNull()
        intSpeed?.let {
            store.onSample(intSpeed, null, null)
        }
    }

    private val onOdometer: (String, String) -> Unit = { topic, odometer ->
        val wsOdo = PluginJson.decode<WsOdometer>(odometer)
        wsOdo?.let {
            store.onSample(null, wsOdo, null)
        }
    }

    private val onTpms: (String, String) -> Unit = { topic, tpms ->
        val wsTpms = PluginJson.decode<WsTyrePressures>(tpms)
        wsTpms?.let {
            store.onSample(null, null, wsTpms)
        }
    }

    override fun onCreate() {
        super.onCreate()
        store = TripAverageStore(applicationContext)
        createNotificationChannel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                topicList.add(WService.instance().subscribeTopic("speed", onSpeed))
                topicList.add(WService.instance().subscribeTopic("odometer", onOdometer))
                topicList.add(WService.instance().subscribeTopic("tpms", onTpms))
                store.setTrackingEnabled(true)
                startInForeground()
                updateNotification()
            }

            ACTION_SAMPLE -> {
                val speedKmh = if (intent.hasExtra(EXTRA_SPEED_KMH)) {
                    intent.getIntExtra(EXTRA_SPEED_KMH, 0)
                } else {
                    null
                }

                val odoKm = if (intent.hasExtra(EXTRA_ODO_KM)) {
                    intent.getParcelableExtra<WsOdometer>(EXTRA_ODO_KM)
                } else {
                    null
                }

                val tpmsData = if (intent.hasExtra(EXTRA_TPMS)) {
                    intent.getParcelableExtra<WsTyrePressures>(EXTRA_TPMS)
                } else {
                    null
                }

                if (!store.isTrackingEnabled()) {
                    store.setTrackingEnabled(true)
                    startInForeground()
                }

                store.onSample(speedKmh, odoKm, tpmsData)
                updateNotification()
            }

            ACTION_RESET -> {
                store.reset()
                updateNotification()
            }

            ACTION_STOP -> {
                topicList.forEach {
                    WService.instance().unsubscribeTopic(it)
                }
                store.setTrackingEnabled(false)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }

            else -> {
                if (store.isTrackingEnabled()) {
                    startInForeground()
                    updateNotification()
                }
            }
        }

        return START_STICKY
    }

    private fun startInForeground() {
        val notification = buildNotification()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        val snapshot = store.snapshot()

        val openIntent = Intent(this, MainActivity::class.java)
        val openPendingIntent = PendingIntent.getActivity(
            this,
            1,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or pendingIntentMutableFlag()
        )

        val resetIntent = Intent(this, TrackingService::class.java).apply {
            action = ACTION_RESET
        }
        val resetPendingIntent = PendingIntent.getService(
            this,
            2,
            resetIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or pendingIntentMutableFlag()
        )

        val stopIntent = Intent(this, TrackingService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            3,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or pendingIntentMutableFlag()
        )

        val contentText = buildString {
            applicationContext.getString(R.string.data_tracking_active)
            /*append("Current: ")
            append(
                snapshot.currentSpeedKmh?.let { String.format(Locale.US, "%d km/h", it) }
                    ?: "--"
            )
            append(" • Avg: ")
            append(
                snapshot.averageSpeedKmh?.let { String.format(Locale.US, "%.1f km/h", it) }
                    ?: "--"
            )*/
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_foreground)
            .setContentTitle(applicationContext.getString(R.string.tracking_active))
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPendingIntent)
            .addAction(0, applicationContext.getString(R.string.reset), resetPendingIntent)
            .addAction(0, applicationContext.getString(R.string.stop), stopPendingIntent)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val nm = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Tracking",
            NotificationManager.IMPORTANCE_LOW
        )
        nm.createNotificationChannel(channel)
    }

    private fun pendingIntentMutableFlag(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_IMMUTABLE
        } else {
            0
        }
    }
}