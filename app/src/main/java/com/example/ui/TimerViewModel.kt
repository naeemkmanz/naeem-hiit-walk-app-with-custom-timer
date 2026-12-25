package com.example.ui

import android.app.Application
import android.media.AudioManager
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SettingsRepository
import com.example.model.FinishSoundStyle
import com.example.model.IntervalSoundStyle
import com.example.model.TimerPreset
import com.example.model.TimerSettings
import com.example.model.TimerStatus
import com.example.model.TimerUiState
import com.example.service.HiitTimerService
import com.example.service.TimerStateHolder
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

class TimerViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepository = SettingsRepository(application)
    val uiState: StateFlow<TimerUiState> = TimerStateHolder.uiState

    init {
        viewModelScope.launch {
            if (!TimerStateHolder.settingsInitialized) {
                val saved = runCatching { settingsRepository.settingsFlow.first() }
                    .getOrDefault(TimerSettings())
                if (!TimerStateHolder.settingsInitialized) {
                    TimerStateHolder.settingsInitialized = true
                    if (!uiState.value.isRunning) {
                        TimerStateHolder.updateSettings(saved, resetElapsed = true)
                    }
                }
            }
        }
    }

    fun toggleStartPause() {
        val ctx = getApplication<Application>()
        when (uiState.value.status) {
            TimerStatus.RUNNING -> HiitTimerService.sendCommand(ctx, HiitTimerService.ACTION_PAUSE)
            TimerStatus.READY, TimerStatus.PAUSED, TimerStatus.DONE -> {
                warnIfSilent()
                HiitTimerService.sendCommand(ctx, HiitTimerService.ACTION_START)
            }
        }
    }

    fun resetTimer() {
        HiitTimerService.sendCommand(getApplication(), HiitTimerService.ACTION_RESET)
    }

    fun applyPreset(preset: TimerPreset) {
        if (uiState.value.isRunning) {
            HiitTimerService.sendCommand(getApplication(), HiitTimerService.ACTION_PAUSE)
        }
        val updated = uiState.value.settings.copy(
            totalMinutes = preset.totalMinutes,
            intervalMinutes = preset.intervalMinutes,
        )
        persistAndApply(updated, resetElapsed = true)
    }

    fun onTotalInputChanged(raw: String) {
        TimerStateHolder.updateInputText(totalText = raw)
        val parsed = raw.toDoubleOrNull() ?: return
        if (parsed in 0.1..180.0) {
            val updated = uiState.value.settings.copy(totalMinutes = parsed)
            persistAndApply(updated, resetElapsed = !uiState.value.isRunning, keepInputText = true)
        }
    }

    fun onIntervalInputChanged(raw: String) {
        TimerStateHolder.updateInputText(intervalText = raw)
        val parsed = raw.toDoubleOrNull() ?: return
        if (parsed in 0.1..60.0) {
            val updated = uiState.value.settings.copy(intervalMinutes = parsed)
            persistAndApply(updated, resetElapsed = !uiState.value.isRunning, keepInputText = true)
        }
    }

    fun adjustTotalMinutes(delta: Double) {
        val current = uiState.value.settings.totalMinutes
        val next = (current + delta).coerceIn(1.0, 180.0)
        val updated = uiState.value.settings.copy(totalMinutes = next)
        persistAndApply(updated, resetElapsed = !uiState.value.isRunning)
    }

    fun adjustIntervalMinutes(delta: Double) {
        val current = uiState.value.settings.intervalMinutes
        val next = ((current + delta) * 10.0).roundToInt() / 10.0
        val clamped = next.coerceIn(0.1, 60.0)
        val updated = uiState.value.settings.copy(intervalMinutes = clamped)
        persistAndApply(updated, resetElapsed = !uiState.value.isRunning)
    }

    fun onLengthScaleChanged(scale: Float) {
        val rounded = ((scale * 10f).roundToInt() / 10f).coerceIn(0.4f, 2.5f)
        val updated = uiState.value.settings.copy(lengthScale = rounded)
        persistAndApply(updated, resetElapsed = false)
    }

    fun onIntervalSoundSelected(style: IntervalSoundStyle) {
        val updated = uiState.value.settings.copy(intervalSound = style)
        persistAndApply(updated, resetElapsed = false)
        testBeep()
    }

    fun onFinishSoundSelected(style: FinishSoundStyle) {
        val updated = uiState.value.settings.copy(finishSound = style)
        persistAndApply(updated, resetElapsed = false)
        testFinish()
    }

    fun toggleMute() {
        val updated = uiState.value.settings.copy(isMuted = !uiState.value.settings.isMuted)
        persistAndApply(updated, resetElapsed = false)
    }

    fun toggleVibrate() {
        val updated = uiState.value.settings.copy(
            isVibrateEnabled = !uiState.value.settings.isVibrateEnabled
        )
        persistAndApply(updated, resetElapsed = false)
    }

    fun testBeep() {
        warnIfSilent()
        HiitTimerService.sendCommand(getApplication(), HiitTimerService.ACTION_TEST_BEEP)
    }

    fun testFinish() {
        warnIfSilent()
        HiitTimerService.sendCommand(getApplication(), HiitTimerService.ACTION_TEST_FINISH)
    }

    private fun warnIfSilent() {
        val ctx = getApplication<Application>()
        if (uiState.value.settings.isMuted) {
            Toast.makeText(
                ctx,
                "Sound is muted — tap speaker icon to turn ON",
                Toast.LENGTH_SHORT,
            ).show()
        } else {
            val am = ctx.getSystemService(AudioManager::class.java)
            val vol = runCatching { am?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 1 }.getOrDefault(1)
            if (vol <= 0) {
                Toast.makeText(
                    ctx,
                    "Media volume is 0 — please raise volume",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    private fun persistAndApply(
        settings: TimerSettings,
        resetElapsed: Boolean,
        keepInputText: Boolean = false,
    ) {
        TimerStateHolder.updateSettings(settings, resetElapsed, keepInputText)
        viewModelScope.launch {
            runCatching { settingsRepository.saveSettings(settings) }
        }
    }
}

fun formatTimeMs(ms: Long): String {
    val totalSec = max(0L, ceil(ms / 1000.0).toLong())
    val minutes = totalSec / 60L
    val seconds = totalSec % 60L
    return String.format("%02d:%02d", minutes, seconds)
}
