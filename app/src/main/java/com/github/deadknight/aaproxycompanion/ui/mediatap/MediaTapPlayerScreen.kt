package com.github.deadknight.aaproxycompanion.ui.mediatap

import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.navigation.NavController
import com.github.deadknight.aaproxycompanion.R
import com.github.deadknight.aaproxycompanion.service.apis.models.MediaTapEndpoint

@Composable
fun MediaTapPlayerScreen(
    modifier: Modifier = Modifier,
    navController: NavController,
    viewModel: MediaTapPlayerViewModel = viewModel()
) {
    viewModel.Init(navController)
    val context = LocalContext.current
    val state by viewModel.state.collectAsState()

    DisposableEffect(Unit) {
        onDispose {
            viewModel.stop()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
    ) {
        when (val current = state) {
            MediaTapPlayerUiState.Idle -> {
                CenterMessage(stringResource(R.string.idle))
            }

            is MediaTapPlayerUiState.Starting -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator()
                    Text(current.message)
                }
            }

            is MediaTapPlayerUiState.Error -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = current.message,
                        color = MaterialTheme.colorScheme.error
                    )
                    viewModel.endpoint?.let {
                        Button(onClick = {
                            viewModel.start(
                                context.applicationContext,
                                viewModel.endpoint!!
                            )
                        }) {
                            Text(stringResource(R.string.retry_connection))
                        }
                    }
                }
            }

            is MediaTapPlayerUiState.Ready -> {
                viewModel.endpoint?.let {
                    if (viewModel.endpoint!!.isVideo) {
                        ExoMediaTapPlayer(
                            streamUrl = current.streamUrl,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        AudioTapPlaceholder(
                            endpoint = viewModel.endpoint!!,
                            streamUrl = current.streamUrl,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExoMediaTapPlayer(
    streamUrl: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var playbackError by remember(streamUrl) { mutableStateOf<String?>(null) }

    val player = remember(streamUrl) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_OFF
            playWhenReady = true
            setMediaItem(
                MediaItem.Builder()
                    .setUri(streamUrl)
                    .setMimeType(MimeTypes.VIDEO_MP2T)
                    .build()
            )
            addListener(object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    playbackError = error.message ?: error.errorCodeName
                }
            })
            prepare()
        }
    }

    DisposableEffect(player) {
        onDispose {
            player.release()
        }
    }

    Box(modifier = modifier.background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    useController = true
                    this.player = player
                }
            },
            update = { view ->
                view.player = player
            }
        )

        playbackError?.let { error ->
            Text(
                text = error,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(12.dp),
                color = Color.White
            )
        }
    }
}

@Composable
private fun AudioTapPlaceholder(
    endpoint: MediaTapEndpoint,
    streamUrl: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(stringResource(R.string.audio_tap_opened))
        Spacer(Modifier.height(8.dp))
        Text(endpoint.displayTitle, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(8.dp))
        Text(streamUrl, style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(16.dp))
        Text(
            "This bridge exposes raw media bytes. Video taps are playable through ExoPlayer; audio taps may need a PCM/WAV wrapper depending on the stream format.",
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
private fun CenterMessage(text: String) {
    Box(Modifier.fillMaxSize()) {
        Text(text = text, modifier = Modifier.align(Alignment.Center))
    }
}
