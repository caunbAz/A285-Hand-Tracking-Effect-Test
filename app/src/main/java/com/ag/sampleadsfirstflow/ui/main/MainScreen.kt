package com.ag.sampleadsfirstflow.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.ag.sampleadsfirstflow.effect.model.Feature
import com.ag.sampleadsfirstflow.ui.main.component.AppTheme
import com.ag.sampleadsfirstflow.ui.main.screen.CameraScreen
import com.ag.sampleadsfirstflow.ui.main.screen.CharactersScreen
import com.ag.sampleadsfirstflow.ui.main.screen.DetailScreen
import com.ag.sampleadsfirstflow.ui.main.screen.EffectsScreen
import com.ag.sampleadsfirstflow.ui.main.screen.HomeScreen
import com.ag.sampleadsfirstflow.ui.main.screen.LanguageScreen
import com.ag.sampleadsfirstflow.ui.main.screen.MusicScreen
import com.ag.sampleadsfirstflow.ui.main.screen.PreviewScreen
import com.ag.sampleadsfirstflow.ui.main.screen.ReviewScreen
import com.ag.sampleadsfirstflow.ui.main.screen.SavedScreen
import com.ag.sampleadsfirstflow.ui.main.screen.SettingsScreen

private object Routes {
    const val HOME = "home"
    const val EFFECTS = "effects/{feature}/{pick}"
    const val CHARACTERS = "characters"
    const val PREVIEW = "preview"
    const val CAMERA = "camera"
    const val MUSIC = "music"
    const val REVIEW = "review"
    const val SAVED = "saved"
    const val DETAIL = "detail/{id}"
    const val SETTINGS = "settings"
    const val LANGUAGE = "language"

    /** [pick] is true when the camera asks for another effect and expects to be shown again. */
    fun effects(feature: Feature, pick: Boolean) = "effects/${feature.id}/$pick"
    fun detail(id: String) = "detail/$id"
}

/**
 * Everything after the first-open flow.
 *
 * [onEnterFeature] wraps the step from an effect list to the next screen, so the activity can show an
 * interstitial there.
 */
@Composable
fun MainScreen(
    viewModel: CreationViewModel,
    languageCode: String,
    onLanguageSelected: (String) -> Unit,
    onEnterFeature: (() -> Unit) -> Unit,
    onExit: () -> Unit,
) = AppTheme {
    val nav = rememberNavController()
    val back: () -> Unit = { nav.popBackStack() }
    fun home(collection: Boolean = false) {
        viewModel.showCollection = collection
        nav.popBackStack(Routes.HOME, inclusive = false)
    }

    val goHome: () -> Unit = { home() }

    NavHost(nav, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                viewModel = viewModel,
                onFeature = { nav.open(Routes.effects(it, pick = false)) },
                onCreation = { nav.open(Routes.detail(it.id)) },
                onSettings = { nav.open(Routes.SETTINGS) },
                onExit = onExit,
            )
        }
        composable(Routes.EFFECTS) { entry ->
            val feature = Feature.fromId(entry.arguments?.getString("feature")) ?: Feature.HAND_TRACKING
            val pick = entry.arguments?.getString("pick") == "true"
            EffectsScreen(
                viewModel, feature, back,
                onCustom = { nav.open(Routes.CHARACTERS) },
                onChoice = { choice ->
                    viewModel.select(choice)
                    if (pick) back()
                    else onEnterFeature { nav.open(if (feature == Feature.FINGER_CHARACTER) Routes.CAMERA else Routes.PREVIEW) }
                },
            )
        }
        composable(Routes.CHARACTERS) {
            CharactersScreen(viewModel, back) {
                viewModel.useCustomCharacters()
                // Coming from the camera: go back to it instead of stacking a second one.
                if (!nav.popBackStack(Routes.CAMERA, inclusive = false)) nav.open(Routes.CAMERA)
            }
        }
        composable(Routes.PREVIEW) {
            NeedsState(viewModel.choice != null, goHome) { PreviewScreen(viewModel, back) { nav.open(Routes.CAMERA) } }
        }
        composable(Routes.CAMERA) {
            NeedsState(viewModel.choice != null, goHome) {
                CameraScreen(
                    viewModel, back,
                    onMusic = { nav.open(Routes.MUSIC) },
                    onChangeEffect = { viewModel.choice?.let { nav.open(Routes.effects(it.feature, pick = true)) } },
                    onCaptured = { nav.open(Routes.REVIEW) },
                )
            }
        }
        composable(Routes.MUSIC) { MusicScreen(viewModel, back) }
        composable(Routes.REVIEW) {
            NeedsState(viewModel.draft != null || viewModel.saved != null, goHome) {
                ReviewScreen(
                    viewModel,
                    onRetry = { viewModel.discardDraft(); back() },
                    onSaved = { nav.navigate(Routes.SAVED) { popUpTo(Routes.CAMERA) } },
                )
            }
        }
        composable(Routes.SAVED) {
            NeedsState(viewModel.saved != null, goHome) {
                SavedScreen(
                    viewModel,
                    onHome = { home() },
                    onCollection = { home(collection = true) },
                    onRetry = back,
                    onChoice = { choice ->
                        viewModel.select(choice)
                        back()
                    },
                )
            }
        }
        composable(Routes.DETAIL) { entry ->
            DetailScreen(viewModel, entry.arguments?.getString("id").orEmpty(), back) { creation ->
                nav.open(if (viewModel.selectFrom(creation)) Routes.CAMERA else Routes.CHARACTERS)
            }
        }
        composable(Routes.SETTINGS) { SettingsScreen(back) { nav.open(Routes.LANGUAGE) } }
        composable(Routes.LANGUAGE) { LanguageScreen(languageCode, back, onLanguageSelected) }
    }
}

private fun NavHostController.open(route: String) = navigate(route) { launchSingleTop = true }

/** Android can restore the screen without the captured media; there is nothing to show then. */
@Composable
private fun NeedsState(available: Boolean, onMissing: () -> Unit, content: @Composable () -> Unit) {
    if (available) content() else LaunchedEffect(Unit) { onMissing() }
}
