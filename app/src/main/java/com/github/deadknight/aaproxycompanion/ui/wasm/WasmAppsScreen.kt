package com.github.deadknight.aaproxycompanion.ui.wasm

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.deadknight.aaproxycompanion.car.wasmui.UiPairingSettings

/** Phone-only UI; existing module registration and key storage are unchanged. */
@Composable
fun WasmAppsScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().imePadding()
            .verticalScroll(rememberScrollState()).padding(8.dp)
    ) {
        UiPairingSettings()
    }
}
