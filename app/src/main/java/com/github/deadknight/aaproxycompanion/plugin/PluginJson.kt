package com.github.deadknight.aaproxycompanion.plugin

import com.github.deadknight.aaproxycompanion.service.SerializerMoshi

object PluginJson {
    inline fun <reified T> encode(value: T): String {
        return SerializerMoshi.moshiKotlin.adapter(T::class.java).toJson(value)
    }

    inline fun <reified T> decode(json: String): T? {
        return try {
            SerializerMoshi.moshiKotlin.adapter(T::class.java).fromJson(json)
        } catch (ex: Exception) {
            null
        }
    }
}