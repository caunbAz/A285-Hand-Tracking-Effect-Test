package com.ag.sampleadsfirstflow.ui.main.component

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.ag.sampleadsfirstflow.R
import com.ag.sampleadsfirstflow.effect.model.Feature

object AppColors {
    val Background = Color(0xFF050B1F)
    val Panel = Color(0xF20E1E3F)
    val Accent = Color(0xFF2EC4F0)
    val AccentDark = Color(0xFF0779A8)
    val Border = Color(0x402EC4F0)
    val Text = Color.White
    val TextSecondary = Color(0xFFB0B8BC)
    val TextMuted = Color(0xFF7C8A97)
    val Success = Color(0xFF4ADE80)
    val Danger = Color(0xFFFF4D4D)
    val Scrim = Color(0x99000000)
    val PrimaryButton = Brush.verticalGradient(listOf(Color(0xFF0E9BD6), Color(0xFF05557A)))
}

object AppText {
    private val baloo = FontFamily(Font(R.font.baloo_regular))
    private val roboto = FontFamily(
        Font(R.font.roboto_400), Font(R.font.roboto_500, FontWeight.Medium), Font(R.font.roboto_700, FontWeight.Bold),
    )
    val Title = TextStyle(fontFamily = baloo, fontSize = 20.sp, color = AppColors.Text)
    val Heading = TextStyle(fontFamily = baloo, fontSize = 16.sp, color = AppColors.Text)
    val Label = TextStyle(fontFamily = baloo, fontSize = 14.sp, color = AppColors.Text)
    val Body = TextStyle(fontFamily = roboto, fontSize = 16.sp, color = AppColors.Text)
    val Small = TextStyle(fontFamily = roboto, fontSize = 14.sp, color = AppColors.TextSecondary)
    val Caption = TextStyle(fontFamily = roboto, fontSize = 12.sp, color = AppColors.TextSecondary)
}

val Feature.accent: Color
    get() = when (this) {
        Feature.HAND_TRACKING -> Color(0xFFFBBF24)
        Feature.REVERSE, Feature.COSMIC_VORTEX -> Color(0xFF22C55E)
        Feature.FINGER_CHARACTER -> Color(0xFFA78BFA)
    }

@Composable
fun AppTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = darkColorScheme(
        primary = AppColors.Accent, background = AppColors.Background, surface = AppColors.Panel,
        onSurface = AppColors.Text, onBackground = AppColors.Text,
    ),
    content = content,
)
