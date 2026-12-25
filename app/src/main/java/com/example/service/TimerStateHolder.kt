package com.example.service

import com.example.model.FlashType
import com.example.model.TimerSettings
import com.example.model.TimerStatus
import com.example.model.TimerUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Shared state holder keeping the UI and background HiitTimerService
 * perfectly synchronized even when the screen turns off or app is reopened.
 */
object TimerStateHolder {

    private val _uiState = MutableStateFlow(TimerUiState())
    val uiState: StateFlow<TimerUiState> = _uiState.asStateFlow()

    @Volatile
    var elapsedBeforePauseMs: Long = 0L

    @Volatile
    var startRealtimeMs: Long = 0L

    @Volatile
    var lastBeepIndex: Int = 0

    @Volatile
    var settingsInitialized: Boolean = false

    fun updateSettings(
        settings: TimerSettings,
        resetElapsed: Boolean,
        keepInputText: Boolean = false,
    ) {
        val totalSec = max(6, (settings.totalMinutes * 60.0).roundToInt())
        val rawIntervalSec = max(6, (settings.intervalMinutes * 60.0).roundToInt())
        val intervalSec = min(rawIntervalSec, totalSec)

        if (resetElapsed) {
            elapsedBeforePauseMs = 0L
            lastBeepIndex = 0
        }

        val currentElapsed = if (resetElapsed) 0L else _uiState.value.elapsedMs.coerceAtMost(totalSec * 1000L)
        val totalText = if (keepInputText) _uiState.value.totalInputText else formatNumber(settings.totalMinutes)
        val intervalText = if (keepInputText) _uiState.value.intervalInputText else formatNumber(settings.intervalMinutes)

        _uiState.update {
            it.copy(
                settings = settings,
                totalInputText = totalText,
                intervalInputText = intervalText,
                status = if (resetElapsed && it.status == TimerStatus.DONE) TimerStatus.READY else it.status,
            )
        }

        updateMetrics(
            elapsedMs = currentElapsed,
            totalSec = totalSec,
            intervalSec = intervalSec,
            status = _uiState.value.status,
        )
    }

    fun updateInputText(totalText: String? = null, intervalText: String? = null) {
        _uiState.update {
            it.copy(
                totalInputText = totalText ?: it.totalInputText,
                intervalInputText = intervalText ?: it.intervalInputText,
            )
        }
    }

    fun updateStatus(status: TimerStatus) {
        _uiState.update { it.copy(status = status) }
    }

    fun setFlash(type: FlashType) {
        _uiState.update {
            it.copy(
                flashType = type,
                flashTriggerId = if (type == FlashType.NONE) it.flashTriggerId else it.flashTriggerId + 1,
            )
        }
    }

    fun updateMetrics(
        elapsedMs: Long,
        totalSec: Int,
        intervalSec: Int,
        status: TimerStatus,
    ) {
        val totalMs = totalSec * 1000L
        val intervalMs = max(1000L, intervalSec * 1000L)
        val clampedElapsed = elapsedMs.coerceIn(0L, totalMs)
        val remainingTotalMs = max(0L, totalMs - clampedElapsed)
        val totalRounds = max(1, ceil(totalSec.toDouble() / intervalSec.toDouble()).toInt())
        val currentRound = if (remainingTotalMs == 0L) {
            totalRounds
        } else {
            min(totalRounds, (clampedElapsed / intervalMs).toInt() + 1)
        }
        val intoIntervalMs = clampedElapsed % intervalMs
        val remainingIntervalMs = if (remainingTotalMs <= 0L) {
            0L
        } else {
            min(remainingTotalMs, intervalMs - intoIntervalMs)
        }
        val totalProgress = if (totalMs > 0L) (clampedElapsed.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) else 0f
        val intervalProgress = if (remainingTotalMs <= 0L) {
            1f
        } else {
            (intoIntervalMs.toFloat() / intervalMs.toFloat()).coerceIn(0f, 1f)
        }

        _uiState.update {
            it.copy(
                status = status,
                totalSeconds = totalSec,
                intervalSeconds = intervalSec,
                elapsedMs = clampedElapsed,
                remainingTotalMs = remainingTotalMs,
                remainingIntervalMs = remainingIntervalMs,
                currentRound = currentRound,
                totalRounds = totalRounds,
                totalProgress = totalProgress,
                intervalProgress = intervalProgress,
            )
        }
    }

    private fun formatNumber(value: Double): String {
        val rounded = (value * 10.0).roundToInt() / 10.0
        return if (rounded % 1.0 == 0.0) {
            rounded.toInt().toString()
        } else {
            String.format("%.1f", rounded)
        }
    }
}
