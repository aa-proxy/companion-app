package com.github.deadknight.aaproxycompanion.ui.shared

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.net.Network
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.car.app.connection.CarConnection
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.Observer
import com.github.deadknight.aaproxycompanion.R
import com.github.deadknight.aaproxycompanion.security.CompanionSecureApi
import com.github.deadknight.aaproxycompanion.service.ServiceResult
import com.github.deadknight.aaproxycompanion.service.WService
import com.github.deadknight.aaproxycompanion.service.apis.models.C
import com.github.deadknight.aaproxycompanion.service.apis.models.CP
import com.github.deadknight.aaproxycompanion.service.apis.models.SETTINGS_KEYS
import com.github.deadknight.aaproxycompanion.ui.settings.SettingsCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.ResponseBody
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.Socket
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import java.util.zip.GZIPInputStream
import javax.net.SocketFactory
import kotlin.coroutines.resume
import kotlin.random.Random

val VEM_URL = listOf("https://aap.opencharge.top/")
const val WEB_URL = "http://10.0.0.1"

class Ref<T>(var obj: T)

class ChosenNetworkSocketFactory(val foundNetwork: Network) : SocketFactory() {

    override fun createSocket(): Socket {
        val socket = Socket()
        try {
            foundNetwork.bindSocket(socket)
            return socket
        } catch (ex: Exception) {}
        return SocketFactory.getDefault().createSocket()
    }

    override fun createSocket(host: String?, port: Int): Socket {
        val socket = Socket(host, port)
        try {
            foundNetwork.bindSocket(socket)
            return socket
        } catch (ex: Exception) {}
        return SocketFactory.getDefault().createSocket(host, port)
    }

    override fun createSocket(
        host: String?,
        port: Int,
        localHost: InetAddress?,
        localPort: Int
    ): Socket {
        val socket = Socket(host, port, localHost, localPort)
        try {
            foundNetwork.bindSocket(socket)
            return socket
        } catch (ex: Exception) {}
        return SocketFactory.getDefault().createSocket(host, port, localHost, localPort)
    }

    override fun createSocket(host: InetAddress?, port: Int): Socket {
        val socket = Socket()
        try {
            foundNetwork.bindSocket(socket)
            return socket
        } catch (ex: Exception) {}
        return SocketFactory.getDefault().createSocket(host, port)
    }

    override fun createSocket(
        address: InetAddress?,
        port: Int,
        localAddress: InetAddress?,
        localPort: Int
    ): Socket {
        val socket = Socket(address, port, localAddress, localPort)
        try {
            foundNetwork.bindSocket(socket)
            return socket
        } catch (ex: Exception) {}
        return SocketFactory.getDefault().createSocket(address, port, localAddress, localPort)
    }
}

/**
 * Find the activity context. If one isn't present, an exception is thrown.
 */
fun Context.requireActivity(): Activity {
    var context = this
    while (context is ContextWrapper) {
        if (context is Activity) return context
        context = context.baseContext
    }
    throw IllegalStateException("No activity was present but it is required.")
}

/**
 * Lock the current screen orientation while composed. Release the lock when the composition is left.
 */
@Composable
fun LockScreenOrientation() {
    val context = LocalContext.current
    DisposableEffect(context) {
        // Lock the screen orientation.
        context.requireActivity().requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
        onDispose {
            // Release the the screen orientation lock.
            context.requireActivity().requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
}

@DoNotStrip
fun Context.findActivity(): ComponentActivity {
    var context = this
    while (context is ContextWrapper) {
        if (context is ComponentActivity) return context
        context = context.baseContext
    }
    throw IllegalStateException("no activity")
}

@Composable
fun KeepScreenOn() {
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val window = context.findActivity().window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
}

@Composable
fun ComposableLifecycleHandler(onEvent: ((Lifecycle.Event) -> Unit)) {
    val lifecycleOwner = LocalLifecycleOwner.current
    // If `lifecycleOwner` changes, dispose and reset the effect
    DisposableEffect(lifecycleOwner) {
        // Create an observer that triggers our remembered callbacks
        // for sending analytics events
        val observer = LifecycleEventObserver { _, event ->
            onEvent.invoke(event)
        }

        // Add the observer to the lifecycle
        lifecycleOwner.lifecycle.addObserver(observer)

        // When the effect leaves the Composition, remove the observer
        onDispose {
            onEvent.invoke(Lifecycle.Event.ON_DESTROY)
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
}

fun <K, V> Map<K, V>.toMutableStateMap(): SnapshotStateMap<K, V> {
    val stateMap = mutableStateMapOf<K, V>()
    stateMap.putAll(this)
    return stateMap
}

/**
 * The current time for the proxy's /set-time (RFC 3339). Unlike OffsetDateTime.toString(), this
 * always has the seconds, which the proxy's parser requires.
 */
fun currentTimeForProxy(): String =
    OffsetDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)

fun setTime(lifecycleScope: CoroutineScope, context: Context) {
    if(WService.instance().hasConnection()) {
        lifecycleScope.launch(Dispatchers.IO) {
            val result = WService.call {
                WService.instance().webApi.setTime(currentTimeForProxy())
            }
            when(result) {
                is ServiceResult.Success -> {}
                else -> {}
            }
        }
    }
}

fun checkC(lifecycleScope: CoroutineScope, context: Context, force: Boolean = false, onResult: (() -> Unit)? = null) {
    if(force || SettingsCache.getSetting(context, SETTINGS_KEYS.ACU).toBoolean()) {
        var lastC = 0L
        val currentTime = System.currentTimeMillis()
        try {
            val lastCStr = SettingsCache.getSetting(context, SETTINGS_KEYS.ACU_LC)
            lastCStr?.let {
                lastC = it.toLong()
            }
        } catch (_: Exception) {
        }
        if (force || ((currentTime - lastC) > 86400000)) {
            lifecycleScope.launch(Dispatchers.IO) {
                val result: ServiceResult<C> = try {
                    ServiceResult.Success(CompanionSecureApi.mitm(context))
                } catch (ex: Exception) {
                    ServiceResult.GenericError(error = ex)
                }
                when (result) {
                    is ServiceResult.Success -> {
                        if(force || result.value.sha.isNotEmpty()) {
                            val resultD = WService.call {
                                WService.instance().webApi.getC()
                            }
                            when (resultD) {
                                is ServiceResult.Success -> {
                                    if (force || (resultD.value.sha != result.value.sha)) {
                                        downloadAndSaveC(lifecycleScope, context, result.value, onResult)
                                    }
                                    else {
                                        try {
                                            onResult?.invoke()
                                        } catch (ex: Exception) {

                                        }
                                    }
                                }
                                else -> {
                                    try {
                                        onResult?.invoke()
                                    } catch (ex: Exception) {

                                    }
                                }
                            }
                        }
                        else {
                            try {
                                onResult?.invoke()
                            } catch (ex: Exception) {

                            }
                        }
                    }
                    else -> {
                        try {
                            onResult?.invoke()
                        } catch (ex: Exception) {

                        }
                    }
                }
            }
        }
        else {
            try {
                onResult?.invoke()
            } catch (ex: Exception) {

            }
        }
    }
}

private fun downloadAndSaveC(
    lifecycleScope: CoroutineScope,
    context: Context,
    c: C,
    onResult: (() -> Unit)?
) {
    lifecycleScope.launch(Dispatchers.IO) {
        try {
            val arr = CompanionSecureApi.downloadMitm(context, c.url, c.sha)
            arr.let {
                val result = WService.call {
                    val requestBody = arr.toRequestBody("application/zip".toMediaType())
                    WService.instance().webApi.postC(requestBody)
                }
                when(result) {
                    is ServiceResult.Success -> {
                        SettingsCache.setSetting(context, SETTINGS_KEYS.ACU_LC, System.currentTimeMillis().toString())
                        try {
                            onResult?.invoke()
                        } catch (ex: Exception) {

                        }
                    }
                    else -> {
                        try {
                            onResult?.invoke()
                        } catch (ex: Exception) {

                        }
                    }
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("CompanionSecureApi", "Secure MITM download failed", e)
            try {
                onResult?.invoke()
            } catch (ex: Exception) {

            }
        }
    }
}

fun ResponseBody.saveFile(destinationPath: String) {
    val destinationFile = File(destinationPath)
    byteStream().use { inputStream->
        destinationFile.outputStream().use { outputStream->
            inputStream.copyTo(outputStream)
        }
    }
}

fun ResponseBody.extractTarGz(
    onFileExtracted: (name: String, bytes: ByteArray) -> Unit
) {
    byteStream().extractTarGz(onFileExtracted)
}

fun ByteArray.extractTarGz(
    onFileExtracted: (name: String, bytes: ByteArray) -> Unit
) {
    inputStream().extractTarGz(onFileExtracted)
}

fun InputStream.extractTarGz(
    onFileExtracted: (name: String, bytes: ByteArray) -> Unit
) {
    GZIPInputStream(this).use { gzipStream ->
        TarArchiveInputStream(gzipStream).use { tarInput ->
            var entry = tarInput.nextEntry
            while (entry != null) {
                if (entry.isFile) {
                    val fileBytes = tarInput.readBytes() // read file content
                    onFileExtracted(entry.name, fileBytes)
                }
                entry = tarInput.nextEntry
            }
        }
    }
}

suspend fun Context.isAndroidAutoProjectionActive(
    timeoutMs: Long = 1500L
): Boolean {
    val appContext = applicationContext

    val type = withTimeoutOrNull(timeoutMs) {
        withContext(Dispatchers.Main.immediate) {
            suspendCancellableCoroutine<Int> { cont ->
                val carConnection = CarConnection(appContext)

                val observer = object : Observer<Int> {
                    override fun onChanged(value: Int) {
                        carConnection.type.removeObserver(this)
                        if (cont.isActive) {
                            cont.resume(value)
                        }
                    }
                }

                carConnection.type.observeForever(observer)

                cont.invokeOnCancellation {
                    GlobalScope.launch(Dispatchers.Main) {
                        try {
                            carConnection.type.removeObserver(observer)
                        } catch (_: Exception) {}
                    }
                }
            }
        }
    } ?: CarConnection.CONNECTION_TYPE_NOT_CONNECTED

    return type == CarConnection.CONNECTION_TYPE_PROJECTION
}

@Composable
fun SearchField(
    modifier: Modifier = Modifier,
    value: String,
    onValueChange: (String) -> Unit
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    OutlinedTextField(
        modifier = modifier,
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        label = {
            Text(stringResource(R.string.search))
        },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(
                    onClick = {
                        onValueChange("")
                        focusManager.clearFocus()
                        keyboardController?.hide()
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.Clear,
                        contentDescription = "Clear search"
                    )
                }
            }
        },
        keyboardOptions = KeyboardOptions(
            imeAction = ImeAction.Search
        ),
        keyboardActions = KeyboardActions(
            onSearch = {
                focusManager.clearFocus()
                keyboardController?.hide()
            }
        )
    )
}