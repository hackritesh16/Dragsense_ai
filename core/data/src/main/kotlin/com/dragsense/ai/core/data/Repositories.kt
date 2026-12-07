package com.dragsense.ai.core.data

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import com.dragsense.ai.core.model.CrosshairColor
import com.dragsense.ai.core.model.Outcome
import com.dragsense.ai.core.model.PathCodec
import com.dragsense.ai.core.model.Sensitivity
import com.dragsense.ai.core.model.Session
import com.dragsense.ai.core.model.Shot
import com.dragsense.ai.core.model.TargetSize
import com.dragsense.ai.core.model.TrainingMode
import com.dragsense.ai.core.model.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Training history, stored only on this device. */
class SessionRepository internal constructor(private val dao: SessionDao) {

    val sessions: Flow<List<Session>> = dao.observeAll().map { rows -> rows.map { it.toModel() } }

    suspend fun save(session: Session): Long = dao.insert(
        SessionEntity(mode = session.mode.name, startedAtEpochMs = session.startedAtEpochMs),
        session.shots.map { it.toEntity() },
    )

    suspend fun delete(id: Long) = dao.delete(id)

    suspend fun clear() = dao.deleteAll()
}

private val Context.settingsStore by preferencesDataStore(
    name = "settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class SettingsRepository internal constructor(context: Context) {
    private val store = context.settingsStore

    val settings: Flow<UserSettings> = store.data.map { it.toModel() }

    suspend fun update(change: (UserSettings) -> UserSettings) {
        store.edit { prefs -> prefs.write(change(prefs.toModel())) }
    }

    private fun Preferences.toModel(): UserSettings {
        val d = UserSettings()
        return UserSettings(
            generalSensitivity = (this[SENSITIVITY] ?: d.generalSensitivity)
                .coerceIn(Sensitivity.MIN, Sensitivity.MAX),
            shotsPerSession = this[SHOTS] ?: d.shotsPerSession,
            targetSize = TargetSize.entries.firstOrNull { it.name == this[TARGET] } ?: d.targetSize,
            crosshairColor = CrosshairColor.entries.firstOrNull { it.name == this[CROSSHAIR] } ?: d.crosshairColor,
            haptics = this[HAPTICS] ?: d.haptics,
            showDragTrail = this[TRAIL] ?: d.showDragTrail,
            fireButtonOnLeft = this[FIRE_LEFT] ?: d.fireButtonOnLeft,
        )
    }

    private fun MutablePreferences.write(s: UserSettings) {
        this[SENSITIVITY] = s.generalSensitivity.coerceIn(Sensitivity.MIN, Sensitivity.MAX)
        this[SHOTS] = s.shotsPerSession
        this[TARGET] = s.targetSize.name
        this[CROSSHAIR] = s.crosshairColor.name
        this[HAPTICS] = s.haptics
        this[TRAIL] = s.showDragTrail
        this[FIRE_LEFT] = s.fireButtonOnLeft
    }

    private companion object {
        val SENSITIVITY = intPreferencesKey("general_sensitivity")
        val SHOTS = intPreferencesKey("shots_per_session")
        val TARGET = stringPreferencesKey("target_size")
        val CROSSHAIR = stringPreferencesKey("crosshair_color")
        val HAPTICS = booleanPreferencesKey("haptics")
        val TRAIL = booleanPreferencesKey("drag_trail")
        val FIRE_LEFT = booleanPreferencesKey("fire_left")
    }
}

/** Process-wide repositories. Create once, in the Application. */
class DataContainer(context: Context) {
    private val app = context.applicationContext

    val sessions = SessionRepository(
        Room.databaseBuilder(app, DragSenseDatabase::class.java, "dragsense.db").build().sessions(),
    )
    val settings = SettingsRepository(app)
}

private fun SessionWithShots.toModel() = Session(
    id = session.id,
    mode = TrainingMode.valueOf(session.mode),
    startedAtEpochMs = session.startedAtEpochMs,
    shots = shots.sortedBy { it.id }.map {
        Shot(
            outcome = Outcome.valueOf(it.outcome),
            score = it.score,
            errorX = it.errorX,
            errorY = it.errorY,
            overshoot = it.overshoot,
            reactionMs = it.reactionMs,
            durationMs = it.durationMs,
            fingerDistance = it.fingerDistance,
            straightness = it.straightness,
            sensitivity = it.sensitivity,
            path = PathCodec.decode(it.path),
        )
    },
)

private fun Shot.toEntity() = ShotEntity(
    sessionId = 0,
    outcome = outcome.name,
    score = score,
    errorX = errorX,
    errorY = errorY,
    overshoot = overshoot,
    reactionMs = reactionMs,
    durationMs = durationMs,
    fingerDistance = fingerDistance,
    straightness = straightness,
    sensitivity = sensitivity,
    path = PathCodec.encode(path),
)
