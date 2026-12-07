package com.dragsense.ai.feature.training

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dragsense.ai.core.data.DataContainer
import com.dragsense.ai.core.model.Session
import com.dragsense.ai.core.model.Shot
import com.dragsense.ai.core.model.TrainingMode
import com.dragsense.ai.core.model.UserSettings
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class TrainingState(
    /** Null until loaded; fixed for the whole session. */
    val settings: UserSettings? = null,
    val shots: List<Shot> = emptyList(),
    val finished: Boolean = false,
)

class TrainingViewModel(private val data: DataContainer, val mode: TrainingMode) : ViewModel() {
    private val _state = MutableStateFlow(TrainingState())
    val state = _state.asStateFlow()
    private var startedAt = System.currentTimeMillis()

    init {
        viewModelScope.launch {
            val settings = data.settings.settings.first()
            _state.update { it.copy(settings = settings) }
        }
    }

    fun onShot(shot: Shot) {
        val current = _state.value
        val total = current.settings?.shotsPerSession ?: return
        if (current.finished) return
        _state.value = current.copy(shots = current.shots + shot)
        if (current.shots.size + 1 >= total) finish()
    }

    /** Ends the session and stores whatever has been fired. */
    fun finish() {
        val current = _state.value
        if (current.finished || current.shots.isEmpty()) return
        _state.value = current.copy(finished = true)
        val session = Session(mode = mode, startedAtEpochMs = startedAt, shots = current.shots)
        viewModelScope.launch {
            withContext(NonCancellable) { data.sessions.save(session) }
        }
    }

    fun restart() {
        startedAt = System.currentTimeMillis()
        _state.update { it.copy(shots = emptyList(), finished = false) }
    }
}
