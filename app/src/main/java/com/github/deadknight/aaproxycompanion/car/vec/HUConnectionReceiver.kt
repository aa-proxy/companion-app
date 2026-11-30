package com.github.deadknight.aaproxycompanion.car.vec

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log

class HUConnectionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        var action = intent?.action ?: return
        if (action != Constants.ACTION_VENDOR_READY) return

        val serviceName = intent.getStringExtra(Constants.EXTRA_SERVICE_NAME)
            ?: Constants.DEFAULT_SERVICE_NAME

        Log.d("HUConnectionReceiver", "Broadcast received: $action")
        Log.d("HUConnectionReceiver", "Starting VecService with serviceName=$serviceName")

        val serviceIntent = Intent(context, VecService::class.java).apply {
            action = Constants.ACTION_START
            putExtra(Constants.EXTRA_SERVICE_NAME, serviceName)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(serviceIntent)
        } else {
            context.startService(serviceIntent)
        }
    }
}
