package com.github.deadknight.aaproxycompanion.ui.console

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.KeyboardDoubleArrowDown
import androidx.compose.material.icons.filled.KeyboardDoubleArrowUp
import androidx.compose.material.icons.filled.ThumbUpOffAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.github.deadknight.aaproxycompanion.R
import kotlinx.coroutines.launch

enum class ConsoleTabDestination(
    val route: String,
    val label: Int,
    val icon: ImageVector
) {
    AA_PROXY("aa-proxy", R.string.app_name, Icons.Default.DeveloperMode),
    MESSAGES("messages", R.string.messages, Icons.Default.AccountTree)
}

@Composable
fun ConsoleScreen(navController: NavController, consoleViewModel: ConsoleViewModel = viewModel(), selectedTab: ConsoleTabDestination) {
    consoleViewModel.Init(navController)

    val consoleMap = consoleViewModel.consoleMap.collectAsStateWithLifecycle().value
    val isLoading = consoleViewModel.isLoading.collectAsStateWithLifecycle().value
    val error = consoleViewModel.error.collectAsStateWithLifecycle().value
    val successDialog = consoleViewModel.successDialog.collectAsStateWithLifecycle().value
    val scrollToTopTrigger by consoleViewModel.scrollToTopTrigger.collectAsStateWithLifecycle()
    val scrollToBottomTrigger by consoleViewModel.scrollToBottomTrigger.collectAsStateWithLifecycle()

    val lazyListState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(scrollToTopTrigger.longValue) {
        coroutineScope.launch {
            lazyListState.animateScrollToItem(0)
        }
    }

    LaunchedEffect(scrollToBottomTrigger.longValue) {
        val list = when(selectedTab) {
            ConsoleTabDestination.AA_PROXY -> {
                consoleMap["aa-proxy-console.txt"] ?: consoleMap["aa-proxy-rs.log"] ?: listOf()
            }
            ConsoleTabDestination.MESSAGES -> {
                consoleMap["messages"] ?: listOf()
            }
        }
        if(list.isNotEmpty()) {
            coroutineScope.launch {
                lazyListState.animateScrollToItem(list.lastIndex)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            state = lazyListState
        ) {
            items(when(selectedTab) {
                ConsoleTabDestination.AA_PROXY -> {
                    consoleMap["aa-proxy-console.txt"] ?: consoleMap["aa-proxy-rs.log"] ?: listOf()
                }
                ConsoleTabDestination.MESSAGES -> {
                    consoleMap["messages"] ?: listOf()
                }
            }) {
                Text(
                    text = it,
                    fontSize = 11.sp
                )
            }
        }
        ElevatedButton(
            modifier = Modifier
                .wrapContentWidth()
                .padding(0.dp, 0.dp, 0.dp, 8.dp)
                .align(Alignment.TopEnd),
            shape = CircleShape,
            contentPadding = PaddingValues(0.dp),
            onClick = {
                consoleViewModel.scrollToTop()
            }) {
            Icon(
                imageVector = Icons.Default.KeyboardDoubleArrowUp,
                contentDescription = stringResource(id = R.string.scroll_to_top)
            )
        }
        ElevatedButton(
            modifier = Modifier
                .wrapContentWidth()
                .padding(0.dp, 0.dp, 0.dp, 8.dp)
                .align(Alignment.BottomEnd),
            shape = CircleShape,
            contentPadding = PaddingValues(0.dp),
            onClick = {
                consoleViewModel.scrollToBottom()
            }) {
            Icon(
                imageVector = Icons.Default.KeyboardDoubleArrowDown,
                contentDescription = stringResource(id = R.string.scroll_to_bottom)
            )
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
                    Text(text = stringResource(R.string.operation_failed))
                },
                dismissButton = {
                },
                onDismissRequest = {
                    error.value = false
                },
                confirmButton = {
                    Button(onClick = {
                        error.value = false
                    }) {
                        Text(stringResource(R.string.ok))
                    }
                },
            )
        }
        if(successDialog.value) {
            AlertDialog(
                icon = {
                    Image(Icons.Default.ThumbUpOffAlt, contentDescription = stringResource(R.string.success))
                },
                title = {
                    Text(text = stringResource(R.string.success))
                },
                text = {
                    Text(text = stringResource(R.string.operation_successfull))
                },
                dismissButton = {
                },
                onDismissRequest = {
                    successDialog.value = false
                },
                confirmButton = {
                    Button(onClick = {
                        successDialog.value = false
                    }) {
                        Text(stringResource(R.string.ok))
                    }
                },
            )
        }
    }
}

@Composable
fun ConsoleAAProxyScreen(modifier: Modifier, navController: NavController, consoleViewModel: ConsoleViewModel = viewModel()) {
    ProcessConsoleScreen(modifier, navController, consoleViewModel)
}

@Composable
fun ConsoleMessagesScreen(modifier: Modifier, navController: NavController, consoleViewModel: ConsoleViewModel = viewModel()) {
    ConsoleScreen(navController, consoleViewModel, ConsoleTabDestination.MESSAGES)
}