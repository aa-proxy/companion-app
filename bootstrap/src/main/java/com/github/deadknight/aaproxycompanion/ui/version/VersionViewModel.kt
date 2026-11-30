package com.github.deadknight.aaproxycompanion.ui.version

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.github.deadknight.aaproxycompanion.BuildConfig
import com.github.deadknight.aaproxycompanion.R
import com.github.deadknight.aaproxycompanion.service.ServiceResult
import com.github.deadknight.aaproxycompanion.service.WService
import com.github.deadknight.aaproxycompanion.service.apis.models.AppVersionInfo
import com.github.deadknight.aaproxycompanion.service.apis.models.SETTINGS_KEYS
import com.github.deadknight.aaproxycompanion.service.apis.models.SettingsCache
import com.github.deadknight.aaproxycompanion.service.apis.models.SettingsData
import com.github.deadknight.aaproxycompanion.ui.AppVersion
import com.github.deadknight.aaproxycompanion.ui.BinaryDownloader
import com.github.deadknight.aaproxycompanion.ui.ComposableLifecycleHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.MediaType
import okhttp3.RequestBody
import okio.Buffer
import okio.BufferedSink
import okio.ForwardingSource
import okio.source
import java.io.File
import java.security.MessageDigest

class VersionViewModel : ViewModel() {
    private val _settingsKeys = MutableStateFlow(mutableStateMapOf<SETTINGS_KEYS, String>())
    val settingsKeys = _settingsKeys.asStateFlow()

    private val _progressText = MutableStateFlow(mutableStateOf(""))
    val progressText = _progressText.asStateFlow()

    private val _isLoading = MutableStateFlow(mutableStateOf(false))
    val isLoading = _isLoading.asStateFlow()

    private val _error = MutableStateFlow(mutableStateOf(false))
    val error = _error.asStateFlow()

    private val _appVersion = MutableStateFlow(mutableStateOf(AppVersionInfo("", "", "", "")))
    val appVersion = _appVersion.asStateFlow()

    private val _downloadProgress = MutableStateFlow(mutableFloatStateOf(1f))
    val downloadProgress = _downloadProgress.asStateFlow()

    var settingsData = SettingsData()

    lateinit var navController: NavController

    private var pendingApkFile: File? = null

    private val _isDownloading = MutableStateFlow(mutableStateOf(false))
    val isDownloading = _isDownloading.asStateFlow()
    val downloader = BinaryDownloader(isDownloading = _isDownloading)

    private val _openUnknownSourcesSettings = MutableSharedFlow<Unit>()
    val openUnknownSourcesSettings = _openUnknownSourcesSettings.asSharedFlow()

    @Composable
    fun Init(navController: NavController) {
        this.navController = navController

        ComposableLifecycleHandler { event ->
            if (event == Lifecycle.Event.ON_START) {
                settingsData = SettingsCache.getSettings(navController.context)
                settingsData.map.keys.forEach { key ->
                    _settingsKeys.value[key] = settingsData.map[key] ?: ""
                }
                getVersionInfo()
            }
            else if (event == Lifecycle.Event.ON_STOP) {
            }
        }
    }

    fun clearState() {
        _error.value.value = false
        _isLoading.value.value = true
    }

    fun updateField(key: SETTINGS_KEYS, value: String) {
        SettingsCache.setSetting(navController.context, key, value)
    }

    fun getVersionInfo() {
        clearState()

        viewModelScope.launch(Dispatchers.IO) {
            val resultAppVersion = WService.call {
                WService.instance().vemApi.getAppVersion()
            }
            when (resultAppVersion) {
                is ServiceResult.Success -> {
                    _appVersion.value.value = resultAppVersion.value
                    _isLoading.value.value = false
                }
                else -> {
                    _isLoading.value.value = false
                    error.value.value = true
                }
            }
        }
    }

    fun startAppUpdate() {
        clearState()

        var url = ""
        val isOnBetaChannel = SettingsCache.getSetting(navController.context, SETTINGS_KEYS.APP_BETA_CHANNEL).toBoolean()
        if(isOnBetaChannel)
            url = _appVersion.value.value.betaUrl
        else
            url = _appVersion.value.value.url

        viewModelScope.launch {
            _progressText.value.value = navController.context.getString(R.string.downloading)
            val result = downloader.downloadToTempFileSuspend(
                url = url,
                outputDir = navController.context.cacheDir.resolve("updates"),
                finalFileName = "companion.apk",
                onProgress = { downloaded, total ->
                    val progress = total?.let { downloaded.toFloat() / it.toFloat() }
                    _downloadProgress.value.floatValue = progress ?: 0f
                }
            )
            result.onSuccess { file ->
                _isLoading.value.value = false
                _progressText.value.value = navController.context.getString(R.string.downloaded_installing)

                onApkDownloaded(file)
            }.onFailure { error ->
                _isLoading.value.value = false
                _progressText.value.value = error.message ?: navController.context.getString(R.string.download_failed)
            }
        }
    }

    fun isAppVersionOlder(): Boolean {
        try {
            val appVersion = AppVersion.parse(BuildConfig.VERSION_NAME)
            val latestAppVersion = AppVersion.parse(_appVersion.value.value.version)
            val latestBetaAppVersion = AppVersion.parse(_appVersion.value.value.betaVersion)

            val isOnBetaChannel = SettingsCache.getSetting(navController.context, SETTINGS_KEYS.APP_BETA_CHANNEL).toBoolean()
            if(isOnBetaChannel)
                return latestBetaAppVersion > appVersion
            else
                return latestAppVersion > appVersion
        }
        catch (ex: Exception) {
            return false
        }
    }

    fun File.sha256(): String {
        val digest = MessageDigest.getInstance("SHA-256")

        inputStream().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)

            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                digest.update(buffer, 0, read)
            }
        }

        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun File.asRequestBodyWithProgress(
        contentType: MediaType,
        progressListener: (progress: Float) -> Unit
    ): RequestBody {
        return object : RequestBody() {
            private val length = length()

            override fun contentType() = contentType

            override fun contentLength() = length

            override fun writeTo(sink: BufferedSink) {
                source().use { source ->
                    sink.writeAll(object : ForwardingSource(source) {
                        var totalBytes: Long = 0

                        override fun read(sink: Buffer, byteCount: Long): Long {
                            val bytesRead = super.read(sink, byteCount)
                            totalBytes += bytesRead
                            progressListener((totalBytes.toFloat() / length.toFloat()))
                            return bytesRead
                        }
                    })
                }
            }
        }
    }

    fun isUpToDate(): Boolean {
        try {
            val appVersion = AppVersion.parse(BuildConfig.VERSION_NAME)
            val latestAppVersion = AppVersion.parse(_appVersion.value.value.version)

            return (appVersion == latestAppVersion)
        }
        catch (ex: Exception) {
            return false
        }
    }

    fun onApkDownloaded(file: File) {
        pendingApkFile = file

        if (navController.context.startApkInstallerAsKing(file)) {
            _progressText.value.value = ""
            return
        }

        if (navController.context.canInstallUnknownApps()) {
            navController.context.startApkInstaller(file)
            _progressText.value.value = ""
        } else {
            viewModelScope.launch {
                _openUnknownSourcesSettings.emit(Unit)
            }

            _progressText.value.value =
                navController.context.getString(R.string.allow_unknown_apps_then_retry)
        }
    }

    fun onReturnedFromUnknownSourcesSettings(context: Context) {
        val file = pendingApkFile ?: return

        pendingApkFile = null

        if (context.startApkInstallerAsKing(file)) {
            _progressText.value.value = context.getString(R.string.downloaded_installing)
            return
        }

        if (context.canInstallUnknownApps()) {
            context.startApkInstaller(file)
            _progressText.value.value =
                context.getString(R.string.downloaded_installing)
        } else {
            _progressText.value.value =
                context.getString(R.string.allow_unknown_apps_then_retry)
        }
    }

    private fun Context.startApkInstallerAsKing(file: File): Boolean {
        if (!file.exists()) return false

        val fileUri = getApkUri(file) ?: return false

        val intent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
            setData(fileUri)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
            putExtra(Intent.EXTRA_INSTALLER_PACKAGE_NAME, "com.android.vending")
        }

        return try {
            startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun Context.getApkUri(file: File): Uri? {
        val authorities = listOf(
            "$packageName.fileprovider",
            "$packageName.provider"
        )

        for (authority in authorities) {
            try {
                return FileProvider.getUriForFile(this, authority, file)
            } catch (_: IllegalArgumentException) {
            }
        }

        return null
    }

    fun stopLoading() {
        _isLoading.value.value = false
    }
}
