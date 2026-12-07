package com.dragsense.ai

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.dragsense.ai.core.data.DataContainer
import com.dragsense.ai.core.model.TrainingMode
import com.dragsense.ai.core.ui.Aurora
import com.dragsense.ai.feature.analysis.AnalysisScreen
import com.dragsense.ai.feature.calibration.CalibrationScreen
import com.dragsense.ai.feature.history.HistoryScreen
import com.dragsense.ai.feature.history.SessionDetailScreen
import com.dragsense.ai.feature.home.HomeScreen
import com.dragsense.ai.feature.settings.SettingsScreen
import com.dragsense.ai.feature.training.TrainingScreen
import com.dragsense.ai.feature.training.TrainingSetupScreen

private object Routes {
    const val HOME = "home"
    const val SETUP = "setup"
    const val TRAIN = "train/{mode}"
    const val CALIBRATION = "calibration"
    const val ANALYSIS = "analysis"
    const val HISTORY = "history"
    const val SESSION = "history/{id}"
    const val SETTINGS = "settings"
}

/** Ignores taps that arrive while a transition is already running. */
private fun NavHostController.go(route: String) {
    if (currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) navigate(route)
}

private fun NavHostController.back() {
    if (previousBackStackEntry != null) popBackStack()
}

@Composable
fun DragSenseNavHost(data: DataContainer) {
    val nav = rememberNavController()
    NavHost(
        navController = nav,
        startDestination = Routes.HOME,
        modifier = Modifier.fillMaxSize().background(Aurora.Night),
        enterTransition = { fadeIn(tween(280)) + slideInHorizontally(tween(280)) { it / 8 } },
        exitTransition = { fadeOut(tween(200)) },
        popEnterTransition = { fadeIn(tween(280)) },
        popExitTransition = { fadeOut(tween(200)) + slideOutHorizontally(tween(280)) { it / 8 } },
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                data = data,
                onTrain = { nav.go(Routes.SETUP) },
                onCalibrate = { nav.go(Routes.CALIBRATION) },
                onAnalysis = { nav.go(Routes.ANALYSIS) },
                onHistory = { nav.go(Routes.HISTORY) },
                onSettings = { nav.go(Routes.SETTINGS) },
            )
        }
        composable(Routes.SETUP) {
            TrainingSetupScreen(onStart = { nav.go("train/${it.name}") }, onBack = nav::back)
        }
        composable(Routes.TRAIN) { entry ->
            val mode = TrainingMode.entries.firstOrNull { it.name == entry.arguments?.getString("mode") }
                ?: TrainingMode.DRAG_HEADSHOT
            TrainingScreen(data = data, mode = mode, onExit = nav::back)
        }
        composable(Routes.CALIBRATION) { CalibrationScreen(data = data, onBack = nav::back) }
        composable(Routes.ANALYSIS) {
            AnalysisScreen(data = data, onTrain = { nav.go(Routes.SETUP) }, onBack = nav::back)
        }
        composable(Routes.HISTORY) {
            HistoryScreen(data = data, onOpen = { nav.go("history/$it") }, onBack = nav::back)
        }
        composable(Routes.SESSION, arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
            SessionDetailScreen(data = data, sessionId = entry.arguments?.getLong("id") ?: 0L, onBack = nav::back)
        }
        composable(Routes.SETTINGS) { SettingsScreen(data = data, onBack = nav::back) }
    }
}
