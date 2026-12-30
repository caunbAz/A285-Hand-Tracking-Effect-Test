package com.ag.sampleadsfirstflow.ui.main.screen

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.ads.control.admob.AppOpenManager
import com.ag.sampleadsfirstflow.R
import com.ag.sampleadsfirstflow.creation.Creation
import com.ag.sampleadsfirstflow.effect.audio.Song
import com.ag.sampleadsfirstflow.effect.model.EffectChoice
import com.ag.sampleadsfirstflow.ui.main.CreationViewModel
import com.ag.sampleadsfirstflow.ui.main.component.AppBar
import com.ag.sampleadsfirstflow.ui.main.component.AppButton
import com.ag.sampleadsfirstflow.ui.main.component.AppColors
import com.ag.sampleadsfirstflow.ui.main.component.AppText
import com.ag.sampleadsfirstflow.ui.main.component.ButtonStyle
import com.ag.sampleadsfirstflow.ui.main.component.ConfirmDialog
import com.ag.sampleadsfirstflow.ui.main.component.GlossyButton
import com.ag.sampleadsfirstflow.ui.main.component.Screen
import com.ag.sampleadsfirstflow.ui.main.component.StatusPill
import com.ag.sampleadsfirstflow.ui.main.component.VideoPlayer
import com.ag.sampleadsfirstflow.ui.main.component.formatTime
import com.ag.sampleadsfirstflow.ui.main.component.musicPlayer
import java.io.File
import kotlinx.coroutines.delay

@Composable
fun MusicScreen(viewModel: CreationViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    var selected by remember { mutableStateOf(viewModel.song) }
    var playing by remember { mutableStateOf<Song?>(null) }
    val player = remember(playing) { playing?.let { musicPlayer(context, it).apply { playWhenReady = true } } }
    DisposableEffect(player) { onDispose { player?.release() } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { playing = null }
    Screen {
        AppBar(stringResource(R.string.music), onBack) {
            // Also enabled for removing the song chosen earlier.
            AppButton(stringResource(R.string.done), { viewModel.song = selected; onBack() }, enabled = selected != null || viewModel.song != null, height = 40.dp)
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(viewModel.music.songs, key = { it.id }) { song ->
                val chosen = song == selected
                val shape = RoundedCornerShape(16.dp)
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(shape).background(if (chosen) Color(0x292EC4F0) else AppColors.Panel)
                        .border(1.dp, if (chosen) AppColors.Accent else AppColors.Border, shape)
                        .clickable { selected = if (chosen) null else song }.padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(song.title, style = AppText.Body, fontWeight = FontWeight.Medium)
                        Text(formatTime(song.durationSeconds * 1000L), style = AppText.Caption)
                    }
                    if (chosen) Icon(painterResource(R.drawable.ic_check), null, Modifier.size(24.dp), tint = Color.White)
                    val isPlaying = song == playing
                    GlossyButton(
                        if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play,
                        stringResource(if (isPlaying) R.string.pause else R.string.play), { playing = if (isPlaying) null else song },
                    )
                }
            }
        }
    }
}

@Composable
fun ReviewScreen(viewModel: CreationViewModel, onRetry: () -> Unit, onSaved: () -> Unit) {
    val context = LocalContext.current
    var askRetry by remember { mutableStateOf(false) }
    val draft = viewModel.draft
    BackHandler { if (viewModel.savingPercent == null) askRetry = true }
    if (askRetry) {
        ConfirmDialog(
            stringResource(R.string.try_again_title), stringResource(R.string.try_again_message),
            stringResource(R.string.cancel), stringResource(R.string.continue_text), { askRetry = false }, { askRetry = false; onRetry() },
        )
    }
    viewModel.savingPercent?.let { SavingDialog(it, draft?.isVideo != false) }
    Screen {
        AppBar(stringResource(R.string.review), { askRetry = true })
        val area = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp)
        when {
            draft == null -> Box(area)
            draft.isVideo -> VideoPlayer(draft.file, area, viewModel.song)
            else -> Photo(draft.file, area)
        }
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AppButton(stringResource(R.string.try_again), { askRetry = true }, Modifier.weight(1f), ButtonStyle.OUTLINE)
            AppButton(stringResource(R.string.continue_text), {
                viewModel.save { ok -> if (ok) onSaved() else Toast.makeText(context, R.string.save_failed, Toast.LENGTH_LONG).show() }
            }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun SavingDialog(percent: Int, isVideo: Boolean) = Dialog({}, DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)) {
    Column(
        Modifier.clip(RoundedCornerShape(20.dp)).background(Color(0xFF0E1E3F)).border(1.dp, AppColors.Border, RoundedCornerShape(20.dp)).padding(horizontal = 36.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CircularProgressIndicator(color = AppColors.Accent)
        Text(stringResource(if (isVideo) R.string.saving_video else R.string.saving_photo), style = AppText.Heading)
        Text(stringResource(R.string.percent, percent), style = AppText.Small)
    }
}

@Composable
private fun Photo(file: File, modifier: Modifier) {
    val image by produceState<ImageBitmap?>(null, file) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { android.graphics.BitmapFactory.decodeFile(file.path)?.asImageBitmap() }
    }
    Box(modifier.clip(RoundedCornerShape(20.dp)).background(Color.Black), contentAlignment = Alignment.Center) {
        image?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
    }
}

/** [folder] is null when the export failed. */
private class ExportResult(val folder: String?)

private class ExportState(val running: Boolean, val result: ExportResult?, val start: () -> Unit)

@Composable
private fun ExportMessage(result: ExportResult, modifier: Modifier = Modifier) {
    val folder = result.folder
    StatusPill(if (folder != null) stringResource(R.string.exported_to, folder) else stringResource(R.string.export_failed), folder != null, modifier)
}

/** Export with the storage permission that Android 9 and older still ask for. */
@Composable
private fun rememberExport(viewModel: CreationViewModel, creation: Creation): ExportState {
    val context = LocalContext.current
    var running by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<ExportResult?>(null) }
    LaunchedEffect(result) {
        if (result != null) {
            delay(3_000)
            result = null
        }
    }
    fun run() {
        running = true
        viewModel.export(creation) { folder ->
            running = false
            result = ExportResult(folder)
        }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) run() else result = ExportResult(null)
    }
    return ExportState(running, result) {
        val permission = Manifest.permission.WRITE_EXTERNAL_STORAGE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q || ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
            run()
        } else {
            AppOpenManager.getInstance().disableAdResumeByClickAction()
            launcher.launch(permission)
        }
    }
}

@Composable
private fun Media(creation: Creation, modifier: Modifier) =
    if (creation.isVideo) VideoPlayer(creation.file, modifier) else Photo(creation.file, modifier)

@Composable
private fun ExportButton(export: ExportState, modifier: Modifier) = AppButton(
    stringResource(if (export.running) R.string.exporting else R.string.export), export.start, modifier,
    enabled = !export.running, icon = R.drawable.ic_export,
)

@Composable
fun SavedScreen(
    viewModel: CreationViewModel,
    onHome: () -> Unit,
    onCollection: () -> Unit,
    onRetry: () -> Unit,
    onChoice: (EffectChoice) -> Unit,
) {
    val creation = viewModel.saved ?: return
    val export = rememberExport(viewModel, creation)
    BackHandler(onBack = onHome)
    Screen {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            GlossyButton(R.drawable.ic_home, stringResource(R.string.home), onHome)
            export.result?.let { ExportMessage(it, Modifier.weight(1f, fill = false)) }
            GlossyButton(R.drawable.ic_collection, stringResource(R.string.collection), onCollection)
        }
        Text(
            stringResource(if (creation.isVideo) R.string.saved_video_title else R.string.saved_photo_title),
            Modifier.fillMaxWidth().padding(bottom = 8.dp), style = AppText.Heading, textAlign = TextAlign.Center,
        )
        Media(creation, Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp))
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ExportButton(export, Modifier.fillMaxWidth())
            AppButton(stringResource(R.string.try_again), onRetry, Modifier.fillMaxWidth(), ButtonStyle.OUTLINE, icon = R.drawable.ic_replay)
            Text(stringResource(R.string.try_another_effect), style = AppText.Heading)
            EffectStrip(viewModel, viewModel.choice, 72, onChoice)
        }
    }
}

@Composable
fun DetailScreen(viewModel: CreationViewModel, id: String, onBack: () -> Unit, onRetry: (Creation) -> Unit) {
    val context = LocalContext.current
    val creation = remember(id) { viewModel.repository.creations.value.firstOrNull { it.id == id } }
    if (creation == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val export = rememberExport(viewModel, creation)
    var askDelete by remember { mutableStateOf(false) }
    if (askDelete) {
        ConfirmDialog(
            stringResource(R.string.delete_title), stringResource(R.string.delete_message), stringResource(R.string.cancel),
            stringResource(R.string.delete), { askDelete = false }, { askDelete = false; viewModel.delete(creation, onBack) }, ButtonStyle.DANGER,
        )
    }
    Screen {
        AppBar(stringResource(R.string.my_work), onBack) { GlossyButton(R.drawable.ic_trash, stringResource(R.string.delete), { askDelete = true }) }
        export.result?.let { ExportMessage(it, Modifier.align(Alignment.CenterHorizontally).padding(bottom = 8.dp)) }
        Media(creation, Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp))
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ExportButton(export, Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AppButton(stringResource(R.string.try_again), { onRetry(creation) }, Modifier.weight(1f), ButtonStyle.OUTLINE, icon = R.drawable.ic_replay)
                AppButton(stringResource(R.string.share), {
                    AppOpenManager.getInstance().disableAdResumeByClickAction()
                    runCatching { context.startActivity(viewModel.repository.shareIntent(creation)) }
                }, Modifier.weight(1f), ButtonStyle.OUTLINE, icon = R.drawable.ic_share_out)
            }
        }
    }
}
