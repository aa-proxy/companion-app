package com.github.deadknight.aaproxycompanion.ui.sdr

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.github.deadknight.aaproxycompanion.R

@Composable
fun SdrScreen(modifier: Modifier, navController: NavController, sdrViewModel: SdrViewModel = viewModel()) {
    sdrViewModel.Init(navController)

    val sdr = sdrViewModel.sdr.collectAsStateWithLifecycle().value
    val isLoading = sdrViewModel.isLoading.collectAsStateWithLifecycle().value
    val error = sdrViewModel.error.collectAsStateWithLifecycle().value

    Box(modifier = Modifier.fillMaxSize()) {
        sdr.value?.let {
            ServiceDiscoveryView(it)
        }
        if(isLoading.value) {
            Box(modifier = Modifier.fillMaxWidth().clickable {  }) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(0.dp, 4.dp)
                )
            }
        }
        if(error.value) {
            AlertDialog(
                icon = {
                    Image(Icons.Default.ErrorOutline, contentDescription = stringResource(R.string.error))
                },
                title = {
                    Text(text = stringResource(R.string.error))
                },
                text = {
                    Text(text = stringResource(R.string.no_sdr_available))
                },
                dismissButton = {
                },
                onDismissRequest = {
                    //error.value = false
                },
                confirmButton = {
                    Button(onClick = {
                        error.value = false
                        navController.navigateUp()
                    }) {
                        Text(stringResource(R.string.ok))
                    }
                },
            )
        }
    }
}