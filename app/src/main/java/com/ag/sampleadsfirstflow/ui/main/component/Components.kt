package com.ag.sampleadsfirstflow.ui.main.component

import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.ag.sampleadsfirstflow.R
import com.ag.sampleadsfirstflow.creation.Creation
import com.ag.sampleadsfirstflow.effect.model.EffectChoice
import com.ag.sampleadsfirstflow.ui.main.CreationViewModel

/** Full-screen background; [content] stays clear of the display cutout. */
@Composable
fun Screen(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(AppColors.Background)) {
        Image(painterResource(R.drawable.bg_dark), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.displayCutout), content = content)
    }
}

@Composable
fun AppBar(title: String, onBack: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlossyButton(R.drawable.ic_arrow_back, stringResource(R.string.back), onBack)
        Text(
            title, Modifier.weight(1f).padding(horizontal = 12.dp), style = AppText.Title,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        trailing()
    }
}

@Composable
fun GlossyButton(
    @DrawableRes icon: Int,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
) {
    // The touch area stays 48 dp even where the design draws a 36 dp button.
    Box(
        modifier.size(maxOf(size, 48.dp)).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(R.drawable.bg_glossy), null, Modifier.size(size))
        Icon(painterResource(icon), description, Modifier.size(size * 0.55f), tint = Color.White)
    }
}

enum class ButtonStyle { PRIMARY, OUTLINE, LIGHT, DANGER }

@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ButtonStyle = ButtonStyle.PRIMARY,
    enabled: Boolean = true,
    @DrawableRes icon: Int? = null,
    height: Dp = 48.dp,
) {
    val shape = RoundedCornerShape(60.dp)
    val (fill, border, color) = when {
        !enabled -> Triple(Brush.verticalGradient(listOf(Color(0xFF454C59), Color(0xFF454C59))), AppColors.TextMuted, AppColors.TextMuted)
        style == ButtonStyle.PRIMARY -> Triple(AppColors.PrimaryButton, AppColors.AccentDark, Color.White)
        style == ButtonStyle.LIGHT -> Triple(Brush.verticalGradient(listOf(Color.White, Color(0xFFE9F9FE))), Color(0xFFBFE9F7), AppColors.AccentDark)
        style == ButtonStyle.DANGER -> Triple(Brush.verticalGradient(listOf(Color(0xFFE00000), Color(0xFFCC0000))), Color.Red, Color.White)
        else -> Triple(Brush.verticalGradient(listOf(Color(0x99071126), Color(0x99071126))), AppColors.AccentDark, AppColors.Accent)
    }
    Row(
        modifier.heightIn(min = height).clip(shape).background(fill).border(1.dp, border, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(painterResource(icon), null, Modifier.size(20.dp), tint = color)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = AppText.Heading, color = color, textAlign = TextAlign.Center, maxLines = 2)
    }
}

/** Two equal buttons, the safe one first. */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    cancel: String,
    confirm: String,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    confirmStyle: ButtonStyle = ButtonStyle.PRIMARY,
    @DrawableRes icon: Int? = null,
) = Dialog(onCancel) {
    val align = if (icon == null) TextAlign.Start else TextAlign.Center
    Column(
        Modifier.widthIn(max = 320.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(0xFF0E1E3F))
            .border(1.dp, AppColors.Border, RoundedCornerShape(20.dp)).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (icon != null) Icon(painterResource(icon), null, Modifier.size(56.dp), tint = Color.Unspecified)
        Text(title, Modifier.fillMaxWidth(), style = AppText.Title, textAlign = align)
        Text(message, Modifier.fillMaxWidth(), style = AppText.Body, color = AppColors.TextSecondary, textAlign = align)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AppButton(cancel, onCancel, Modifier.weight(1f), ButtonStyle.LIGHT)
            AppButton(confirm, onConfirm, Modifier.weight(1f), confirmStyle)
        }
    }
}

@Composable
fun EffectImage(viewModel: CreationViewModel, choice: EffectChoice, modifier: Modifier = Modifier) {
    val bitmap by produceState(viewModel.thumbnails.cached(choice), choice) { value = viewModel.thumbnails.load(choice) }
    BitmapBox(bitmap, choice.title(LocalContext.current), modifier)
}

@Composable
fun CreationImage(viewModel: CreationViewModel, creation: Creation, modifier: Modifier = Modifier) {
    val bitmap by produceState<Bitmap?>(null, creation.id) { value = viewModel.repository.thumbnail(creation.file, 400) }
    BitmapBox(bitmap, null, modifier)
}

@Composable
private fun BitmapBox(bitmap: Bitmap?, description: String?, modifier: Modifier) {
    Box(modifier.background(Color(0xFF13254A))) {
        bitmap?.let { Image(it.asImageBitmap(), description, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    }
}

/** Comic-style card: a white framed picture on top of an offset panel in the feature's colour. */
@Composable
fun EffectCard(
    title: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    image: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Box(modifier.aspectRatio(1f).clip(shape).clickable(role = Role.Button, onClick = onClick)) {
        Box(Modifier.fillMaxSize().padding(start = 10.dp, top = 10.dp).background(accent, shape).border(3.dp, Color(0xFF1B1030), shape))
        Box(
            Modifier.fillMaxSize().padding(end = 8.dp, bottom = 8.dp).background(Color.White, shape)
                .border(3.dp, Color(0xFF1B1030), shape).padding(7.dp).clip(RoundedCornerShape(6.dp)),
        ) {
            image()
            Box(
                Modifier.align(Alignment.BottomStart).fillMaxWidth().height(52.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000)))),
            )
            Text(
                title, Modifier.align(Alignment.BottomStart).padding(horizontal = 8.dp, vertical = 4.dp),
                style = AppText.Label, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Short confirmation at the top of a screen. */
@Composable
fun StatusPill(text: String, success: Boolean, modifier: Modifier = Modifier) {
    val color = if (success) AppColors.Success else AppColors.Danger
    Row(
        modifier.clip(CircleShape).background(Color(0xF2071126)).border(1.dp, color.copy(alpha = 0.4f), CircleShape)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(painterResource(if (success) R.drawable.ic_check else R.drawable.ic_alert), null, Modifier.size(18.dp), tint = color)
        Text(text, style = AppText.Small, color = color)
    }
}
