package com.github.deadknight.aaproxycompanion.ui.wasm

import android.content.ContentResolver
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.IOException

/** Mirrors the exact file-name and size restrictions in src/wasm_hooks_web.rs. */
internal object WasmImport {
    const val MAX_BYTES: Int = 16 * 1024 * 1024
    private val safeName = Regex("""[A-Za-z0-9][A-Za-z0-9._-]{0,122}\.wasm""")

    fun validName(name: String): Boolean = name.length <= 128 && safeName.matches(name)

    /** Read a SAF Uri with a strict limit, instead of trusting its claimed size. */
    fun readBytes(resolver: ContentResolver, uri: Uri): ByteArray {
        val input = resolver.openInputStream(uri) ?: throw IOException("Cannot open selected file")
        return input.use { stream ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var size = 0
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                if (count == 0) continue
                if (count > MAX_BYTES - size) throw IOException("Maximum WASM size is 16 MiB")
                out.write(buffer, 0, count)
                size += count
            }
            val bytes = out.toByteArray()
            if (bytes.size < 8 || bytes[0] != 0.toByte() ||
                bytes[1] != 'a'.code.toByte() || bytes[2] != 's'.code.toByte() ||
                bytes[3] != 'm'.code.toByte()
            ) throw IOException("Selected file has no WebAssembly header")
            bytes
        }
    }
}
