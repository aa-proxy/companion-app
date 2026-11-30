package com.github.deadknight.aaproxycompanion.service

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkInfo
import android.os.Build
import com.chuckerteam.chucker.api.ChuckerInterceptor
import com.chuckerteam.chucker.api.ExtendedChuckerCollector
import com.chuckerteam.chucker.api.RetentionManager
import com.github.deadknight.aaproxycompanion.security.CompanionSecureApi
import com.github.deadknight.aaproxycompanion.BuildConfig
import com.github.deadknight.aaproxycompanion.service.adapter.BigDecimalAdapter
import com.github.deadknight.aaproxycompanion.service.adapter.BigIntegerAdapter
import com.github.deadknight.aaproxycompanion.service.adapter.ByteArrayAdapter
import com.github.deadknight.aaproxycompanion.service.adapter.LocalDateAdapter
import com.github.deadknight.aaproxycompanion.service.adapter.LocalDateTimeAdapter
import com.github.deadknight.aaproxycompanion.service.adapter.OffsetDateTimeAdapter
import com.github.deadknight.aaproxycompanion.service.adapter.URIAdapter
import com.github.deadknight.aaproxycompanion.service.adapter.UUIDAdapter
import com.squareup.moshi.Moshi
import com.squareup.moshi.adapters.Rfc3339DateJsonAdapter
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Dns
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.converter.scalars.ScalarsConverterFactory
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.Proxy
import java.util.Date
import java.util.concurrent.TimeUnit

object Serializer {
    @JvmStatic
    val moshiBuilder: Moshi.Builder = Moshi.Builder()
        .add(OffsetDateTimeAdapter())
        .add(LocalDateTimeAdapter())
        .add(LocalDateAdapter())
        .add(UUIDAdapter())
        .add(ByteArrayAdapter())
        .add(URIAdapter())
        .add(BigDecimalAdapter())
        .add(BigIntegerAdapter())

    @JvmStatic
    val moshi: Moshi by lazy {
        moshiBuilder.build()
    }
}

/*object StringNullFactory {
    @FromJson
    fun fromJson(reader: JsonReader): String? {
        if (reader.peek() != JsonReader.Token.NULL) {
            return reader.nextString()
        }
        reader.nextNull<Unit>()
        return ""
    }
}*/

object SerializerMoshi {
    @JvmStatic
    val moshiKotlin: Moshi by lazy {
        Serializer.moshiBuilder
            //.add(StringNullFactory)
            .add(KotlinJsonAdapterFactory())
            .add(Date::class.java, Rfc3339DateJsonAdapter())
            .build()
    }
}

class ServiceCreator(
    context: Context,
    baseUrl: String, debug: Boolean,
    tokenInterceptor: Interceptor?,
    vecInterceptor: VecRoutingInterceptor?,
    proxy: Proxy? = null
) {
    private val client: OkHttpClient
    private val noTokenClient: OkHttpClient
    private val retrofitBuilder: Retrofit.Builder
    fun <S> createService(serviceClass: Class<S>?): S {
        val retrofit = retrofitBuilder.client(client).build()
        return retrofit.create(serviceClass)
    }

    init {
        val logging = HttpLoggingInterceptor()
        setOf(
            "Authorization",
            "Cookie",
            "Set-Cookie",
            "X-Companion-Id",
            "X-Companion-Challenge",
            "X-Companion-Signature",
            "X-Companion-Version-Code",
            "X-API-Key"
        ).forEach { logging.redactHeader(it) }
        val builder: OkHttpClient.Builder = OkHttpClient.Builder()
            .writeTimeout(1, TimeUnit.MINUTES)
            .readTimeout(1, TimeUnit.MINUTES)
            .connectTimeout(1, TimeUnit.MINUTES)
        builder.addInterceptor(
            logging.setLevel(
                if (BuildConfig.DEBUG && debug) HttpLoggingInterceptor.Level.HEADERS else HttpLoggingInterceptor.Level.NONE
            )
        )
        if(BuildConfig.DEBUG) {
            val collector = ExtendedChuckerCollector(
                context = context,
                showNotification = true,
                retentionPeriod = RetentionManager.Period.ONE_HOUR
            )

            @Suppress("MagicNumber")
            val chuckerInterceptor = ChuckerInterceptor.Builder(context)
                .collector(collector)
                .maxContentLength(250_000L)
                .redactHeaders(
                    setOf(
                        "Authorization",
                        "Cookie",
                        "Set-Cookie",
                        "X-Companion-Id",
                        "X-Companion-Challenge",
                        "X-Companion-Signature",
                        "X-Companion-Version-Code",
                        "X-API-Key"
                    )
                )
                .skipPaths("anything")
                .alwaysReadResponseBody(false)
                .build()

            builder
                // Add a ChuckerInterceptor instance to your OkHttp client as an application or a network interceptor.
                // Learn more about interceptor types here – https://square.github.io/okhttp/interceptors.
                // "activeForType" is needed only in this sample to control it from the UI.
                .addInterceptor(chuckerInterceptor)
                .addNetworkInterceptor(chuckerInterceptor)
            //builder.addInterceptor(ChuckerInterceptor(context))
        }
        vecInterceptor?.let {
            builder.addInterceptor(it)
        }
        if(proxy != null)
            builder.proxy(proxy)
        noTokenClient = builder.build()
        if (tokenInterceptor != null) {
            builder.addInterceptor(tokenInterceptor)
        }
        // Only the remote EV API uses this attested authentication layer.
        // Local AA reverse-proxy and SWUpdate clients remain untouched.
        if (baseUrl.startsWith("https://aap.opencharge.top/")) {
            builder.followRedirects(false).followSslRedirects(false)
            builder.addInterceptor(CompanionSecureApi.networkInterceptor(context))
        }
        client = builder.build()

        retrofitBuilder = Retrofit.Builder()
            .baseUrl(baseUrl)
            .addConverterFactory(ScalarsConverterFactory.create())
            .addConverterFactory(MoshiConverterFactory.create(Serializer.moshi))
    }

    fun getClient() : OkHttpClient {
        return client
    }

    fun getNoTokenClient() : OkHttpClient {
        return noTokenClient
    }
}

class WifiOnlyServiceCreator(
    connectivityManager: ConnectivityManager,
    baseUrl: String, debug: Boolean,
    tokenInterceptor: Interceptor?
) {
    private val client: OkHttpClient
    private val noTokenClient: OkHttpClient
    private val retrofitBuilder: Retrofit.Builder
    private lateinit var foundNetwork: Network
    fun <S> createService(serviceClass: Class<S>?): S {
        val retrofit = retrofitBuilder.client(client).build()
        return retrofit.create(serviceClass)
    }

    init {
        val logging = HttpLoggingInterceptor()
        setOf(
            "Authorization",
            "Cookie",
            "Set-Cookie",
            "X-Companion-Id",
            "X-Companion-Challenge",
            "X-Companion-Signature",
            "X-Companion-Version-Code",
            "X-API-Key"
        ).forEach { logging.redactHeader(it) }
        val builder: OkHttpClient.Builder = OkHttpClient.Builder()
            .writeTimeout(1, TimeUnit.MINUTES)
            .readTimeout(1, TimeUnit.MINUTES)
            .connectTimeout(1, TimeUnit.MINUTES)
        builder.addInterceptor(
            logging.setLevel(
                if (BuildConfig.DEBUG && debug) HttpLoggingInterceptor.Level.HEADERS else HttpLoggingInterceptor.Level.NONE
            )
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val networks: Array<Network> = connectivityManager.getAllNetworks()

            for (network in networks) {
                val netInfo: NetworkInfo? = connectivityManager.getNetworkInfo(network)
                if (netInfo?.type == ConnectivityManager.TYPE_WIFI) {
                    // works as expected and route traffic throw wifi

                    foundNetwork = network

                    val wifiDns = object : Dns {
                        override fun lookup(hostname: String): List<InetAddress> {
                            val socket = DatagramSocket()
                            foundNetwork.bindSocket(socket)  // Ensures DNS goes over Wi-Fi
                            socket.close()

                            // Use system DNS (but now bound to Wi-Fi)
                            return Dns.SYSTEM.lookup(hostname)
                        }
                    }

                    // not works, route traffic in same way
                    builder.dns(wifiDns)
                    builder.proxy(Proxy.NO_PROXY);
                    builder.socketFactory(network.socketFactory);
                    //builder.socketFactory(ChosenNetworkSocketFactory(foundNetwork))
                    break
                }
            }
        }
        noTokenClient = builder.build()
        if (tokenInterceptor != null) {
            builder.addInterceptor(tokenInterceptor)
        }
        client = builder.build()

        retrofitBuilder = Retrofit.Builder()
            .baseUrl(baseUrl)
            .addConverterFactory(ScalarsConverterFactory.create())
            .addConverterFactory(MoshiConverterFactory.create(Serializer.moshi))
    }

    fun getClient() : OkHttpClient {
        return client
    }

    fun getNoTokenClient() : OkHttpClient {
        return noTokenClient
    }
}