package com.ag.sampleadsfirstflow.ui.main.screen

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.util.Log
import android.util.Size
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ads.control.admob.AppOpenManager
import com.ag.sampleadsfirstflow.R
import com.ag.sampleadsfirstflow.effect.camera.CameraStage
import com.ag.sampleadsfirstflow.effect.model.Feature
import com.ag.sampleadsfirstflow.ui.main.CreationViewModel
import com.ag.sampleadsfirstflow.ui.main.component.AppBar
import com.ag.sampleadsfirstflow.ui.main.component.AppButton
import com.ag.sampleadsfirstflow.ui.main.component.AppColors
import com.ag.sampleadsfirstflow.ui.main.component.AppText
import com.ag.sampleadsfirstflow.ui.main.component.ConfirmDialog
import com.ag.sampleadsfirstflow.ui.main.component.EffectImage
import com.ag.sampleadsfirstflow.ui.main.component.GlossyButton
import com.ag.sampleadsfirstflow.ui.main.component.Screen
import com.ag.sampleadsfirstflow.ui.main.component.formatTime
import com.ag.sampleadsfirstflow.ui.main.component.musicPlayer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

private fun Context.isGranted(permission: String) =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

@Composable
fun CameraScreen(
    viewModel: CreationViewModel,
    onBack: () -> Unit,
    onMusic: () -> Unit,
    onChangeEffect: () -> Unit,
    onCaptured: () -> Unit,
) {
    val context = LocalContext.current
    var cameraGranted by remember { mutableStateOf(context.isGranted(Manifest.permission.CAMERA)) }
    // The user may have changed the permission in the system settings.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { cameraGranted = context.isGranted(Manifest.permission.CAMERA) }
    if (cameraGranted) {
        CameraContent(viewModel, onBack, onMusic, onChangeEffect, onCaptured)
    } else {
        CameraPermission(stringResource(viewModel.choice?.feature?.title ?: R.string.preview_effect), onBack) { cameraGranted = true }
    }
}

@Composable
private fun CameraPermission(title: String, onBack: () -> Unit, onGranted: () -> Unit) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result[Manifest.permission.CAMERA] == true) {
            onGranted()
        } else if (activity?.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA) == false) {
            // Android no longer shows its dialog, the settings page is the only way left.
            context.openAppSettings()
        }
    }
    Screen {
        AppBar(title, onBack)
        Column(
            Modifier.fillMaxSize().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        ) {
            Image(painterResource(R.drawable.img_camera_permission), null, Modifier.size(164.dp))
            Text(stringResource(R.string.camera_access_title), style = AppText.Title)
            Text(stringResource(R.string.camera_access_message), style = AppText.Body, color = AppColors.TextSecondary, textAlign = TextAlign.Center)
            AppButton(stringResource(R.string.allow_access), {
                AppOpenManager.getInstance().disableAdResumeByClickAction()
                launcher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
            }, Modifier.fillMaxWidth())
        }
    }
}

private fun Context.openAppSettings() {
    AppOpenManager.getInstance().disableAdResumeByClickAction()
    runCatching { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))) }
}

private enum class Recording { IDLE, RUNNING, PAUSED, FINISHING }

private const val MIN_CLIP_MS = 2_000L

@Composable
private fun CameraContent(
    viewModel: CreationViewModel,
    onBack: () -> Unit,
    onMusic: () -> Unit,
    onChangeEffect: () -> Unit,
    onCaptured: () -> Unit,
) {
    val context = LocalContext.current
    val choice = viewModel.choice ?: return
    var front by rememberSaveable { mutableStateOf(true) }
    var video by rememberSaveable { mutableStateOf(true) }
    var micWanted by rememberSaveable { mutableStateOf(true) }
    var micGranted by remember { mutableStateOf(context.isGranted(Manifest.permission.RECORD_AUDIO)) }
    var askMic by remember { mutableStateOf(false) }
    var recording by remember { mutableStateOf(Recording.IDLE) }
    var takingPhoto by remember { mutableStateOf(false) }
    var elapsed by remember { mutableLongStateOf(0L) }
    val micOn = micWanted && micGranted
    val captured by rememberUpdatedState(onCaptured)
    val stage = remember { CameraStage(context) { viewModel.selectNext() } }
    val state by stage.state.collectAsStateWithLifecycle()

    fun toast(text: Int) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

    fun finish() {
        if (recording == Recording.FINISHING || recording == Recording.IDLE) return
        if (elapsed < MIN_CLIP_MS) return toast(R.string.recording_too_short)
        recording = Recording.FINISHING
        stage.stopRecording { file ->
            recording = Recording.IDLE
            if (file == null) toast(R.string.recording_failed) else {
                viewModel.setVideoDraft(file)
                captured()
            }
        }
    }

    fun shutter() {
        when {
            !video -> if (!takingPhoto) {
                takingPhoto = true
                stage.takePhoto { bitmap ->
                    if (bitmap == null) {
                        takingPhoto = false
                        toast(R.string.photo_failed)
                    } else viewModel.setPhotoDraft(bitmap) { ok ->
                        takingPhoto = false
                        if (ok) captured() else toast(R.string.photo_failed)
                    }
                }
            }

            recording == Recording.IDLE -> {
                recording = Recording.FINISHING // Blocks a second tap until the encoder answers.
                elapsed = 0L
                stage.startRecording(viewModel.repository.newDraft(isVideo = true), micOn) { started ->
                    recording = if (started) Recording.RUNNING else Recording.IDLE
                    if (!started) toast(R.string.recording_failed)
                }
            }

            recording == Recording.RUNNING -> { stage.setPaused(true); recording = Recording.PAUSED }
            recording == Recording.PAUSED -> { stage.setPaused(false); recording = Recording.RUNNING }
        }
    }

    LaunchedEffect(choice) { stage.setChoice(choice) }
    CameraBinding(stage, front) { toast(R.string.camera_unavailable) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (recording == Recording.RUNNING) { stage.setPaused(true); recording = Recording.PAUSED }
    }
    LaunchedEffect(recording) {
        while (recording == Recording.RUNNING) {
            stage.queryElapsed { value ->
                if (recording != Recording.RUNNING) return@queryElapsed
                if (value == null) {
                    recording = Recording.FINISHING
                    stage.stopRecording { recording = Recording.IDLE }
                    toast(R.string.recording_failed)
                } else {
                    elapsed = value
                    if (value >= viewModel.durationSeconds * 1000L) finish()
                }
            }
            delay(100)
        }
    }
    BackingTrack(viewModel, audible = !micOn, playing = recording == Recording.RUNNING, active = recording != Recording.IDLE)
    BackHandler(recording != Recording.IDLE) {
        when (recording) {
            // First back only pauses, so one stray gesture does not throw the clip away.
            Recording.RUNNING -> { stage.setPaused(true); recording = Recording.PAUSED }
            Recording.PAUSED -> {
                recording = Recording.FINISHING
                stage.stopRecording { it?.delete(); recording = Recording.IDLE }
            }
            else -> Unit
        }
    }

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        micGranted = granted
        micWanted = granted
    }
    if (askMic) {
        ConfirmDialog(
            stringResource(R.string.microphone_title), stringResource(R.string.microphone_message),
            stringResource(R.string.dont_allow), stringResource(R.string.allow), { askMic = false },
            {
                askMic = false
                AppOpenManager.getInstance().disableAdResumeByClickAction()
                micLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }, icon = R.drawable.ic_mic_neon,
        )
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = {
                SurfaceView(it).apply {
                    holder.addCallback(object : SurfaceHolder.Callback {
                        override fun surfaceCreated(holder: SurfaceHolder) = Unit
                        override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) =
                            stage.attachScreen(holder.surface, width, height)
                        override fun surfaceDestroyed(holder: SurfaceHolder) = stage.detachScreen()
                    })
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.displayCutout)) {
            if (recording == Recording.IDLE) {
                Header(viewModel, micOn, onBack, onMusic) { if (!micGranted) askMic = true else micWanted = !micWanted }
                if (video) DurationRail(viewModel, Modifier.align(Alignment.TopEnd).padding(top = 72.dp, end = 16.dp))
            } else {
                Timer(elapsed, recording == Recording.RUNNING, Modifier.align(Alignment.TopCenter).padding(top = 16.dp))
            }
            Column(Modifier.align(Alignment.TopCenter).padding(top = 72.dp, start = 16.dp, end = 80.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (choice.feature == Feature.COSMIC_VORTEX) CastProgress(state.completedSteps)
            }
            if (!state.handVisible) {
                Text(
                    stringResource(R.string.hand_hint),
                    Modifier.align(Alignment.Center).padding(horizontal = 40.dp).clip(CircleShape).background(Color(0x99071126)).padding(horizontal = 16.dp, vertical = 8.dp),
                    style = AppText.Small, color = Color.White, textAlign = TextAlign.Center,
                )
            }
            Controls(
                viewModel, video, recording, elapsed,
                onMode = { video = it }, onShutter = ::shutter, onFinish = ::finish,
                onSwitch = { front = !front }, onChangeEffect = onChangeEffect,
            )
        }
    }
}

/** Keeps the camera bound while the screen is shown and frees everything afterwards. */
@Composable
private fun CameraBinding(stage: CameraStage, front: Boolean, onError: () -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val view = LocalView.current
    var provider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    DisposableEffect(stage) {
        view.keepScreenOn = true
        onDispose {
            view.keepScreenOn = false
            provider?.unbindAll()
            stage.release()
        }
    }
    LaunchedEffect(stage, front) {
        try {
            val cameras = ProcessCameraProvider.awaitInstance(context).also { provider = it }
            val wanted = if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
            val selector = if (cameras.hasCamera(wanted)) wanted else cameras.availableCameraInfos.first().cameraSelector
            fun sizes(width: Int, height: Int) = ResolutionSelector.Builder()
                .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
                .setResolutionStrategy(ResolutionStrategy(Size(width, height), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
                .build()
            val preview = Preview.Builder().setResolutionSelector(sizes(1280, 720)).build()
            val analysis = ImageAnalysis.Builder()
                .setResolutionSelector(sizes(640, 360))
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                .build()
            cameras.unbindAll()
            stage.setMirrored(cameras.getCameraInfo(selector).lensFacing == CameraSelector.LENS_FACING_FRONT)
            preview.setSurfaceProvider(stage.surfaceProvider)
            analysis.setAnalyzer(stage.detector.executor, stage.detector)
            cameras.bindToLifecycle(owner, selector, preview, analysis)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("CameraScreen", "Cannot open the camera", e)
            onError()
        }
    }
}

/** Plays the chosen song while filming without a microphone, which would record it a second time. */
@Composable
private fun BackingTrack(viewModel: CreationViewModel, audible: Boolean, playing: Boolean, active: Boolean) {
    val song = viewModel.song ?: return
    if (!audible || !active) return
    val context = LocalContext.current
    val player = remember(song) { musicPlayer(context, song) }
    LaunchedEffect(player, playing) { player.playWhenReady = playing }
    DisposableEffect(player) { onDispose { player.release() } }
}

@Composable
private fun Header(viewModel: CreationViewModel, micOn: Boolean, onBack: () -> Unit, onMusic: () -> Unit, onMic: () -> Unit) = Row(
    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
) {
    GlossyButton(R.drawable.ic_arrow_back, stringResource(R.string.back), onBack)
    Row(
        Modifier.height(48.dp).widthIn(max = 200.dp).clip(CircleShape).background(Color(0x99071126)).clickable(role = Role.Button, onClick = onMusic).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(painterResource(R.drawable.ic_music), null, Modifier.size(20.dp), tint = Color.White)
        Text(viewModel.song?.title ?: stringResource(R.string.add_music), style = AppText.Label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    GlossyButton(if (micOn) R.drawable.ic_mic else R.drawable.ic_mic_off, stringResource(R.string.microphone), onMic)
}

@Composable
private fun DurationRail(viewModel: CreationViewModel, modifier: Modifier) {
    var open by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    if (open) {
        Column(modifier.width(48.dp).clip(shape).background(Color(0x99071126))) {
            listOf(15, 30, 60).forEach { seconds ->
                val selected = viewModel.durationSeconds == seconds
                Box(
                    Modifier.fillMaxWidth().height(48.dp).clip(shape).background(if (selected) AppColors.Accent else Color.Transparent)
                        .clickable { viewModel.durationSeconds = seconds; open = false },
                    contentAlignment = Alignment.Center,
                ) { Text(stringResource(R.string.seconds_short, seconds), style = AppText.Label) }
            }
        }
    } else {
        Column(
            modifier.size(48.dp, 60.dp).clip(shape).background(Color(0x99071126)).clickable(onClickLabel = stringResource(R.string.duration)) { open = true },
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            Icon(painterResource(R.drawable.ic_timer), stringResource(R.string.duration), Modifier.size(24.dp), tint = Color.White)
            Text(stringResource(R.string.seconds_short, viewModel.durationSeconds), style = AppText.Label)
        }
    }
}

@Composable
private fun Timer(elapsed: Long, running: Boolean, modifier: Modifier) = Row(
    modifier.heightIn(min = 32.dp).clip(CircleShape).background(Color(0x99071126)).padding(horizontal = 12.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
) {
    if (running) Box(Modifier.size(8.dp).background(Color.Red, CircleShape))
    Text(formatTime(elapsed), style = AppText.Label)
}

private val STEP_LABELS = listOf(R.string.cast_short_1, R.string.cast_short_2, R.string.cast_short_3, R.string.cast_short_4)

@Composable
private fun CastProgress(done: Int) = Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0x99071126)).padding(8.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
) {
    STEP_LABELS.forEachIndexed { index, label ->
        val color = when {
            index < done -> Color(0xFF22C55E)
            index == done -> AppColors.Success.copy(alpha = 0.6f)
            else -> Color(0x4DFFFFFF)
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().height(4.dp).background(color, CircleShape))
            Text(stringResource(label), Modifier.padding(top = 4.dp), style = AppText.Caption.copy(fontSize = 10.sp), color = Color.White, maxLines = 2, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun BoxScope.Controls(
    viewModel: CreationViewModel,
    video: Boolean,
    recording: Recording,
    elapsed: Long,
    onMode: (Boolean) -> Unit,
    onShutter: () -> Unit,
    onFinish: () -> Unit,
    onSwitch: () -> Unit,
    onChangeEffect: () -> Unit,
) = Column(
    Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 16.dp, vertical = 20.dp),
    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp),
) {
    val idle = recording == Recording.IDLE
    if (idle) {
        Row(Modifier.size(168.dp, 40.dp).clip(CircleShape).background(Color(0xCC071126)).padding(4.dp)) {
            listOf(true to R.string.video, false to R.string.photo).forEach { (isVideo, label) ->
                val selected = video == isVideo
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(CircleShape).background(if (selected) Color.White else Color.Transparent)
                        .clickable(role = Role.Tab) { onMode(isVideo) },
                    contentAlignment = Alignment.Center,
                ) { Text(stringResource(label), style = AppText.Label, color = if (selected) AppColors.AccentDark else Color.White) }
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(56.dp)) {
            if (idle) viewModel.choice?.let { choice ->
                EffectImage(
                    viewModel, choice,
                    Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)).border(2.dp, Color.White, RoundedCornerShape(16.dp))
                        .clickable(onClickLabel = stringResource(R.string.change_effect), onClick = onChangeEffect),
                )
            }
        }
        Shutter(video, recording, elapsed / (viewModel.durationSeconds * 1000f), onShutter)
        Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
            if (idle) {
                Box(Modifier.size(52.dp).clip(CircleShape).background(Color(0x99071126)).clickable(onClick = onSwitch), contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_switch_camera), stringResource(R.string.switch_camera), Modifier.size(34.dp), tint = Color.White)
                }
            } else if (recording == Recording.PAUSED) {
                GlossyButton(R.drawable.ic_check, stringResource(R.string.finish_recording), onFinish, size = 56.dp)
            }
        }
    }
}

@Composable
private fun Shutter(video: Boolean, recording: Recording, progress: Float, onClick: () -> Unit) {
    val active = recording == Recording.RUNNING || recording == Recording.PAUSED
    val label = stringResource(
        when {
            !video -> R.string.take_photo
            recording == Recording.RUNNING -> R.string.pause
            recording == Recording.PAUSED -> R.string.resume
            else -> R.string.record
        },
    )
    Box(
        Modifier.size(80.dp).clip(CircleShape).semantics { contentDescription = label }
            .clickable(enabled = recording != Recording.FINISHING, role = Role.Button, onClick = onClick)
            .drawBehind {
                val stroke = 5.dp.toPx()
                val inset = Offset(stroke / 2, stroke / 2)
                val arc = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
                drawArc(Color.White.copy(alpha = if (active) 0.4f else 1f), 0f, 360f, false, inset, arc, style = Stroke(stroke))
                if (active) drawArc(Color.Red, -90f, 360f * progress.coerceIn(0f, 1f), false, inset, arc, style = Stroke(stroke))
            },
        contentAlignment = Alignment.Center,
    ) {
        if (active) Box(Modifier.size(30.dp).background(Color.Red, RoundedCornerShape(if (recording == Recording.RUNNING) 6.dp else 15.dp)))
        else Box(Modifier.size(56.dp).background(if (video) Color.Red else Color.White, CircleShape))
    }
}
