package com.github.deadknight.aaproxycompanion.ui.shared

import android.app.Activity
import androidx.fragment.app.Fragment
import com.squareup.moshi.Moshi
//import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

fun <T> Moshi.fromJson(clazz: Class<T>, json: String): T {
    return this.adapter(clazz).fromJson(json) ?: clazz.newInstance()
}

fun <T> Moshi.toJson(clazz: Class<T>, data: T): String {
    return this.adapter(clazz).toJson(data)
}

fun <T> Fragment.moshiFromJson(clazz: Class<T>, json: String): T {
    val moshi = Moshi.Builder()/*.add(KotlinJsonAdapterFactory())*/.build()
    return moshi.fromJson(clazz, json)
}

fun <T> Fragment.moshiToJson(clazz: Class<T>, data: T): String {
    val moshi = Moshi.Builder()/*.add(KotlinJsonAdapterFactory())*/.build()
    return moshi.toJson(clazz, data)
}

fun <T> Activity.moshiFromJson(clazz: Class<T>, json: String): T {
    val moshi = Moshi.Builder()/*.add(KotlinJsonAdapterFactory())*/.build()
    return moshi.fromJson(clazz, json)
}

fun <T> Activity.moshiToJson(clazz: Class<T>, data: T): String {
    val moshi = Moshi.Builder()/*.add(KotlinJsonAdapterFactory())*/.build()
    return moshi.toJson(clazz, data)
}