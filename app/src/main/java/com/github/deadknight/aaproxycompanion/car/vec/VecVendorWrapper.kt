package com.github.deadknight.aaproxycompanion.car.vec

import b.b.b.a.a.a.h.d.a as VecVendorManager

class VecVendorWrapper(
    private val manager: VecVendorManager,
    private val onBytes: (ByteArray) -> Unit,
    private val onLog: (String) -> Unit,
) {
    private var listener: VecVendorManager.InterfaceC0046a? = null

    fun open() {
        val callback = object : VecVendorManager.InterfaceC0046a {
            override fun a(vendorManager: VecVendorManager, data: ByteArray) {
                onLog("VEC RX ${data.size} bytes${data.toSafeVecLogSuffix()}")
                onBytes(data)
            }
        }

        listener = callback
        manager.a(callback)

        onLog("VEC listener registered")
    }

    fun send(data: ByteArray) {
        onLog("VEC TX ${data.size} bytes${data.toSafeVecLogSuffix()}")
        manager.sendData(data)
    }

    fun close() {
        runCatching {
            manager.unregisterListener()
        }.onFailure {
            onLog("VEC unregisterListener failed: ${it.javaClass.simpleName}: ${it.message}")
        }

        runCatching {
            manager.release()
        }.onFailure {
            onLog("VEC release failed: ${it.javaClass.simpleName}: ${it.message}")
        }

        listener = null
        onLog("VEC wrapper closed")
    }
}

fun ByteArray.toHex(): String =
    joinToString(" ") { "%02X".format(it) }

fun ByteArray.toLogHexSuffix(maxBytes: Int = 256): String =
    if (size <= maxBytes) {
        ": ${toHex()}"
    } else {
        ""
    }

private fun ByteArray.toSafeVecLogSuffix(): String {
    if (size >= 2 && (this[0].toInt() and 0xff) == VecProtocol.VERSION) {
        val opcode = this[1].toInt() and 0xff
        if (opcode == VecProtocol.OP_REST_CALL || opcode == VecProtocol.OP_REST_CALL_SYNC ||
            opcode == VecProtocol.OP_REST_CALL_REPLY || opcode == VecProtocol.OP_REST_CALL_RESULT) return ""
    }
    return toLogHexSuffix()
}
