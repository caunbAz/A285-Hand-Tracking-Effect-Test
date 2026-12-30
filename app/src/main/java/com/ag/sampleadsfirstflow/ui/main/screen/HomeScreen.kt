package com.ag.sampleadsfirstflow.ui.main.screen

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ag.sampleadsfirstflow.R
import com.ag.sampleadsfirstflow.creation.Creation
import com.ag.sampleadsfirstflow.effect.model.Feature
import com.ag.sampleadsfirstflow.ui.main.CreationViewModel
import com.ag.sampleadsfirstflow.ui.main.component.AppButton
import com.ag.sampleadsfirstflow.ui.main.component.AppColors
import com.ag.sampleadsfirstflow.ui.main.component.AppText
import com.ag.sampleadsfirstflow.ui.main.component.ConfirmDialog
import com.ag.sampleadsfirstflow.ui.main.component.CreationImage
import com.ag.sampleadsfirstflow.ui.main.component.GlossyButton
import com.ag.sampleadsfirstflow.ui.main.component.Screen

@Composable
fun HomeScreen(
    viewModel: CreationViewModel,
    onFeature: (Feature) -> Unit,
    onCreation: (Creation) -> Unit,
    onSettings: () -> Unit,
    onExit: () -> Unit,
) {
    var askExit by remember { mutableStateOf(false) }
    BackHandler { if (viewModel.showCollection) viewModel.showCollection = false else askExit = true }
    if (askExit) {
        ConfirmDialog(
            stringResource(R.string.exit_app), stringResource(R.string.exit_message),
            stringResource(R.string.no), stringResource(R.string.yes), { askExit = false }, onExit,
        )
    }
    Screen {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
        ) {
            if (viewModel.showCollection) {
                Text(stringResource(R.string.collection), style = AppText.Title)
            } else {
                Image(painterResource(R.drawable.img_logo), stringResource(R.string.app_name), Modifier.size(120.dp, 58.dp))
            }
            GlossyButton(R.drawable.ic_settings_game, stringResource(R.string.settings), onSettings)
        }
        Box(Modifier.weight(1f)) {
            if (viewModel.showCollection) Collection(viewModel, onCreation) { onFeature(Feature.HAND_TRACKING) }
            else Features(onFeature)
        }
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().height(72.dp).clip(RoundedCornerShape(60.dp))
                .background(AppColors.Panel).border(1.dp, AppColors.Border, RoundedCornerShape(60.dp)).padding(8.dp),
        ) {
            Tab(!viewModel.showCollection, R.drawable.ic_home, R.drawable.ic_home_bold, R.string.home) { viewModel.showCollection = false }
            Tab(viewModel.showCollection, R.drawable.ic_collection, R.drawable.ic_collection_bold, R.string.collection) { viewModel.showCollection = true }
        }
    }
}

@Composable
private fun RowScope.Tab(selected: Boolean, @DrawableRes icon: Int, @DrawableRes iconSelected: Int, label: Int, onClick: () -> Unit) {
    val color = if (selected) AppColors.Accent else AppColors.TextMuted
    Column(
        Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(60.dp))
            .background(if (selected) Color(0x292EC4F0) else Color.Transparent).clickable(role = Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(painterResource(if (selected) iconSelected else icon), null, Modifier.size(24.dp), tint = color)
        Text(stringResource(label), style = AppText.Caption, color = color)
    }
}

private class FeatureCard(val feature: Feature, @DrawableRes val image: Int, val border: Color, val from: Color, val to: Color)

private val featureCards = listOf(
    FeatureCard(Feature.FINGER_CHARACTER, R.drawable.img_card_finger, Color(0x73A78BFA), Color(0xFF3B1D7A), Color(0xFF160B33)),
    FeatureCard(Feature.COSMIC_VORTEX, R.drawable.img_card_cosmic, Color(0x734ADE80), Color(0xFF0B4A2E), Color(0xFF051F18)),
    FeatureCard(Feature.REVERSE, R.drawable.img_card_reverse, Color(0x4D2EC4F0), Color(0xFF0B3A5E), Color(0xFF061428)),
    FeatureCard(Feature.HAND_TRACKING, R.drawable.img_card_hand, Color(0x73FBBF24), Color(0xFF5A3A07), Color(0xFF231503)),
)

@Composable
private fun Features(onFeature: (Feature) -> Unit) = Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
) {
    val shape = RoundedCornerShape(20.dp)
    Box(Modifier.fillMaxWidth().aspectRatio(328f / 240f).clip(shape).border(1.dp, Color(0x662EC4F0), shape).clickable { onFeature(Feature.HAND_TRACKING) }) {
        Image(painterResource(R.drawable.img_hero), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Column(Modifier.align(Alignment.CenterStart).fillMaxWidth(0.46f).padding(start = 16.dp, top = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.hero_title), style = AppText.Title.copy(lineHeight = 24.sp))
            Text(stringResource(R.string.hero_message), style = AppText.Small)
            AppButton(stringResource(R.string.try_it_now), { onFeature(Feature.HAND_TRACKING) }, height = 44.dp)
        }
    }
    featureCards.chunked(2).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            row.forEach { card -> FeatureTile(card, Modifier.weight(1f)) { onFeature(card.feature) } }
        }
    }
}

@Composable
private fun FeatureTile(card: FeatureCard, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier.aspectRatio(1f).clip(shape).background(Brush.verticalGradient(listOf(card.from, card.to)))
            .border(1.dp, card.border, shape).clickable(role = Role.Button, onClick = onClick),
    ) {
        // Some pictures have a black backdrop; fading their lower edge blends them into the card.
        Image(
            painterResource(card.image), null,
            Modifier.fillMaxSize().padding(bottom = 28.dp).graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(Brush.verticalGradient(0.7f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
                },
            contentScale = ContentScale.Crop, alignment = Alignment.TopCenter,
        )
        Row(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 12.dp, end = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(card.feature.title), Modifier.weight(1f), style = AppText.Heading.copy(lineHeight = 18.sp), maxLines = 2)
            Box(Modifier.size(36.dp).background(card.border, CircleShape), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_open), null, Modifier.size(20.dp), tint = Color.White)
            }
        }
    }
}

@Composable
private fun Collection(viewModel: CreationViewModel, onCreation: (Creation) -> Unit, onCreate: () -> Unit) {
    val creations by viewModel.repository.creations.collectAsStateWithLifecycle()
    var videos by rememberSaveable { mutableStateOf(true) }
    val shown = creations.filter { it.isVideo == videos }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().height(48.dp).clip(RoundedCornerShape(60.dp))
                .background(AppColors.Panel).border(1.dp, AppColors.Border, RoundedCornerShape(60.dp)).padding(4.dp),
        ) {
            listOf(true to R.string.videos, false to R.string.photos).forEach { (isVideo, label) ->
                val selected = videos == isVideo
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(60.dp))
                        .background(if (selected) AppColors.PrimaryButton else Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent)))
                        .clickable(role = Role.Tab) { videos = isVideo },
                    contentAlignment = Alignment.Center,
                ) { Text(stringResource(label), style = AppText.Heading, color = if (selected) Color.White else AppColors.TextMuted) }
            }
        }
        if (shown.isEmpty()) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            ) {
                Image(painterResource(R.drawable.img_empty), null, Modifier.size(200.dp))
                Text(stringResource(if (videos) R.string.no_video_yet else R.string.no_photo_yet), style = AppText.Title)
                Text(stringResource(R.string.empty_collection_message), style = AppText.Small, textAlign = TextAlign.Center)
                AppButton(stringResource(R.string.create_now), onCreate, Modifier.fillMaxWidth())
            }
        } else {
            LazyVerticalGrid(
                GridCells.Fixed(2), Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 8.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(shown, key = { it.id }) { creation ->
                    Box(
                        Modifier.aspectRatio(156f / 208f).clip(RoundedCornerShape(16.dp)).border(1.dp, AppColors.Border, RoundedCornerShape(16.dp))
                            .clickable { onCreation(creation) },
                        contentAlignment = Alignment.Center,
                    ) {
                        CreationImage(viewModel, creation, Modifier.fillMaxSize())
                        if (creation.isVideo) {
                            Box(Modifier.size(40.dp).background(Color(0x99000000), CircleShape), contentAlignment = Alignment.Center) {
                                Icon(painterResource(R.drawable.ic_play), stringResource(R.string.play), Modifier.size(24.dp), tint = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}
