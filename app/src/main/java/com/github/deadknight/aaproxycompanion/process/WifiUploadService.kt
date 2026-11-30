package com.github.deadknight.aaproxycompanion.process

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import com.github.deadknight.aaproxycompanion.service.ServiceCreator
import com.github.deadknight.aaproxycompanion.service.ServiceResult
import com.github.deadknight.aaproxycompanion.service.WService
import com.github.deadknight.aaproxycompanion.service.apis.WebApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch

const val WIFI_UPLOAD = "com.github.deadknight.aaproxycompanion.WIFI_UPLOAD"
const val WIFI_UPLOAD_RESULT = "com.github.deadknight.aaproxycompanion.WIFI_UPLOAD_RESULT"
const val WIFI_DATA_SWITCH = "wifi_data_switch"
const val WIFI_DATA = "wifi_data"
const val SWITCH_UPLOAD_VEM = "uploadVem"

class WifiUploadService : Service() {
    lateinit var webApi: WebApi

    override fun onStartCommand(intent: Intent, flags: Int, startId: Int): Int {
        webApi = ServiceCreator(this, "http://10.0.0.1", true,  null, null).createService(WebApi::class.java)
        val wifiData = intent.getStringExtra(WIFI_DATA)
        val wifiDataSwitch = intent.getStringExtra(WIFI_DATA_SWITCH)
        requestWifiNetwork { success ->
            if (success) {
                when(wifiDataSwitch) {
                    SWITCH_UPLOAD_VEM -> {
                        GlobalScope.launch(Dispatchers.IO) {
                            val result = WService.call {
                                webApi.sendVemModel(wifiData.toString())
                            }
                            when(result) {
                                is ServiceResult.Success -> {
                                    sendResult(wifiDataSwitch, "")

                                    stopSelf()
                                }
                                else -> {
                                    sendResult(wifiDataSwitch, wifiData.toString())

                                    stopSelf()
                                }
                            }
                        }
                    }
                    else -> {
                        stopSelf()
                    }
                }
            } else {
                Log.e("WifiUploadService", "Wi-Fi network binding failed")
            }
        }
        return START_NOT_STICKY
    }

    private fun sendResult(switch: String, hex: String) {
        val intent = Intent(WIFI_UPLOAD_RESULT)
        intent.putExtra(WIFI_DATA_SWITCH, switch)
        intent.putExtra(WIFI_DATA, hex)
        applicationContext.sendBroadcast(intent)
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    private fun requestWifiNetwork(callback: (Boolean) -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val networks: Array<Network> = connectivityManager.getAllNetworks()

            for (network in networks) {
                val netInfo: NetworkInfo? = connectivityManager.getNetworkInfo(network)
                if (netInfo?.type == ConnectivityManager.TYPE_WIFI) {
                    try {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                            connectivityManager.bindProcessToNetwork(network) // this only affects this process
                        } else {
                            ConnectivityManager.setProcessDefaultNetwork(network)
                        }

                        callback(true)

                    } catch (e: Exception) {
                        e.printStackTrace()
                        callback(false)
                    }
                    break
                }
            }
        }
        /*val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()

        cm.requestNetwork(request, object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        cm.bindProcessToNetwork(network) // this only affects this process
                    } else {
                        ConnectivityManager.setProcessDefaultNetwork(network)
                    }

                    callback(true)
                    cm.unregisterNetworkCallback(this)

                } catch (e: Exception) {
                    e.printStackTrace()
                    callback(false)
                }
            }

            override fun onUnavailable() {
                callback(false)
            }
        })*/
    }

    override fun onBind(intent: Intent?): IBinder? = null
}