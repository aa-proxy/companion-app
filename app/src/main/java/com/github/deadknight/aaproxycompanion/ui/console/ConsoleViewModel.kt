package com.github.deadknight.aaproxycompanion.ui.console

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.github.deadknight.aaproxycompanion.R
import com.github.deadknight.aaproxycompanion.RootScreenValues
import com.github.deadknight.aaproxycompanion.service.SerializerMoshi
import com.github.deadknight.aaproxycompanion.service.ServiceResult
import com.github.deadknight.aaproxycompanion.service.WService
import com.github.deadknight.aaproxycompanion.ui.config.StopBt
import com.github.deadknight.aaproxycompanion.ui.shared.ComposableLifecycleHandler
import com.github.deadknight.aaproxycompanion.ui.shared.extractTarGz
import com.github.deadknight.aaproxycompanion.ui.shared.fromJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException
import java.nio.charset.Charset
import kotlin.random.Random

class ConsoleViewModel : ViewModel() {
    private val _isLoading = MutableStateFlow(mutableStateOf(false))
    val isLoading = _isLoading.asStateFlow()

    private val _error = MutableStateFlow(mutableStateOf(false))
    val error = _error.asStateFlow()

    private val _successDialog = MutableStateFlow(mutableStateOf(false))
    val successDialog = _successDialog.asStateFlow()

    private val _consoleMap = MutableStateFlow(mutableStateMapOf<String, List<String>>())
    val consoleMap = _consoleMap.asStateFlow()

    val random = Random(System.currentTimeMillis())

    private val _scrollToTopTrigger = MutableStateFlow(mutableLongStateOf(random.nextLong()))
    val scrollToTopTrigger = _scrollToTopTrigger.asStateFlow()

    private val _scrollToBottomTrigger = MutableStateFlow(mutableLongStateOf(random.nextLong()))
    val scrollToBottomTrigger = _scrollToBottomTrigger.asStateFlow()

    lateinit var navController: NavController

    // Raw tar.gz of the logs currently displayed; this is what "Save" writes.
    @Volatile
    private var lastArchive: ByteArray? = null
    private var skipNextRefresh = false

    @Composable
    fun Init(navController: NavController) {
        this.navController = navController

        val createDocumentLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("application/gzip"),
            onResult = { uri ->
                uri?.let { selectedUri ->
                    saveArchive(navController.context.applicationContext, selectedUri)
                }
            }
        )
        ComposableLifecycleHandler { event ->
            if (event == Lifecycle.Event.ON_START) {
                RootScreenValues.rootActions.value = {
                    IconButton(onClick = {
                        // The picker creates the (empty) target file right away, so only
                        // open it when we already hold the data that will be written.
                        if (lastArchive == null) {
                            _error.value.value = true
                        } else {
                            // Coming back from the picker fires ON_START again; do not
                            // start another download because of that.
                            skipNextRefresh = true
                            createDocumentLauncher.launch("aa-proxy-rs-${System.currentTimeMillis()}.tar.gz")
                        }
                    }) {
                        Icon(Icons.Default.Save, null)
                    }
                }
                if (skipNextRefresh) {
                    skipNextRefresh = false
                } else {
                    getMessages(navController.context)
                }
            }
            else if (event == Lifecycle.Event.ON_STOP) {
                RootScreenValues.rootActions.value = null
            }
        }
    }

    /**
     * Writes the archive that is currently displayed to the document chosen by the user.
     * No network is involved here: the document already exists (empty) at this point,
     * so anything that could fail must have happened before the picker was opened.
     */
    private fun saveArchive(context: Context, uri: Uri) {
        val archive = lastArchive
        _error.value.value = false
        _isLoading.value.value = true
        viewModelScope.launch(Dispatchers.IO) {
            val saved = try {
                if (archive == null || archive.isEmpty()) {
                    false
                } else {
                    val out = context.contentResolver.openOutputStream(uri, "wt")
                        ?: throw IOException("Cannot open $uri for writing")
                    out.use {
                        it.write(archive)
                        it.flush()
                    }
                    true
                }
            } catch (e: Exception) {
                Log.e("ConsoleViewModel", "Saving logs failed: ${e.message}", e)
                false
            }
            if (!saved) {
                // Do not leave a zero byte / truncated file behind.
                try {
                    DocumentsContract.deleteDocument(context.contentResolver, uri)
                } catch (e: Exception) {
                    Log.w("ConsoleViewModel", "Cannot remove incomplete log file: ${e.message}")
                }
            }
            _isLoading.value.value = false
            if (saved) {
                _successDialog.value.value = true
            } else {
                _error.value.value = true
            }
        }
    }

    fun clearState() {
        _error.value.value = false
        _isLoading.value.value = true
    }

    fun getMessages(context: Context) {
        clearState()
        if(WService.instance().hasConnection()) {
            viewModelScope.launch(Dispatchers.IO) {
                val result = WService.call {
                    WService.instance().webApi.downloadMessages()
                }
                when(result) {
                    is ServiceResult.Success -> {
                        _consoleMap.value.values.clear()
                        try {
                            // Keep the raw archive so "Save" can write exactly what is shown
                            // without another round trip to the device.
                            val archive = result.value.use { it.bytes() }
                            archive.extractTarGz { name, bytes ->
                                _consoleMap.value[name] = bytes.toString(Charset.forName("UTF-8")).split("\n")
                            }
                            lastArchive = archive
                        } catch (ex: Exception) {
                            Log.e("ConsoleViewModel", "Loading logs failed: ${ex.message}", ex)
                            error.value.value = true
                        }
                        _isLoading.value.value = false
                    }
                    else -> {
                        _isLoading.value.value = false
                        error.value.value = true
                    }
                }
            }
        } else {
            _isLoading.value.value = false
            Toast.makeText(context, context.resources.getString(R.string.currently_not_working_on_ble), Toast.LENGTH_SHORT).show()
        }
    }

    fun scrollToTop() {
        _scrollToTopTrigger.value.longValue = random.nextLong()
    }

    fun scrollToBottom() {
        _scrollToBottomTrigger.value.longValue = random.nextLong()
    }
}