package com.github.deadknight.aaproxycompanion.car.wasmui

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.github.deadknight.aaproxycompanion.service.WService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

internal data class UiRegistration(val id: String, val port: Int, val topic: String) {
    init { require(id.matches(Regex("[A-Za-z0-9_-]{1,96}"))); require(port in 24120..24151); require(topic.matches(Regex("[A-Za-z0-9._-]{1,96}"))) }
    val identity get() = "$id:$port:$topic"
}
internal fun ByteArray.hex() = joinToString("") { "%02x".format(it.toInt() and 255) }
internal fun unhex(s: String): ByteArray {
    require(s.length % 2 == 0 && s.length <= 24000 && s.matches(Regex("[0-9a-fA-F]*")))
    return ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
}
internal fun deriveUiKey(value: String): ByteArray {
    val bytes = value.toByteArray(Charsets.UTF_8)
    require(bytes.size in 1..1024 && value != "revoke" && value.none { it.isISOControl() })
    return if (value.matches(Regex("[0-9a-fA-F]{64}"))) unhex(value)
    else MessageDigest.getInstance("SHA-256").digest("AAP-APP-1 passphrase\u0000".toByteArray(Charsets.UTF_8) + bytes)
}

/** Key material remains local to this app; ciphertext stored under noBackupFilesDir. */
internal class UiKeys(context: Context) {
    companion object {
        private val changes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        val pairingChanges = changes.asSharedFlow()
    }
    private val dir = java.io.File(context.noBackupFilesDir, "wasm-ui-keys")
    private fun file(r: UiRegistration) = java.io.File(dir, MessageDigest.getInstance("SHA-256").digest(r.identity.toByteArray()).hex())
    private fun secret(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val alias = "wasm_car_ui_keys_v1"
        (ks.getKey(alias, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    fun put(r: UiRegistration, key: ByteArray) {
        require(key.size == 32); dir.mkdirs()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, secret()); updateAAD(r.identity.toByteArray()) }
        val out = JSONObject().put("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .put("data", Base64.encodeToString(cipher.doFinal(key), Base64.NO_WRAP)).toString()
        val dest = android.util.AtomicFile(file(r)); val stream = dest.startWrite()
        try { stream.write(out.toByteArray()); dest.finishWrite(stream) } catch (t: Throwable) { dest.failWrite(stream); throw t }
        changes.tryEmit(Unit)
    }
    fun get(r: UiRegistration): ByteArray? = runCatching {
        val f = file(r); if (!f.isFile || f.length() > 512) return null
        val j = JSONObject(f.readText())
        Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.DECRYPT_MODE, secret(), GCMParameterSpec(128, Base64.decode(j.getString("iv"), Base64.NO_WRAP)))
            updateAAD(r.identity.toByteArray())
        }.doFinal(Base64.decode(j.getString("data"), Base64.NO_WRAP)).also { require(it.size == 32) }
    }.getOrNull()
    fun hasPairing(r: UiRegistration): Boolean = file(r).isFile
    fun remove(r: UiRegistration) {
        android.util.AtomicFile(file(r)).delete()
        changes.tryEmit(Unit)
    }
}

internal suspend fun registrations(): List<UiRegistration> = withContext(Dispatchers.IO) {
    val response = WService.instance().webApi.wasmUiRegistrations()
    check(response.isSuccessful) { "WASM UI discovery unavailable (${response.code()})" }
    val j = JSONObject(response.body()?.use { it.string() } ?: error("Empty discovery response"))
    UiProtocol.array(j.getJSONArray("services"), 32).map { UiRegistration(it.getString("id"), it.getInt("port"), it.getString("topic")) }
}

/** The REST protocol signs both directions; no unauthenticated fallback or automatic mutation retry. */
internal class UiSession(val registration: UiRegistration, private val key: ByteArray) {
    private var session: String? = null
    private var context = ""
    private var sequence = 1L
    private fun mac(s: String): String = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(key, "HmacSHA256")) }.doFinal(s.toByteArray(Charsets.UTF_8)).hex()
    private fun verify(actual: String, expected: String) = check(MessageDigest.isEqual(actual.toByteArray(), expected.toByteArray())) { "Invalid authenticated reply" }
    private suspend fun frame(text: String): JSONObject = withContext(Dispatchers.IO) {
        val request = JSONObject().put("frame", text).apply { session?.let { put("session", it) } }
        val response = WService.instance().webApi.wasmUiFrame(request.toString().toRequestBody("application/json".toMediaType()))
        check(response.isSuccessful) { "App services rejected (${response.code()}); check pairing and reconnect" }
        val raw = response.body()?.use { it.string() } ?: error("Empty app-services reply")
        require(raw.length <= 32768)
        JSONObject(raw)
    }
    suspend fun open() {
        check(session == null)
        val nonce = ByteArray(16).also { SecureRandom().nextBytes(it) }.hex()
        val hello = frame("HELLO ${registration.port} ${registration.topic} $nonce")
        val fields = hello.getString("frame").split(' ')
        require(fields.size == 3 && fields[0] == "AUTH" && fields[1].matches(Regex("[0-9a-f]{32}")))
        require(hello.getString("session") == fields[1])
        context = "AAP-APP-REST-1 ${registration.port} ${registration.topic} $nonce ${fields[1]}"
        verify(fields[2], mac("server $context"))
        session = fields[1]
        try {
            val ready = frame("OK ${mac("client $context")}")
            require(ready.getString("session") == session)
            verify(ready.getString("frame"), "READY ${mac("ready $context")}")
            sequence = 1
        } catch (t: Throwable) { session = null; throw t }
    }
    suspend fun command(command: String): JSONObject {
        require(command.toByteArray().size in 1..256)
        try {
            if (session == null) open()
            val body = "REQ $sequence ${command.toByteArray(Charsets.UTF_8).hex()}"
            val reply = frame("$body ${mac("$context $body")}")
            require(reply.getString("session") == session)
            val f = reply.getString("frame").split(' ')
            require(f.size == 4 && f[0] == "RES" && f[1] == sequence.toString())
            verify(f[3], mac("$context RES ${f[1]} ${f[2]}"))
            sequence++
            val result = JSONObject(unhex(f[2]).toString(Charsets.UTF_8))
            return result
        } catch (t: Throwable) { session = null; throw t }
    }
    suspend fun close() {
        if (session != null) try { command("@ui/close") } catch (c: CancellationException) { throw c } catch (_: Exception) { } finally { session = null }
    }
}
