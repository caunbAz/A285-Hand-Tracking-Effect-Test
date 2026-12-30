package com.ag.sampleadsfirstflow.ui.main.component

import android.net.Uri
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import com.ag.sampleadsfirstflow.R
import com.ag.sampleadsfirstflow.effect.audio.Song
import java.io.File
import java.util.Locale
import kotlinx.coroutines.delay

private const val SKIP_MS = 15_000L

/** Plays [file]; [song] runs alongside it to preview a mix that is only written when saving. */
@Composable
fun VideoPlayer(file: File, modifier: Modifier = Modifier, song: Song? = null) {
    val context = LocalContext.current
    val player = remember(file) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            repeatMode = Player.REPEAT_MODE_ONE
            playWhenReady = true
            prepare()
        }
    }
    val music = remember(file, song) { song?.let { musicPlayer(context, it) } }
    var playing by remember(player) { mutableStateOf(true) }
    var position by remember(player) { mutableLongStateOf(0L) }
    var duration by remember(player) { mutableLongStateOf(0L) }
    var ratio by remember(player) { mutableFloatStateOf(9f / 16f) }

    fun alignMusic() {
        val length = music?.duration?.takeIf { it > 0 } ?: return
        music.seekTo(player.currentPosition % length)
    }

    fun seekTo(target: Long) {
        player.seekTo(target.coerceIn(0L, duration.coerceAtLeast(0L)))
        position = player.currentPosition
        alignMusic()
    }

    DisposableEffect(player, music) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                music?.playWhenReady = isPlaying
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                playing = playWhenReady
            }

            override fun onVideoSizeChanged(size: VideoSize) {
                if (size.width > 0 && size.height > 0) ratio = size.width * size.pixelWidthHeightRatio / size.height
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) alignMusic()
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    DisposableEffect(music) { onDispose { music?.release() } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { player.pause() }
    LaunchedEffect(player) {
        while (true) {
            position = player.currentPosition
            duration = player.duration.coerceAtLeast(0L)
            delay(100)
        }
    }

    Box(modifier.clip(RoundedCornerShape(20.dp)).background(Color.Black), contentAlignment = Alignment.Center) {
        AndroidView(
            factory = { TextureView(it).also(player::setVideoTextureView) },
            modifier = Modifier.aspectRatio(ratio, matchHeightConstraintsFirst = true),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundControl(R.drawable.ic_rewind_15, stringResource(R.string.rewind_15)) { seekTo(player.currentPosition - SKIP_MS) }
            Box(
                Modifier.size(64.dp).clip(CircleShape).clickable { if (playing) player.pause() else player.play() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play),
                    stringResource(if (playing) R.string.pause else R.string.play), Modifier.size(48.dp), tint = Color.White,
                )
            }
            RoundControl(R.drawable.ic_forward_15, stringResource(R.string.forward_15)) { seekTo(player.currentPosition + SKIP_MS) }
        }
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(formatTime(position), style = AppText.Caption, color = Color.White)
            SeekBar(if (duration > 0) position.toFloat() / duration else 0f, Modifier.weight(1f)) { seekTo((it * duration).toLong()) }
            Text(formatTime(duration), style = AppText.Caption, color = Color.White)
        }
    }
}

@Composable
private fun RoundControl(icon: Int, description: String, onClick: () -> Unit) = Box(
    Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(Color(0x99333A44)).clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
) { Icon(painterResource(icon), description, Modifier.size(26.dp), tint = Color.White) }

@Composable
private fun SeekBar(progress: Float, modifier: Modifier, onSeek: (Float) -> Unit) = Box(
    modifier.height(28.dp)
        .pointerInput(Unit) { detectTapGestures { onSeek((it.x / size.width).coerceIn(0f, 1f)) } }
        .pointerInput(Unit) { detectHorizontalDragGestures { change, _ -> onSeek((change.position.x / size.width).coerceIn(0f, 1f)) } },
    contentAlignment = Alignment.CenterStart,
) {
    Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Color(0x66FFFFFF)))
    Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(4.dp).clip(CircleShape).background(AppColors.Accent))
    Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).fillMaxHeight(), contentAlignment = Alignment.CenterEnd) {
        Box(Modifier.size(10.dp).background(Color.White, CircleShape))
    }
}

fun musicPlayer(context: android.content.Context, song: Song): ExoPlayer = ExoPlayer.Builder(context).build().apply {
    setMediaItem(MediaItem.fromUri("asset:///${song.asset}"))
    repeatMode = Player.REPEAT_MODE_ONE
    volume = 0.6f
    prepare()
}

fun formatTime(ms: Long): String = String.format(Locale.ROOT, "%02d:%02d", ms / 60_000, ms / 1_000 % 60)
