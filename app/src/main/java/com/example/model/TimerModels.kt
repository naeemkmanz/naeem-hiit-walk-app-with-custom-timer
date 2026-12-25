package com.example.model

import androidx.annotation.StringRes
import com.example.R

enum class TimerStatus {
    READY,
    RUNNING,
    PAUSED,
    DONE,
}

enum class FlashType {
    NONE,
    INTERVAL,
    FINISH,
}

enum class IntervalSoundStyle(
    val key: String,
    @StringRes val labelRes: Int,
) {
    BELL("bell", R.string.sound_bell),
    POWERUP("powerup", R.string.sound_powerup),
    TRIPLE("triple", R.string.sound_triple),
    LASER("laser", R.string.sound_laser),
    BUZZ("buzz", R.string.sound_buzz);

    companion object {
        fun fromKey(key: String?): IntervalSoundStyle =
            entries.firstOrNull { it.key == key } ?: BELL
    }
}

/**
 * Full 5-second celebratory finish-line sounds featuring stadium applause,
 * crowd cheering, finish bells, and triumphant victory fanfares.
 */
enum class FinishSoundStyle(
    val key: String,
    @StringRes val labelRes: Int,
) {
    APPLAUSE_FANFARE("applause_fanfare", R.string.finish_applause_fanfare),
    BELL_CHEERS("bell_cheers", R.string.finish_bell_cheers),
    GRAND_FANFARE("grand_fanfare", R.string.finish_grand_fanfare),
    CROWD_APPLAUSE("crowd_applause", R.string.finish_crowd_applause),
    VICTORY_CHIMES("victory_chimes", R.string.finish_victory_chimes);

    companion object {
        fun fromKey(key: String?): FinishSoundStyle =
            entries.firstOrNull { it.key == key } ?: APPLAUSE_FANFARE
    }
}

data class TimerPreset(
    val totalMinutes: Double,
    val intervalMinutes: Double,
    @StringRes val labelRes: Int,
)

val DefaultPresets = listOf(
    TimerPreset(30.0, 3.0, R.string.preset_30_3),
    TimerPreset(20.0, 2.0, R.string.preset_20_2),
    TimerPreset(15.0, 1.0, R.string.preset_15_1),
    TimerPreset(10.0, 0.5, R.string.preset_10_30),
)

data class TimerSettings(
    val totalMinutes: Double = 30.0,
    val intervalMinutes: Double = 3.0,
    val lengthScale: Float = 0.8f,
    val intervalSound: IntervalSoundStyle = IntervalSoundStyle.BELL,
    val finishSound: FinishSoundStyle = FinishSoundStyle.APPLAUSE_FANFARE,
    val isMuted: Boolean = false,
    val isVibrateEnabled: Boolean = true,
)

data class TimerUiState(
    val status: TimerStatus = TimerStatus.READY,
    val settings: TimerSettings = TimerSettings(),
    val totalSeconds: Int = 30 * 60,
    val intervalSeconds: Int = 3 * 60,
    val elapsedMs: Long = 0L,
    val remainingIntervalMs: Long = 3 * 60 * 1000L,
    val remainingTotalMs: Long = 30 * 60 * 1000L,
    val currentRound: Int = 1,
    val totalRounds: Int = 10,
    val totalProgress: Float = 0f,
    val intervalProgress: Float = 0f,
    val flashType: FlashType = FlashType.NONE,
    val flashTriggerId: Int = 0,
    val totalInputText: String = "30",
    val intervalInputText: String = "3",
) {
    val isRunning: Boolean get() = status == TimerStatus.RUNNING
    val isDone: Boolean get() = status == TimerStatus.DONE
}
