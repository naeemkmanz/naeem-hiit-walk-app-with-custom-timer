package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.FinishSoundStyle
import com.example.model.IntervalSoundStyle
import com.example.model.TimerSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.timerSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "hiit_timer_settings"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val TOTAL_MINUTES = doublePreferencesKey("total_minutes")
        val INTERVAL_MINUTES = doublePreferencesKey("interval_minutes")
        val LENGTH_SCALE = floatPreferencesKey("length_scale")
        val INTERVAL_SOUND = stringPreferencesKey("interval_sound")
        val FINISH_SOUND = stringPreferencesKey("finish_sound")
        val IS_MUTED = booleanPreferencesKey("is_muted")
        val IS_VIBRATE = booleanPreferencesKey("is_vibrate")
    }

    val settingsFlow: Flow<TimerSettings> = context.timerSettingsDataStore.data.map { prefs ->
        TimerSettings(
            totalMinutes = (prefs[Keys.TOTAL_MINUTES] ?: 30.0).coerceIn(0.1, 180.0),
            intervalMinutes = (prefs[Keys.INTERVAL_MINUTES] ?: 3.0).coerceIn(0.1, 60.0),
            lengthScale = (prefs[Keys.LENGTH_SCALE] ?: 0.8f).coerceIn(0.3f, 2.5f),
            intervalSound = IntervalSoundStyle.fromKey(prefs[Keys.INTERVAL_SOUND]),
            finishSound = FinishSoundStyle.fromKey(prefs[Keys.FINISH_SOUND]),
            isMuted = prefs[Keys.IS_MUTED] ?: false,
            isVibrateEnabled = prefs[Keys.IS_VIBRATE] ?: true,
        )
    }

    suspend fun saveSettings(settings: TimerSettings) {
        context.timerSettingsDataStore.edit { prefs ->
            prefs[Keys.TOTAL_MINUTES] = settings.totalMinutes
            prefs[Keys.INTERVAL_MINUTES] = settings.intervalMinutes
            prefs[Keys.LENGTH_SCALE] = settings.lengthScale
            prefs[Keys.INTERVAL_SOUND] = settings.intervalSound.key
            prefs[Keys.FINISH_SOUND] = settings.finishSound.key
            prefs[Keys.IS_MUTED] = settings.isMuted
            prefs[Keys.IS_VIBRATE] = settings.isVibrateEnabled
        }
    }
}
