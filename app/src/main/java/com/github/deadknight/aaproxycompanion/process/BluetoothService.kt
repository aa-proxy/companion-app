package com.github.deadknight.aaproxycompanion.process

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.github.deadknight.aaproxycompanion.service.apis.models.SETTINGS_KEYS
import com.github.deadknight.aaproxycompanion.ui.settings.SettingsCache
import java.lang.reflect.Method


class BluetoothService : Service() {
    @SuppressLint("MissingPermission")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val device = intent?.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
        val action = intent?.action

        Log.d("BTService", "Received: ${device?.name} $action")

        if(action == BluetoothDevice.ACTION_ACL_DISCONNECTED) {
            val settingsData = SettingsCache.getSettings(applicationContext)
            if (settingsData.map[SETTINGS_KEYS.REMOVE_BT].toBoolean()) {
                if (settingsData.map[SETTINGS_KEYS.REMOVE_BT_NAME] == device?.name) {
                    try {
                        val mBluetoothAdapter = BluetoothAdapter.getDefaultAdapter()
                        val pairedDevices = mBluetoothAdapter.bondedDevices

                        val btName = settingsData.map[SETTINGS_KEYS.REMOVE_BT_NAME] ?: ""

                        for (bt in pairedDevices) {
                            if (bt.name == btName) {
                                try {
                                    val removeBond: Method = bt!!.javaClass.getMethod("removeBond")
                                    Log.d("BTService", "device.removeBond() (hidden)")
                                    removeBond.invoke(bt)
                                } catch (e: Exception) {
                                    Log.w(
                                        "BTService",
                                        "An exception occurred while removing bond",
                                        e
                                    )
                                }
                                break
                            }
                        }
                    } catch (_: Exception) {
                    }
                }
            }
        }

        // --- Ensure notification channel exists (Android 8.0+ requires it) ---
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channelId = "bt_channel"
            val channelName = "Bluetooth Events"
            val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager

            if (nm.getNotificationChannel(channelId) == null) {
                val channel = NotificationChannel(
                    channelId,
                    channelName,
                    NotificationManager.IMPORTANCE_LOW
                )
                nm.createNotificationChannel(channel)
            }
        }

        // --- Start as foreground service with notification ---
        val notification = NotificationCompat.Builder(this, "bt_channel")
            .setContentTitle("Bluetooth Service")
            .setContentText("Handling Bluetooth event: ${device?.name ?: "Unknown"}")
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .build()

        startForeground(1, notification)

        // stop quickly (you can remove this if you want it to keep running)
        stopSelf()

        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?) = null
}