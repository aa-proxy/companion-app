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

    fun wasmFormat(bytes: ByteArray): String? {
        if (bytes.size < 8 || !bytes.copyOfRange(0, 4).contentEquals(byteArrayOf(0, 97, 115, 109))) return null
        val version = bytes.copyOfRange(4, 8)
        return when {
            version.contentEquals(byteArrayOf(1, 0, 0, 0)) -> "core"
            version.contentEquals(byteArrayOf(13, 0, 1, 0)) -> "component"
            else -> null
        }
    }

    fun validWasm(bytes: ByteArray): Boolean = wasmFormat(bytes) != null

    private val numericVersion = Regex("(0|[1-9][0-9]{0,5})(\\.(0|[1-9][0-9]{0,5})){2,3}")
    fun versionAtLeast(actual: String, minimum: String): Boolean {
        if (!numericVersion.matches(actual) || !numericVersion.matches(minimum)) return false
        val a = actual.split('.').map { it.toInt() }
        val b = minimum.split('.').map { it.toInt() }
        for (i in 0..3) {
            val av = a.getOrElse(i) { 0 }
            val bv = b.getOrElse(i) { 0 }
            if (av != bv) return av > bv
        }
        return true
    }
}

