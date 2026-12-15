package com.github.deadknight.aaproxycompanion.ui.version

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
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
import com.github.deadknight.aaproxycompanion.service.apis.models.ReleaseAsset
import com.github.deadknight.aaproxycompanion.service.apis.models.ReleaseInfo
import com.github.deadknight.aaproxycompanion.service.apis.models.SETTINGS_KEYS
import com.github.deadknight.aaproxycompanion.service.apis.models.SettingsData
import com.github.deadknight.aaproxycompanion.service.apis.models.Version
import com.github.deadknight.aaproxycompanion.ui.settings.SettingsCache
import com.github.deadknight.aaproxycompanion.ui.shared.AppVersion
import com.github.deadknight.aaproxycompanion.ui.shared.BinaryDownloader
import com.github.deadknight.aaproxycompanion.ui.shared.ComposableLifecycleHandler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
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

    private val _showChangelogDialog = MutableStateFlow(mutableStateOf(false))
    val showChangelogDialog = _showChangelogDialog.asStateFlow()

    private val _showBoardDialog = MutableStateFlow(mutableStateOf(false))
    val showBoardDialog = _showBoardDialog.asStateFlow()

    private val _showVersionDialog = MutableStateFlow(mutableStateOf(false))
    val showVersionDialog = _showVersionDialog.asStateFlow()

    private val _isLoading = MutableStateFlow(mutableStateOf(false))
    val isLoading = _isLoading.asStateFlow()

    private val _error = MutableStateFlow(mutableStateOf(false))
    val error = _error.asStateFlow()

    private val _versionList = MutableStateFlow(mutableStateListOf<ReleaseInfo>())
    val versionList = _versionList.asStateFlow()

    private val _versionToWork = MutableStateFlow(mutableStateOf<ReleaseInfo?>(null))
    val versionToWork = _versionToWork.asStateFlow()

    private val _updateList = MutableStateFlow(mutableStateListOf<ReleaseAsset>())
    val updateList = _updateList.asStateFlow()

    private val _version = MutableStateFlow(mutableStateOf(Version("")))
    val version = _version.asStateFlow()

    private val _appVersion = MutableStateFlow(mutableStateOf(AppVersionInfo("", "", "", "")))
    val appVersion = _appVersion.asStateFlow()

    private val _selectedDevice = MutableStateFlow(mutableStateOf<ReleaseAsset?>(null))
    val selectedDevice = _selectedDevice.asStateFlow()

    private val _downloadProgress = MutableStateFlow(mutableFloatStateOf(1f))
    val downloadProgress = _downloadProgress.asStateFlow()

    var settingsData = SettingsData()

    lateinit var navController: NavController

    private var pendingApkFile: File? = null

    private val _isDownloading = MutableStateFlow(mutableStateOf(false))
    val isDownloading = _isDownloading.asStateFlow()
    var downloader = BinaryDownloader(isDownloading = _isDownloading)
        private set
    private var apkCheckJob: Job? = null
    private var binaryCheckJob: Job? = null
    private val _apkReady = mutableStateOf(false)
    private val _binaryReady = mutableStateOf(false)
    val binaryReady = _binaryReady
    val apkStatus = mutableStateOf("")
    val binaryStatus = mutableStateOf("")
    private var updateContext: Context? = null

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

    fun getVersionInfo(context: Context = navController.context, includeBinary: Boolean = true) {
        if (_isDownloading.value.value || (_isLoading.value.value && apkCheckJob?.isActive != true)) return
        val appContext = context.applicationContext
        updateContext = appContext
        apkCheckJob?.cancel()
        _apkReady.value = false
        _appVersion.value.value = AppVersionInfo("", "", "", "")
        apkStatus.value = "Checking APK updates…"
        if (includeBinary) clearState()
        apkCheckJob = viewModelScope.launch {
            try {
                _appVersion.value.value = DirectAppUpdates.fetch(appContext)
                _apkReady.value = true
                apkStatus.value = ""
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                apkStatus.value = "APK update check failed: ${e.message ?: "network error"}"
            } finally {
                if (kotlin.coroutines.coroutineContext[Job]?.isActive == true && includeBinary)
                    _isLoading.value.value = false
            }
        }
        if (!includeBinary) return

        binaryCheckJob?.cancel()
        _binaryReady.value = false
        _versionList.value.clear()
        _updateList.value.clear()
        _versionToWork.value.value = null
        _selectedDevice.value.value = null
        _version.value.value = Version("")
        if (!WService.instance().hasConnection()) {
            binaryStatus.value = "Connect to AAP to check binary updates."
            return
        }
        binaryStatus.value = "Checking binary updates…"
        binaryCheckJob = viewModelScope.launch {
            try {
                val releases = WService.call(errorHandled = true) { WService.instance().vemApi.getSwUpdate() }
                ensureActive()
                val device = WService.call(errorHandled = true) { WService.instance().webApi.getVersion() }
                ensureActive()
                if (releases is ServiceResult.Success && device is ServiceResult.Success &&
                    releases.value.isNotEmpty() && device.value.version.isNotBlank()) {
                    _versionList.value.addAll(releases.value)
                    _versionToWork.value.value = releases.value.first()
                    _updateList.value.addAll(releases.value.first().assets)
                    _version.value.value = device.value
                    _binaryReady.value = true
                    binaryStatus.value = ""
                } else {
                    binaryStatus.value = "Binary update check unavailable. Recheck after connecting to AAP."
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { binaryStatus.value = "Binary update check failed." }
        }
    }

    fun startAppUpdate() {
        if (_isLoading.value.value || !isAppVersionOlder()) return
        clearState()
        downloader = BinaryDownloader(client = DirectAppUpdates.client(navController.context.applicationContext),
            isDownloading = _isDownloading)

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

    fun startUpdate() {
        if (_isLoading.value.value || !isBinaryVersionOlder() || !WService.instance().hasConnection()) return
        clearState()
        downloader = BinaryDownloader(isDownloading = _isDownloading)

        val versionToDownload = versionToWork.value.value?.version.toString()
        val foundVersion = versionList.value.find {
            it.version == versionToDownload
        }
        val foundBoardVersion = foundVersion?.assets?.find {
            it.board == _selectedDevice.value.value?.board
        }

        if(foundBoardVersion != null) {
            viewModelScope.launch {
                _progressText.value.value = navController.context.getString(R.string.downloading)
                val result = downloader.downloadToTempFileSuspend(
                    url = foundBoardVersion.url.toString(),
                    outputDir = navController.context.cacheDir.resolve("updates"),
                    finalFileName = "aa-proxy-rs-update.tar.gz",
                    onProgress = { downloaded, total ->
                        val progress = total?.let { downloaded.toFloat() / it.toFloat() }
                        _downloadProgress.value.floatValue = progress ?: 0f
                    }
                )

                result.onSuccess { file ->
                    val actualSha256 = file.sha256()

                    if (!actualSha256.equals(foundBoardVersion.digest, ignoreCase = true)) {
                        file.delete()
                        _isLoading.value.value = false
                        _progressText.value.value = navController.context.getString(R.string.checksum_error)
                        return@launch
                    }
                    _progressText.value.value = navController.context.getString(R.string.downloaded_installing)

                    val resultSend = WService.call {
                        WService.instance().swUpdateApi.upload(
                            MultipartBody.Part.createFormData(
                                "file",
                                file.name,
                                file.asRequestBodyWithProgress("application/octet-stream".toMediaType()) { percentage ->
                                    _downloadProgress.value.value = percentage
                                })
                        )
                    }
                    when(resultSend) {
                        is ServiceResult.Success -> {
                            WService.instance().swUpdateApi.restart()
                            _isLoading.value.value = false
                        }

                        else -> {
                            _isLoading.value.value = false
                            error.value.value = true
                        }
                    }
                }.onFailure { error ->
                    _isLoading.value.value = false
                    _progressText.value.value = error.message ?: navController.context.getString(R.string.download_failed)
                }
            }
        }
        else {
            _isLoading.value.value = false
            _progressText.value.value = navController.context.getString(R.string.cannot_find_version)
        }
    }

    fun isBinaryVersionOlder(): Boolean {
        if (!_binaryReady.value) return false
        try {
            val deviceVersion = AppVersion.parse(_version.value.value.version)
            val netVersion = AppVersion.parse(_versionToWork.value.value?.version.toString())
            val latestVersion = AppVersion.parse(_versionList.value.firstOrNull()?.version.toString())

            if(latestVersion != netVersion)
                return true

            return netVersion > deviceVersion
        }
        catch (ex: Exception) {
            return false
        }
    }

    fun isAppVersionOlder(): Boolean {
        if (!_apkReady.value) return false
        val context = updateContext ?: return false
        try {
            val appVersion = AppVersion.parse(BuildConfig.VERSION_NAME)
            val latestAppVersion = AppVersion.parse(_appVersion.value.value.version)
            val latestBetaAppVersion = AppVersion.parse(_appVersion.value.value.betaVersion)

            val isOnBetaChannel = SettingsCache.getSetting(context, SETTINGS_KEYS.APP_BETA_CHANNEL).toBoolean()
            if(isOnBetaChannel)
                return _appVersion.value.value.betaUrl.startsWith("https://") && latestBetaAppVersion > appVersion
            else
                return _appVersion.value.value.url.startsWith("https://") && latestAppVersion > appVersion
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
        if (!_apkReady.value) return false
        val context = updateContext ?: return false
        val beta = SettingsCache.getSetting(context, SETTINGS_KEYS.APP_BETA_CHANNEL).toBoolean()
        val latest = if (beta) _appVersion.value.value.betaVersion else _appVersion.value.value.version
        return latest.isNotBlank() && AppVersion.parse(BuildConfig.VERSION_NAME) == AppVersion.parse(latest)
    }

    fun onApkDownloaded(file: File) {
        pendingApkFile = file

        val context = navController.context
        if (startApkInstallerAsKingOrFallback(context, file)) {
            _progressText.value.value = ""
            return
        }

        viewModelScope.launch {
            _openUnknownSourcesSettings.emit(Unit)
        }

        _progressText.value.value =
            context.getString(R.string.allow_unknown_apps_then_retry)
    }

    fun onReturnedFromUnknownSourcesSettings(context: Context) {
        val file = pendingApkFile ?: return

        pendingApkFile = null

        if (startApkInstallerAsKingOrFallback(context, file)) {
            _progressText.value.value =
                context.getString(R.string.downloaded_installing)
        } else {
            _progressText.value.value =
                context.getString(R.string.allow_unknown_apps_then_retry)
        }
    }

    private fun startApkInstallerAsKingOrFallback(context: Context, file: File): Boolean {
        if (tryStartApkInstallerAsKing(context, file)) {
            return true
        }

        if (!context.canInstallUnknownApps()) {
            return false
        }

        return try {
            context.startApkInstaller(file)
            true
        } catch (ex: Exception) {
            _progressText.value.value = ex.message ?: ex.toString()
            false
        }
    }

    private fun tryStartApkInstallerAsKing(context: Context, file: File): Boolean {
        if (!file.exists()) {
            _progressText.value.value = context.getString(R.string.file_error)
            return false
        }

        return try {
            val fileUri = FileProvider.getUriForFile(
                context,
                "${BuildConfig.APPLICATION_ID}.fileprovider",
                file
            )

            val intent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
                data = fileUri
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
                putExtra(Intent.EXTRA_INSTALLER_PACKAGE_NAME, "com.android.vending")
            }

            context.packageManager
                .queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
                .forEach { resolveInfo ->
                    context.grantUriPermission(
                        resolveInfo.activityInfo.packageName,
                        fileUri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }

            context.startActivity(intent)
            true
        } catch (ex: Exception) {
            false
        }
    }

    fun stopLoading() {
        downloader.cancel()
    }
}