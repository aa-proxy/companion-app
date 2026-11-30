package com.github.deadknight.aaproxycompanion.service

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.github.deadknight.aaproxycompanion.process.BluetoothService

class BluetoothReceiver : BroadcastReceiver() {
    @SuppressLint("MissingPermission")
    override fun onReceive(context: Context, intent: Intent) {
        /*val bluetoothDevice =
            intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
        Log.i("received bt", bluetoothDevice?.name + " " + intent.action.toString())

        if (intent.action != BluetoothDevice.ACTION_ACL_CONNECTED) {
            return
        }



        bluetoothDevice?.let {
            Log.d("testtest", bluetoothDevice.uuids.joinToString { "\n" })
        }*/
        val serviceIntent = Intent(context, BluetoothService::class.java).apply {
            putExtras(intent.extras ?: android.os.Bundle())
            action = intent.action
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(serviceIntent)
        } else {
            context.startService(serviceIntent)
        }
    }
}