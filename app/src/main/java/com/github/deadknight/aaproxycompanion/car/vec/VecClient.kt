package com.github.deadknight.aaproxycompanion.car.vec

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.support.car.Car
import android.support.car.CarConnectionCallback
import b.b.b.a.a.a.h.a as VecLoader

class VecClient(
    context: Context,
    private val serviceName: String,
    private val onReady: () -> Unit,
    private val onBytes: (ByteArray) -> Unit,
    private val onLog: (String) -> Unit,
    private val onDisconnect: () -> Unit
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private var car: Car? = null
    private var wrapper: VecVendorWrapper? = null
    private var disconnectRequested = false

    val isReady: Boolean
        get() = wrapper != null

    fun connect() {
        disconnectRequested = false

        if (car != null) {
            onLog("VEC connect ignored: car already exists")
            return
        }

        val createdCar = Car.createCar(
            appContext,
            object : CarConnectionCallback() {
                override fun onConnected(car: Car) {
                    onLog("Car connected. connectionType=${safeConnectionType(car)}")
                    openVendor(car)
                }

                override fun onDisconnected(car: Car) {
                    onDisconnect()
                    closeVendor()

                    if (!disconnectRequested) {
                        onLog("Car disconnected unexpectedly")
                    }
                }
            },
            mainHandler
        )

        if (createdCar == null) {
            error("Car.createCar returned null. Android Auto / projected car service not available.")
        }

        car = createdCar

        onLog("Car created; calling connect()")
        createdCar.connect()
    }

    private fun openVendor(car: Car) {
        try {
            val manager = car.getCarManager("vec_loader")
            if (manager == null) {
                onLog("vec_loader manager is null")
                return
            }

            onLog("vec_loader manager type=${manager.javaClass.name}")

            val loader = manager as? VecLoader
            if (loader == null) {
                onLog("vec_loader has unexpected type=${manager.javaClass.name}")
                return
            }

            val vendor = loader.a(serviceName)
            if (vendor == null) {
                onLog("Vendor manager is null for serviceName=$serviceName")
                return
            }

            closeVendor()

            wrapper = VecVendorWrapper(
                manager = vendor,
                onBytes = onBytes,
                onLog = onLog
            ).also {
                it.open()
            }

            onLog("Vendor wrapper ready for serviceName=$serviceName")
            onReady()
        } catch (t: Throwable) {
            onLog("VEC openVendor failed: ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    fun send(payload: ByteArray) {
        val current = wrapper ?: error("VEC wrapper is not ready")
        current.send(payload)
    }

    fun disconnect() {
        disconnectRequested = true

        closeVendor()

        val currentCar = car
        car = null

        if (currentCar != null) {
            runCatching {
                currentCar.disconnect()
            }.onFailure {
                onLog("Car disconnect failed: ${it.javaClass.simpleName}: ${it.message}")
            }
        }

        onLog("VEC disconnected")
    }

    private fun closeVendor() {
        val current = wrapper
        wrapper = null

        if (current != null) {
            runCatching {
                current.close()
            }.onFailure {
                onLog("VEC wrapper close failed: ${it.javaClass.simpleName}: ${it.message}")
            }
        }
    }

    private fun safeConnectionType(car: Car): Int {
        return runCatching { car.carConnectionType }.getOrDefault(-1)
    }
}