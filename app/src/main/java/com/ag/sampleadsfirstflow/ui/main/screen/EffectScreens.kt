package com.ag.sampleadsfirstflow.ui.main.screen

import android.graphics.SurfaceTexture
import android.view.TextureView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import com.ag.sampleadsfirstflow.R
import com.ag.sampleadsfirstflow.effect.gl.DemoPlayer
import com.ag.sampleadsfirstflow.effect.model.EffectChoice
import com.ag.sampleadsfirstflow.effect.model.Feature
import com.ag.sampleadsfirstflow.ui.main.CreationViewModel
import com.ag.sampleadsfirstflow.ui.main.component.AppBar
import com.ag.sampleadsfirstflow.ui.main.component.AppButton
import com.ag.sampleadsfirstflow.ui.main.component.AppColors
import com.ag.sampleadsfirstflow.ui.main.component.AppText
import com.ag.sampleadsfirstflow.ui.main.component.ButtonStyle
import com.ag.sampleadsfirstflow.ui.main.component.EffectCard
import com.ag.sampleadsfirstflow.ui.main.component.EffectImage
import com.ag.sampleadsfirstflow.ui.main.component.GlossyButton
import com.ag.sampleadsfirstflow.ui.main.component.Screen
import com.ag.sampleadsfirstflow.ui.main.component.accent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun EffectsScreen(
    viewModel: CreationViewModel,
    feature: Feature,
    onBack: () -> Unit,
    onCustom: () -> Unit,
    onChoice: (EffectChoice) -> Unit,
) = Screen {
    val context = LocalContext.current
    AppBar(stringResource(feature.title), onBack)
    LazyVerticalGrid(
        GridCells.Fixed(2), Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 24.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (feature == Feature.FINGER_CHARACTER) {
            item(key = "custom") {
                EffectCard(stringResource(R.string.custom_character), feature.accent, onCustom) {
                    Image(painterResource(R.drawable.img_custom_character), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
            }
        }
        items(viewModel.choices(feature), key = { it.id }) { choice ->
            EffectCard(choice.title(context), feature.accent, { onChoice(choice) }) { EffectImage(viewModel, choice, Modifier.fillMaxSize()) }
        }
    }
}

/** Live demo of an effect, drawn with the same shaders as the camera. */
@Composable
fun EffectDemo(choice: EffectChoice, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val player = remember { DemoPlayer(context) }
    LaunchedEffect(choice) { player.setChoice(choice) }
    DisposableEffect(Unit) { onDispose { player.release() } }
    AndroidView(
        factory = {
            TextureView(it).apply {
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) = player.attach(texture, width, height)
                    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) = player.attach(texture, width, height)
                    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit
                    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
                        // Released by us once the GL thread has let go of it.
                        player.detach { texture.release() }
                        return false
                    }
                }
            }
        },
        modifier = modifier,
    )
}

@Composable
fun PreviewScreen(viewModel: CreationViewModel, onBack: () -> Unit, onTry: () -> Unit) {
    val choice = viewModel.choice ?: return
    val name = choice.title(LocalContext.current)
    val cosmic = choice.feature == Feature.COSMIC_VORTEX
    var showGuide by rememberSaveable { mutableStateOf(false) }
    if (showGuide) CastDialog(choice) { showGuide = false }
    Screen {
        AppBar(stringResource(R.string.preview_effect), onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (cosmic) {
                CosmicPreview(choice) { showGuide = true }
                Text(stringResource(R.string.how_to_cast), style = AppText.Heading)
                CAST_STEPS.chunked(2).forEachIndexed { row, steps ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        steps.forEachIndexed { column, step -> CastStep(row * 2 + column + 1, step, Modifier.weight(1f)) }
                    }
                }
            } else {
                val shape = RoundedCornerShape(20.dp)
                Box(Modifier.fillMaxWidth().aspectRatio(328f / 344f).clip(shape).border(1.dp, choice.feature.accent, shape)) {
                    EffectDemo(choice, Modifier.fillMaxSize())
                    Text(
                        name, Modifier.align(Alignment.BottomStart).padding(12.dp).clip(CircleShape).background(Color(0xB3071126))
                            .padding(horizontal = 14.dp, vertical = 6.dp), style = AppText.Heading,
                    )
                }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(AppColors.Panel).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(painterResource(R.drawable.ic_sparkle), null, Modifier.size(24.dp), tint = choice.feature.accent)
                    Text(stringResource(R.string.guide_frame), style = AppText.Small)
                }
            }
            EffectStrip(viewModel, choice, 64) { viewModel.select(it) }
        }
        Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            AppButton(
                if (cosmic) stringResource(R.string.try_named_effect, name) else stringResource(R.string.try_this_effect),
                onTry, Modifier.fillMaxWidth(), icon = R.drawable.ic_camera,
            )
            if (cosmic) Text(stringResource(R.string.opens_camera), Modifier.padding(top = 6.dp), style = AppText.Caption)
        }
    }
}

@Composable
fun EffectStrip(viewModel: CreationViewModel, selected: EffectChoice?, size: Int, onChoice: (EffectChoice) -> Unit) {
    val feature = selected?.feature ?: return
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(viewModel.choices(feature), key = { it.id }) { choice ->
            val shape = RoundedCornerShape(16.dp)
            EffectImage(
                viewModel, choice,
                Modifier.size(size.dp).clip(shape)
                    .border(if (choice == selected) 2.dp else 1.dp, if (choice == selected) AppColors.Accent else AppColors.Border, shape)
                    .clickable { onChoice(choice) },
            )
        }
    }
}

private val CAST_STEPS = listOf(R.string.cast_step_1, R.string.cast_step_2, R.string.cast_step_3, R.string.cast_step_4)

@Composable
private fun CosmicPreview(choice: EffectChoice, onGuide: () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        Modifier.fillMaxWidth().aspectRatio(328f / 212f).clip(shape).background(Color(0xFF071126)).border(2.dp, AppColors.AccentDark, shape)
            .clickable(onClick = onGuide).padding(10.dp),
    ) {
        EffectDemo(choice, Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)))
        Text(
            stringResource(R.string.preview_label),
            Modifier.align(Alignment.BottomCenter).padding(8.dp).clip(CircleShape).background(Color(0xCC071126)).padding(horizontal = 12.dp, vertical = 4.dp),
            style = AppText.Caption, color = AppColors.Accent,
        )
        Icon(painterResource(R.drawable.ic_play), stringResource(R.string.how_to_cast), Modifier.align(Alignment.Center).size(44.dp), tint = Color.White)
    }
}

@Composable
private fun CastStep(number: Int, text: Int, modifier: Modifier) = Row(
    modifier.height(76.dp).clip(RoundedCornerShape(16.dp)).background(AppColors.Panel).border(1.dp, AppColors.Border, RoundedCornerShape(16.dp)).padding(horizontal = 12.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
) {
    Text(
        "$number",
        style = AppText.Title.copy(fontSize = 40.sp, brush = Brush.verticalGradient(listOf(Color.White, Color(0xFF8796A8), Color(0xFFE8EEF5)))),
    )
    Text(stringResource(text), style = AppText.Small, color = Color.White)
}

@Composable
private fun CastDialog(choice: EffectChoice, onClose: () -> Unit) = Dialog(onClose) {
    val shape = RoundedCornerShape(20.dp)
    var step by remember { mutableIntStateOf(0) }
    // Follows the demo loop, which restarts whenever the dialog opens.
    LaunchedEffect(Unit) {
        while (true) for ((index, length) in listOf(1_000L, 1_400L, 1_900L, 1_700L).withIndex()) {
            step = index
            delay(length)
        }
    }
    Column(Modifier.fillMaxWidth().clip(shape).background(Color(0xFF0E1E3F)).border(1.dp, AppColors.Border, shape).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.how_to_cast), Modifier.weight(1f), style = AppText.Title)
            Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_close), stringResource(R.string.close), Modifier.size(24.dp), tint = Color.White)
            }
        }
        EffectDemo(choice, Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(16.dp)))
        Text("${step + 1}. ${stringResource(CAST_STEPS[step])}", Modifier.fillMaxWidth(), style = AppText.Heading, textAlign = TextAlign.Center)
    }
}

/** Centres of the character slots on the picture of two hands (328 x 224), left hand from the thumb on. */
private val LEFT_SLOTS = listOf(132 to 100, 100 to 32, 68 to 20, 36 to 36, 4 to 64)
private val RIGHT_SLOTS = listOf(164 to 100, 196 to 32, 228 to 20, 260 to 36, 292 to 64)

private val CATEGORY_NAMES = mapOf(
    "cartoon" to R.string.category_cartoon, "travel" to R.string.category_travel, "food" to R.string.category_food,
    "fashion" to R.string.category_fashion, "sports" to R.string.category_sports, "music" to R.string.category_music,
    "gaming" to R.string.category_gaming, "nature" to R.string.category_nature,
)

@Composable
fun CharactersScreen(viewModel: CreationViewModel, onBack: () -> Unit, onDone: () -> Unit) {
    val selected = viewModel.customCharacters
    val full = selected.size == EffectChoice.MAX_CHARACTERS
    val categories = viewModel.stickers.categories
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var limitShownAt by remember { mutableIntStateOf(0) }
    val shown = remember(category) { categories.filter { category == null || it.id == category }.flatMap { it.stickers } }
    LaunchedEffect(limitShownAt) {
        if (limitShownAt > 0) {
            delay(2_000)
            limitShownAt = 0
        }
    }
    Box {
        Screen {
            AppBar(stringResource(R.string.choose_characters), onBack) {
                AppButton(stringResource(R.string.done), onDone, enabled = full, height = 40.dp)
            }
            HandSlots(selected) { viewModel.toggleCharacter(it) }
            LazyRow(contentPadding = PaddingValues(16.dp, 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { CategoryTab(stringResource(R.string.category_all), category == null) { category = null } }
                items(categories, key = { it.id }) { item ->
                    // A category added to the asset catalogue later has no translated name yet.
                    val label = CATEGORY_NAMES[item.id]?.let { stringResource(it) } ?: item.id.replaceFirstChar(Char::uppercase)
                    CategoryTab(label, category == item.id) { category = item.id }
                }
            }
            LazyVerticalGrid(
                GridCells.Fixed(4), Modifier.weight(1f), contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 24.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(shown, key = { it }) { file ->
                    val chosen = file in selected
                    val shape = RoundedCornerShape(16.dp)
                    Box(
                        Modifier.aspectRatio(1f).clip(shape).background(if (chosen) Color(0x292EC4F0) else AppColors.Panel)
                            .border(if (chosen) 2.dp else 1.dp, if (chosen) Color(0xFFFBBF24) else AppColors.Border, shape)
                            .clickable { if (!viewModel.toggleCharacter(file)) limitShownAt++ }.padding(8.dp),
                    ) {
                        Sticker(file, Modifier.fillMaxSize(), if (full && !chosen) 0.35f else 1f)
                        if (chosen) Icon(painterResource(R.drawable.ic_check), null, Modifier.align(Alignment.TopEnd).size(16.dp), tint = Color(0xFFFBBF24))
                    }
                }
            }
        }
        if (limitShownAt > 0) {
            Text(
                stringResource(R.string.max_characters),
                Modifier.align(Alignment.BottomCenter).padding(24.dp).clip(CircleShape).background(Color(0xF20E1E3F))
                    .border(1.dp, AppColors.Border, CircleShape).padding(horizontal = 18.dp, vertical = 12.dp),
                style = AppText.Small, color = Color.White,
            )
        }
    }
}

@Composable
private fun CategoryTab(label: String, selected: Boolean, onClick: () -> Unit) = Box(
    Modifier.height(36.dp).clip(CircleShape).background(if (selected) Color(0x292EC4F0) else AppColors.Panel)
        .border(1.dp, if (selected) AppColors.Accent else AppColors.Border, CircleShape).clickable(role = Role.Tab, onClick = onClick).padding(horizontal = 16.dp),
    contentAlignment = Alignment.Center,
) { Text(label, style = AppText.Label, color = if (selected) AppColors.Accent else AppColors.TextSecondary) }

@Composable
private fun HandSlots(selected: List<String>, onRemove: (String) -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    // The slot positions are physical points on a picture, so this part never mirrors for RTL.
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr,
    ) {
        BoxWithConstraints(
            Modifier.padding(horizontal = 16.dp).fillMaxWidth().aspectRatio(328f / 224f).clip(shape)
                .background(Brush.verticalGradient(listOf(Color(0xFF2A1463), Color(0xFF120A33)))).border(1.dp, Color(0xFF8B5CF6), shape),
        ) {
            val unit = maxWidth / 328
            Image(painterResource(R.drawable.img_hands), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            listOf(LEFT_SLOTS, RIGHT_SLOTS).forEach { slots ->
                slots.forEachIndexed { i, (x, y) ->
                    val file = selected.getOrNull(i)
                    Box(
                        Modifier.offset(unit * x, unit * y).size(unit * 32).clip(CircleShape)
                            .background(if (file == null) Color(0x99160B33) else Color(0x33FFFFFF)).border(1.dp, Color(0xFFA78BFA), CircleShape)
                            .clickable(enabled = file != null) { file?.let(onRemove) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (file == null) Icon(painterResource(R.drawable.ic_plus), null, Modifier.size(unit * 16), tint = Color.White)
                        else Sticker(file, Modifier.fillMaxSize())
                    }
                }
            }
            val color = if (selected.size == EffectChoice.MAX_CHARACTERS) Color(0xFFFBBF24) else Color.White
            Text(
                stringResource(R.string.characters_count, selected.size, EffectChoice.MAX_CHARACTERS),
                Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp).clip(CircleShape).background(Color(0xB3071126))
                    .border(1.dp, color.copy(alpha = 0.6f), CircleShape).padding(horizontal = 12.dp, vertical = 3.dp),
                style = AppText.Label, color = color,
            )
        }
    }
}

@Composable
private fun Sticker(file: String, modifier: Modifier, alpha: Float = 1f) {
    val context = LocalContext.current
    val image by produceState<ImageBitmap?>(null, file) {
        value = withContext(Dispatchers.IO) {
            runCatching { context.assets.open(file).use(android.graphics.BitmapFactory::decodeStream)?.asImageBitmap() }.getOrNull()
        }
    }
    Box(modifier) { image?.let { Image(it, stringResource(R.string.character), Modifier.fillMaxSize(), alpha = alpha) } }
}
