package com.github.deadknight.aaproxycompanion.car.vec

import android.util.Base64
import android.util.Log
import org.json.JSONObject

object VecProtocol {
    private const val TAG = "VecProtocol"

    const val VERSION = 0x01

    var connected = false

    // Android -> aa-proxy-rs
    const val OP_APP_VERSION = 0x01
    const val OP_PING = 0x02
    const val OP_GET_STATUS = 0x03
    const val OP_ECHO = 0x04
    const val OP_REST_CALL = 0x05
    const val OP_REST_CALL_SYNC = 0x06
    const val OP_SUBSCRIBE_TOPIC_EVENT = 0x07
    const val OP_UNSUBSCRIBE_TOPIC_EVENT = 0x08
    const val OP_ON_SCRIPT_EVENT = 0x09

    // aa-proxy-rs -> Android
    const val OP_PONG = 0x81
    const val OP_STATUS = 0x82
    const val OP_ECHO_REPLY = 0x83
    const val OP_REST_CALL_REPLY = 0x85
    const val OP_REST_CALL_RESULT = 0x86
    const val OP_ON_TOPIC_EVENT = 0x87
    const val OP_ERROR = 0xFF

    data class Frame(
        val version: Int,
        val opcode: Int,
        val payload: ByteArray,
    )

    data class RestCallStatus(
        val requestId: String,
        val status: Int,
    )

    data class RestCallResult(
        val requestId: String,
        val payload: String,
    )

    data class TopicEvent(
        val topic: String,
        val payload: String,
    )

    fun encode(opcode: Int, payload: ByteArray = ByteArray(0)): ByteArray {
        return byteArrayOf(
            VERSION.toByte(),
            opcode.toByte(),
        ) + payload
    }

    fun encodeText(opcode: Int, text: String): ByteArray {
        return encode(opcode, text.toByteArray(Charsets.UTF_8))
    }

    fun encodePing(text: String = "ping"): ByteArray {
        return encodeText(OP_PING, text)
    }

    fun encodeGetStatus(): ByteArray {
        return encode(OP_GET_STATUS)
    }

    fun encodeEcho(text: String): ByteArray {
        return encodeText(OP_ECHO, text)
    }

    fun encodeRestCall(
        method: String,
        path: String,
        body: String = "",
        headers: Map<String, String> = emptyMap(),
        bodyBytes: ByteArray? = null,
    ): ByteArray {
        val json = JSONObject()
            .put("method", method)
            .put("path", path)
            .put("headers", JSONObject(headers))
            .put("body", body)

        if (bodyBytes != null) {
            json.put("body_base64", Base64.encodeToString(bodyBytes, Base64.NO_WRAP))
        }

        return encodeText(OP_REST_CALL, json.toString())
    }

    fun encodeSubscribeTopic(topic: String): ByteArray {
        val json = JSONObject()
            .put("topic", topic)
            .toString()

        return encodeText(OP_SUBSCRIBE_TOPIC_EVENT, json)
    }

    fun encodeUnsubscribeTopic(topic: String): ByteArray {
        val json = JSONObject()
            .put("topic", topic)
            .toString()

        return encodeText(OP_UNSUBSCRIBE_TOPIC_EVENT, json)
    }

    fun encodeScriptEvent(topic: String, payload: String): ByteArray {
        val json = JSONObject()
            .put("topic", topic)
            .put("payload", payload)
            .toString()

        return encodeText(OP_ON_SCRIPT_EVENT, json)
    }

    fun decode(bytes: ByteArray): Frame? {
        if (bytes.size < 2) {
            Log.i(TAG, "VEC frame too short len=${bytes.size}")
            return null
        }

        val version = bytes[0].toInt() and 0xFF
        val opcode = bytes[1].toInt() and 0xFF

        if (version != VERSION) {
            Log.i(TAG, "VEC invalid version=$version expected=$VERSION")
            return null
        }

        return Frame(
            version = version,
            opcode = opcode,
            payload = bytes.copyOfRange(2, bytes.size),
        )
    }

    fun payloadText(frame: Frame): String {
        return frame.payload.toString(Charsets.UTF_8)
    }

    fun payloadJson(frame: Frame): JSONObject? {
        return runCatching {
            JSONObject(payloadText(frame))
        }.onFailure {
            Log.i(TAG, "Invalid JSON payload for ${opcodeName(frame.opcode)}: ${it.message}")
        }.getOrNull()
    }

    fun parseRestCallStatus(frame: Frame): RestCallStatus? {
        val json = payloadJson(frame) ?: return null

        return RestCallStatus(
            requestId = json.optString("request_id"),
            status = json.optInt("status"),
        )
    }

    fun parseRestCallResult(frame: Frame): RestCallResult? {
        val json = payloadJson(frame) ?: return null

        return RestCallResult(
            requestId = json.optString("request_id"),
            payload = json.optString("payload"),
        )
    }

    fun parseTopicEvent(frame: Frame): TopicEvent? {
        val json = payloadJson(frame) ?: return null

        return TopicEvent(
            topic = json.optString("topic"),
            payload = json.optString("payload"),
        )
    }

    /*fun opcodeName(opcode: Int): String {
        return when (opcode) {
            OP_PING -> "PING"
            OP_GET_STATUS -> "GET_STATUS"
            OP_ECHO -> "ECHO"
            OP_REST_CALL -> "REST_CALL"
            OP_SUBSCRIBE_TOPIC_EVENT -> "SUBSCRIBE_TOPIC_EVENT"
            OP_UNSUBSCRIBE_TOPIC_EVENT -> "UNSUBSCRIBE_TOPIC_EVENT"
            OP_ON_SCRIPT_EVENT -> "ON_SCRIPT_EVENT"

            OP_PONG -> "PONG"
            OP_STATUS -> "STATUS"
            OP_ECHO_REPLY -> "ECHO_REPLY"
            OP_REST_CALL_REPLY -> "REST_CALL_REPLY"
            OP_REST_CALL_RESULT -> "REST_CALL_RESULT"
            OP_ON_TOPIC_EVENT -> "ON_TOPIC_EVENT"
            OP_ERROR -> "ERROR"

            else -> "UNKNOWN_0x${opcode.toString(16)}"
        }
    }*/

    fun opcodeName(opcode: Int): String = opcode.toString()
}