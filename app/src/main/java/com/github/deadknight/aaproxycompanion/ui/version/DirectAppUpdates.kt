package com.github.deadknight.aaproxycompanion.ui.version

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.github.deadknight.aaproxycompanion.service.Serializer
import com.github.deadknight.aaproxycompanion.service.apis.VemApi
import com.github.deadknight.aaproxycompanion.service.apis.models.AppVersionInfo
import okhttp3.Dns
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.IOException
import java.net.Proxy
import java.util.concurrent.TimeUnit

/** Public APK recovery endpoint: deliberately independent of AA transport and attestation. */
internal object DirectAppUpdates {
    fun client(context: Context): OkHttpClient {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        fun validated(network: android.net.Network): Boolean =
            cm.getNetworkCapabilities(network)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        val network = cm.activeNetwork?.takeIf { validated(it) }
            ?: cm.allNetworks.firstOrNull { validated(it) }
        val builder = OkHttpClient.Builder().proxy(Proxy.NO_PROXY)
            .connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS)
            .followSslRedirects(false)
            .addNetworkInterceptor { chain ->
                if (!chain.request().url.isHttps) throw IOException("APK update requires HTTPS")
                chain.proceed(chain.request())
            }
        if (network != null) {
            builder.socketFactory(network.socketFactory)
            builder.dns(object : Dns {
                override fun lookup(hostname: String) = network.getAllByName(hostname).toList()
            })
        }
        return builder.build()
    }

    suspend fun fetch(context: Context): AppVersionInfo {
        val api = Retrofit.Builder().baseUrl("https://aap.opencharge.top/")
            .client(client(context).newBuilder().callTimeout(45, TimeUnit.SECONDS).build())
            .addConverterFactory(MoshiConverterFactory.create(Serializer.moshi))
            .build().create(VemApi::class.java)
        val response = api.getAppVersion()
        if (!response.isSuccessful) throw IOException("APK version service: HTTP ${response.code()}")
        return response.body() ?: throw IOException("Empty APK version response")
    }
}
