package com.dragsense.ai.feature.calibration

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dragsense.ai.core.data.DataContainer
import com.dragsense.ai.core.model.CalibrationResult
import com.dragsense.ai.core.model.CalibrationStep
import com.dragsense.ai.core.model.Calibrator
import com.dragsense.ai.core.model.Confidence
import com.dragsense.ai.core.model.Session
import com.dragsense.ai.core.model.Shot
import com.dragsense.ai.core.model.TrainingMode
import com.dragsense.ai.core.model.UserSettings
import com.dragsense.ai.core.ui.Aurora
import com.dragsense.ai.core.ui.GlassCard
import com.dragsense.ai.core.ui.ScreenScaffold
import com.dragsense.ai.feature.training.ArenaHud
import com.dragsense.ai.feature.training.DragArena
import com.dragsense.ai.feature.training.LandscapeImmersive
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

data class CalibrationState(
    val settings: UserSettings? = null,
    val plan: List<CalibrationStep> = emptyList(),
    val index: Int = 0,
    val scored: List<Shot> = emptyList(),
    val result: CalibrationResult? = null,
) {
    val running get() = plan.isNotEmpty() && result == null
}

class CalibrationViewModel(private val data: DataContainer) : ViewModel() {
    private val _state = MutableStateFlow(CalibrationState())
    val state = _state.asStateFlow()
    private var startedAt = 0L

    init {
        viewModelScope.launch {
            data.settings.settings.collect { settings -> _state.update { it.copy(settings = settings) } }
        }
    }

    fun start() {
        val settings = _state.value.settings ?: return
        startedAt = System.currentTimeMillis()
        _state.value = CalibrationState(settings, Calibrator.plan(settings.generalSensitivity))
    }

    fun cancel() {
        _state.value = CalibrationState(_state.value.settings)
    }

    fun onShot(shot: Shot) {
        val s = _state.value
        val step = s.plan.getOrNull(s.index) ?: return
        val scored = if (step.warmUp) s.scored else s.scored + shot
        val done = s.index + 1 >= s.plan.size
        _state.value = s.copy(
            index = s.index + 1,
            scored = scored,
            result = if (done) Calibrator.evaluate(scored) else null,
        )
        if (done) {
            val session = Session(mode = TrainingMode.CALIBRATION, startedAtEpochMs = startedAt, shots = scored)
            viewModelScope.launch { withContext(NonCancellable) { data.sessions.save(session) } }
        }
    }

    fun apply(sensitivity: Int) {
        viewModelScope.launch { data.settings.update { it.copy(generalSensitivity = sensitivity) } }
    }
}

@Composable
fun CalibrationScreen(data: DataContainer, onBack: () -> Unit) {
    val model = viewModel { CalibrationViewModel(data) }
    val state by model.state.collectAsStateWithLifecycle()
    val settings = state.settings
    val result = state.result

    if (state.running && settings != null) {
        val step = state.plan[state.index]
        BackHandler(onBack = model::cancel)
        LandscapeImmersive()
        Box(Modifier.fillMaxSize()) {
            DragArena(
                shotIndex = state.index,
                mode = TrainingMode.CALIBRATION,
                sensitivity = step.sensitivity,
                settings = settings,
                onShot = model::onShot,
            )
            ArenaHud(
                done = state.index,
                total = state.plan.size,
                status = "Feel ${step.block + 1} of ${state.plan.last().block + 1}" +
                    if (step.warmUp) " · warm-up" else " · scored",
                onExit = model::cancel,
            )
        }
        return
    }

    ScreenScaffold("Sensitivity Calibration", onBack) {
        if (result == null) {
            GlassCard(Modifier.fillMaxWidth()) {
                Text("Current General: ${settings?.generalSensitivity ?: "–"}", style = MaterialTheme.typography.titleLarge)
                Text(
                    "You will try ${Calibrator.candidates(settings?.generalSensitivity ?: 100).size} hidden " +
                        "sensitivities, ${Calibrator.WARM_UP_SHOTS} warm-up and ${Calibrator.SCORED_SHOTS} " +
                        "scored shots each. Drag the way you normally do. It takes about two minutes.",
                    color = Aurora.Muted,
                )
            }
            Button(onClick = model::start, enabled = settings != null, modifier = Modifier.fillMaxWidth()) {
                Text("Start calibration")
            }
        } else {
            ResultCards(result, current = settings?.generalSensitivity)
            Button(
                onClick = { model.apply(result.recommended) },
                enabled = settings?.generalSensitivity != result.recommended,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (settings?.generalSensitivity == result.recommended) "Applied in DragSense" else "Apply ${result.recommended}")
            }
            OutlinedButton(onClick = model::start, modifier = Modifier.fillMaxWidth()) { Text("Test again") }
        }
        Text(
            "The number is relative to this trainer's drag model. In the game, treat it as a starting " +
                "point and fine-tune in small steps. DragSense never reads or changes the game.",
            color = Aurora.Muted,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun ResultCards(result: CalibrationResult, current: Int?) {
    var target by remember { mutableIntStateOf(0) }
    LaunchedEffect(result) { target = result.recommended }
    val shown by animateIntAsState(target, tween(900), label = "recommended")

    GlassCard(Modifier.fillMaxWidth()) {
        Text("Recommended General", color = Aurora.Muted)
        Text("$shown", style = MaterialTheme.typography.displayLarge, color = Aurora.Cyan)
        Text(
            when (result.confidence) {
                Confidence.HIGH -> "High confidence: one clear sweet spot."
                Confidence.MEDIUM -> "Medium confidence. Another run will sharpen it."
                Confidence.LOW -> "Low confidence: results were too close or uneven. Run it again before relying on it."
            },
        )
        if (current != null) Text("Currently set: $current", color = Aurora.Muted)
    }
    GlassCard(Modifier.fillMaxWidth()) {
        Text("What you tested", style = MaterialTheme.typography.titleMedium)
        result.candidates.forEach { c ->
            Row(Modifier.padding(top = 10.dp)) {
                Text("Sens ${c.sensitivity}", modifier = Modifier.weight(1f))
                Text("score ${c.averageScore.roundToInt()} · ${c.headshots}/${c.shots} headshots", color = Aurora.Muted)
            }
            LinearProgressIndicator(progress = { c.averageScore / 100f }, modifier = Modifier.fillMaxWidth())
        }
    }
}
