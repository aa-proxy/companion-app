package com.github.deadknight.aaproxycompanion.ui.version

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.github.deadknight.aaproxycompanion.BuildConfig
import com.github.deadknight.aaproxycompanion.R
import com.github.deadknight.aaproxycompanion.service.apis.models.AppVersionInfo
import com.github.deadknight.aaproxycompanion.service.apis.models.SETTINGS_KEYS
import com.github.deadknight.aaproxycompanion.service.apis.models.SettingsCache
import com.github.deadknight.aaproxycompanion.service.apis.models.SettingsData
import com.github.deadknight.aaproxycompanion.ui.AppVersion
import com.github.deadknight.aaproxycompanion.ui.BinaryDownloader
import com.github.deadknight.aaproxycompanion.ui.ComposableLifecycleHandler
import com.github.deadknight.aaproxycompanion.security.ApkVerifier
import com.github.deadknight.aaproxycompanion.security.BootstrapArtifact
import com.github.deadknight.aaproxycompanion.security.BootstrapCatalog
import com.github.deadknight.aaproxycompanion.security.BootstrapSecureApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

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

    private data class PendingApk(val file: File, val artifact: BootstrapArtifact)
    private var pendingApk: PendingApk? = null
    private var catalog: BootstrapCatalog? = null
    private var refreshJob: Job? = null
    private var updateJob: Job? = null

    private val _isDownloading = MutableStateFlow(mutableStateOf(false))
    val isDownloading = _isDownloading.asStateFlow()
    private var downloader: BinaryDownloader? = null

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

    private fun publishCatalog(value: BootstrapCatalog) {
        catalog = value
        _appVersion.value.value = AppVersionInfo(value.stable.version, value.stable.url,
            value.beta?.version.orEmpty(), value.beta?.url.orEmpty())
    }

    fun getVersionInfo() {
        if (!::navController.isInitialized || refreshJob?.isActive == true || updateJob?.isActive == true) return
        clearState()
        catalog = null
        _appVersion.value.value = AppVersionInfo("", "", "", "")
        val context = navController.context.applicationContext
        refreshJob = viewModelScope.launch {
            try {
                publishCatalog(withContext(Dispatchers.IO) { BootstrapSecureApi.fetchCatalog(context) })
                _progressText.value.value = ""
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                _progressText.value.value = e.message ?: "Authenticated version check failed"
                _error.value.value = true
            } finally { _isLoading.value.value = false }
        }
    }

    fun startAppUpdate() {
        if (updateJob?.isActive == true || refreshJob?.isActive == true || !isAppVersionOlder()) return
        clearState()
        pendingApk = null
        val context = navController.context.applicationContext
        val beta = SettingsCache.getSetting(context, SETTINGS_KEYS.APP_BETA_CHANNEL).toBoolean()
        updateJob = viewModelScope.launch {
            try {
                // Reauthorize and refresh metadata immediately before starting the transfer.
                val fresh = withContext(Dispatchers.IO) { BootstrapSecureApi.fetchCatalog(context) }
                publishCatalog(fresh)
                val artifact = fresh.selected(beta)
                if (!artifact.differsFrom(BuildConfig.VERSION_NAME)) {
                    _progressText.value.value = "APK is already up to date"
                    return@launch
                }
                val transfer = BinaryDownloader(client = BootstrapSecureApi.downloadClient(),
                    isDownloading = _isDownloading,
                    verifyBeforePublish = { ApkVerifier.verify(context, it, artifact) })
                downloader = transfer
                _downloadProgress.value.floatValue = 0f
                _progressText.value.value = context.getString(R.string.downloading)
                val file = transfer.downloadToTempFileSuspend(
                    url = artifact.url,
                    outputDir = context.cacheDir.resolve("updates"),
                    finalFileName = "companion-${java.util.UUID.randomUUID()}.apk",
                    onProgress = { downloaded, total ->
                        _downloadProgress.value.floatValue = total?.takeIf { it > 0 }?.let { downloaded.toFloat() / it.toFloat() } ?: 0f
                    }
                ).getOrThrow()
                val pending = PendingApk(file, artifact)
                // Recheck the exact published file before handing it to the installer.
                verifyAndInstall(pending)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                _progressText.value.value = e.message ?: context.getString(R.string.download_failed)
                _error.value.value = true
            } finally {
                downloader = null
                _isLoading.value.value = false
            }
        }
    }

    private fun selectedArtifact(): BootstrapArtifact? {
        val beta = SettingsCache.getSetting(navController.context, SETTINGS_KEYS.APP_BETA_CHANNEL).toBoolean()
        return catalog?.let { if (beta) it.beta else it.stable }
    }

    fun isAppVersionOlder(): Boolean =
        selectedArtifact()?.differsFrom(BuildConfig.VERSION_NAME) == true

    fun isUpToDate(): Boolean =
        selectedArtifact()?.differsFrom(BuildConfig.VERSION_NAME) == false

    private suspend fun verifyAndInstall(pending: PendingApk) {
        val context = navController.context
        try {
            withContext(Dispatchers.IO) { ApkVerifier.verify(context.applicationContext, pending.file, pending.artifact) }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            pending.file.delete()
            throw e
        }
        if (context.canInstallUnknownApps()) {
            pendingApk = null
            context.startApkInstaller(pending.file)
            _progressText.value.value = context.getString(R.string.downloaded_installing)
        } else {
            pendingApk = pending
            _progressText.value.value = context.getString(R.string.allow_unknown_apps_then_retry)
            _openUnknownSourcesSettings.emit(Unit)
        }
    }

    fun onReturnedFromUnknownSourcesSettings(context: Context) {
        val pending = pendingApk ?: return
        pendingApk = null
        if (!context.canInstallUnknownApps()) {
            pending.file.delete()
            _progressText.value.value = context.getString(R.string.allow_unknown_apps_then_retry)
            return
        }
        viewModelScope.launch {
            try {
                verifyAndInstall(pending)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                _progressText.value.value = e.message ?: context.getString(R.string.download_failed)
                _error.value.value = true
            }
        }
    }

    fun stopLoading() {
        // Do not allow a second transfer until the first one has unwound.
        downloader?.cancel()
    }
}
