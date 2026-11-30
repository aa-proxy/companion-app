package com.github.deadknight.aaproxycompanion.car.vec

object HexUtils {
    fun toHex(bytes: ByteArray): String = bytes.joinToString(" ") { "%02X".format(it) }
}
