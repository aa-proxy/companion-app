package com.github.deadknight.aaproxycompanion.ui.wasm

import java.security.MessageDigest
import java.util.Locale

/** Keep basic validation independent from Compose and external services for JVM tests. */
internal object WasmCatalogRules {
    private val hashPattern = Regex("[0-9a-fA-F]{64}")
    private val idPattern = Regex("[a-zA-Z0-9][a-zA-Z0-9._-]{0,79}")

    fun validHash(value: String): Boolean = hashPattern.matches(value)
    fun validId(value: String): Boolean = idPattern.matches(value)

    fun validFilename(value: String): Boolean =
        value.length <= 128 && Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,122}\\.wasm").matches(value)

    fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
        .digest(bytes).joinToString("") { "%02x".format(Locale.US, it.toInt() and 0xff) }

    fun validWasm(bytes: ByteArray): Boolean =
        bytes.size >= 8 && bytes[0] == 0.toByte() && bytes[1] == 'a'.code.toByte() &&
            bytes[2] == 's'.code.toByte() && bytes[3] == 'm'.code.toByte() &&
            bytes[4] == 1.toByte() && bytes[5] == 0.toByte() &&
            bytes[6] == 0.toByte() && bytes[7] == 0.toByte()
}

